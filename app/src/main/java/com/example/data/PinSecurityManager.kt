package com.example.data

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class SaltedHash(
    val hashBase64: String,
    val saltBase64: String
)

sealed interface PinVerificationResult {
    data object Success : PinVerificationResult
    data class Invalid(val failedAttempts: Int, val lockoutSeconds: Int) : PinVerificationResult
    data class LockedOut(val lockoutSeconds: Int) : PinVerificationResult
}

/**
 * Cryptographic security helper for Parent Mode PINs and one-time Recovery Codes.
 * Uses per-secret random salts, PBKDF2WithHmacSHA256 key derivation, and constant-time comparison.
 */
object PinSecurityManager {

    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 20_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val RECOVERY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val secureRandom = SecureRandom()

    const val MAX_FREE_ATTEMPTS = 5

    fun normalizeRecoveryCode(raw: String): String =
        raw.trim().uppercase().replace("-", "").replace(" ", "")

    fun generateRecoveryCode(): String {
        val chars = CharArray(8) {
            RECOVERY_ALPHABET[secureRandom.nextInt(RECOVERY_ALPHABET.length)]
        }
        return "${String(chars, 0, 4)}-${String(chars, 4, 4)}"
    }

    fun hashSecret(secret: String, existingSaltBase64: String? = null): SaltedHash {
        val salt = if (!existingSaltBase64.isNullOrBlank()) {
            decodeBase64(existingSaltBase64)
        } else {
            ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        }
        val spec = PBEKeySpec(secret.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance(ALGORITHM)
        val hash = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SaltedHash(
            hashBase64 = encodeBase64(hash),
            saltBase64 = encodeBase64(salt)
        )
    }

    fun verifySecret(input: String, expectedHashBase64: String, saltBase64: String): Boolean {
        if (input.isEmpty() || expectedHashBase64.isBlank() || saltBase64.isBlank()) return false
        return runCatching {
            val expected = decodeBase64(expectedHashBase64)
            val salt = decodeBase64(saltBase64)
            val spec = PBEKeySpec(input.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
            val factory = SecretKeyFactory.getInstance(ALGORITHM)
            val actual = factory.generateSecret(spec).encoded
            spec.clearPassword()
            MessageDigest.isEqual(actual, expected)
        }.getOrDefault(false)
    }

    fun verifyPin(
        enteredPin: String,
        settings: FamilySettings
    ): Boolean {
        if (settings.hasHashedPin) {
            return verifySecret(enteredPin, settings.pinHash, settings.pinSalt)
        }
        // Seamless compatibility upgrade path for pre-Upgrade-3 plaintext records
        val expected = settings.parentPin
        if (expected.isBlank()) return false
        return MessageDigest.isEqual(
            enteredPin.toByteArray(Charsets.UTF_8),
            expected.toByteArray(Charsets.UTF_8)
        )
    }

    fun verifyRecoveryCode(
        enteredCode: String,
        settings: FamilySettings
    ): Boolean {
        if (!settings.hasRecoveryCode) return false
        return verifySecret(
            normalizeRecoveryCode(enteredCode),
            settings.recoveryCodeHash,
            settings.recoveryCodeSalt
        )
    }

    fun lockoutDurationMs(failedAttempts: Int): Long = when {
        failedAttempts < MAX_FREE_ATTEMPTS -> 0L
        failedAttempts == MAX_FREE_ATTEMPTS -> 15_000L
        failedAttempts == MAX_FREE_ATTEMPTS + 1 -> 30_000L
        else -> 60_000L
    }

    fun remainingLockoutSeconds(lockoutUntilEpochMs: Long, nowMs: Long = System.currentTimeMillis()): Int {
        val diff = lockoutUntilEpochMs - nowMs
        return if (diff <= 0L) 0 else ((diff + 999L) / 1000L).toInt()
    }

    private fun encodeBase64(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decodeBase64(raw: String): ByteArray =
        Base64.decode(raw, Base64.NO_WRAP)
}
