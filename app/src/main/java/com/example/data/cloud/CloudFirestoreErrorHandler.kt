package com.example.data.cloud

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

/**
 * Structured JSON Firestore error logger required for diagnosing security rule
 * or permission issues without crashing asynchronous listeners.
 */
fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        Firebase.auth.currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun isPermissionDeniedError(error: Throwable): Boolean =
    generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .any { it.code == FirebaseFirestoreException.Code.PERMISSION_DENIED }

fun isAlreadyExistsError(error: Throwable): Boolean =
    generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .any { it.code == FirebaseFirestoreException.Code.ALREADY_EXISTS }

fun isTransientOfflineError(error: Throwable): Boolean {
    if (generateSequence(error) { it.cause }.any { it is TimeoutCancellationException }) return true
    val fsCodes = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .map { it.code }
        .toList()
    if (fsCodes.any {
            it == FirebaseFirestoreException.Code.UNAVAILABLE ||
                it == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ||
                it == FirebaseFirestoreException.Code.ABORTED
        }
    ) {
        return true
    }
    val upper = generateSequence(error) { it.cause }
        .mapNotNull { it.message }
        .joinToString(" ")
        .uppercase()
    return upper.contains("UNAVAILABLE") ||
        upper.contains("DEADLINE_EXCEEDED") ||
        upper.contains("TIMED OUT") ||
        upper.contains("NETWORK") ||
        upper.contains("FAILED TO CONNECT") ||
        upper.contains("UNABLE TO RESOLVE HOST")
}
