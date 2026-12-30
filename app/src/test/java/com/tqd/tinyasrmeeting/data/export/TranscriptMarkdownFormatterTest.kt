package com.tqd.tinyasrmeeting.data.export

import com.tqd.tinyasrmeeting.data.db.TranscriptSegment
import com.tqd.tinyasrmeeting.ui.components.SectionTone
import com.tqd.tinyasrmeeting.ui.components.parseStructuredDocument
import com.tqd.tinyasrmeeting.ui.components.parseTaskDetails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TranscriptMarkdownFormatterTest {

    @Test
    fun formatTimestampHandlesMinutesAndHours() {
        assertEquals("00:00", TranscriptMarkdownFormatter.formatTimestamp(-3f))
        assertEquals("02:15", TranscriptMarkdownFormatter.formatTimestamp(135.8f))
        assertEquals("01:02:05", TranscriptMarkdownFormatter.formatTimestamp(3725f))
    }

    @Test
    fun formatsTranscriptWithSegmentsAndVietnameseMetadata() {
        val md = TranscriptMarkdownFormatter.format(
            title = "Họp chốt tiến độ CRM Q2",
            createdAtMs = 1_767_000_000_000L,
            durationMs = 3_725_000L,
            participants = "Minh, Lan, Hùng",
            terms = "CRM, KPI, API",
            transcriptText = "Nội dung dự phòng",
            segments = listOf(
                TranscriptSegment(0f, 12f, "Chào mọi người, hôm nay chốt tiến độ CRM."),
                TranscriptSegment(12.5f, 18f, "   "),
                TranscriptSegment(3665f, 3690f, "Anh Minh phụ trách kiểm thử API.")
            )
        )

        assertTrue(md.startsWith("# Họp chốt tiến độ CRM Q2\n"))
        assertTrue(md.contains("- **Thời gian:** "))
        assertTrue(md.contains("- **Thời lượng:** 01:02:05"))
        assertTrue(md.contains("- **Người tham dự:** Minh, Lan, Hùng"))
        assertTrue(md.contains("- **Thuật ngữ:** CRM, KPI, API"))
        assertTrue(md.contains("## Nội dung gỡ băng"))
        assertTrue(md.contains("**[00:00]** Chào mọi người, hôm nay chốt tiến độ CRM."))
        assertTrue(md.contains("**[01:01:05]** Anh Minh phụ trách kiểm thử API."))
        assertTrue("Blank segments should be skipped", !md.contains("**[00:12]**"))
        assertTrue("Fallback text should not appear when segments exist", !md.contains("Nội dung dự phòng"))
    }

    @Test
    fun fallsBackToPlainTranscriptWhenSegmentsEmpty() {
        val md = TranscriptMarkdownFormatter.format(
            title = "   ",
            createdAtMs = 1_767_000_000_000L,
            durationMs = 0L,
            participants = "",
            terms = "",
            transcriptText = "  Gỡ băng tiếng Việt đủ dấu: ă â đ ê ô ơ ư.  ",
            segments = emptyList()
        )
        assertTrue(md.startsWith("# Cuộc họp chưa đặt tên\n"))
        assertTrue(!md.contains("**Thời lượng:**"))
        assertTrue(!md.contains("**Người tham dự:**"))
        assertTrue(md.contains("Gỡ băng tiếng Việt đủ dấu: ă â đ ê ô ơ ư."))
    }

    @Test
    fun markdownAstParsesQuoteTableAndInlineCode() {
        val md = """
            > Ghi chú nhanh từ **ban lãnh đạo** về `tinyasr`.

            | Hạng mục | Trạng thái |
            | --- | --- |
            | API `v2` | **Đạt** |
            | Báo cáo KPI | Đang xử lý |
        """.trimIndent()
        val blocks = MarkdownAst.parse(md)
        assertEquals(2, blocks.size)

        val quote = blocks[0] as MdBlock.Quote
        assertTrue(quote.spans.any { it.bold && it.text == "ban lãnh đạo" })
        assertTrue(quote.spans.any { it.code && it.text == "tinyasr" })

        val table = blocks[1] as MdBlock.Table
        assertEquals(2, table.headers.size)
        assertEquals("Hạng mục", table.headers[0].joinToString("") { it.text })
        assertEquals(2, table.rows.size)
        assertTrue(table.rows[0][0].any { it.code && it.text == "v2" })
        assertTrue(table.rows[0][1].any { it.bold && it.text == "Đạt" })
    }

    @Test
    fun parseStructuredDocumentExtractsHeroMetaSectionsAndTaskDetails() {
        val md = """
            # BIÊN BẢN HỌP: Chốt CRM quý 2
            **Thời gian:** 30/12/2026 09:00 | **Thời lượng:** 42:10
            **Thành phần:** Minh, Lan

            ## 1. Mục tiêu cuộc họp
            Chốt phạm vi phát hành nội bộ.

            ## 2. Quyết định đã thống nhất
            - Giữ nguyên API `v1`.

            ## 3. Đầu việc cần làm
            - [ ] **Kiểm thử API** — Phụ trách: Minh | Hạn: Thứ Sáu | Ghi chú: chạy trên máy thật
            - [x] Gửi tài liệu KPI đơn giản

            ## 4. Rủi ro & điểm nghẽn
            > Máy 2 GB RAM cần giảm tải xử lý.
        """.trimIndent()

        val doc = parseStructuredDocument(md)
        assertEquals("BIÊN BẢN HỌP: Chốt CRM quý 2", doc.title)
        assertEquals(3, doc.meta.size)
        assertEquals("Thời gian", doc.meta[0].key)
        assertEquals("30/12/2026 09:00", doc.meta[0].value)
        assertEquals("42:10", doc.meta[1].value)
        assertEquals("Minh, Lan", doc.meta[2].value)
        assertEquals(4, doc.sections.size)
        assertEquals(SectionTone.GOAL, doc.sections[0].tone)
        assertEquals(SectionTone.DECISION, doc.sections[1].tone)
        assertEquals(SectionTone.ACTION, doc.sections[2].tone)
        assertEquals(SectionTone.RISK, doc.sections[3].tone)
        assertEquals(2, doc.taskCount)

        val structuredTask = doc.sections[2].blocks[0] as MdBlock.TaskItem
        val parsed = parseTaskDetails(structuredTask.spans)
        assertEquals("Kiểm thử API", parsed.titleSpans.joinToString("") { it.text })
        assertEquals("Minh", parsed.owner)
        assertEquals("Thứ Sáu", parsed.deadline)
        assertEquals("chạy trên máy thật", parsed.note)

        val plainTask = doc.sections[2].blocks[1] as MdBlock.TaskItem
        val plainParsed = parseTaskDetails(plainTask.spans)
        assertEquals("Gửi tài liệu KPI đơn giản", plainParsed.titleSpans.joinToString("") { it.text })
        assertNull(plainParsed.owner)
        assertNull(plainParsed.deadline)
        assertNull(plainParsed.note)
    }
}
