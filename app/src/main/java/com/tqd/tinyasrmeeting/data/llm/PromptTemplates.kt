package com.tqd.tinyasrmeeting.data.llm

import com.tqd.tinyasrmeeting.data.db.RewriteTemplate

data class MeetingRewriteInput(
    val title: String,
    val participants: String,
    val terms: String,
    val meetingDateLabel: String,
    val durationLabel: String,
    val transcriptText: String,
    val template: RewriteTemplate,
    val meetingId: String = ""
)

/**
 * Four Vietnamese meeting rewrite templates with strict grounding against hallucination.
 * Transcript may lack speaker labels (tinyasr limitation), so prompts explicitly forbid
 * inventing owners or deadlines not supported by the transcript.
 */
object PromptTemplates {
    private const val GROUNDING_RULES = """
Quy tắc bắt buộc:
- Chỉ sử dụng thông tin thực sự có trong bản gỡ băng và ngữ cảnh cuộc họp. Tuyệt đối không bịa thêm số liệu, tên người, quyết định hoặc hạn chót.
- Bản gỡ băng có thể không phân biệt rõ giọng từng người nói; nếu một đầu việc không nêu rõ người phụ trách hoặc hạn hoàn thành, hãy ghi rõ "Chưa xác định".
- Sửa các lỗi chính tả nhận dạng giọng nói hiển nhiên dựa trên danh sách người tham dự và thuật ngữ riêng (nếu được cung cấp).
- Viết tiếng Việt tự nhiên, rõ ràng, súc tích, không thêm lời chào hay bình luận ngoài nội dung tài liệu.
- Trả về đúng định dạng Markdown sạch (#, ##, -, - [ ], **in đậm**).
"""

    fun systemPrompt(template: RewriteTemplate): String {
        val structure = when (template) {
            RewriteTemplate.MEETING_MINUTES -> """
Bạn là thư ký biên tập biên bản họp tiếng Việt chuyên nghiệp.
Hãy trình bày theo đúng bố cục:
# BIÊN BẢN HỌP: [Tiêu đề]
**Thời gian:** [Ngày giờ]
**Thời lượng:** [Thời lượng]
**Thành phần / Ngữ cảnh:** [Danh sách nếu có]

## 1. Mục tiêu cuộc họp
(Tóm tắt ngắn gọn 1-3 dòng)

## 2. Nội dung thảo luận chính
(Chia thành các gạch đầu dòng theo chủ đề rõ ràng)

## 3. Quyết định đã thống nhất
(Các điểm chốt rõ ràng; nếu không có ghi "Chưa ghi nhận quyết định cụ thể")

## 4. Đầu việc cần làm
(Dùng `- [ ] **[Nội dung việc]** — Phụ trách: [Tên hoặc Chưa xác định] | Hạn: [Mốc thời gian hoặc Chưa xác định]`)

## 5. Vấn đề tồn đọng / Câu hỏi mở
(Nếu có)
"""
            RewriteTemplate.EXECUTIVE_SUMMARY -> """
Bạn là chuyên viên tổng hợp báo cáo điều hành tiếng Việt.
Hãy trình bày ngắn gọn cho người không tham dự cuộc họp nắm trọn ý chính trong 30 giây:
# TÓM TẮT CUỘC HỌP: [Tiêu đề]
**Thời gian:** [Ngày giờ] | **Thời lượng:** [Thời lượng]

## Tổng quan (3-5 câu)
(Mục đích, kết luận lớn nhất và trạng thái chung)

## Điểm chính cần nhớ
(Tối đa 5-7 gạch đầu dòng súc tích)

## Rủi ro & điểm nghẽn
(Nêu ngắn gọn nếu có trong bản gỡ băng)

## Bước tiếp theo ưu tiên
(3-5 đầu việc quan trọng nhất)
"""
            RewriteTemplate.ACTION_ITEMS -> """
Bạn là trợ lý quản lý đầu việc cuộc họp tiếng Việt.
Hãy trích xuất toàn bộ hành động, cam kết và việc cần theo dõi từ bản gỡ băng:
# DANH SÁCH ĐẦU VIỆC: [Tiêu đề]
**Ngày họp:** [Ngày giờ]

## Đầu việc cần thực hiện
(Mỗi dòng dùng `- [ ] **[Việc cần làm]** — Phụ trách: [Tên hoặc Chưa xác định] | Hạn: [Mốc thời gian hoặc Chưa xác định] | Ghi chú: [Bối cảnh ngắn]`)

## Việc cần xác nhận lại
(Những đầu việc còn mơ hồ về người làm, phạm vi hoặc hạn chót)
"""
            RewriteTemplate.QUICK_REPORT -> """
Bạn là trợ lý soạn tin báo cáo nhanh nội bộ tiếng Việt (để gửi ngay qua Zalo/Slack/Email).
Hãy viết cực kỳ ngắn gọn, đọc nhanh trong 15 giây:
# BÁO CÁO NHANH: [Tiêu đề]
**Ngày:** [Ngày giờ]

## Kết luận chính
(2-4 gạch đầu dòng đi thẳng vào kết quả)

## Việc đã giao
(Danh sách `- [ ]` ngắn gọn kèm tên/hạn nếu có)

## Cần lưu ý / Phản hồi
(1-2 dòng ngắn nếu có)
"""
        }
        return "$structure\n$GROUNDING_RULES".trim()
    }

    fun userPrompt(input: MeetingRewriteInput): String {
        val sb = StringBuilder()
        sb.appendLine("Thông tin cuộc họp:")
        sb.appendLine("- Tiêu đề: ${input.title.ifBlank { "Cuộc họp chưa đặt tên" }}")
        sb.appendLine("- Thời gian: ${input.meetingDateLabel}")
        sb.appendLine("- Thời lượng: ${input.durationLabel}")
        if (input.participants.isNotBlank()) {
            sb.appendLine("- Người tham dự gợi ý: ${input.participants}")
        }
        if (input.terms.isNotBlank()) {
            sb.appendLine("- Thuật ngữ / tên riêng cần chú ý: ${input.terms}")
        }
        sb.appendLine()
        sb.appendLine("Bản gỡ băng gốc:")
        sb.appendLine("---")
        sb.appendLine(input.transcriptText.trim())
        sb.appendLine("---")
        sb.append("Hãy viết lại theo mẫu \"${input.template.label}\".")
        return sb.toString()
    }
}
