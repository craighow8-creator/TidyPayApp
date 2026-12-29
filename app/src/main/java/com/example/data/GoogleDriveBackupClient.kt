package com.example.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

sealed interface DriveAuthOutcome {
    data class Authorized(val accessToken: String) : DriveAuthOutcome
    data class NeedsConsent(val pendingIntent: PendingIntent) : DriveAuthOutcome
    data class Failed(val message: String) : DriveAuthOutcome
}

data class DriveBackupMetadata(
    val fileId: String,
    val modifiedTime: String,
    val sizeBytes: Long
)

/**
 * Strictly opt-in Google Drive App Data backup client using Android's modern
 * AuthorizationClient + OkHttp HTTPS REST calls scoped exclusively to drive.appdata.
 * Never requests broad Drive access and never blocks local-first app usage.
 */
class GoogleDriveBackupClient(context: Context) {

    private val appContext = context.applicationContext
    private val authClient = Identity.getAuthorizationClient(appContext)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun requestAuthorization(): DriveAuthOutcome = suspendCancellableCoroutine { cont ->
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(SCOPE_DRIVE_APPDATA)))
            .build()

        authClient.authorize(request)
            .addOnSuccessListener { result ->
                if (!cont.isActive) return@addOnSuccessListener
                when {
                    result.hasResolution() && result.pendingIntent != null -> {
                        cont.resume(DriveAuthOutcome.NeedsConsent(result.pendingIntent!!))
                    }
                    !result.accessToken.isNullOrBlank() -> {
                        cont.resume(DriveAuthOutcome.Authorized(result.accessToken!!))
                    }
                    else -> {
                        cont.resume(DriveAuthOutcome.Failed("Google Drive did not return an authorization token."))
                    }
                }
            }
            .addOnFailureListener { err ->
                if (!cont.isActive) return@addOnFailureListener
                cont.resume(DriveAuthOutcome.Failed(friendlyDriveErrorMessage(err)))
            }
    }

    fun extractTokenFromConsentResult(data: Intent?, resultCode: Int = android.app.Activity.RESULT_OK): Result<String> = runCatching {
        if (resultCode != android.app.Activity.RESULT_OK || data == null) {
            throw IllegalStateException(DRIVE_CANCELLED_MESSAGE)
        }
        val result = authClient.getAuthorizationResultFromIntent(data)
        val token = result.accessToken
        if (token.isNullOrBlank()) {
            throw IllegalStateException(DRIVE_CANCELLED_MESSAGE)
        }
        token
    }.recoverCatching { err ->
        throw IllegalStateException(mapFriendlyDriveError(err))
    }

    private fun friendlyDriveErrorMessage(err: Throwable): String = mapFriendlyDriveError(err)

    suspend fun findLatestBackup(accessToken: String): Result<DriveBackupMetadata?> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://www.googleapis.com/drive/v3/files" +
                "?spaces=appDataFolder" +
                "&q=name%3D%27$BACKUP_FILE_NAME%27%20and%20trashed%3Dfalse" +
                "&orderBy=modifiedTime%20desc" +
                "&pageSize=1" +
                "&fields=files(id,name,modifiedTime,size)"

            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Google Drive lookup failed (HTTP ${resp.code}).")
                }
                val body = resp.body?.string().orEmpty()
                val files = JSONObject(body).optJSONArray("files") ?: JSONArray()
                if (files.length() == 0) return@runCatching null
                val first = files.getJSONObject(0)
                DriveBackupMetadata(
                    fileId = first.getString("id"),
                    modifiedTime = first.optString("modifiedTime", ""),
                    sizeBytes = first.optString("size", "0").toLongOrNull() ?: 0L
                )
            }
        }
    }

    suspend fun uploadVaultBackup(accessToken: String, snapshotJson: String): Result<DriveBackupMetadata> =
        withContext(Dispatchers.IO) {
            runCatching {
                val existing = findLatestBackup(accessToken).getOrNull()
                val boundary = "tidypay_vault_boundary_${System.currentTimeMillis()}"
                val metadataJson = JSONObject().apply {
                    put("name", BACKUP_FILE_NAME)
                    put("mimeType", "application/json")
                    if (existing == null) {
                        put("parents", JSONArray().put("appDataFolder"))
                    }
                }.toString()

                val multipartBody = buildString {
                    append("--$boundary\r\n")
                    append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                    append(metadataJson)
                    append("\r\n--$boundary\r\n")
                    append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                    append(snapshotJson)
                    append("\r\n--$boundary--\r\n")
                }.toRequestBody("multipart/related; boundary=$boundary".toMediaType())

                val requestBuilder = if (existing != null) {
                    Request.Builder()
                        .url("https://www.googleapis.com/upload/drive/v3/files/${existing.fileId}?uploadType=multipart&fields=id,modifiedTime,size")
                        .patch(multipartBody)
                } else {
                    Request.Builder()
                        .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,modifiedTime,size")
                        .post(multipartBody)
                }

                val req = requestBuilder
                    .header("Authorization", "Bearer $accessToken")
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Google Drive backup upload failed (HTTP ${resp.code}).")
                    }
                    val obj = JSONObject(resp.body?.string().orEmpty())
                    DriveBackupMetadata(
                        fileId = obj.optString("id", existing?.fileId.orEmpty()),
                        modifiedTime = obj.optString("modifiedTime", ""),
                        sizeBytes = obj.optString("size", snapshotJson.length.toString()).toLongOrNull()
                            ?: snapshotJson.length.toLong()
                    )
                }
            }
        }

    suspend fun downloadLatestBackup(accessToken: String): Result<VaultSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val meta = findLatestBackup(accessToken).getOrThrow()
                ?: throw IllegalStateException("No TidyPay backup found in your Google Drive app folder yet.")

            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/${meta.fileId}?alt=media")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Google Drive download failed (HTTP ${resp.code}).")
                }
                val raw = resp.body?.string().orEmpty()
                VaultSnapshotSerializer.fromJson(raw).getOrThrow()
            }
        }
    }

    suspend fun deleteVaultBackup(accessToken: String): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val meta = findLatestBackup(accessToken).getOrThrow() ?: return@runCatching false
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/${meta.fileId}")
                .header("Authorization", "Bearer $accessToken")
                .delete()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 404) {
                    throw IllegalStateException("Could not delete Google Drive backup (HTTP ${resp.code}).")
                }
                true
            }
        }
    }

    companion object {
        const val SCOPE_DRIVE_APPDATA = "https://www.googleapis.com/auth/drive.appdata"
        const val BACKUP_FILE_NAME = "tidypay_vault_backup.json"
        const val DRIVE_CANCELLED_MESSAGE =
            "Google Drive backup wasn't enabled — your vault stays safely on this device."

        fun mapFriendlyDriveError(err: Throwable): String {
            val raw = err.localizedMessage.orEmpty().trim()
            val isCancelled = (err is ApiException && err.statusCode == CommonStatusCodes.CANCELED) ||
                raw.contains("cancel", ignoreCase = true) ||
                raw.startsWith("16:") ||
                raw.contains("[16]")
            return when {
                isCancelled -> DRIVE_CANCELLED_MESSAGE
                err is ApiException && err.statusCode == CommonStatusCodes.NETWORK_ERROR ->
                    "No internet connection right now — your vault remains safely stored on this device."
                err is ApiException ->
                    "Google Drive backup isn't available right now — your vault remains safely stored on this device."
                raw.matches(Regex("""^\d+:\s*.*""")) ->
                    "Google Drive backup isn't available right now — your vault remains safely stored on this device."
                raw.isNotBlank() -> raw
                else -> "Google Drive backup isn't available on this device right now."
            }
        }
    }
}
