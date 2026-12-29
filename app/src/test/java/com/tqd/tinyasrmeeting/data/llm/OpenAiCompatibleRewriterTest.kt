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
    }
}
