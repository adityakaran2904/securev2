package com.securecall.security

import android.os.SystemClock
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.securecall.data.Store
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/**
 * Administrator PIN (exactly 6 digits).
 *
 * Storage: PBKDF2-HMAC-SHA256 (150k iterations, random 16-byte salt) -> 32-byte hash,
 * then AES-256-GCM encrypted with a non-exportable Android Keystore key. Copying the app's
 * preferences off the device is therefore useless without the hardware-backed key.
 *
 * Brute-force limiting: 5 free attempts, then exponential lockout (30s, 60s, ... capped at 1h).
 * There is NO backdoor and NO PIN reset. See docs/RECOVERY.md.
 */
class PinManager(private val store: Store) {

    sealed interface VerifyResult {
        data object Ok : VerifyResult
        data class Wrong(val attemptsLeft: Int) : VerifyResult
        data class Locked(val retryAfterMs: Long) : VerifyResult
    }

    fun isPinSet(): Boolean = store.pinBlob != null && store.pinSalt != null

    fun isValidFormat(pin: String) = pin.length == PIN_LENGTH && pin.all { it in '0'..'9' }

    fun setPin(pin: String) {
        require(isValidFormat(pin)) { "PIN must be $PIN_LENGTH digits" }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = derive(pin, salt)
        store.pinSalt = Base64.encodeToString(salt, Base64.NO_WRAP)
        store.pinBlob = Base64.encodeToString(encrypt(hash), Base64.NO_WRAP)
        store.failedAttempts = 0
        store.lockoutUntil = 0L
    }

    fun verify(pin: String): VerifyResult {
        val now = System.currentTimeMillis()
        if (store.lockoutUntil > now) return VerifyResult.Locked(store.lockoutUntil - now)

        val ok = try {
            val salt = Base64.decode(store.pinSalt ?: return VerifyResult.Wrong(0), Base64.NO_WRAP)
            val stored = decrypt(Base64.decode(store.pinBlob ?: return VerifyResult.Wrong(0), Base64.NO_WRAP))
            MessageDigest.isEqual(stored, derive(pin, salt))
        } catch (e: Exception) {
            false
        }

        if (ok) {
            store.failedAttempts = 0
            store.lockoutUntil = 0L
            return VerifyResult.Ok
        }
        val fails = store.failedAttempts + 1
        store.failedAttempts = fails
        if (fails >= FREE_ATTEMPTS) {
            val shift = minOf(fails - FREE_ATTEMPTS, 7)
            val delay = minOf(30_000L shl shift, 3_600_000L)
            store.lockoutUntil = now + delay
            return VerifyResult.Locked(delay)
        }
        return VerifyResult.Wrong(FREE_ATTEMPTS - fails)
    }

    // ---- crypto helpers ----

    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 150_000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    private fun encrypt(data: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key())
        return c.iv + c.doFinal(data)
    }

    private fun decrypt(blob: ByteArray): ByteArray {
        val iv = blob.copyOfRange(0, 12)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        return c.doFinal(blob, 12, blob.size - 12)
    }

    companion object {
        const val PIN_LENGTH = 6
        private const val FREE_ATTEMPTS = 5
        private const val ALIAS = "securecall_pin_wrap_v1"
    }
}

/** In-memory administrator session. Expires after 5 minutes; never persisted. */
object AdminSession {
    private const val DURATION_MS = 5 * 60_000L
    @Volatile private var until = 0L

    fun open() { until = SystemClock.elapsedRealtime() + DURATION_MS }
    fun close() { until = 0L }
    fun isOpen(): Boolean = SystemClock.elapsedRealtime() < until
}
