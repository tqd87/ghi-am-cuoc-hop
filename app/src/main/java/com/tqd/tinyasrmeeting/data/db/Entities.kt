package com.tqd.tinyasrmeeting.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

enum class MeetingStatus {
    RECORDING,
    TRANSCRIBING,
    TRANSCRIBED,
    FAILED
}

enum class DocumentStatus {
    READY,
    PENDING_NETWORK,
    ERROR
}

enum class RewriteTemplate(
    val label: String,
    val shortLabel: String,
    val description: String,
    val fileSuffix: String
) {
    MEETING_MINUTES(
        label = "Biên bản họp",
        shortLabel = "Biên bản",
        description = "Bố cục đầy đủ: thông tin, thảo luận, kết luận và đầu việc",
        fileSuffix = "bien-ban-hop"
    ),
    EXECUTIVE_SUMMARY(
        label = "Tóm tắt ý chính",
        shortLabel = "Tóm tắt",
        description = "Điểm cốt lõi ngắn gọn cho người không dự họp",
        fileSuffix = "tom-tat"
    ),
    ACTION_ITEMS(
        label = "Đầu việc cần làm",
        shortLabel = "Đầu việc",
        description = "Danh sách việc cần làm, người phụ trách và hạn chót",
        fileSuffix = "dau-viec"
    ),
    QUICK_REPORT(
        label = "Báo cáo nhanh",
        shortLabel = "Báo cáo",
        description = "Tin ngắn gửi nhanh qua chat hoặc email sau cuộc họp",
        fileSuffix = "bao-cao-nhanh"
    )
}

@Serializable
data class TranscriptSegment(
    val startSec: Float,
    val endSec: Float,
    val text: String
)

@Entity(tableName = "meetings")
data class MeetingEntity(
    @PrimaryKey val id: String,
    val title: String,
    val participants: String = "",
    val terms: String = "",
    val audioPath: String,
    val durationMs: Long = 0L,
    val createdAtMs: Long,
    val status: MeetingStatus,
    val progress: Float = 0f,
    val transcriptText: String = "",
    val transcriptSegmentsJson: String = "[]",
    val errorMessage: String? = null,
    val recoveredFromCrash: Boolean = false
)

@Entity(tableName = "meeting_documents")
data class MeetingDocumentEntity(
    @PrimaryKey val id: String,
    val meetingId: String,
    val template: RewriteTemplate,
    val contentMarkdown: String = "",
    val status: DocumentStatus,
    val errorMessage: String? = null,
    val modelUsed: String = "",
    val updatedAtMs: Long
)
