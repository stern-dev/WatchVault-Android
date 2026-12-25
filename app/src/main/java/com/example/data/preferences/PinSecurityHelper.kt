package com.example.data.preferences

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Result of hashing a 4-digit user PIN using salted PBKDF2-HMAC-SHA256.
 */
data class PinHashRecord(
    val hashBase64: String,
    val saltBase64: String,
    val iterations: Int = PinSecurityHelper.DEFAULT_ITERATIONS
)

/**
 * Snapshot of persistent failed-attempt throttling state for the vault PIN lock.
 */
data class PinLockoutState(
    val failedAttempts: Int = 0,
    val lockoutUntilMillis: Long = 0L,
    val lockoutTier: Int = 0
) {
    fun remainingCooldownSeconds(nowMillis: Long): Int {
        val remainingMs = (lockoutUntilMillis - nowMillis).coerceAtLeast(0L)
        if (remainingMs <= 0L) return 0
        return ((remainingMs + 999L) / 1000L).toInt()
    }

    fun isLockedOut(nowMillis: Long): Boolean = lockoutUntilMillis > nowMillis
}

object PinSecurityHelper {
    const val PIN_LENGTH = 4
    const val DEFAULT_ITERATIONS = 120_000
    const val SALT_BYTES = 16
    const val KEY_BITS = 256
    const val MAX_FAILED_ATTEMPTS_BEFORE_LOCKOUT = 5
    const val BACKGROUND_RELOCK_TIMEOUT_MILLIS = 5L * 60L * 1000L

    private val LOCKOUT_DURATIONS_MILLIS = longArrayOf(
        30_000L,   // Tier 1: 30s
        60_000L,   // Tier 2: 1m
        120_000L,  // Tier 3: 2m
        300_000L,  // Tier 4: 5m
        900_000L   // Tier 5+: 15m cap
    )

    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private val secureRandom = SecureRandom()

    fun isValidPinFormat(pin: String): Boolean =
        pin.length == PIN_LENGTH && pin.all { it.isDigit() }

    fun hashPin(pin: String, iterations: Int = DEFAULT_ITERATIONS): PinHashRecord {
        require(isValidPinFormat(pin)) { "PIN must be $PIN_LENGTH digits" }
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        val hash = deriveKey(pin, salt, iterations)
        return PinHashRecord(
            hashBase64 = Base64.encodeToString(hash, Base64.NO_WRAP),
            saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
            iterations = iterations
        )
    }

    fun verifyPin(pin: String, record: PinHashRecord): Boolean {
        if (!isValidPinFormat(pin)) return false
        if (record.hashBase64.isBlank() || record.saltBase64.isBlank() || record.iterations <= 0) {
            return false
        }
        return try {
            val salt = Base64.decode(record.saltBase64, Base64.NO_WRAP)
            val expectedHash = Base64.decode(record.hashBase64, Base64.NO_WRAP)
            val candidateHash = deriveKey(pin, salt, record.iterations)
            MessageDigest.isEqual(candidateHash, expectedHash)
        } catch (_: Exception) {
            false
        }
    }

    fun computeFailedAttemptState(
        current: PinLockoutState,
        nowMillis: Long
    ): PinLockoutState {
        val nextAttempts = current.failedAttempts + 1
        return if (nextAttempts >= MAX_FAILED_ATTEMPTS_BEFORE_LOCKOUT) {
            val nextTier = current.lockoutTier + 1
            val durationMs = lockoutDurationForTier(nextTier)
            PinLockoutState(
                failedAttempts = 0,
                lockoutUntilMillis = nowMillis + durationMs,
                lockoutTier = nextTier
            )
        } else {
            current.copy(failedAttempts = nextAttempts)
        }
    }

    fun lockoutDurationForTier(tier: Int): Long {
        if (tier <= 0) return 0L
        val idx = (tier - 1).coerceIn(0, LOCKOUT_DURATIONS_MILLIS.lastIndex)
        return LOCKOUT_DURATIONS_MILLIS[idx]
    }

    fun shouldRelockAfterBackground(
        pinLockEnabled: Boolean,
        hasPinConfigured: Boolean,
        backgroundedAtElapsedMillis: Long?,
        returnedAtElapsedMillis: Long,
        timeoutMillis: Long = BACKGROUND_RELOCK_TIMEOUT_MILLIS
    ): Boolean {
        if (!pinLockEnabled || !hasPinConfigured) return false
        val leftAt = backgroundedAtElapsedMillis ?: return false
        val elapsed = returnedAtElapsedMillis - leftAt
        return elapsed >= timeoutMillis
    }

    private fun deriveKey(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
