package com.tqd.tinyasrmeeting.data.export

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure-Kotlin OOXML `.docx` exporter using only `java.util.zip.ZipOutputStream`.
 * Produces clean Word & Google Docs compatible documents with full UTF-8 Vietnamese diacritics,
 * headings, bold inline runs, bullet lists, and task checkboxes. Zero Apache POI dependency.
 */
object DocxExporter {

    fun exportToBytes(title: String, markdown: String): ByteArray {
        val baos = ByteArrayOutputStream()
        exportToStream(title, markdown, baos)
        return baos.toByteArray()
    }

    fun exportToStream(title: String, markdown: String, output: OutputStream) {
        val blocks = MarkdownAst.parse(markdown)
        ZipOutputStream(output).use { zip ->
            writeEntry(zip, "[Content_Types].xml", contentTypesXml())
            writeEntry(zip, "_rels/.rels", rootRelsXml())
            writeEntry(zip, "word/_rels/document.xml.rels", documentRelsXml())
            writeEntry(zip, "word/styles.xml", stylesXml())
            writeEntry(zip, "docProps/core.xml", corePropsXml(title))
            writeEntry(zip, "word/document.xml", documentXml(blocks))
        }
    }

    private fun writeEntry(zip: ZipOutputStream, path: String, xml: String) {
        val entry = ZipEntry(path)
        zip.putNextEntry(entry)
        zip.write(xml.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun escapeXml(input: String): String {
        val sb = StringBuilder(input.length + 16)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                '\t', '\n', '\r' -> sb.append(ch)
                else -> {
                    // Strip invalid XML 1.0 control chars while preserving all Unicode/Vietnamese chars.
                    if (ch.code >= 0x20) sb.append(ch)
                }
            }
        }
        return sb.toString()
    }

    private fun runXml(span: MdSpan, forceBold: Boolean = false, sizeHalfPt: Int? = null, colorHex: String? = null, italic: Boolean = false): String {
        val rPr = StringBuilder()
        if (span.code) {
            rPr.append("<w:rFonts w:ascii=\"Courier New\" w:hAnsi=\"Courier New\" w:cs=\"Courier New\"/>")
        }
        if (span.bold || forceBold) rPr.append("<w:b/>")
        if (italic) rPr.append("<w:i/>")
        if (colorHex != null) {
            rPr.append("<w:color w:val=\"").append(colorHex).append("\"/>")
        }
        if (sizeHalfPt != null) {
            rPr.append("<w:sz w:val=\"").append(sizeHalfPt).append("\"/>")
            rPr.append("<w:szCs w:val=\"").append(sizeHalfPt).append("\"/>")
        }
        val props = if (rPr.isNotEmpty()) "<w:rPr>$rPr</w:rPr>" else ""
        return "<w:r>$props<w:t xml:space=\"preserve\">${escapeXml(span.text)}</w:t></w:r>"
    }

    private fun documentXml(blocks: List<MdBlock>): String {
        val body = StringBuilder()
        for (block in blocks) {
            when (block) {
                is MdBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> "Heading1"
                        2 -> "Heading2"
                        else -> "Heading3"
                    }
                    body.append("<w:p><w:pPr><w:pStyle w:val=\"$style\"/></w:pPr>")
                    for (s in block.spans) {
                        body.append(runXml(s, forceBold = true))
                    }
                    body.append("</w:p>\n")
                }
                is MdBlock.BulletItem -> {
                    body.append(
                        "<w:p><w:pPr><w:spacing w:after=\"80\"/>" +
                            "<w:ind w:left=\"420\" w:hanging=\"220\"/></w:pPr>"
                    )
                    body.append(runXml(MdSpan("•  "), forceBold = true, colorHex = "111111"))
                    for (s in block.spans) {
                        body.append(runXml(s))
                    }
                    body.append("</w:p>\n")
                }
                is MdBlock.OrderedItem -> {
                    body.append(
                        "<w:p><w:pPr><w:spacing w:after=\"80\"/>" +
                            "<w:ind w:left=\"420\" w:hanging=\"260\"/></w:pPr>"
                    )
                    body.append(runXml(MdSpan("${block.marker}  "), forceBold = true, colorHex = "111111"))
                    for (s in block.spans) {
                        body.append(runXml(s))
                    }
                    body.append("</w:p>\n")
                }
                is MdBlock.TaskItem -> {
                    val box = if (block.checked) "☑  " else "☐  "
                    body.append(
                        "<w:p><w:pPr><w:spacing w:after=\"80\"/>" +
                            "<w:ind w:left=\"420\" w:hanging=\"260\"/></w:pPr>"
                    )
                    body.append(runXml(MdSpan(box), colorHex = "111111"))
                    for (s in block.spans) {
                        body.append(runXml(s))
                    }
                    body.append("</w:p>\n")
                }
                is MdBlock.Quote -> {
                    body.append(
                        "<w:p><w:pPr>" +
                            "<w:pBdr><w:left w:val=\"single\" w:sz=\"18\" w:space=\"10\" w:color=\"87510C\"/></w:pBdr>" +
                            "<w:spacing w:before=\"60\" w:after=\"100\" w:line=\"276\" w:lineRule=\"auto\"/>" +
                            "<w:ind w:left=\"300\"/>" +
                            "</w:pPr>"
                    )
                    for (s in block.spans) {
                        body.append(runXml(s, colorHex = "4A4640", italic = true))
                    }
                    body.append("</w:p>\n")
                }
                is MdBlock.Table -> {
                    val colCount = block.headers.size.coerceAtLeast(1)
                    val colWidth = 9638 / colCount
                    body.append(
                        "<w:tbl><w:tblPr>" +
                            "<w:tblW w:w=\"9638\" w:type=\"dxa\"/>" +
                            "<w:tblBorders>" +
                            "<w:top w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"D6D1C7\"/>" +
                            "<w:left w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"D6D1C7\"/>" +
                            "<w:bottom w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"D6D1C7\"/>" +
                            "<w:right w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"D6D1C7\"/>" +
                            "<w:insideH w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"D6D1C7\"/>" +
                            "<w:insideV w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"D6D1C7\"/>" +
                            "</w:tblBorders>" +
                            "</w:tblPr>"
                    )
                    body.append("<w:tblGrid>")
                    repeat(colCount) {
                        body.append("<w:gridCol w:w=\"$colWidth\"/>")
                    }
                    body.append("</w:tblGrid>")
                    body.append("<w:tr>")
                    for (cell in block.headers) {
                        body.append(
                            "<w:tc><w:tcPr><w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"F2EFE8\"/></w:tcPr>" +
                                "<w:p><w:pPr><w:spacing w:before=\"60\" w:after=\"60\"/></w:pPr>"
                        )
                        for (s in cell) {
                            body.append(runXml(s, forceBold = true, sizeHalfPt = 20))
                        }
                        body.append("</w:p></w:tc>")
                    }
                    body.append("</w:tr>\n")
                    for (row in block.rows) {
                        body.append("<w:tr>")
                        for (cell in row) {
                            body.append("<w:tc><w:p><w:pPr><w:spacing w:before=\"40\" w:after=\"40\"/></w:pPr>")
                            for (s in cell) {
                                body.append(runXml(s, sizeHalfPt = 20))
                            }
                            body.append("</w:p></w:tc>")
                        }
                        body.append("</w:tr>\n")
                    }
                    body.append("</w:tbl>\n<w:p><w:pPr><w:spacing w:after=\"80\"/></w:pPr></w:p>\n")
                }
                is MdBlock.Paragraph -> {
                    body.append("<w:p><w:pPr><w:spacing w:after=\"120\" w:line=\"276\" w:lineRule=\"auto\"/></w:pPr>")
                    for (s in block.spans) {
                        body.append(runXml(s))
                    }
                    body.append("</w:p>\n")
                }
                MdBlock.Rule -> {
                    body.append(
                        "<w:p><w:pPr><w:pBdr><w:bottom w:val=\"single\" w:sz=\"6\" w:space=\"4\" w:color=\"E2DFD7\"/></w:pBdr>" +
                            "<w:spacing w:before=\"80\" w:after=\"160\"/></w:pPr></w:p>\n"
                    )
                }
            }
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    $body
    <w:sectPr>
      <w:pgSz w:w="11906" w:h="16838"/>
      <w:pgMar w:top="1134" w:right="1134" w:bottom="1134" w:left="1134" w:header="708" w:footer="708" w:gutter="0"/>
    </w:sectPr>
  </w:body>
</w:document>"""
    }

    private fun contentTypesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
  <Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/>
</Types>"""

    private fun rootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/>
</Relationships>"""

    private fun documentRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private fun stylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:docDefaults>
    <w:rPrDefault>
      <w:rPr>
        <w:rFonts w:ascii="Arial" w:hAnsi="Arial" w:cs="Arial"/>
        <w:color w:val="111111"/>
        <w:sz w:val="22"/>
        <w:szCs w:val="22"/>
        <w:lang w:val="vi-VN"/>
      </w:rPr>
    </w:rPrDefault>
  </w:docDefaults>
  <w:style w:type="paragraph" w:default="1" w:styleId="Normal">
    <w:name w:val="Normal"/>
    <w:pPr><w:spacing w:after="120" w:line="276" w:lineRule="auto"/></w:pPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading1">
    <w:name w:val="heading 1"/>
    <w:basedOn w:val="Normal"/>
    <w:pPr><w:keepNext/><w:spacing w:before="120" w:after="160"/></w:pPr>
    <w:rPr><w:b/><w:color w:val="111111"/><w:sz w:val="34"/><w:szCs w:val="34"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading2">
    <w:name w:val="heading 2"/>
    <w:basedOn w:val="Normal"/>
    <w:pPr><w:keepNext/><w:spacing w:before="220" w:after="100"/><w:pBdr><w:bottom w:val="single" w:sz="4" w:space="2" w:color="E2DFD7"/></w:pBdr></w:pPr>
    <w:rPr><w:b/><w:color w:val="111111"/><w:sz w:val="26"/><w:szCs w:val="26"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading3">
    <w:name w:val="heading 3"/>
    <w:basedOn w:val="Normal"/>
    <w:pPr><w:keepNext/><w:spacing w:before="160" w:after="80"/></w:pPr>
    <w:rPr><w:b/><w:color w:val="111111"/><w:sz w:val="23"/><w:szCs w:val="23"/></w:rPr>
  </w:style>
</w:styles>"""

    private fun corePropsXml(title: String): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties"
  xmlns:dc="http://purl.org/dc/elements/1.1/">
  <dc:title>${escapeXml(title)}</dc:title>
  <dc:creator>Sổ Họp</dc:creator>
</cp:coreProperties>"""
}
