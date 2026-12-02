package com.example.data.security

import com.example.BuildConfig

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore AES-256-GCM storage for sensitive AI API keys.
 * API keys are never written in plaintext, never exported in settings JSON, and never logged.
 */
class EncryptedKeyStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveGeminiKey(apiKey: String) {
        saveEncrypted(KEY_GEMINI, apiKey.trim())
    }

    fun getGeminiKey(): String {
        return readDecrypted(KEY_GEMINI).ifBlank { BuildConfig.GEMINI_API_KEY }
    }

    fun saveClaudeKey(apiKey: String) {
        saveEncrypted(KEY_CLAUDE, apiKey.trim())
    }

    fun getClaudeKey(): String {
        return readDecrypted(KEY_CLAUDE)
    }

    fun hasAnyKey(): Boolean = getGeminiKey().isNotBlank() || getClaudeKey().isNotBlank()

    fun getMaskedGeminiKey(): String = maskKey(getGeminiKey())

    fun getMaskedClaudeKey(): String = maskKey(getClaudeKey())

    fun maskKey(key: String): String {
        if (key.isBlank()) return ""
        if (key.length <= 8) return "••••••••"
        return "${key.take(4)}••••••••${key.takeLast(4)}"
    }

    private fun saveEncrypted(slot: String, plaintext: String) {
        if (plaintext.isEmpty()) {
            prefs.edit().remove(slot).apply()
            return
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val encoded = Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        prefs.edit().putString(slot, encoded).apply()
    }

    private fun readDecrypted(slot: String): String {
        val stored = prefs.getString(slot, null) ?: return ""
        return try {
            val parts = stored.split(":")
            if (parts.size != 2) return ""
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "emperor_bot_api_key_aes"
        private const val PREFS_NAME = "emperor_bot_secure_keys"
        private const val KEY_GEMINI = "enc_gemini_key"
        private const val KEY_CLAUDE = "enc_claude_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
