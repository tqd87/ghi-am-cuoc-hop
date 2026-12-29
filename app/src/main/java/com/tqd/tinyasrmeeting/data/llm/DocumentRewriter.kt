package com.tqd.tinyasrmeeting.data.llm

/**
 * Narrow extensible boundary for rewriting meeting transcripts into structured documents.
 * Today backed by [OpenAiCompatibleRewriter]; future LAN/proxy or local backends slot in here.
 */
interface DocumentRewriter {
    suspend fun rewrite(input: MeetingRewriteInput, settings: ApiSettings): RewriteResult
    suspend fun testConnection(settings: ApiSettings): Result<String>
}

sealed interface RewriteResult {
    data class Success(val markdown: String, val modelUsed: String) : RewriteResult
    data class OfflineFailure(val message: String) : RewriteResult
    data class ApiFailure(val message: String, val httpCode: Int? = null) : RewriteResult
}
