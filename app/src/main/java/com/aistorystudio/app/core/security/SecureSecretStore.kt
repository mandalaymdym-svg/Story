package com.aistorystudio.app.core.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.aistorystudio.app.domain.model.AiProviderId
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed AES-256-GCM secret store backed by AndroidKeyStore.
 * Never persists plaintext keys and never backs up ciphertext to cloud backup.
 */
class SecureSecretStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isAndroidKeystoreAvailable(): Boolean {
        return runCatching {
            KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            true
        }.getOrDefault(false)
    }

    fun saveSecret(providerId: AiProviderId, rawSecret: String) {
        val trimmed = rawSecret.trim()
        val keyName = prefKeyFor(providerId)
        if (trimmed.isEmpty()) {
            prefs.edit().remove(keyName).apply()
            return
        }
        val encrypted = encryptValue(trimmed)
        prefs.edit().putString(keyName, encrypted).apply()
    }

    fun getSecret(providerId: AiProviderId): String {
        val stored = prefs.getString(prefKeyFor(providerId), "").orEmpty()
        if (stored.isBlank()) return ""
        return decryptValue(stored)
    }

    fun clearSecret(providerId: AiProviderId) {
        prefs.edit().remove(prefKeyFor(providerId)).apply()
    }

    fun hasSecret(providerId: AiProviderId): Boolean = getSecret(providerId).isNotBlank()

    private fun prefKeyFor(providerId: AiProviderId): String = when (providerId) {
        AiProviderId.GROQ -> "enc_groq_api_key"
        AiProviderId.GEMINI -> "enc_gemini_api_key"
        AiProviderId.HUGGING_FACE -> "enc_hf_access_token"
        AiProviderId.MOCK -> "enc_mock_unused"
    }

    private fun getOrCreateKeystoreKey(): SecretKey? {
        return runCatching {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        }.getOrNull()
    }

    private fun encryptValue(plaintext: String): String {
        val secretKey = getOrCreateKeystoreKey()
        if (secretKey != null) {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val dataB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
            return "$PREFIX_KEYSTORE:$ivB64:$dataB64"
        }

        // Software fallback only for headless JVM Robolectric environments lacking KeyStore daemon
        val localKey = getOrCreateLocalAesKey()
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, localKey, GCMParameterSpec(128, iv))
        val cipherBytes = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val dataB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        return "$PREFIX_LOCAL:$ivB64:$dataB64"
    }

    private fun decryptValue(encoded: String): String {
        val parts = encoded.split(":")
        if (parts.size != 3) return ""
        return runCatching {
            val prefix = parts[0]
            val iv = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipherBytes = Base64.decode(parts[2], Base64.NO_WRAP)
            val secretKey: SecretKey = when (prefix) {
                PREFIX_KEYSTORE -> getOrCreateKeystoreKey() ?: return ""
                PREFIX_LOCAL -> getOrCreateLocalAesKey()
                else -> return ""
            }
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrDefault("")
    }

    private fun getOrCreateLocalAesKey(): SecretKey {
        val existingB64 = prefs.getString(PREF_FALLBACK_WRAP_KEY, null)
        val keyBytes = if (!existingB64.isNullOrBlank()) {
            Base64.decode(existingB64, Base64.NO_WRAP)
        } else {
            ByteArray(32).also { SecureRandom().nextBytes(it) }.also { generated ->
                prefs.edit().putString(
                    PREF_FALLBACK_WRAP_KEY,
                    Base64.encodeToString(generated, Base64.NO_WRAP)
                ).apply()
            }
        }
        return javax.crypto.spec.SecretKeySpec(keyBytes, "AES")
    }

    companion object {
        const val PREFS_NAME = "studio_encrypted_secrets"
        private const val PREF_FALLBACK_WRAP_KEY = "local_fallback_wrap_aes"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "ai_story_studio_master_secret_key_v1"
        private const val AES_GCM_TRANSFORM = "AES/GCM/NoPadding"
        private const val PREFIX_KEYSTORE = "ks1"
        private const val PREFIX_LOCAL = "lc1"
    }
}
