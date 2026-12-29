package com.example.core.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore AES-256-GCM encryption for private launcher metadata,
 * offline backup caches, and salted SHA-256 MFA PIN verification.
 */
object EncryptionManager {
    private const val TAG = "EncryptionManager"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "forma_launcher_aes256_gcm_master"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    @Volatile
    private var cachedKey: SecretKey? = null

    private fun getOrCreateMasterKey(): SecretKey {
        cachedKey?.let { return it }
        synchronized(this) {
            cachedKey?.let { return it }
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) {
                cachedKey = existing
                return existing
            }
            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
            )
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            keyGenerator.init(spec)
            val created = keyGenerator.generateKey()
            cachedKey = created
            return created
        }
    }

    /**
     * Encrypts plaintext into "v1:<base64_iv>:<base64_ciphertext>".
     */
    fun encrypt(plaintext: String): String {
        if (plaintext.isEmpty()) return ""
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val ctB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
            "v1:$ivB64:$ctB64"
        } catch (e: Exception) {
            Log.e(TAG, "AES-256-GCM encryption failed", e)
            ""
        }
    }

    /**
     * Decrypts a "v1:<base64_iv>:<base64_ciphertext>" string.
     */
    fun decrypt(payload: String): String {
        if (payload.isBlank()) return ""
        val parts = payload.split(":")
        if (parts.size != 3 || parts[0] != "v1") return ""
        return try {
            val iv = Base64.decode(parts[1], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[2], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (e: Exception) {
            Log.w(TAG, "AES-256-GCM decryption failed (different device key or corrupted payload)", e)
            ""
        }
    }

    /**
     * Non-secret fingerprint representing the active Keystore encryption key.
     */
    fun getKeyFingerprint(userId: String): String {
        return try {
            getOrCreateMasterKey()
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("$KEY_ALIAS:$userId:AES256-GCM".toByteArray(Charsets.UTF_8))
            "aes256_" + digest.take(12).joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            "aes256_local_fallback"
        }
    }

    /**
     * Produces a salted SHA-256 hash formatted as "<hex_salt>:<hex_hash>" for MFA PIN verification.
     */
    fun hashMfaPin(pin: String): String {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val saltHex = salt.joinToString("") { "%02x".format(it) }
        val hashHex = computePinDigest(saltHex, pin)
        return "$saltHex:$hashHex"
    }

    /**
     * Constant-time verification of a 6-digit MFA PIN against its stored salted hash.
     */
    fun verifyMfaPin(pin: String, storedHash: String): Boolean {
        val parts = storedHash.split(":")
        if (parts.size != 2) return false
        val expected = computePinDigest(parts[0], pin).toByteArray(Charsets.UTF_8)
        val actual = parts[1].toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(expected, actual)
    }

    private fun computePinDigest(saltHex: String, pin: String): String {
        var bytes = "$saltHex:$pin:forma_mfa_v1".toByteArray(Charsets.UTF_8)
        val md = MessageDigest.getInstance("SHA-256")
        repeat(4096) {
            bytes = md.digest(bytes)
        }
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
