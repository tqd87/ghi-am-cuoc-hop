package com.tqd.tinyasrmeeting.data.export

import com.tqd.tinyasrmeeting.data.db.MeetingEntity
import com.tqd.tinyasrmeeting.data.db.TranscriptSegment
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure-Kotlin formatter turning an offline meeting transcript (plus optional timestamps and
 * context metadata) into clean, portable UTF-8 Vietnamese Markdown suitable for `.md` download
 * and sharing.
 */
object TranscriptMarkdownFormatter {

    fun formatTimestamp(seconds: Float): String {
        val total = seconds.toInt().coerceAtLeast(0)
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) {
            "%02d:%02d:%02d".format(h, m, s)
        } else {
            "%02d:%02d".format(m, s)
        }
    }

    fun format(meeting: MeetingEntity, segments: List<TranscriptSegment>): String {
        return format(
            title = meeting.title,
            createdAtMs = meeting.createdAtMs,
            durationMs = meeting.durationMs,
            participants = meeting.participants,
            terms = meeting.terms,
            transcriptText = meeting.transcriptText,
            segments = segments
        )
    }

    fun format(
        title: String,
        createdAtMs: Long,
        durationMs: Long,
        participants: String,
        terms: String,
        transcriptText: String,
        segments: List<TranscriptSegment>
    ): String {
        val sb = StringBuilder()
        val cleanTitle = title.trim().ifBlank { "Cuộc họp chưa đặt tên" }
        sb.append("# ").append(cleanTitle).append("\n\n")

        val dateLabel = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("vi", "VN")).format(Date(createdAtMs))
        sb.append("- **Thời gian:** ").append(dateLabel).append('\n')
        if (durationMs > 0L) {
            sb.append("- **Thời lượng:** ")
                .append(formatTimestamp(durationMs / 1000f))
                .append('\n')
        }
        val cleanParticipants = participants.trim()
        if (cleanParticipants.isNotEmpty()) {
            sb.append("- **Người tham dự:** ").append(cleanParticipants).append('\n')
        }
        val cleanTerms = terms.trim()
        if (cleanTerms.isNotEmpty()) {
            sb.append("- **Thuật ngữ:** ").append(cleanTerms).append('\n')
        }
        sb.append("- **Nguồn:** Sổ Họp · tinyasr (vi.tzf, ngoại tuyến)\n\n")
        sb.append("---\n\n")
        sb.append("## Nội dung gỡ băng\n\n")

        val validSegments = segments.mapNotNull { seg ->
            val txt = seg.text.trim()
            if (txt.isEmpty()) null else seg.copy(text = txt)
        }

        if (validSegments.isNotEmpty()) {
            validSegments.forEachIndexed { idx, seg ->
                if (idx > 0) sb.append("\n\n")
                sb.append("**[")
                    .append(formatTimestamp(seg.startSec))
                    .append("]** ")
                    .append(seg.text)
            }
        } else {
            sb.append(transcriptText.trim())
        }
        sb.append('\n')
        return sb.toString()
    }
}
