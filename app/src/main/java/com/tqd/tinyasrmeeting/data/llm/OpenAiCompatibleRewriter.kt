package com.tqd.tinyasrmeeting.data.llm

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

@Serializable
private data class ChatMessage(
    val role: String,
    val content: String
)

@Serializable
private data class ChatCompletionRequest(
    val model: String,
    val messages: List<ChatMessage>,
    val temperature: Double = 0.2
)

@Serializable
private data class ChatChoice(
    val message: ChatMessage? = null
)

@Serializable
private data class ChatCompletionResponse(
    val model: String? = null,
    val choices: List<ChatChoice> = emptyList(),
    val error: ApiErrorBody? = null
)

@Serializable
private data class ApiErrorBody(
    val message: String? = null,
    @SerialName("code") val code: String? = null
)

class OpenAiCompatibleRewriter(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
) : DocumentRewriter {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    override suspend fun rewrite(
        input: MeetingRewriteInput,
        settings: ApiSettings
    ): RewriteResult = withContext(Dispatchers.IO) {
        if (input.transcriptText.isBlank()) {
            return@withContext RewriteResult.ApiFailure("Bản gỡ băng đang trống.")
        }
        val baseUrl = settings.baseUrl.trim().trimEnd('/')
        val model = settings.model.trim()
        if (baseUrl.isEmpty() || model.isEmpty()) {
            return@withContext RewriteResult.ApiFailure("Chưa cấu hình Base URL hoặc tên model trong Cài đặt.")
        }
        if (settings.apiKey.isBlank() && isLikelyPublicHost(baseUrl)) {
            return@withContext RewriteResult.ApiFailure("Chưa nhập API Key trong mục Cài đặt.")
        }

        val payload = ChatCompletionRequest(
            model = model,
            messages = listOf(
                ChatMessage("system", PromptTemplates.systemPrompt(input.template)),
                ChatMessage("user", PromptTemplates.userPrompt(input))
            ),
            temperature = 0.2
        )

        val requestBuilder = Request.Builder()
            .url(buildChatCompletionsUrl(baseUrl))
            .header("Content-Type", "application/json")
            .post(json.encodeToString(payload).toRequestBody(jsonMediaType))
        if (settings.apiKey.isNotBlank()) {
            requestBuilder.header("Authorization", "Bearer ${settings.apiKey.trim()}")
        }

        try {
            client.newCall(requestBuilder.build()).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errDetail = runCatching {
                        json.decodeFromString<ChatCompletionResponse>(rawBody).error?.message
                    }.getOrNull()
                    val msg = errDetail?.takeIf { it.isNotBlank() }
                        ?: "Lỗi API (HTTP ${resp.code})"
                    return@withContext RewriteResult.ApiFailure(msg, resp.code)
                }
                val parsed = runCatching {
                    json.decodeFromString<ChatCompletionResponse>(rawBody)
                }.getOrElse {
                    return@withContext RewriteResult.ApiFailure("Phản hồi JSON từ API không hợp lệ.")
                }
                val text = parsed.choices.firstOrNull()?.message?.content?.trim().orEmpty()
                if (text.isEmpty()) {
                    return@withContext RewriteResult.ApiFailure("API trả về nội dung rỗng.")
                }
                RewriteResult.Success(
                    markdown = text,
                    modelUsed = parsed.model?.takeIf { it.isNotBlank() } ?: model
                )
            }
        } catch (e: UnknownHostException) {
            RewriteResult.OfflineFailure("Không có kết nối mạng hoặc không tìm thấy máy chủ API.")
        } catch (e: SocketTimeoutException) {
            RewriteResult.OfflineFailure("Quá thời gian chờ phản hồi mạng. Bản gỡ băng vẫn được giữ nguyên.")
        } catch (e: IOException) {
            RewriteResult.OfflineFailure("Mất kết nối mạng: ${e.message ?: "không thể gửi yêu cầu"}.")
        }
    }

    override suspend fun testConnection(settings: ApiSettings): Result<String> = withContext(Dispatchers.IO) {
        val baseUrl = settings.baseUrl.trim().trimEnd('/')
        val model = settings.model.trim()
        if (baseUrl.isEmpty() || model.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Vui lòng nhập đầy đủ Base URL và tên model."))
        }
        val payload = ChatCompletionRequest(
            model = model,
            messages = listOf(ChatMessage("user", "Trả lời ngắn gọn một từ: OK")),
            temperature = 0.0
        )
        val reqBuilder = Request.Builder()
            .url(buildChatCompletionsUrl(baseUrl))
            .header("Content-Type", "application/json")
            .post(json.encodeToString(payload).toRequestBody(jsonMediaType))
        if (settings.apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${settings.apiKey.trim()}")
        }
        runCatching {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val detail = runCatching {
                        json.decodeFromString<ChatCompletionResponse>(raw).error?.message
                    }.getOrNull()
                    throw IOException(detail ?: "HTTP ${resp.code}")
                }
                val parsed = json.decodeFromString<ChatCompletionResponse>(raw)
                val reply = parsed.choices.firstOrNull()?.message?.content?.trim().orEmpty()
                if (reply.isEmpty()) throw IOException("Phản hồi rỗng từ máy chủ")
                "Kết nối thành công (${parsed.model ?: model})"
            }
        }
    }

    companion object {
        fun buildChatCompletionsUrl(baseUrl: String): String {
            val clean = baseUrl.trim().trimEnd('/')
            return if (clean.endsWith("/chat/completions")) clean else "$clean/chat/completions"
        }

        private fun isLikelyPublicHost(url: String): Boolean {
            val lower = url.lowercase()
            return !lower.contains("127.0.0.1") &&
                !lower.contains("localhost") &&
                !lower.contains("10.0.2.2") &&
                !lower.contains(".ts.net") &&
                !lower.contains("192.168.")
        }
    }
}
