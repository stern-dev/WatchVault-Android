package com.example.data.backup

import android.util.Base64
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedPayload(
    val saltBase64: String,
    val ivBase64: String,
    val ciphertextBase64: String,
    val iterations: Int
)

class InvalidPassphraseException(
    message: String = "Incorrect passphrase or corrupted backup payload."
) : GeneralSecurityException(message)

class BackupIntegrityException(
    message: String = "Backup integrity check failed. The file may be corrupted or modified."
) : IllegalArgumentException(message)

object BackupCrypto {

    const val DEFAULT_PBKDF2_ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_LENGTH_BITS = 256
    private const val GCM_TAG_BITS = 128

    private val secureRandom = SecureRandom()

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { "%02x".format(it) }
    }

    fun encrypt(plaintext: String, passphrase: String): EncryptedPayload {
        require(passphrase.isNotEmpty()) { "Passphrase must not be empty." }
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val keyBytes = deriveAesKey(passphrase, salt, DEFAULT_PBKDF2_ITERATIONS)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
            val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            EncryptedPayload(
                saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
                ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
                ciphertextBase64 = Base64.encodeToString(encrypted, Base64.NO_WRAP),
                iterations = DEFAULT_PBKDF2_ITERATIONS
            )
        } finally {
            keyBytes.fill(0)
        }
    }

    fun decrypt(payload: EncryptedPayload, passphrase: String): String {
        if (passphrase.isEmpty()) {
            throw InvalidPassphraseException("Enter the backup passphrase to unlock.")
        }
        val salt = decodeBase64(payload.saltBase64)
        val iv = decodeBase64(payload.ivBase64)
        val ciphertext = decodeBase64(payload.ciphertextBase64)
        if (salt.size < 8 || iv.size != IV_BYTES || ciphertext.isEmpty()) {
            throw BackupIntegrityException("Encrypted backup parameters are invalid.")
        }
        val safeIterations = payload.iterations.coerceIn(10_000, 500_000)
        val keyBytes = deriveAesKey(passphrase, salt, safeIterations)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
            val plain = cipher.doFinal(ciphertext)
            String(plain, Charsets.UTF_8)
        } catch (_: AEADBadTagException) {
            throw InvalidPassphraseException()
        } catch (e: GeneralSecurityException) {
            throw InvalidPassphraseException(e.localizedMessage ?: "Failed to decrypt backup.")
        } finally {
            keyBytes.fill(0)
        }
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray, iterations: Int): ByteArray {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        return try {
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun decodeBase64(raw: String): ByteArray {
        return try {
            Base64.decode(raw.trim(), Base64.NO_WRAP)
        } catch (_: IllegalArgumentException) {
            throw BackupIntegrityException("Invalid Base64 data inside encrypted backup.")
        }
    }
}
