package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Storage-safe, local-only device store for:
 * 1) Proof photo thumbnails in app filesDir/proofs (strictly bounded to 10 MB with LRU eviction and atomic writes)
 * 2) Device Assignment preference ("Shared / Parent" vs locked to a specific childId)
 *
 * Uses lazy prefs and an in-memory file-existence cache warmed on Dispatchers.IO
 * so Compose composition never blocks the main thread with disk I/O.
 */
class LocalProofStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs by lazy {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val proofsDir: File by lazy {
        File(appContext.filesDir, "proofs")
    }
    private val existingFiles = ConcurrentHashMap<String, File>()

    private val _proofVersion = MutableStateFlow(0)
    val proofVersion: StateFlow<Int> = _proofVersion.asStateFlow()

    suspend fun warmCache(): String = withContext(Dispatchers.IO) {
        existingFiles.clear()
        val dir = proofsDir
        if (dir.exists()) {
            // Clean up any leftover temp files from interrupted writes
            dir.listFiles()?.forEach { f ->
                when {
                    f.name.endsWith(".tmp") -> runCatching { f.delete() }
                    f.isFile && f.length() > 0L && f.name.endsWith(".jpg") -> {
                        existingFiles[f.name.removeSuffix(".jpg")] = f
                    }
                    f.isFile && f.length() == 0L -> runCatching { f.delete() }
                }
            }
            enforceStorageLimitLocked(dir, protectKey = null)
        }
        _proofVersion.value = _proofVersion.value + 1
        prefs.getString(KEY_DEVICE_OWNER_CHILD_ID, "") ?: ""
    }

    fun getDeviceOwnerChildId(): String = prefs.getString(KEY_DEVICE_OWNER_CHILD_ID, "") ?: ""

    fun setDeviceOwnerChildId(childId: String) {
        prefs.edit().putString(KEY_DEVICE_OWNER_CHILD_ID, childId.trim()).apply()
    }

    fun getLastSelectedChildId(): String = prefs.getString(KEY_LAST_SELECTED_CHILD_ID, "") ?: ""

    fun setLastSelectedChildId(childId: String) {
        prefs.edit().putString(KEY_LAST_SELECTED_CHILD_ID, childId.trim()).apply()
    }

    fun isCloudDisconnected(): Boolean = prefs.getBoolean(KEY_CLOUD_DISCONNECTED, false)

    fun setCloudDisconnected(disconnected: Boolean) {
        prefs.edit().putBoolean(KEY_CLOUD_DISCONNECTED, disconnected).apply()
    }

    private fun safeKey(proofKey: String): String =
        proofKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")

    fun getProofFileIfExists(proofKey: String): File? {
        val key = safeKey(proofKey)
        val cached = existingFiles[key]
        if (cached != null) {
            return if (cached.exists() && cached.length() > 0L) {
                cached
            } else {
                existingFiles.remove(key)
                null
            }
        }
        // Direct filesystem fallback ensures proof photos survive process death even
        // on the very first frame before async warmCache() completes.
        val direct = File(proofsDir, "$key.jpg")
        if (direct.exists() && direct.length() > 0L) {
            existingFiles[key] = direct
            return direct
        }
        return null
    }

    suspend fun getTotalStorageBytes(): Long = withContext(Dispatchers.IO) {
        val dir = proofsDir
        if (!dir.exists()) return@withContext 0L
        dir.listFiles()?.filter { it.isFile && it.name.endsWith(".jpg") }?.sumOf { it.length() } ?: 0L
    }

    suspend fun saveBitmapProof(proofKey: String, bitmap: Bitmap): File? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = proofsDir
            if (!dir.exists()) dir.mkdirs()

            // Refuse to write if device internal storage is critically low (< 15 MB free)
            if (dir.usableSpace < MIN_FREE_DISK_BYTES) {
                return@withContext null
            }

            val key = safeKey(proofKey)
            val scaled = scaleDown(bitmap, maxEdge = MAX_IMAGE_EDGE_PX)
            val tempFile = File(dir, "$key.jpg.tmp")
            val targetFile = File(dir, "$key.jpg")

            try {
                FileOutputStream(tempFile).use { out ->
                    val ok = scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                    out.flush()
                    if (!ok || tempFile.length() == 0L) {
                        tempFile.delete()
                        return@withContext null
                    }
                }
                if (tempFile.length() > MAX_SINGLE_FILE_BYTES) {
                    // Re-compress more aggressively if somehow still above single-file limit
                    val smaller = scaleDown(scaled, maxEdge = 540)
                    FileOutputStream(tempFile).use { out ->
                        smaller.compress(Bitmap.CompressFormat.JPEG, 60, out)
                        out.flush()
                    }
                    if (smaller !== scaled) smaller.recycle()
                }
                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.delete()
                    return@withContext null
                }
            } finally {
                if (scaled !== bitmap) scaled.recycle()
                if (tempFile.exists()) runCatching { tempFile.delete() }
            }

            existingFiles[key] = targetFile
            enforceStorageLimitLocked(dir, protectKey = key)
            _proofVersion.value = _proofVersion.value + 1
            targetFile
        }.getOrNull()
    }

    suspend fun saveUriProof(proofKey: String, uri: Uri): File? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = appContext.contentResolver
            // First pass: inspect dimensions only to avoid OOM on large camera photos
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@withContext null

            val sampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, MAX_IMAGE_EDGE_PX)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val orientation = runCatching {
                resolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            val oriented = applyExifOrientation(decoded, orientation)
            try {
                saveBitmapProof(proofKey, oriented)
            } finally {
                if (oriented !== decoded) oriented.recycle()
                decoded.recycle()
            }
        }.getOrNull()
    }

    /**
     * Decodes a compact, EXIF-upright preview bitmap from a Photo Picker URI
     * for unsaved draft child profiles (Onboarding & Add Child Profile).
     */
    suspend fun decodePreviewBitmapFromUri(uri: Uri, maxEdgePx: Int = 320): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = appContext.contentResolver
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@withContext null

            val sampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxEdgePx)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val orientation = runCatching {
                resolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            val oriented = applyExifOrientation(decoded, orientation)
            val scaled = scaleDown(oriented, maxEdge = maxEdgePx)
            if (oriented !== decoded && oriented !== scaled) oriented.recycle()
            if (decoded !== oriented && decoded !== scaled) decoded.recycle()
            scaled
        }.getOrNull()
    }

    fun listProofKeysAndFiles(): Map<String, File> {
        val dir = proofsDir
        if (dir.exists()) {
            dir.listFiles()?.forEach { f ->
                if (f.isFile && f.length() > 0L && f.name.endsWith(".jpg")) {
                    existingFiles.putIfAbsent(f.name.removeSuffix(".jpg"), f)
                }
            }
        }
        return existingFiles.filterValues { it.exists() && it.length() > 0L }.toMap()
    }

    /**
     * Exports bounded Base64-encoded JPEG proof photos for Vault JSON backup survival.
     * Newest photos are prioritized and capped so backups stay compact and fast.
     */
    suspend fun exportProofBlobs(
        maxFiles: Int = MAX_BACKUP_PROOF_FILES,
        maxTotalBytes: Long = MAX_BACKUP_PROOF_BYTES
    ): Map<String, String> = withContext(Dispatchers.IO) {
        val dir = proofsDir
        if (!dir.exists()) return@withContext emptyMap()
        val files = dir.listFiles()
            ?.filter { it.isFile && it.length() in 1L..MAX_SINGLE_FILE_BYTES && it.name.endsWith(".jpg") }
            ?.sortedWith(
                compareByDescending<File> { isChildAvatarKey(it.name.removeSuffix(".jpg")) }
                    .thenByDescending { it.lastModified() }
            )
            ?: return@withContext emptyMap()

        val result = LinkedHashMap<String, String>()
        var totalRawBytes = 0L
        for (file in files) {
            if (result.size >= maxFiles) break
            val len = file.length()
            if (totalRawBytes + len > maxTotalBytes) continue
            val bytes = runCatching { file.readBytes() }.getOrNull() ?: continue
            if (bytes.isEmpty()) continue
            val key = file.name.removeSuffix(".jpg")
            result[key] = Base64.encodeToString(bytes, Base64.NO_WRAP)
            totalRawBytes += bytes.size
        }
        result
    }

    /**
     * Restores Base64-encoded JPEG proof photos from a Vault JSON backup into local proofsDir.
     */
    suspend fun importProofBlobs(blobs: Map<String, String>): Int = withContext(Dispatchers.IO) {
        if (blobs.isEmpty()) return@withContext 0
        var restored = 0
        for ((rawKey, encoded) in blobs.entries.take(MAX_BACKUP_PROOF_FILES * 2)) {
            if (rawKey.isBlank() || encoded.isBlank()) continue
            val bytes = runCatching { Base64.decode(encoded, Base64.DEFAULT) }.getOrNull() ?: continue
            if (bytes.isEmpty()) continue
            if (saveRawJpegBytes(rawKey, bytes) != null) {
                restored++
            }
        }
        restored
    }

    suspend fun saveRawJpegBytes(proofKey: String, bytes: ByteArray): File? = withContext(Dispatchers.IO) {
        runCatching {
            if (bytes.isEmpty() || bytes.size > MAX_SINGLE_FILE_BYTES * 2L) return@withContext null
            val dir = proofsDir
            if (!dir.exists()) dir.mkdirs()
            if (dir.usableSpace < MIN_FREE_DISK_BYTES) return@withContext null

            val key = safeKey(proofKey)
            val tempFile = File(dir, "$key.jpg.tmp")
            val targetFile = File(dir, "$key.jpg")
            // Path confinement check
            if (!targetFile.canonicalPath.startsWith(dir.canonicalPath + File.separator)) {
                return@withContext null
            }
            try {
                FileOutputStream(tempFile).use { out ->
                    out.write(bytes)
                    out.flush()
                }
                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.delete()
                    return@withContext null
                }
            } finally {
                if (tempFile.exists()) runCatching { tempFile.delete() }
            }
            existingFiles[key] = targetFile
            enforceStorageLimitLocked(dir, protectKey = key)
            _proofVersion.value = _proofVersion.value + 1
            targetFile
        }.getOrNull()
    }

    /**
     * Produces a compact compressed JPEG Base64 thumbnail (<= 60 KB raw / <= 82 KB base64)
     * suitable for syncing Before/After audit evidence through Cloud Sync without bloating docs.
     */
    suspend fun encodeAuditThumbnailBase64(proofKey: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val file = getProofFileIfExists(proofKey) ?: return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
            val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, AUDIT_THUMB_MAX_EDGE_PX)
            val decoded = BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: return@withContext null
            try {
                val scaled = scaleDown(decoded, AUDIT_THUMB_MAX_EDGE_PX)
                try {
                    val out = java.io.ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, AUDIT_THUMB_QUALITY, out)
                    var bytes = out.toByteArray()
                    if (bytes.size > MAX_AUDIT_THUMB_RAW_BYTES) {
                        val smaller = scaleDown(scaled, 300)
                        try {
                            val out2 = java.io.ByteArrayOutputStream()
                            smaller.compress(Bitmap.CompressFormat.JPEG, 45, out2)
                            bytes = out2.toByteArray()
                        } finally {
                            if (smaller !== scaled) smaller.recycle()
                        }
                    }
                    if (bytes.isEmpty() || bytes.size > MAX_AUDIT_THUMB_RAW_BYTES) return@withContext null
                    Base64.encodeToString(bytes, Base64.NO_WRAP)
                } finally {
                    if (scaled !== decoded) scaled.recycle()
                }
            } finally {
                decoded.recycle()
            }
        }.getOrNull()
    }

    suspend fun saveAuditThumbnailFromBase64(photoId: String, encoded: String): File? =
        withContext(Dispatchers.IO) {
            if (photoId.isBlank() || encoded.isBlank()) return@withContext null
            if (encoded.length > MAX_AUDIT_THUMB_BASE64_CHARS) return@withContext null
            val bytes = runCatching { Base64.decode(encoded, Base64.DEFAULT) }.getOrNull()
                ?: return@withContext null
            if (bytes.isEmpty() || bytes.size > MAX_AUDIT_THUMB_RAW_BYTES) return@withContext null
            saveRawJpegBytes(photoId, bytes)
        }

    fun deleteProof(proofKey: String) {
        val key = safeKey(proofKey)
        existingFiles.remove(key)
        runCatching {
            val file = File(proofsDir, "$key.jpg")
            if (file.exists()) file.delete()
        }
        _proofVersion.value = _proofVersion.value + 1
    }

    suspend fun clearAllProofs() = withContext(Dispatchers.IO) {
        existingFiles.clear()
        val dir = proofsDir
        if (dir.exists()) {
            dir.listFiles()?.forEach { runCatching { it.delete() } }
        }
        _proofVersion.value = _proofVersion.value + 1
    }

    /**
     * Clears cached chore/habit/spot-check proof photos while preserving saved child profile avatars.
     */
    suspend fun clearCachedProofsOnly(): Int = withContext(Dispatchers.IO) {
        var deletedCount = 0
        val dir = proofsDir
        if (dir.exists()) {
            dir.listFiles()?.forEach { file ->
                val key = file.name.removeSuffix(".jpg")
                if (!isChildAvatarKey(key)) {
                    if (runCatching { file.delete() }.getOrDefault(false)) {
                        deletedCount++
                    }
                    existingFiles.remove(key)
                }
            }
        }
        existingFiles.keys.filter { !isChildAvatarKey(it) }.forEach { existingFiles.remove(it) }
        _proofVersion.value = _proofVersion.value + 1
        deletedCount
    }

    private fun enforceStorageLimitLocked(dir: File, protectKey: String?) {
        val files = dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".jpg") }
            ?.sortedBy { it.lastModified() }
            ?: return

        var totalBytes = files.sumOf { it.length() }
        if (totalBytes <= MAX_PROOF_DIR_BYTES) return

        for (file in files) {
            if (totalBytes <= MAX_PROOF_DIR_BYTES) break
            val key = file.name.removeSuffix(".jpg")
            if (key == protectKey || isChildAvatarKey(key)) continue
            val len = file.length()
            if (runCatching { file.delete() }.getOrDefault(false)) {
                existingFiles.remove(key)
                totalBytes -= len
            }
        }
    }

    private fun computeInSampleSize(width: Int, height: Int, reqMaxEdge: Int): Int {
        var inSampleSize = 1
        var halfW = width / 2
        var halfH = height / 2
        while (halfW / inSampleSize >= reqMaxEdge && halfH / inSampleSize >= reqMaxEdge) {
            inSampleSize *= 2
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun scaleDown(source: Bitmap, maxEdge: Int): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxEdge && height <= maxEdge) return source
        val ratio = maxEdge.toFloat() / maxOf(width, height).toFloat()
        val newW = (width * ratio).toInt().coerceAtLeast(1)
        val newH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }

    private fun applyExifOrientation(source: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return source
        }
        return runCatching {
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        }.getOrDefault(source)
    }

    companion object {
        private const val PREFS_NAME = "tidypay_device_prefs"
        private const val KEY_DEVICE_OWNER_CHILD_ID = "device_owner_child_id"
        private const val KEY_LAST_SELECTED_CHILD_ID = "last_selected_child_id"
        private const val KEY_CLOUD_DISCONNECTED = "cloud_disconnected"
        private const val MAX_IMAGE_EDGE_PX = 800
        private const val JPEG_QUALITY = 75
        private const val MAX_SINGLE_FILE_BYTES = 350L * 1024L // 350 KB max per proof photo
        const val MAX_PROOF_DIR_BYTES = 10L * 1024L * 1024L // 10 MB total cap
        private const val MIN_FREE_DISK_BYTES = 15L * 1024L * 1024L // 15 MB safety margin
        private const val MAX_BACKUP_PROOF_FILES = 24
        private const val MAX_BACKUP_PROOF_BYTES = 2L * 1024L * 1024L // 2 MB raw (~2.7 MB base64)
        private const val AUDIT_THUMB_MAX_EDGE_PX = 400
        private const val AUDIT_THUMB_QUALITY = 62
        const val MAX_AUDIT_THUMB_RAW_BYTES = 60 * 1024
        const val MAX_AUDIT_THUMB_BASE64_CHARS = 88_000

        fun choreBeforeKey(choreId: String): String = "chore_${choreId}_before"
        fun choreAfterKey(choreId: String): String = "chore_${choreId}_after"
        fun standardProofKey(standardId: String): String = "std_${standardId}_proof"
        fun spotCheckPhotoKey(spotId: String, index: Int = 0): String = "spot_${spotId}_$index"
        fun issuePhotoKey(issueId: String): String = "issue_${issueId}_proof"
        fun wishPhotoKey(wishId: String): String = "wish_${wishId}_photo"
        fun childAvatarKey(childId: String): String = "child_${childId}_avatar"
        fun auditPhotoKey(itemType: String, itemId: String, slot: String, capturedAtMs: Long): String {
            val cleanType = if (itemType == "chore") "chore" else "std"
            val cleanSlot = if (slot == "after") "after" else "before"
            val cleanId = itemId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(48)
            return "audit_${cleanType}_${cleanId}_${cleanSlot}_${capturedAtMs.coerceAtLeast(1L)}"
        }
        fun isChildAvatarKey(key: String): Boolean = key.startsWith("child_") && key.endsWith("_avatar")
    }
}
