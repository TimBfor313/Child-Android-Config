package com.childguard.dpc

import android.content.SharedPreferences
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Manages salted PBKDF2-HMAC-SHA256 hashing and verification of the Parent PIN,
 * with persistent brute-force cooldowns that survive app restarts.
 */
class PinManager(
    private val prefs: SharedPreferences,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    sealed class VerifyResult {
        data object Success : VerifyResult()
        data class InvalidPin(val failedAttempts: Int, val lockoutSeconds: Long) : VerifyResult()
        data class LockedOut(val remainingSeconds: Long) : VerifyResult()
        data object NotConfigured : VerifyResult()
    }

    fun isPinConfigured(): Boolean {
        return prefs.contains(KEY_PIN_HASH) && prefs.contains(KEY_PIN_SALT)
    }

    fun validateNewPin(pin: String): String? {
        if (pin.length < MIN_PIN_LENGTH || pin.length > MAX_PIN_LENGTH) {
            return "PIN must be between $MIN_PIN_LENGTH and $MAX_PIN_LENGTH digits."
        }
        if (!pin.all { it.isDigit() }) {
            return "PIN must contain digits (0-9) only."
        }
        return null
    }

    fun setPin(pin: String) {
        val error = validateNewPin(pin)
        require(error == null) { error ?: "Invalid PIN" }

        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = deriveKey(pin, salt)

        prefs.edit()
            .putString(KEY_PIN_SALT, Base64.getEncoder().encodeToString(salt))
            .putString(KEY_PIN_HASH, Base64.getEncoder().encodeToString(hash))
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
            .apply()
    }

    fun getLockoutRemainingSeconds(): Long {
        val until = prefs.getLong(KEY_LOCKOUT_UNTIL_MS, 0L)
        val remainingMs = until - clockMs()
        return if (remainingMs > 0L) (remainingMs + 999L) / 1000L else 0L
    }

    fun verifyPin(candidate: String): VerifyResult {
        if (!isPinConfigured()) return VerifyResult.NotConfigured

        val remainingLockout = getLockoutRemainingSeconds()
        if (remainingLockout > 0L) {
            return VerifyResult.LockedOut(remainingLockout)
        }

        val saltB64 = prefs.getString(KEY_PIN_SALT, null) ?: return VerifyResult.NotConfigured
        val expectedB64 = prefs.getString(KEY_PIN_HASH, null) ?: return VerifyResult.NotConfigured

        val salt = Base64.getDecoder().decode(saltB64)
        val expectedHash = Base64.getDecoder().decode(expectedB64)
        val actualHash = deriveKey(candidate, salt)

        return if (MessageDigest.isEqual(expectedHash, actualHash)) {
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
                .apply()
            VerifyResult.Success
        } else {
            val failures = prefs.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
            val lockoutSec = computeLockoutSeconds(failures)
            val lockoutUntil = if (lockoutSec > 0L) clockMs() + lockoutSec * 1000L else 0L
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, failures)
                .putLong(KEY_LOCKOUT_UNTIL_MS, lockoutUntil)
                .apply()
            VerifyResult.InvalidPin(failures, lockoutSec)
        }
    }

    private fun computeLockoutSeconds(failures: Int): Long {
        if (failures < MAX_FREE_ATTEMPTS) return 0L
        val exponent = (failures - MAX_FREE_ATTEMPTS).coerceAtMost(5)
        val seconds = BASE_LOCKOUT_SECONDS * (1L shl exponent)
        return seconds.coerceAtMost(MAX_LOCKOUT_SECONDS)
    }

    private fun deriveKey(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, HASH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    companion object {
        const val MIN_PIN_LENGTH = 6
        const val MAX_PIN_LENGTH = 12
        const val MAX_FREE_ATTEMPTS = 5
        private const val BASE_LOCKOUT_SECONDS = 30L
        private const val MAX_LOCKOUT_SECONDS = 900L // 15 minutes
        private const val SALT_BYTES = 16
        private const val HASH_BITS = 256
        private const val PBKDF2_ITERATIONS = 120_000

        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_FAILED_ATTEMPTS = "pin_failed_attempts"
        private const val KEY_LOCKOUT_UNTIL_MS = "pin_lockout_until_ms"
    }
}
