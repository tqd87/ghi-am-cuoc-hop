package com.tqd.tinyasrmeeting.data.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

class DocxExporterTest {

    private val sampleMarkdown = """
        # BIÊN BẢN HỌP: Chốt tiến độ CRM quý 2
        **Thời gian:** 29/12/2026 14:00 | **Thành phần:** Minh, Lan & Hùng

        ## 1. Nội dung chính
        - Hoàn thành kiểm thử API trước thứ Sáu (tỷ lệ lỗi < 1%).
        - Đánh giá lại KPI doanh số cho từng khu vực.

        ## 2. Đầu việc cần làm
        1. Chốt danh sách API cần kiểm thử.
        - [ ] **Minh:** Kiểm thử toàn bộ endpoint CRM & báo cáo.
        - [x] **Lan:** Gửi bảng tổng hợp KPI quý 1.

        ---
        Ghi chú: Đã rà soát kỹ "đặc thù" tiếng Việt có đủ dấu: ă, â, đ, ê, ô, ơ, ư.
    """.trimIndent()

    @Test
    fun exportsValidOoxmlZipWithWellFormedXmlAndVietnameseText() {
        val bytes = DocxExporter.exportToBytes("Biên bản họp CRM Q2", sampleMarkdown)
        assertTrue(bytes.size > 500)

        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = zis.readBytes()
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val required = listOf(
            "[Content_Types].xml",
            "_rels/.rels",
            "word/_rels/document.xml.rels",
            "word/styles.xml",
            "docProps/core.xml",
            "word/document.xml"
        )
        for (path in required) {
            assertTrue("Missing OOXML entry: $path", entries.containsKey(path))
            val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            val doc = factory.newDocumentBuilder().parse(ByteArrayInputStream(entries[path]!!))
            assertTrue("Invalid XML root in $path", doc.documentElement != null)
        }

        val docXml = String(entries["word/document.xml"]!!, Charsets.UTF_8)
        assertTrue(docXml.contains("BIÊN BẢN HỌP: Chốt tiến độ CRM quý 2"))
        assertTrue(docXml.contains("Heading1"))
        assertTrue(docXml.contains("Heading2"))
        assertTrue(docXml.contains("☐"))
        assertTrue(docXml.contains("☑"))
        assertTrue(docXml.contains("ă, â, đ, ê, ô, ơ, ư"))
        assertTrue("Ordered list should keep marker", docXml.contains("1.  "))
        assertTrue("Ordered list must not gain bullet prefix", !docXml.contains("•  </w:t></w:r><w:r><w:t xml:space=\"preserve\">1."))
        assertTrue("XML entities must be escaped", docXml.contains("&lt; 1%"))
        assertTrue("Ampersand must be escaped", docXml.contains("&amp;"))

        // Also write a copy if soffice integration check path is requested via env.
        val outPath = System.getenv("SOHOP_TEST_DOCX_OUT")
        if (!outPath.isNullOrBlank()) {
            File(outPath).writeBytes(bytes)
        }
    }

    @Test
    fun exportsQuotesTablesAndInlineCodeAsValidOoxml() {
        val richMd = """
            # BÁO CÁO KỸ THUẬT
            > Kiểm tra **độ trễ < 2s** với `tinyasr`.

            | Mục tiêu | Kết quả & Ghi chú |
            | --- | --- |
            | `vi.tzf` | Đạt chuẩn (< 1% & "ổn định") |
            |  |  |
        """.trimIndent()
        val bytes = DocxExporter.exportToBytes("Báo cáo kỹ thuật", richMd)
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = zis.readBytes()
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val doc = factory.newDocumentBuilder().parse(ByteArrayInputStream(entries["word/document.xml"]!!))
        assertTrue(doc.documentElement != null)
        val stylesDoc = factory.newDocumentBuilder().parse(ByteArrayInputStream(entries["word/styles.xml"]!!))
        assertTrue(stylesDoc.documentElement != null)

        val xml = String(entries["word/document.xml"]!!, Charsets.UTF_8)
        assertTrue(xml.contains("87510C"))
        assertTrue(xml.contains("Courier New"))
        assertTrue(xml.contains("<w:tbl>"))
        assertTrue(xml.contains("<w:tblGrid><w:gridCol w:w=\"4819\"/><w:gridCol w:w=\"4819\"/></w:tblGrid>"))
        assertTrue(xml.contains("<w:tc>"))
        assertTrue(xml.contains("độ trễ &lt; 2s"))
        assertTrue(xml.contains("Kết quả &amp; Ghi chú"))
        assertTrue(xml.contains("(&lt; 1% &amp; &quot;ổn định&quot;)"))
        assertTrue(xml.contains("Đạt chuẩn"))
        assertTrue(
            "Quote must emit <w:spacing> before <w:ind>",
            xml.indexOf("<w:spacing w:before=\"60\"") < xml.indexOf("<w:ind w:left=\"300\"/>")
        )
        assertTrue(
            "runXml must emit <w:color> before <w:sz>",
            xml.indexOf("<w:color w:val=\"4A4640\"/>") < xml.indexOf("<w:sz w:val=\"20\"/>")
        )
        val stylesXml = String(entries["word/styles.xml"]!!, Charsets.UTF_8)
        assertTrue(
            "styles.xml must emit <w:color> before <w:sz>",
            stylesXml.indexOf("<w:color w:val=\"111111\"/>") < stylesXml.indexOf("<w:sz w:val=\"22\"/>")
        )
    }

    @Test
    fun safeFileBaseNameStripsVietnameseDiacritics() {
        assertEquals(
            "hop-chot-tien-do-crm-q2-bien-ban-hop",
            DocumentShareHelper.safeFileBaseName("Họp chốt tiến độ CRM Q2", "bien-ban-hop")
        )
        assertEquals(
            "cuoc-hop-tom-tat",
            DocumentShareHelper.safeFileBaseName("   ", "tom-tat")
        )
    }
}
