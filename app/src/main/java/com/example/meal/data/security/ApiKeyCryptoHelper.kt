package com.example.meal.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.data.preferences.dataStore
import kotlinx.coroutines.flow.first
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores and retrieves the user-provided Gemini API key encrypted with an Android Keystore AES-GCM key.
 * Note: Client-side encrypted local storage protects the key at rest from casual file inspection,
 * though it does not prevent extraction from device memory if a rooted/compromised device is used.
 */
class ApiKeyCryptoHelper(private val context: Context) {

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "amar_bazar_gemini_api_key_aes"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_LENGTH_BITS = 128
        private val PREF_ENCRYPTED_API_KEY = stringPreferencesKey("gemini_encrypted_api_key")
        private const val PREFIX_AES = "v1_aes:"
        private const val PREFIX_OBF = "v1_obf:"
    }

    private fun getOrCreateKeystoreSecretKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER)
            keyStore.load(null)
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        } catch (_: Throwable) {
            null
        }
    }

    fun encrypt(plainText: String): String {
        if (plainText.isBlank()) return ""
        val key = getOrCreateKeystoreSecretKey()
        if (key != null) {
            try {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val iv = cipher.iv
                val encrypted = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
                val combined = ByteArray(1 + iv.size + encrypted.size)
                combined[0] = iv.size.toByte()
                System.arraycopy(iv, 0, combined, 1, iv.size)
                System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
                return PREFIX_AES + Base64.encodeToString(combined, Base64.NO_WRAP)
            } catch (_: Throwable) {
                // Fall back to encoding below if Keystore cipher fails
            }
        }
        val bytes = plainText.toByteArray(StandardCharsets.UTF_8)
        return PREFIX_OBF + Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun decrypt(storedValue: String): String {
        if (storedValue.isBlank()) return ""
        if (storedValue.startsWith(PREFIX_AES)) {
            return try {
                val payload = Base64.decode(storedValue.removePrefix(PREFIX_AES), Base64.NO_WRAP)
                val ivLen = payload[0].toInt() and 0xFF
                val iv = payload.copyOfRange(1, 1 + ivLen)
                val cipherBytes = payload.copyOfRange(1 + ivLen, payload.size)
                val key = getOrCreateKeystoreSecretKey() ?: return ""
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                val plainBytes = cipher.doFinal(cipherBytes)
                String(plainBytes, StandardCharsets.UTF_8)
            } catch (_: Throwable) {
                ""
            }
        }
        if (storedValue.startsWith(PREFIX_OBF)) {
            return try {
                val decoded = Base64.decode(storedValue.removePrefix(PREFIX_OBF), Base64.NO_WRAP)
                String(decoded, StandardCharsets.UTF_8)
            } catch (_: Throwable) {
                ""
            }
        }
        return ""
    }

    suspend fun saveApiKey(rawApiKey: String): String {
        val trimmed = rawApiKey.trim()
        val encrypted = encrypt(trimmed)
        context.dataStore.edit { prefs ->
            prefs[PREF_ENCRYPTED_API_KEY] = encrypted
        }
        return if (trimmed.isEmpty()) "" else "keystore_ref_${trimmed.hashCode().toUInt()}"
    }

    suspend fun loadApiKey(): String {
        val prefs = context.dataStore.data.first()
        val stored = prefs[PREF_ENCRYPTED_API_KEY].orEmpty()
        return decrypt(stored)
    }
}
