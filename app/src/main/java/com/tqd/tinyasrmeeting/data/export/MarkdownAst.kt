package com.tqd.tinyasrmeeting.data.export

sealed interface MdBlock {
    data class Heading(val level: Int, val spans: List<MdSpan>) : MdBlock
    data class BulletItem(val spans: List<MdSpan>) : MdBlock
    data class OrderedItem(val marker: String, val spans: List<MdSpan>) : MdBlock
    data class TaskItem(val checked: Boolean, val spans: List<MdSpan>) : MdBlock
    data class Quote(val spans: List<MdSpan>) : MdBlock
    data class Table(val headers: List<List<MdSpan>>, val rows: List<List<List<MdSpan>>>) : MdBlock
    data class Paragraph(val spans: List<MdSpan>) : MdBlock
    data object Rule : MdBlock
}

data class MdSpan(val text: String, val bold: Boolean = false, val code: Boolean = false)

/**
 * Minimal Markdown block & inline parser shared by DocxExporter and Compose reader view.
 * Supports headings (H1-H3), bullet/ordered/task lists, blockquotes, GFM tables, horizontal
 * rules, `**bold**`, and `` `code` `` spans.
 */
object MarkdownAst {
    private val headingRegex = Regex("^(#{1,3})\\s+(.*)$")
    private val taskRegex = Regex("^[-*]\\s+\\[([ xX])]\\s+(.*)$")
    private val bulletRegex = Regex("^[-*•]\\s+(.*)$")
    private val numberedRegex = Regex("^(\\d+\\.)\\s+(.*)$")
    private val quoteRegex = Regex("^>\\s?(.*)$")
    private val ruleRegex = Regex("^(-{3,}|\\*{3,})$")
    private val tableDelimRegex = Regex("^\\|?(\\s*:?-{3,}:?\\s*\\|)+\\s*:?-{3,}:?\\s*\\|?$")

    fun parse(markdown: String): List<MdBlock> {
        val blocks = mutableListOf<MdBlock>()
        val paraBuf = mutableListOf<String>()

        fun flushParagraph() {
            if (paraBuf.isNotEmpty()) {
                val joined = paraBuf.joinToString(" ").trim()
                if (joined.isNotEmpty()) {
                    blocks.add(MdBlock.Paragraph(parseInline(joined)))
                }
                paraBuf.clear()
            }
        }

        val lines = markdown.replace("\r\n", "\n").lines()
        var i = 0
        while (i < lines.size) {
            val trimmed = lines[i].trimEnd().trim()
            if (trimmed.isEmpty()) {
                flushParagraph()
                i++
                continue
            }
            if (ruleRegex.matches(trimmed)) {
                flushParagraph()
                blocks.add(MdBlock.Rule)
                i++
                continue
            }
            // GFM table detection: header line containing `|` followed by delimiter row.
            if (trimmed.contains('|') && i + 1 < lines.size && tableDelimRegex.matches(lines[i + 1].trim())) {
                flushParagraph()
                val headerCells = splitTableRow(trimmed).map { parseInline(it) }
                val dataRows = mutableListOf<List<List<MdSpan>>>()
                i += 2
                while (i < lines.size) {
                    val rowLine = lines[i].trim()
                    if (rowLine.isEmpty() || !rowLine.contains('|')) break
                    val rawCells = splitTableRow(rowLine)
                    val normalized = List(headerCells.size) { idx ->
                        parseInline(rawCells.getOrNull(idx).orEmpty())
                    }
                    dataRows.add(normalized)
                    i++
                }
                if (headerCells.isNotEmpty()) {
                    blocks.add(MdBlock.Table(headers = headerCells, rows = dataRows))
                }
                continue
            }
            val quote = quoteRegex.matchEntire(trimmed)
            if (quote != null) {
                flushParagraph()
                val quoteLines = mutableListOf(quote.groupValues[1].trim())
                i++
                while (i < lines.size) {
                    val nextQuote = quoteRegex.matchEntire(lines[i].trim()) ?: break
                    val part = nextQuote.groupValues[1].trim()
                    if (part.isNotEmpty()) quoteLines.add(part)
                    i++
                }
                blocks.add(MdBlock.Quote(parseInline(quoteLines.joinToString(" "))))
                continue
            }
            val heading = headingRegex.matchEntire(trimmed)
            if (heading != null) {
                flushParagraph()
                blocks.add(
                    MdBlock.Heading(
                        level = heading.groupValues[1].length.coerceIn(1, 3),
                        spans = parseInline(heading.groupValues[2].trim())
                    )
                )
                i++
                continue
            }
            val task = taskRegex.matchEntire(trimmed)
            if (task != null) {
                flushParagraph()
                blocks.add(
                    MdBlock.TaskItem(
                        checked = task.groupValues[1].equals("x", ignoreCase = true),
                        spans = parseInline(task.groupValues[2].trim())
                    )
                )
                i++
                continue
            }
            val bullet = bulletRegex.matchEntire(trimmed)
            if (bullet != null) {
                flushParagraph()
                blocks.add(MdBlock.BulletItem(parseInline(bullet.groupValues[1].trim())))
                i++
                continue
            }
            val numbered = numberedRegex.matchEntire(trimmed)
            if (numbered != null) {
                flushParagraph()
                blocks.add(
                    MdBlock.OrderedItem(
                        marker = numbered.groupValues[1],
                        spans = parseInline(numbered.groupValues[2].trim())
                    )
                )
                i++
                continue
            }
            paraBuf.add(trimmed)
            i++
        }
        flushParagraph()
        return blocks
    }

    private fun splitTableRow(row: String): List<String> {
        val stripped = row.trim().removePrefix("|").removeSuffix("|")
        return stripped.split('|').map { it.trim() }
    }

    fun parseInline(text: String): List<MdSpan> {
        val out = mutableListOf<MdSpan>()
        var idx = 0
        while (idx < text.length) {
            val nextBold = text.indexOf("**", idx)
            val nextCode = text.indexOf('`', idx)
            val markerIdx = when {
                nextBold >= 0 && nextCode >= 0 -> minOf(nextBold, nextCode)
                nextBold >= 0 -> nextBold
                nextCode >= 0 -> nextCode
                else -> -1
            }
            if (markerIdx < 0) {
                val tail = text.substring(idx)
                if (tail.isNotEmpty()) out.add(MdSpan(tail))
                break
            }
            if (markerIdx > idx) {
                out.add(MdSpan(text.substring(idx, markerIdx)))
            }
            if (markerIdx == nextBold) {
                val close = text.indexOf("**", markerIdx + 2)
                if (close < 0) {
                    out.add(MdSpan(text.substring(markerIdx)))
                    break
                }
                val boldText = text.substring(markerIdx + 2, close)
                if (boldText.isNotEmpty()) {
                    out.add(MdSpan(boldText, bold = true))
                }
                idx = close + 2
            } else {
                val close = text.indexOf('`', markerIdx + 1)
                if (close < 0) {
                    out.add(MdSpan(text.substring(markerIdx)))
                    break
                }
                val codeText = text.substring(markerIdx + 1, close)
                if (codeText.isNotEmpty()) {
                    out.add(MdSpan(codeText, code = true))
                }
                idx = close + 1
            }
        }
        return if (out.isEmpty()) listOf(MdSpan(text)) else out
    }
}
