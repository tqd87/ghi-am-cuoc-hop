package com.tqd.tinyasrmeeting.data.llm

import com.tqd.tinyasrmeeting.data.db.RewriteTemplate
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class OpenAiCompatibleRewriterTest {

    private fun sampleInput(template: RewriteTemplate) = MeetingRewriteInput(
        title = "Họp chốt tiến độ CRM Q2",
        participants = "Minh, Lan",
        terms = "CRM, KPI, API",
        meetingDateLabel = "29/12/2026 14:00",
        durationLabel = "42:10",
        transcriptText = "Hôm nay chốt tiến độ CRM trước thứ Sáu. Anh Minh kiểm thử API. Chị Lan gửi báo cáo KPI.",
        template = template
    )

    @Test
    fun allFourTemplatesSendAuthAndVietnameseSystemPromptAndParseResponse() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            val rewriter = OpenAiCompatibleRewriter(
                OkHttpClient.Builder()
                    .connectTimeout(5, TimeUnit.SECONDS)
                    .readTimeout(5, TimeUnit.SECONDS)
                    .build()
            )
            val settings = ApiSettings(
                baseUrl = server.url("/v1").toString(),
                model = "gemini-2.5-flash",
                apiKey = "test-secret-key"
            )

            for (tpl in RewriteTemplate.entries) {
                val expectedMd = "# ${tpl.label}\n- **Minh**: Kiểm thử API"
                val mockJson = JSONObject()
                    .put("model", "gemini-2.5-flash")
                    .put(
                        "choices",
                        org.json.JSONArray().put(
                            JSONObject().put(
                                "message",
                                JSONObject().put("role", "assistant").put("content", expectedMd)
                            )
                        )
                    )
                    .toString()
                server.enqueue(MockResponse().setResponseCode(200).setBody(mockJson))

                val result = rewriter.rewrite(sampleInput(tpl), settings)
                assertTrue("Expected Success for $tpl, got $result", result is RewriteResult.Success)
                val success = result as RewriteResult.Success
                assertEquals(expectedMd, success.markdown)
                assertEquals("gemini-2.5-flash", success.modelUsed)

                val req = server.takeRequest()
                assertEquals("/v1/chat/completions", req.path)
                assertEquals("Bearer test-secret-key", req.getHeader("Authorization"))
                val body = JSONObject(req.body.readUtf8())
                val sysMsg = body.getJSONArray("messages").getJSONObject(0).getString("content")
                assertTrue("Missing anti-hallucination rule for $tpl", sysMsg.contains("Chưa xác định"))
                val userMsg = body.getJSONArray("messages").getJSONObject(1).getString("content")
                assertTrue("Missing transcript for $tpl", userMsg.contains("CRM"))
                assertTrue("Missing template label for $tpl", userMsg.contains(tpl.label))
            }
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun networkDisconnectReturnsOfflineFailureForRetry() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            val rewriter = OpenAiCompatibleRewriter(
                OkHttpClient.Builder()
                    .connectTimeout(2, TimeUnit.SECONDS)
                    .readTimeout(2, TimeUnit.SECONDS)
                    .retryOnConnectionFailure(false)
                    .build()
            )
            val offlinePort = server.port
            val baseUrl = "http://127.0.0.1:$offlinePort/v1"
            server.shutdown()

            val settings = ApiSettings(
                baseUrl = baseUrl,
                model = "gemini-2.5-flash",
                apiKey = "test-key"
            )

            // Truly unreachable server simulates offline mode.
            val failResult = rewriter.rewrite(sampleInput(RewriteTemplate.MEETING_MINUTES), settings)
            assertTrue("Expected OfflineFailure, got $failResult", failResult is RewriteResult.OfflineFailure)

            // Bring server back online and verify one-tap retry succeeds.
            val onlineServer = MockWebServer()
            val okJson = """{"model":"gemini-2.5-flash","choices":[{"message":{"role":"assistant","content":"# BIÊN BẢN HỌP\nĐã thử lại thành công."}}]}"""
            onlineServer.enqueue(MockResponse().setResponseCode(200).setBody(okJson))
            onlineServer.start()
            try {
                val onlineSettings = settings.copy(baseUrl = onlineServer.url("/v1").toString())
                val retryResult = rewriter.rewrite(sampleInput(RewriteTemplate.MEETING_MINUTES), onlineSettings)
                assertTrue("Expected Success on retry, got $retryResult", retryResult is RewriteResult.Success)
            } finally {
                onlineServer.shutdown()
            }
        } finally {
            runCatching { server.shutdown() }
        }
    }

    @Test
    fun httpErrorReturnsApiFailureWithCode() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            val rewriter = OpenAiCompatibleRewriter()
            val settings = ApiSettings(
                baseUrl = server.url("/v1").toString(),
                model = "gpt-4o-mini",
                apiKey = "bad-key"
            )
            server.enqueue(
                MockResponse()
                    .setResponseCode(401)
                    .setBody("""{"error":{"message":"Invalid API key"}}""")
            )
            val res = rewriter.rewrite(sampleInput(RewriteTemplate.QUICK_REPORT), settings)
            assertTrue(res is RewriteResult.ApiFailure)
            val fail = res as RewriteResult.ApiFailure
            assertEquals(401, fail.httpCode)
            assertEquals("Invalid API key", fail.message)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun rejectsMalformedUrlAndPublicHttpCleartextAndSubstringBypass() = runTest {
        val rewriter = OpenAiCompatibleRewriter()

        val malformed = rewriter.rewrite(
            sampleInput(RewriteTemplate.QUICK_REPORT),
            ApiSettings(baseUrl = "not a url", model = "gpt-4o-mini", apiKey = "k")
        )
        assertTrue("Expected ApiFailure for malformed URL, got $malformed", malformed is RewriteResult.ApiFailure)

        val publicHttp = rewriter.rewrite(
            sampleInput(RewriteTemplate.QUICK_REPORT),
            ApiSettings(baseUrl = "http://api.openai.com/v1", model = "gpt-4o-mini", apiKey = "k")
        )
        assertTrue("Expected ApiFailure for public HTTP, got $publicHttp", publicHttp is RewriteResult.ApiFailure)

        val bypassAttempt = rewriter.rewrite(
            sampleInput(RewriteTemplate.QUICK_REPORT),
            ApiSettings(baseUrl = "http://127.0.0.1.evil.com/v1?q=localhost", model = "gpt-4o-mini", apiKey = "k")
        )
        assertTrue("Expected ApiFailure for substring bypass, got $bypassAttempt", bypassAttempt is RewriteResult.ApiFailure)

        val tsNetHttp = rewriter.rewrite(
            sampleInput(RewriteTemplate.QUICK_REPORT),
            ApiSettings(baseUrl = "http://my-host.tail123.ts.net/v1", model = "llama3", apiKey = "k")
        )
        assertTrue("Expected ApiFailure for .ts.net cleartext HTTP, got $tsNetHttp", tsNetHttp is RewriteResult.ApiFailure)
    }

    @Test
    fun opencodeHostDetectionAndPresetsCatalogAreValid() {
        val ocUrl = okhttp3.HttpUrl.Builder()
            .scheme("https")
            .host("opencode.ai")
            .addPathSegments("inference/go/openai/v1/chat/completions")
            .build()
        val nonOcUrl = okhttp3.HttpUrl.Builder()
            .scheme("https")
            .host("api.openai.com")
            .addPathSegments("v1/chat/completions")
            .build()
        assertTrue(OpenAiCompatibleRewriter.isOpenCodeHost(ocUrl))
        assertTrue(!OpenAiCompatibleRewriter.isOpenCodeHost(nonOcUrl))

        assertEquals("opencode-go", ApiSettingsStore.DEFAULT_PROVIDER_ID)
        assertEquals("https://opencode.ai/inference/go/openai/v1", ApiSettingsStore.DEFAULT_BASE_URL)
        assertEquals("deepseek-v4.1-flash-fast", ApiSettingsStore.DEFAULT_MODEL)
        assertTrue(ApiSettingsStore.PRESETS.size >= 7)

        for (preset in ApiSettingsStore.PRESETS) {
            if (!preset.isCustom) {
                assertTrue("${preset.id} must use HTTPS", preset.baseUrl.startsWith("https://"))
                assertTrue("${preset.id} must have defaultModel", preset.defaultModel.isNotBlank())
                assertTrue("${preset.id} must have models", preset.models.isNotEmpty())
                assertTrue(
                    "${preset.id} defaultModel must be listed in models",
                    preset.models.any { it.id == preset.defaultModel }
                )
            }
        }
    }

    @Test
    fun openCodeGoInterceptorHeaderAddedOnlyForOpenCodeHosts() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            var seenSessionHeader: String? = null
            var seenRequestHeader: String? = null
            val client = OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val orig = chain.request()
                    val isOc = OpenAiCompatibleRewriter.isOpenCodeHost(orig.url)
                    if (isOc) {
                        seenSessionHeader = orig.header("x-opencode-session")
                        seenRequestHeader = orig.header("x-opencode-request")
                    }
                    // Route opencode.ai traffic directly to local MockWebServer in unit test.
                    val redirected = orig.newBuilder()
                        .url(server.url(orig.url.encodedPath))
                        .build()
                    chain.proceed(redirected)
                }
                .build()
            val rewriter = OpenAiCompatibleRewriter(client)

            server.enqueue(
                MockResponse().setResponseCode(200)
                    .setBody("""{"model":"deepseek-v4.1-flash-fast","choices":[{"message":{"role":"assistant","content":"# BIÊN BẢN\nOK"}}]}""")
            )
            val ocSettings = ApiSettings(
                providerId = "opencode-go",
                baseUrl = "https://opencode.ai/inference/go/openai/v1",
                model = "deepseek-v4.1-flash-fast",
                apiKey = "oc-test-key"
            )
            val ocRes = rewriter.rewrite(
                sampleInput(RewriteTemplate.MEETING_MINUTES).copy(meetingId = "mtg_42"),
                ocSettings
            )
            assertTrue(ocRes is RewriteResult.Success)
            assertEquals("ses_sohop_mtg_42", seenSessionHeader)
            assertTrue(!seenRequestHeader.isNullOrBlank() && seenRequestHeader!!.startsWith("req_"))
            val recordedOc = server.takeRequest()
            assertEquals("/inference/go/openai/v1/chat/completions", recordedOc.path)
            assertEquals("Bearer oc-test-key", recordedOc.getHeader("Authorization"))

            // Non-OpenCode host must NOT carry x-opencode-session.
            server.enqueue(
                MockResponse().setResponseCode(200)
                    .setBody("""{"model":"gpt-4.1-mini","choices":[{"message":{"role":"assistant","content":"OK"}}]}""")
            )
            val regularRes = rewriter.rewrite(
                sampleInput(RewriteTemplate.QUICK_REPORT).copy(meetingId = "mtg_99"),
                ApiSettings(providerId = "openai", baseUrl = server.url("/v1").toString(), model = "gpt-4.1-mini", apiKey = "sk-x")
            )
            assertTrue(regularRes is RewriteResult.Success)
            val recordedRegular = server.takeRequest()
            assertEquals(null, recordedRegular.getHeader("x-opencode-session"))
            assertEquals(null, recordedRegular.getHeader("x-opencode-request"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun detectProviderIdMatchesStrictHostAndIsConfiguredValidatesCustom() {
        assertEquals("opencode-go", ApiSettingsStore.detectProviderId("https://opencode.ai/inference/go/openai/v1"))
        assertEquals("gemini", ApiSettingsStore.detectProviderId("https://generativelanguage.googleapis.com/v1beta/openai"))
        assertEquals("openai", ApiSettingsStore.detectProviderId("https://api.openai.com/v1"))
        // Spoofed query/subdomain must NOT map to openai
        assertEquals("custom", ApiSettingsStore.detectProviderId("https://evil.example/v1?x=api.openai.com"))
        assertEquals("custom", ApiSettingsStore.detectProviderId("https://api.openai.com.evil.example/v1"))
        assertEquals(null, ApiSettingsStore.detectProviderId("not a url"))

        // Custom blank URL/model, public cleartext HTTP, or custom public without key must be false; LAN custom without key is allowed.
        assertTrue(!ApiSettingsStore.isConfigured(ApiSettings(providerId = "custom", baseUrl = "", model = "", apiKey = "")))
        assertTrue(!ApiSettingsStore.isConfigured(ApiSettings(providerId = "custom", baseUrl = "https://my-proxy.example.com/v1", model = "m", apiKey = "")))
        assertTrue(!ApiSettingsStore.isConfigured(ApiSettings(providerId = "custom", baseUrl = "http://api.example.com/v1", model = "m", apiKey = "k")))
        assertTrue(ApiSettingsStore.isConfigured(ApiSettings(providerId = "custom", baseUrl = "https://api.example.com/v1", model = "m", apiKey = "k")))
        assertTrue(ApiSettingsStore.isConfigured(ApiSettings(providerId = "custom", baseUrl = "http://192.168.1.50:11434/v1", model = "qwen3", apiKey = "")))
        assertTrue(!ApiSettingsStore.isConfigured(ApiSettings(providerId = "opencode-go", baseUrl = ApiSettingsStore.DEFAULT_BASE_URL, model = ApiSettingsStore.DEFAULT_MODEL, apiKey = "")))
        assertTrue(ApiSettingsStore.isConfigured(ApiSettings(providerId = "opencode-go", baseUrl = ApiSettingsStore.DEFAULT_BASE_URL, model = ApiSettingsStore.DEFAULT_MODEL, apiKey = "oc-key")))
    }
}
