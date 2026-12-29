package com.example.data

import android.util.Base64
import org.json.JSONObject
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Authenticated AES-256-GCM encryption for portable local TidyPay vault backups.
 * Derives a per-file key from the user's passphrase via PBKDF2WithHmacSHA256 with a random
 * 16-byte salt and random 12-byte GCM nonce, binding the envelope header as AAD.
 */
object VaultBackupCrypto {

    const val ENVELOPE_FORMAT = "TIDYPAY_ENCRYPTED_VAULT_V1"
    const val MIN_PASSPHRASE_LENGTH = 6

    private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val DEFAULT_ITERATIONS = 120_000
    private const val MIN_ITERATIONS = 10_000
    private const val MAX_ITERATIONS = 500_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private val secureRandom = SecureRandom()

    fun isEncryptedVault(raw: String): Boolean {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{")) return false
        return runCatching {
            JSONObject(trimmed).optString("format", "") == ENVELOPE_FORMAT
        }.getOrDefault(false)
    }

    fun encrypt(plainJson: String, passphrase: String): Result<String> = runCatching {
        require(plainJson.isNotBlank()) { "Vault payload is empty." }
        require(passphrase.length >= MIN_PASSPHRASE_LENGTH) {
            "Backup passphrase must be at least $MIN_PASSPHRASE_LENGTH characters."
        }

        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val keyBytes = deriveKeyBytes(passphrase, salt, DEFAULT_ITERATIONS)

        val ciphertext = try {
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(keyBytes, "AES"),
                GCMParameterSpec(GCM_TAG_BITS, iv)
            )
            cipher.updateAAD(ENVELOPE_FORMAT.toByteArray(Charsets.UTF_8))
            cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))
        } finally {
            keyBytes.fill(0)
        }

        JSONObject().apply {
            put("app", "TidyPay")
            put("format", ENVELOPE_FORMAT)
            put("kdf", KDF_ALGORITHM)
            put("iterations", DEFAULT_ITERATIONS)
            put("saltB64", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("ivB64", Base64.encodeToString(iv, Base64.NO_WRAP))
            put("ciphertextB64", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
        }.toString(2)
    }

    fun decrypt(rawEnvelope: String, passphrase: String): Result<String> = runCatching {
        require(rawEnvelope.isNotBlank()) { "Backup file is empty." }
        require(passphrase.isNotEmpty()) { "Please enter your backup passphrase." }

        val root = runCatching { JSONObject(rawEnvelope) }.getOrElse {
            throw IllegalArgumentException("Backup file is corrupted or unreadable.")
        }
        val format = root.optString("format", "")
        require(format == ENVELOPE_FORMAT) { "Unsupported encrypted backup format." }

        val iterations = root.optInt("iterations", -1)
        require(iterations in MIN_ITERATIONS..MAX_ITERATIONS) {
            "Encrypted backup has unsupported key settings."
        }

        val salt = decodeB64(root.optString("saltB64", ""))
        val iv = decodeB64(root.optString("ivB64", ""))
        val ciphertext = decodeB64(root.optString("ciphertextB64", ""))

        require(salt.size == SALT_BYTES && iv.size == IV_BYTES && ciphertext.size > 16) {
            "Encrypted backup file is incomplete or corrupted."
        }

        val keyBytes = deriveKeyBytes(passphrase, salt, iterations)
        try {
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(keyBytes, "AES"),
                GCMParameterSpec(GCM_TAG_BITS, iv)
            )
            cipher.updateAAD(ENVELOPE_FORMAT.toByteArray(Charsets.UTF_8))
            val plainBytes = cipher.doFinal(ciphertext)
            String(plainBytes, Charsets.UTF_8)
        } catch (_: AEADBadTagException) {
            throw IllegalArgumentException("Incorrect backup passphrase or corrupted backup file.")
        } catch (_: GeneralSecurityException) {
            throw IllegalArgumentException("Incorrect backup passphrase or corrupted backup file.")
        } finally {
            keyBytes.fill(0)
        }
    }

    private fun deriveKeyBytes(passphrase: String, salt: ByteArray, iterations: Int): ByteArray {
        val chars = passphrase.toCharArray()
        val spec = PBEKeySpec(chars, salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance(KDF_ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }

    private fun decodeB64(raw: String): ByteArray {
        if (raw.isBlank()) return ByteArray(0)
        return runCatching { Base64.decode(raw, Base64.DEFAULT) }.getOrDefault(ByteArray(0))
    }
}
