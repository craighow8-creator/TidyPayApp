package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.example.data.LocalProofStore
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class LiveCameraResult(
    val proofKey: String,
    val file: File,
    val capturedAtMs: Long
)

interface LiveCameraCaptureController {
    /**
     * Launches the device's native camera app directly so all verification/audit photos
     * are captured live (gallery and saved-image uploads are strictly disabled).
     */
    fun launch(proofKey: String)
}

@Composable
fun rememberLiveCameraCaptureController(
    proofStore: LocalProofStore,
    onCaptured: (LiveCameraResult) -> Unit,
    onError: (String) -> Unit = {}
): LiveCameraCaptureController {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnCaptured by rememberUpdatedState(onCaptured)
    val currentOnError by rememberUpdatedState(onError)

    var pendingCapture by remember { mutableStateOf<Triple<String, File, Uri>?>(null) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { savedOk: Boolean ->
        val pending = pendingCapture
        pendingCapture = null
        if (pending == null) return@rememberLauncherForActivityResult
        val (proofKey, tempFile, contentUri) = pending
        if (!savedOk) {
            runCatching { tempFile.delete() }
            return@rememberLauncherForActivityResult
        }
        val capturedAtMs = System.currentTimeMillis()
        scope.launch {
            val savedFile = try {
                proofStore.saveUriProof(proofKey, contentUri)
            } finally {
                runCatching { tempFile.delete() }
            }
            if (savedFile != null) {
                currentOnCaptured(
                    LiveCameraResult(
                        proofKey = proofKey,
                        file = savedFile,
                        capturedAtMs = capturedAtMs
                    )
                )
            } else {
                currentOnError("Could not save photo. Check available device storage and try again.")
            }
        }
    }

    return remember(context, launcher, proofStore) {
        object : LiveCameraCaptureController {
            override fun launch(proofKey: String) {
                if (proofKey.isBlank()) return
                val created = createCameraTempFileAndUri(context)
                if (created == null) {
                    currentOnError("Camera storage is unavailable right now.")
                    return
                }
                val (tempFile, uri) = created
                pendingCapture = Triple(proofKey, tempFile, uri)
                try {
                    launcher.launch(uri)
                } catch (_: ActivityNotFoundException) {
                    pendingCapture = null
                    runCatching { tempFile.delete() }
                    currentOnError("No camera app found on this device.")
                } catch (_: SecurityException) {
                    pendingCapture = null
                    runCatching { tempFile.delete() }
                    currentOnError("Camera access was blocked by the system.")
                } catch (_: Exception) {
                    pendingCapture = null
                    runCatching { tempFile.delete() }
                    currentOnError("Could not open the camera right now.")
                }
            }
        }
    }
}

private fun createCameraTempFileAndUri(context: Context): Pair<File, Uri>? = runCatching {
    val dir = File(context.cacheDir, "camera")
    if (!dir.exists()) dir.mkdirs()
    // Opportunistically clear stale temp captures older than 30 minutes
    val cutoff = System.currentTimeMillis() - 30L * 60L * 1000L
    dir.listFiles()?.forEach { old ->
        if (old.isFile && old.lastModified() < cutoff) runCatching { old.delete() }
    }
    val file = File(dir, "capture_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg")
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    file to uri
}.getOrNull()

fun formatAuditTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return "Not captured"
    val formatter = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault())
    return formatter.format(Date(epochMs))
}
