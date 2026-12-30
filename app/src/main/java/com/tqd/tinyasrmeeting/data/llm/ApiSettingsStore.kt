package com.tqd.tinyasrmeeting.data.llm

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class ThemeMode(val label: String) {
    SYSTEM("Hệ thống"),
    LIGHT("Sáng"),
    DARK("Tối")
}

enum class GlassStyle(val label: String) {
    LIQUID("Kính lỏng"),
    SUBTLE("Nhẹ"),
    OFF("Tắt")
}

data class LlmModelOption(
    val id: String,
    val label: String,
    val note: String
)

data class LlmPreset(
    val id: String,
    val name: String,
    val badge: String? = null,
    val subtitle: String,
    val baseUrl: String,
    val defaultModel: String,
    val models: List<LlmModelOption> = emptyList(),
    val keyPlaceholder: String = "Dán API Key tại đây...",
    val keyHelpText: String,
    val requiresOpenCodeSession: Boolean = false,
    val isCustom: Boolean = false
)

data class ApiSettings(
    val providerId: String = ApiSettingsStore.DEFAULT_PROVIDER_ID,
    val baseUrl: String = ApiSettingsStore.DEFAULT_BASE_URL,
    val model: String = ApiSettingsStore.DEFAULT_MODEL,
    val apiKey: String = "",
    val configuredProviderIds: Set<String> = emptySet(),
    val themeMode: ThemeMode = ThemeMode.DARK,
    val glassStyle: GlassStyle = GlassStyle.LIQUID,
    val deleteAudioAfterTranscribe: Boolean = false
)

/**
 * Stores non-secret LLM configuration in SharedPreferences and encrypts API keys per provider
 * at rest using an AES-256-GCM key backed by Android Keystore.
 *
 * Defaults to OpenCode Go (`deepseek-v4.1-flash-fast`) so non-technical users only pick a
 * pre-configured provider and paste their API key.
 */
class ApiSettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    init {
        migrateLegacyKeyIfNeeded()
    }
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<ApiSettings> = _settings.asStateFlow()

    /**
     * One-time migration moving v1.0.0 single `api_key_enc` slot into `api_key_enc_<providerId>`
     * based on the original stored `base_url`, then deleting the legacy key so clearing or
     * switching providers can never leak or resurrect an old secret.
     */
    private fun migrateLegacyKeyIfNeeded() {
        val legacyEnc = prefs.getString(KEY_API_KEY_ENC_LEGACY, null) ?: return
        val editor = prefs.edit().remove(KEY_API_KEY_ENC_LEGACY)
        if (legacyEnc.isNotBlank()) {
            val originalProvider = detectProviderId(prefs.getString(KEY_BASE_URL, null).orEmpty())
                ?: DEFAULT_PROVIDER_ID
            val targetKey = providerKeyPref(originalProvider)
            if (!prefs.contains(targetKey)) {
                editor.putString(targetKey, legacyEnc)
            }
        }
        editor.apply()
    }

    fun load(): ApiSettings {
        val rawProviderId = prefs.getString(KEY_PROVIDER_ID, null).orEmpty()
        val rawBaseUrl = prefs.getString(KEY_BASE_URL, null).orEmpty()
        val providerId = if (rawProviderId.isNotBlank() && presetById(rawProviderId) != null) {
            rawProviderId
        } else {
            detectProviderId(rawBaseUrl) ?: DEFAULT_PROVIDER_ID
        }
        val preset = presetById(providerId) ?: PRESETS.first()
        val baseUrl = rawBaseUrl.ifBlank { preset.baseUrl }
        val model = prefs.getString(KEY_MODEL, null).orEmpty().ifBlank { preset.defaultModel }
        val apiKey = loadKeyForProvider(providerId)
        val themeRaw = prefs.getString(KEY_THEME_MODE, ThemeMode.DARK.name) ?: ThemeMode.DARK.name
        val themeMode = runCatching { ThemeMode.valueOf(themeRaw) }.getOrDefault(ThemeMode.DARK)
        val glassRaw = prefs.getString(KEY_GLASS_STYLE, GlassStyle.LIQUID.name) ?: GlassStyle.LIQUID.name
        val glassStyle = runCatching { GlassStyle.valueOf(glassRaw) }.getOrDefault(GlassStyle.LIQUID)
        val deleteAudio = prefs.getBoolean(KEY_DELETE_AUDIO, false)
        return ApiSettings(
            providerId = providerId,
            baseUrl = baseUrl,
            model = model,
            apiKey = apiKey,
            configuredProviderIds = loadConfiguredProviderIds(),
            themeMode = themeMode,
            glassStyle = glassStyle,
            deleteAudioAfterTranscribe = deleteAudio
        )
    }

    fun loadKeyForProvider(providerId: String): String {
        val perProvider = prefs.getString(providerKeyPref(providerId), null)
        if (perProvider.isNullOrBlank()) return ""
        return decryptSecret(perProvider)
    }

    private fun loadConfiguredProviderIds(): Set<String> {
        val out = mutableSetOf<String>()
        for (p in PRESETS) {
            val enc = prefs.getString(providerKeyPref(p.id), null)
            if (!enc.isNullOrBlank() && decryptSecret(enc).isNotBlank()) {
                out.add(p.id)
            }
        }
        return out
    }

    /**
     * Persists configuration and encrypts [ApiSettings.apiKey] into Android Keystore.
     * Validates custom Base URL/Model (never silently falls back to OpenCode Go defaults),
     * clears legacy secret key, and returns the normalized saved [ApiSettings] on success.
     */
    fun save(updated: ApiSettings): Result<ApiSettings> {
        val cleanProvider = updated.providerId.trim().ifBlank { DEFAULT_PROVIDER_ID }
        val preset = presetById(cleanProvider)
        val isCustom = preset?.isCustom == true

        val cleanUrl = updated.baseUrl.trim().trimEnd('/').ifBlank {
            if (isCustom) {
                return Result.failure(IllegalArgumentException("Vui lòng nhập Base URL cho Máy chủ riêng."))
            }
            preset?.baseUrl?.takeIf { it.isNotBlank() } ?: DEFAULT_BASE_URL
        }
        if (cleanUrl.toHttpUrlOrNull() == null) {
            return Result.failure(IllegalArgumentException("Base URL không hợp lệ."))
        }
        val cleanModel = updated.model.trim().ifBlank {
            if (isCustom) {
                return Result.failure(IllegalArgumentException("Vui lòng nhập Model ID cho Máy chủ riêng."))
            }
            preset?.defaultModel?.takeIf { it.isNotBlank() } ?: DEFAULT_MODEL
        }
        val cleanKey = updated.apiKey.trim()

        val encKey = if (cleanKey.isEmpty()) {
            ""
        } else {
            runCatching { encryptSecret(cleanKey) }.getOrElse { err ->
                return Result.failure(
                    IllegalStateException("Không thể mã hóa API Key bằng Android Keystore: ${err.message}", err)
                )
            }
        }

        prefs.edit()
            .remove(KEY_API_KEY_ENC_LEGACY)
            .putString(KEY_PROVIDER_ID, cleanProvider)
            .putString(KEY_BASE_URL, cleanUrl)
            .putString(KEY_MODEL, cleanModel)
            .putString(providerKeyPref(cleanProvider), encKey)
            .putString(KEY_THEME_MODE, updated.themeMode.name)
            .putString(KEY_GLASS_STYLE, updated.glassStyle.name)
            .putBoolean(KEY_DELETE_AUDIO, updated.deleteAudioAfterTranscribe)
            .apply()

        val normalized = updated.copy(
            providerId = cleanProvider,
            baseUrl = cleanUrl,
            model = cleanModel,
            apiKey = cleanKey,
            configuredProviderIds = loadConfiguredProviderIds()
        )
        _settings.value = normalized
        return Result.success(normalized)
    }

    fun saveThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    fun saveGlassStyle(style: GlassStyle) {
        prefs.edit().putString(KEY_GLASS_STYLE, style.name).apply()
        _settings.value = _settings.value.copy(glassStyle = style)
    }

    fun saveDeleteAudio(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DELETE_AUDIO, enabled).apply()
        _settings.value = _settings.value.copy(deleteAudioAfterTranscribe = enabled)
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
        private const val KEY_PROVIDER_ID = "provider_id"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_MODEL = "model"
        private const val KEY_API_KEY_ENC_LEGACY = "api_key_enc"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_GLASS_STYLE = "glass_style"
        private const val KEY_DELETE_AUDIO = "delete_audio_after_transcribe"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "sohop_llm_api_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        private fun providerKeyPref(providerId: String): String = "api_key_enc_$providerId"

        const val DEFAULT_PROVIDER_ID = "opencode-go"
        const val DEFAULT_BASE_URL = "https://opencode.ai/inference/go/openai/v1"
        const val DEFAULT_MODEL = "deepseek-v4.1-flash-fast"

        val PRESETS = listOf(
            LlmPreset(
                id = "opencode-go",
                name = "OpenCode Go",
                badge = "Khuyên dùng",
                subtitle = "DeepSeek Flash cực nhanh",
                baseUrl = "https://opencode.ai/inference/go/openai/v1",
                defaultModel = "deepseek-v4.1-flash-fast",
                models = listOf(
                    LlmModelOption("deepseek-v4.1-flash-fast", "DeepSeek Flash Fast", "Nhanh nhất · Khuyên dùng"),
                    LlmModelOption("deepseek-v4.1-flash", "DeepSeek Flash", "Cân bằng chất lượng"),
                    LlmModelOption("deepseek-v4-pro", "DeepSeek v4 Pro", "Phân tích sâu"),
                    LlmModelOption("kimi-k3.2-flash", "Kimi K3.2 Flash", "Tóm tắt họp dài tốt"),
                    LlmModelOption("qwen3.8-flash", "Qwen 3.8 Flash", "Đa ngôn ngữ nhẹ")
                ),
                keyPlaceholder = "sk-...",
                keyHelpText = "Lấy API Key tại opencode.ai/console (gói Go). Tự gửi header phiên.",
                requiresOpenCodeSession = true
            ),
            LlmPreset(
                id = "gemini",
                name = "Google Gemini",
                badge = "Phổ biến",
                subtitle = "Ngữ cảnh dài 1M token",
                baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
                defaultModel = "gemini-2.5-flash",
                models = listOf(
                    LlmModelOption("gemini-2.5-flash", "Gemini 2.5 Flash", "Nhanh & miễn phí hạn mức"),
                    LlmModelOption("gemini-2.5-pro", "Gemini 2.5 Pro", "Văn phong sắc nét nhất"),
                    LlmModelOption("gemini-2.5-flash-lite", "Gemini 2.5 Lite", "Rất tiết kiệm")
                ),
                keyPlaceholder = "AIza...",
                keyHelpText = "Lấy API Key miễn phí tại aistudio.google.com/apikey."
            ),
            LlmPreset(
                id = "deepseek",
                name = "DeepSeek",
                badge = "Giá rẻ",
                subtitle = "Gọi thẳng API gốc",
                baseUrl = "https://api.deepseek.com/v1",
                defaultModel = "deepseek-chat",
                models = listOf(
                    LlmModelOption("deepseek-chat", "DeepSeek Chat", "Ổn định, chi phí rất thấp"),
                    LlmModelOption("deepseek-reasoner", "DeepSeek Reasoner", "Suy luận kỹ hơn")
                ),
                keyPlaceholder = "sk-...",
                keyHelpText = "Lấy API Key tại platform.deepseek.com."
            ),
            LlmPreset(
                id = "openai",
                name = "OpenAI",
                badge = "Chuẩn",
                subtitle = "GPT-4.1 Mini & GPT-4o",
                baseUrl = "https://api.openai.com/v1",
                defaultModel = "gpt-4.1-mini",
                models = listOf(
                    LlmModelOption("gpt-4.1-mini", "GPT-4.1 Mini", "Nhanh, chuẩn tiếng Việt"),
                    LlmModelOption("gpt-4o-mini", "GPT-4o Mini", "Tiết kiệm chi phí"),
                    LlmModelOption("gpt-4.1", "GPT-4.1", "Chất lượng cao nhất")
                ),
                keyPlaceholder = "sk-proj-...",
                keyHelpText = "Lấy API Key tại platform.openai.com/api-keys."
            ),
            LlmPreset(
                id = "openrouter",
                name = "OpenRouter",
                badge = "Đa model",
                subtitle = "1 khóa dùng trăm model",
                baseUrl = "https://openrouter.ai/api/v1",
                defaultModel = "deepseek/deepseek-chat-v3-0324",
                models = listOf(
                    LlmModelOption("deepseek/deepseek-chat-v3-0324", "DeepSeek V3", "Rẻ & mượt"),
                    LlmModelOption("google/gemini-2.5-flash", "Gemini 2.5 Flash", "Họp dài tốt"),
                    LlmModelOption("openai/gpt-4.1-mini", "GPT-4.1 Mini", "Ổn định cao")
                ),
                keyPlaceholder = "sk-or-v1-...",
                keyHelpText = "Lấy API Key tại openrouter.ai/keys."
            ),
            LlmPreset(
                id = "groq",
                name = "Groq",
                badge = "Siêu tốc",
                subtitle = "Llama & Qwen tốc độ cao",
                baseUrl = "https://api.groq.com/openai/v1",
                defaultModel = "llama-3.3-70b-versatile",
                models = listOf(
                    LlmModelOption("llama-3.3-70b-versatile", "Llama 3.3 70B", "Tốc độ phản hồi rất nhanh"),
                    LlmModelOption("qwen/qwen3-32b", "Qwen 3 32B", "Gọn nhẹ, tiếng Việt tốt")
                ),
                keyPlaceholder = "gsk_...",
                keyHelpText = "Lấy API Key tại console.groq.com/keys."
            ),
            LlmPreset(
                id = "custom",
                name = "Máy chủ riêng",
                badge = null,
                subtitle = "Proxy nội bộ / Ollama",
                baseUrl = "",
                defaultModel = "",
                models = emptyList(),
                keyPlaceholder = "Để trống nếu máy chủ nội bộ không cần khóa",
                keyHelpText = "Dành cho quản trị viên nhập LiteLLM, vLLM hoặc Ollama (OpenAI-compatible).",
                isCustom = true
            )
        )

        fun presetById(id: String): LlmPreset? = PRESETS.find { it.id == id }

        fun friendlyModelLabel(modelId: String): String {
            for (p in PRESETS) {
                p.models.find { it.id == modelId }?.let { return it.label }
            }
            return modelId.substringAfterLast('/').ifBlank { DEFAULT_MODEL }
        }

        fun isConfigured(settings: ApiSettings): Boolean {
            val url = settings.baseUrl.trim().toHttpUrlOrNull() ?: return false
            if (settings.model.isBlank()) return false
            val isPublic = OpenAiCompatibleRewriter.isPublicHost(url)
            if (!url.isHttps && isPublic) return false
            val preset = presetById(settings.providerId)
            return if (preset?.isCustom == true) {
                !isPublic || settings.apiKey.isNotBlank()
            } else {
                settings.apiKey.isNotBlank()
            }
        }

        fun detectProviderId(baseUrl: String): String? {
            val parsed = baseUrl.trim().toHttpUrlOrNull() ?: return null
            val host = parsed.host.lowercase()
            return when {
                host == "opencode.ai" || host.endsWith(".opencode.ai") -> "opencode-go"
                host == "generativelanguage.googleapis.com" -> "gemini"
                host == "api.deepseek.com" -> "deepseek"
                host == "api.openai.com" -> "openai"
                host == "openrouter.ai" || host.endsWith(".openrouter.ai") -> "openrouter"
                host == "api.groq.com" -> "groq"
                else -> "custom"
            }
        }
    }
}
