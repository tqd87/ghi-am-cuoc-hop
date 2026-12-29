package com.tqd.tinyasrmeeting.data.export

sealed interface MdBlock {
    data class Heading(val level: Int, val spans: List<MdSpan>) : MdBlock
    data class BulletItem(val spans: List<MdSpan>) : MdBlock
    data class OrderedItem(val marker: String, val spans: List<MdSpan>) : MdBlock
    data class TaskItem(val checked: Boolean, val spans: List<MdSpan>) : MdBlock
    data class Paragraph(val spans: List<MdSpan>) : MdBlock
    data object Rule : MdBlock
}

data class MdSpan(val text: String, val bold: Boolean = false)

/**
 * Minimal Markdown block & inline-bold parser shared by DocxExporter and Compose reader view.
 */
object MarkdownAst {
    private val headingRegex = Regex("^(#{1,3})\\s+(.*)$")
    private val taskRegex = Regex("^[-*]\\s+\\[([ xX])]\\s+(.*)$")
    private val bulletRegex = Regex("^[-*•]\\s+(.*)$")
    private val numberedRegex = Regex("^(\\d+\\.)\\s+(.*)$")
    private val ruleRegex = Regex("^(-{3,}|\\*{3,})$")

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
        for (rawLine in lines) {
            val line = rawLine.trimEnd()
            val trimmed = line.trim()
            if (trimmed.isEmpty()) {
                flushParagraph()
                continue
            }
            if (ruleRegex.matches(trimmed)) {
                flushParagraph()
                blocks.add(MdBlock.Rule)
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
                continue
            }
            val bullet = bulletRegex.matchEntire(trimmed)
            if (bullet != null) {
                flushParagraph()
                blocks.add(MdBlock.BulletItem(parseInline(bullet.groupValues[1].trim())))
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
                continue
            }
            paraBuf.add(trimmed)
        }
        flushParagraph()
        return blocks
    }

    fun parseInline(text: String): List<MdSpan> {
        val out = mutableListOf<MdSpan>()
        var idx = 0
        while (idx < text.length) {
            val open = text.indexOf("**", idx)
            if (open < 0) {
                val tail = text.substring(idx)
                if (tail.isNotEmpty()) out.add(MdSpan(tail, bold = false))
                break
            }
            if (open > idx) {
                out.add(MdSpan(text.substring(idx, open), bold = false))
            }
            val close = text.indexOf("**", open + 2)
            if (close < 0) {
                out.add(MdSpan(text.substring(open), bold = false))
                break
            }
            val boldText = text.substring(open + 2, close)
            if (boldText.isNotEmpty()) {
                out.add(MdSpan(boldText, bold = true))
            }
            idx = close + 2
        }
        return if (out.isEmpty()) listOf(MdSpan(text)) else out
    }
}
