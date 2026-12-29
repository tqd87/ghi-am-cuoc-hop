package com.tqd.tinyasrmeeting.data.llm

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class ThemeMode(val label: String) {
    SYSTEM("Hệ thống"),
    LIGHT("Sáng (Giấy ấm)"),
    DARK("Tối (Phòng họp)")
}

data class LlmPreset(
    val id: String,
    val name: String,
    val baseUrl: String,
    val defaultModel: String
)

data class ApiSettings(
    val baseUrl: String = ApiSettingsStore.DEFAULT_BASE_URL,
    val model: String = ApiSettingsStore.DEFAULT_MODEL,
    val apiKey: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val deleteAudioAfterTranscribe: Boolean = false
)

/**
 * Stores non-secret LLM configuration in SharedPreferences and encrypts the API key at rest
 * using an AES-256-GCM key backed by Android Keystore.
 */
class ApiSettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<ApiSettings> = _settings.asStateFlow()

    fun load(): ApiSettings {
        val baseUrl = prefs.getString(KEY_BASE_URL, DEFAULT_BASE_URL).orEmpty().ifBlank { DEFAULT_BASE_URL }
        val model = prefs.getString(KEY_MODEL, DEFAULT_MODEL).orEmpty().ifBlank { DEFAULT_MODEL }
        val apiKey = decryptSecret(prefs.getString(KEY_API_KEY_ENC, null))
        val themeRaw = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        val themeMode = runCatching { ThemeMode.valueOf(themeRaw) }.getOrDefault(ThemeMode.SYSTEM)
        val deleteAudio = prefs.getBoolean(KEY_DELETE_AUDIO, false)
        return ApiSettings(
            baseUrl = baseUrl,
            model = model,
            apiKey = apiKey,
            themeMode = themeMode,
            deleteAudioAfterTranscribe = deleteAudio
        )
    }

    fun save(updated: ApiSettings) {
        val cleanUrl = updated.baseUrl.trim().trimEnd('/')
        val cleanModel = updated.model.trim()
        val encKey = runCatching { encryptSecret(updated.apiKey.trim()) }.getOrDefault("")
        prefs.edit()
            .putString(KEY_BASE_URL, cleanUrl)
            .putString(KEY_MODEL, cleanModel)
            .putString(KEY_API_KEY_ENC, encKey)
            .putString(KEY_THEME_MODE, updated.themeMode.name)
            .putBoolean(KEY_DELETE_AUDIO, updated.deleteAudioAfterTranscribe)
            .apply()
        _settings.value = updated.copy(
            baseUrl = cleanUrl.ifBlank { DEFAULT_BASE_URL },
            model = cleanModel.ifBlank { DEFAULT_MODEL },
            apiKey = updated.apiKey.trim()
        )
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null)
        if (existing is SecretKey) return existing
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        gen.init(spec)
        return gen.generateKey()
    }

    private fun encryptSecret(plain: String): String {
        if (plain.isEmpty()) return ""
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val packed = ByteArray(1 + iv.size + ciphertext.size)
        packed[0] = iv.size.toByte()
        System.arraycopy(iv, 0, packed, 1, iv.size)
        System.arraycopy(ciphertext, 0, packed, 1 + iv.size, ciphertext.size)
        return Base64.encodeToString(packed, Base64.NO_WRAP)
    }

    private fun decryptSecret(encoded: String?): String {
        if (encoded.isNullOrBlank()) return ""
        return runCatching {
            val packed = Base64.decode(encoded, Base64.NO_WRAP)
            if (packed.size < 2) return ""
            val ivLen = packed[0].toInt() and 0xFF
            if (packed.size <= 1 + ivLen) return ""
            val iv = packed.copyOfRange(1, 1 + ivLen)
            val ciphertext = packed.copyOfRange(1 + ivLen, packed.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrDefault("")
    }

    companion object {
        private const val PREFS_NAME = "sohop_settings"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_MODEL = "model"
        private const val KEY_API_KEY_ENC = "api_key_enc"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DELETE_AUDIO = "delete_audio_after_transcribe"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "sohop_llm_api_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        const val DEFAULT_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/openai"
        const val DEFAULT_MODEL = "gemini-2.5-flash"

        val PRESETS = listOf(
            LlmPreset(
                id = "gemini",
                name = "Gemini",
                baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
                defaultModel = "gemini-2.5-flash"
            ),
            LlmPreset(
                id = "openai",
                name = "OpenAI",
                baseUrl = "https://api.openai.com/v1",
                defaultModel = "gpt-4o-mini"
            ),
            LlmPreset(
                id = "deepseek",
                name = "DeepSeek",
                baseUrl = "https://api.deepseek.com/v1",
                defaultModel = "deepseek-chat"
            ),
            LlmPreset(
                id = "openrouter",
                name = "OpenRouter",
                baseUrl = "https://openrouter.ai/api/v1",
                defaultModel = "google/gemini-2.5-flash"
            )
        )
    }
}
