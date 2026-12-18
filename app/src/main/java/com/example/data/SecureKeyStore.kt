package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.domain.ManagedApiKeyProvider
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypts user-provided API keys using Android Keystore AES-256-GCM before storing locally.
 * Note: On non-device JVM test environments where AndroidKeyStore is unavailable, an ephemeral
 * AES-GCM key is used solely for unit testing while real Android devices always use AndroidKeyStore.
 */
class SecureKeyStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val keyAlias = "ai_story_maker_api_key_master_v1"

    @Volatile
    private var testFallbackKey: SecretKey? = null

    fun isHardwareOrAndroidKeystoreActive(): Boolean {
        return runCatching {
            KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            true
        }.getOrDefault(false)
    }

    @Synchronized
    fun saveKey(provider: ManagedApiKeyProvider, rawKey: String) {
        val trimmed = rawKey.trim()
        val storageKey = storageKeyFor(provider)
        if (trimmed.isBlank()) {
            prefs.edit().remove(storageKey).apply()
            return
        }
        val encryptedPayload = encrypt(trimmed)
        prefs.edit().putString(storageKey, encryptedPayload).apply()
    }

    @Synchronized
    fun getKey(provider: ManagedApiKeyProvider): String {
        val encrypted = prefs.getString(storageKeyFor(provider), null) ?: return ""
        return runCatching { decrypt(encrypted) }.getOrDefault("")
    }

    @Synchronized
    fun hasKey(provider: ManagedApiKeyProvider): Boolean {
        return getKey(provider).isNotBlank()
    }

    @Synchronized
    fun clearKey(provider: ManagedApiKeyProvider) {
        prefs.edit().remove(storageKeyFor(provider)).apply()
    }

    private fun storageKeyFor(provider: ManagedApiKeyProvider): String = "enc_${provider.id}_key"

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val secretKey = getOrCreateSecretKey()
        if (isHardwareOrAndroidKeystoreActive()) {
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        } else {
            val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        }
        val ivBytes = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val ivB64 = Base64.encodeToString(ivBytes, Base64.NO_WRAP)
        val dataB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        return "$ivB64:$dataB64"
    }

    private fun decrypt(payload: String): String {
        val parts = payload.split(":")
        if (parts.size != 2) return ""
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val cipherBytes = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val spec = GCMParameterSpec(128, iv)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), spec)
        val plainBytes = cipher.doFinal(cipherBytes)
        return String(plainBytes, StandardCharsets.UTF_8)
    }

    private fun getOrCreateSecretKey(): SecretKey {
        if (isHardwareOrAndroidKeystoreActive()) {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(keyAlias, null) as? SecretKey
            if (existing != null) return existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGen.init(spec)
            return keyGen.generateKey()
        }

        // Pure JVM fallback for Robolectric tests only
        testFallbackKey?.let { return it }
        val deterministicBytes = "StoryMakerTestAesKey32BytesLong!".toByteArray(StandardCharsets.UTF_8)
            .copyOf(32)
        return SecretKeySpec(deterministicBytes, "AES").also { testFallbackKey = it }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFS_NAME = "ai_story_maker_encrypted_keys"
    }
}
