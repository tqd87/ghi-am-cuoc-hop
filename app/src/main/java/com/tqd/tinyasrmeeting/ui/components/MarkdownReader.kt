package com.tqd.tinyasrmeeting.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tqd.tinyasrmeeting.data.export.MarkdownAst
import com.tqd.tinyasrmeeting.data.export.MdBlock
import com.tqd.tinyasrmeeting.data.export.MdSpan
import com.tqd.tinyasrmeeting.ui.theme.DesignTokens
import com.tqd.tinyasrmeeting.ui.theme.SoHopTheme

enum class SectionTone {
    GOAL,
    DECISION,
    ACTION,
    RISK,
    NEUTRAL
}

data class DocMetaEntry(val key: String, val value: String)

data class DocSection(
    val heading: MdBlock.Heading?,
    val tone: SectionTone,
    val blocks: List<MdBlock>
)

data class StructuredDoc(
    val title: String?,
    val meta: List<DocMetaEntry>,
    val sections: List<DocSection>,
    val taskCount: Int
)

data class ParsedTask(
    val titleSpans: List<MdSpan>,
    val owner: String?,
    val deadline: String?,
    val note: String?
)

private val metaSplitRegex = Regex("\\s*\\|\\s*|\\s+(?=\\*\\*[^*:]+?(?::\\*\\*|\\*\\*:))")
private val metaPairRegex = Regex("^\\s*\\*\\*([^*:]+?)(?::\\*\\*|\\*\\*:)\\s*(.+?)\\s*$")
private val taskSeparatorRegex = Regex("\\s+(?:—|–|-|\\|)\\s+(?=(?:phụ\\s*trách|hạn|ghi\\s*chú)\\s*:)", RegexOption.IGNORE_CASE)
private val taskFieldRegex = Regex("^(phụ\\s*trách|hạn|ghi\\s*chú)\\s*:\\s*(.+)$", RegexOption.IGNORE_CASE)

/**
 * Pure-Kotlin structuring pass turning AI-generated Markdown into an executive hero +
 * semantic section cards without mutating the underlying `.md` source.
 */
fun parseStructuredDocument(markdown: String): StructuredDoc {
    val rawBlocks = MarkdownAst.parse(markdown)
    if (rawBlocks.isEmpty()) {
        return StructuredDoc(title = null, meta = emptyList(), sections = emptyList(), taskCount = 0)
    }

    var idx = 0
    val title = if (rawBlocks[idx] is MdBlock.Heading && (rawBlocks[idx] as MdBlock.Heading).level == 1) {
        val h1 = rawBlocks[idx] as MdBlock.Heading
        idx++
        h1.spans.joinToString("") { it.text }.trim().ifBlank { null }
    } else {
        null
    }

    val meta = mutableListOf<DocMetaEntry>()
    while (idx < rawBlocks.size && meta.size < 6) {
        val para = rawBlocks[idx] as? MdBlock.Paragraph ?: break
        val reconstructed = para.spans.joinToString("") { s ->
            when {
                s.bold -> "**${s.text}**"
                else -> s.text
            }
        }
        val parts = reconstructed.split(metaSplitRegex).map { it.trim() }.filter { it.isNotEmpty() }
        val extracted = parts.mapNotNull { part ->
            val m = metaPairRegex.matchEntire(part) ?: return@mapNotNull null
            val cleanVal = m.groupValues[2].replace("**", "").trim()
            if (cleanVal.isEmpty()) return@mapNotNull null
            DocMetaEntry(m.groupValues[1].trim(), cleanVal)
        }
        if (extracted.isNotEmpty() && extracted.size == parts.size && meta.size + extracted.size <= 6) {
            meta.addAll(extracted)
            idx++
        } else {
            break
        }
    }

    val sections = mutableListOf<DocSection>()
    var currentHeading: MdBlock.Heading? = null
    val currentBlocks = mutableListOf<MdBlock>()
    var taskCount = 0

    fun flushSection() {
        val cleaned = currentBlocks.dropWhile { it is MdBlock.Rule }.dropLastWhile { it is MdBlock.Rule }
        if (currentHeading != null || cleaned.isNotEmpty()) {
            val headingText = currentHeading?.spans?.joinToString("") { it.text }.orEmpty()
            sections.add(
                DocSection(
                    heading = currentHeading,
                    tone = classifySectionTone(headingText),
                    blocks = cleaned
                )
            )
        }
        currentBlocks.clear()
    }

    while (idx < rawBlocks.size) {
        val block = rawBlocks[idx]
        if (block is MdBlock.Heading && block.level == 2) {
            flushSection()
            currentHeading = block
        } else {
            if (block is MdBlock.TaskItem) taskCount++
            currentBlocks.add(block)
        }
        idx++
    }
    flushSection()

    return StructuredDoc(
        title = title,
        meta = meta,
        sections = sections,
        taskCount = taskCount
    )
}

private fun classifySectionTone(heading: String): SectionTone {
    val h = heading.lowercase()
    return when {
        listOf("mục tiêu", "tổng quan", "kết luận", "tóm tắt").any { h.contains(it) } -> SectionTone.GOAL
        listOf("quyết định", "thống nhất", "chốt").any { h.contains(it) } -> SectionTone.DECISION
        listOf("đầu việc", "hành động", "việc đã giao", "bước tiếp theo", "cần thực hiện").any { h.contains(it) } -> SectionTone.ACTION
        listOf("rủi ro", "tồn đọng", "lưu ý", "câu hỏi", "cần xác nhận", "điểm nghẽn", "phản hồi").any { h.contains(it) } -> SectionTone.RISK
        else -> SectionTone.NEUTRAL
    }
}

/**
 * Separates structured action-item metadata (`Phụ trách:`, `Hạn:`, `Ghi chú:`) into pill fields
 * while preserving inline formatting on the task title.
 */
fun parseTaskDetails(spans: List<MdSpan>): ParsedTask {
    val full = spans.joinToString("") { it.text }
    val match = taskSeparatorRegex.find(full)
        ?: return ParsedTask(titleSpans = spans, owner = null, deadline = null, note = null)

    val titleCut = match.range.first
    val tail = full.substring(match.range.last + 1)
    var owner: String? = null
    var deadline: String? = null
    var note: String? = null

    for (chunk in tail.split('|').map { it.trim() }.filter { it.isNotEmpty() }) {
        val fm = taskFieldRegex.matchEntire(chunk) ?: continue
        val key = fm.groupValues[1].lowercase().replace(Regex("\\s+"), " ")
        val value = fm.groupValues[2].trim().ifBlank { null }
        when (key) {
            "phụ trách" -> owner = value
            "hạn" -> deadline = value
            "ghi chú" -> note = value
        }
    }

    if (owner == null && deadline == null && note == null) {
        return ParsedTask(titleSpans = spans, owner = null, deadline = null, note = null)
    }

    val slicedTitle = sliceSpans(spans, titleCut)
    return ParsedTask(
        titleSpans = if (slicedTitle.isNotEmpty()) slicedTitle else spans,
        owner = owner,
        deadline = deadline,
        note = note
    )
}

private fun sliceSpans(spans: List<MdSpan>, maxChars: Int): List<MdSpan> {
    if (maxChars <= 0) return emptyList()
    val out = mutableListOf<MdSpan>()
    var consumed = 0
    for (span in spans) {
        if (consumed >= maxChars) break
        val remaining = maxChars - consumed
        if (span.text.length <= remaining) {
            out.add(span)
            consumed += span.text.length
        } else {
            val part = span.text.substring(0, remaining).trimEnd()
            if (part.isNotEmpty()) out.add(span.copy(text = part))
            consumed = maxChars
        }
    }
    return out
}

/**
 * Executive visual reader for AI-generated Vietnamese Markdown documents.
 * Renders a top hero card, semantic section cards, structured action-item mini-cards,
 * callout quotes, inline code badges, and horizontally scrollable tables while keeping
 * raw Markdown completely intact for `.md`/`.docx` export.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarkdownReader(
    markdown: String,
    modifier: Modifier = Modifier,
    templateLabel: String? = null
) {
    val palette = SoHopTheme.palette
    val doc = remember(markdown) { parseStructuredDocument(markdown) }
    val namedSectionCount = remember(doc) { doc.sections.count { it.heading != null } }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (doc.title != null || doc.meta.isNotEmpty()) {
            SpecularCard(
                accentBorderColor = palette.brand.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Luminous top accent bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(palette.brand)
                    )
                    Column(
                        modifier = Modifier.padding(DesignTokens.Grid2),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val kpiSummary = buildList {
                            if (namedSectionCount > 0) add("$namedSectionCount MỤC")
                            if (doc.taskCount > 0) add("${doc.taskCount} VIỆC")
                        }.joinToString(" · ")
                        StudioSectionHeader(
                            title = (templateLabel ?: "VĂN BẢN AI").uppercase(),
                            trailing = kpiSummary.ifBlank { null }
                        )
                        if (doc.title != null) {
                            Text(
                                text = doc.title,
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.ink,
                                textAlign = TextAlign.Start,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (doc.meta.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for (entry in doc.meta) {
                                    Row(
                                        modifier = Modifier
                                            .background(palette.surfaceSubtle, RoundedCornerShape(DesignTokens.RadiusChip))
                                            .border(
                                                DesignTokens.Hairline,
                                                palette.hairlineStrong,
                                                RoundedCornerShape(DesignTokens.RadiusChip)
                                            )
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "${entry.key}:",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = palette.inkSecondary,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = entry.value,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.ink,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        for (section in doc.sections) {
            SectionCard(section = section)
        }
    }
}

@Composable
private fun SectionCard(section: DocSection) {
    val palette = SoHopTheme.palette
    val icon: ImageVector
    val iconTint: Color
    val iconBg: Color
    val rimColor: Color

    when (section.tone) {
        SectionTone.GOAL -> {
            icon = Icons.Outlined.Flag
            iconTint = palette.brandText
            iconBg = palette.brandContainer
            rimColor = palette.brand.copy(alpha = 0.35f)
        }
        SectionTone.DECISION -> {
            icon = Icons.Outlined.Verified
            iconTint = palette.successText
            iconBg = palette.successContainer
            rimColor = palette.successText.copy(alpha = 0.35f)
        }
        SectionTone.ACTION -> {
            icon = Icons.Outlined.TaskAlt
            iconTint = palette.brandText
            iconBg = palette.brandContainer
            rimColor = palette.brand.copy(alpha = 0.40f)
        }
        SectionTone.RISK -> {
            icon = Icons.Outlined.WarningAmber
            iconTint = palette.champagne
            iconBg = palette.champagneContainer
            rimColor = palette.champagne.copy(alpha = 0.40f)
        }
        SectionTone.NEUTRAL -> {
            icon = Icons.AutoMirrored.Outlined.Article
            iconTint = palette.inkSecondary
            iconBg = palette.surfaceSubtle
            rimColor = palette.specularBorder
        }
    }

    val taskItemsInSection = section.blocks.count { it is MdBlock.TaskItem }
    val itemCount = section.blocks.count {
        it is MdBlock.BulletItem || it is MdBlock.OrderedItem || it is MdBlock.TaskItem
    }
    val countLabel = when {
        taskItemsInSection > 0 && taskItemsInSection == itemCount -> "$taskItemsInSection VIỆC"
        itemCount > 0 -> "$itemCount Ý"
        else -> null
    }

    SpecularCard(
        accentBorderColor = rimColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(DesignTokens.Grid2),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            section.heading?.let { heading ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .background(iconBg, RoundedCornerShape(DesignTokens.RadiusChip))
                            .border(
                                DesignTokens.Hairline,
                                iconTint.copy(alpha = 0.25f),
                                RoundedCornerShape(DesignTokens.RadiusChip)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Text(
                        text = buildSpanText(heading.spans, defaultBold = true, codeBg = palette.surfaceSubtle, codeFg = palette.brandText),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.weight(1f)
                    )
                    if (countLabel != null) {
                        Text(
                            text = countLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = iconTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .background(iconBg, RoundedCornerShape(DesignTokens.RadiusPill))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairlineStrong)
            }

            for (block in section.blocks) {
                RenderSectionBlock(block = block, accentColor = iconTint)
            }
        }
    }
}

@Composable
private fun RenderSectionBlock(block: MdBlock, accentColor: Color) {
    val palette = SoHopTheme.palette
    when (block) {
        is MdBlock.Heading -> {
            Text(
                text = buildSpanText(block.spans, defaultBold = true, codeBg = palette.surfaceSubtle, codeFg = palette.brandText),
                style = MaterialTheme.typography.labelLarge,
                color = palette.brandText,
                textAlign = TextAlign.Start,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            )
        }
        is MdBlock.BulletItem -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 9.dp)
                        .size(6.dp)
                        .background(accentColor, CircleShape)
                )
                Text(
                    text = buildSpanText(block.spans, codeBg = palette.surfaceSubtle, codeFg = palette.brandText),
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.ink,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        is MdBlock.OrderedItem -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .background(palette.brandContainer, RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = block.marker,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.brandText,
                        maxLines = 1
                    )
                }
                Text(
                    text = buildSpanText(block.spans, codeBg = palette.surfaceSubtle, codeFg = palette.brandText),
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.ink,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        is MdBlock.TaskItem -> {
            ActionItemMiniCard(block = block)
        }
        is MdBlock.Quote -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .background(palette.champagneContainer, RoundedCornerShape(DesignTokens.RadiusControl))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(palette.champagne, RoundedCornerShape(DesignTokens.RadiusPill))
                )
                Text(
                    text = buildSpanText(
                        block.spans,
                        defaultItalic = true,
                        codeBg = palette.surface,
                        codeFg = palette.champagne
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.ink,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        is MdBlock.Table -> {
            MarkdownTableCard(table = block)
        }
        is MdBlock.Paragraph -> {
            Text(
                text = buildSpanText(block.spans, codeBg = palette.surfaceSubtle, codeFg = palette.brandText),
                style = MaterialTheme.typography.bodyLarge,
                color = palette.ink,
                textAlign = TextAlign.Start,
                modifier = Modifier.fillMaxWidth()
            )
        }
        MdBlock.Rule -> {
            HorizontalDivider(
                thickness = DesignTokens.Hairline,
                color = palette.hairlineStrong,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionItemMiniCard(block: MdBlock.TaskItem) {
    val palette = SoHopTheme.palette
    val parsed = remember(block.spans) { parseTaskDetails(block.spans) }
    val hasPills = parsed.owner != null || parsed.deadline != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surfaceSubtle, RoundedCornerShape(DesignTokens.RadiusControl))
            .border(
                DesignTokens.Hairline,
                if (block.checked) palette.successText.copy(alpha = 0.35f) else palette.hairlineStrong,
                RoundedCornerShape(DesignTokens.RadiusControl)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (block.checked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                contentDescription = if (block.checked) "Đã xong" else "Chưa xong",
                tint = if (block.checked) palette.successText else palette.brandText,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
            Text(
                text = buildSpanText(parsed.titleSpans, codeBg = palette.surface, codeFg = palette.brandText),
                style = MaterialTheme.typography.bodyLarge,
                color = palette.ink,
                textAlign = TextAlign.Start,
                modifier = Modifier.weight(1f)
            )
        }

        if (hasPills) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(start = 30.dp)
            ) {
                parsed.owner?.let { owner ->
                    val uncertain = owner.lowercase().contains("chưa xác định")
                    TaskMetaPill(
                        icon = Icons.Outlined.PersonOutline,
                        text = owner,
                        fg = if (uncertain) palette.inkSecondary else palette.brandText,
                        bg = if (uncertain) palette.surface else palette.brandContainer
                    )
                }
                parsed.deadline?.let { deadline ->
                    val uncertain = deadline.lowercase().contains("chưa xác định")
                    TaskMetaPill(
                        icon = Icons.Outlined.Event,
                        text = deadline,
                        fg = if (uncertain) palette.inkSecondary else palette.champagne,
                        bg = if (uncertain) palette.surface else palette.champagneContainer
                    )
                }
            }
        }

        parsed.note?.let { note ->
            Text(
                text = "Ghi chú: $note",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary,
                modifier = Modifier.padding(start = 30.dp)
            )
        }
    }
}

@Composable
private fun TaskMetaPill(
    icon: ImageVector,
    text: String,
    fg: Color,
    bg: Color
) {
    Row(
        modifier = Modifier
            .background(bg, RoundedCornerShape(DesignTokens.RadiusPill))
            .border(DesignTokens.Hairline, fg.copy(alpha = 0.25f), RoundedCornerShape(DesignTokens.RadiusPill))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MarkdownTableCard(table: MdBlock.Table) {
    val palette = SoHopTheme.palette
    val scroll = rememberScrollState()
    val colCount = table.headers.size.coerceAtLeast(1)
    val minColWidth = 112.dp

    val tableShape = RoundedCornerShape(DesignTokens.RadiusControl)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(tableShape)
            .background(palette.surface, tableShape)
            .border(DesignTokens.Hairline, palette.hairlineStrong, tableShape)
    ) {
        Column(modifier = Modifier.horizontalScroll(scroll)) {
            Row(
                modifier = Modifier
                    .background(palette.surfaceSubtle)
                    .padding(vertical = 8.dp, horizontal = 4.dp)
            ) {
                for (c in 0 until colCount) {
                    Text(
                        text = buildSpanText(
                            table.headers.getOrNull(c).orEmpty(),
                            defaultBold = true,
                            codeBg = palette.surface,
                            codeFg = palette.brandText
                        ),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.brandText,
                        modifier = Modifier
                            .width(minColWidth)
                            .padding(horizontal = 8.dp)
                    )
                }
            }
            HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairlineStrong)
            table.rows.forEachIndexed { rIdx, row ->
                Row(modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)) {
                    for (c in 0 until colCount) {
                        Text(
                            text = buildSpanText(
                                row.getOrNull(c).orEmpty(),
                                codeBg = palette.surfaceSubtle,
                                codeFg = palette.brandText
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.ink,
                            modifier = Modifier
                                .width(minColWidth)
                                .padding(horizontal = 8.dp)
                        )
                    }
                }
                if (rIdx < table.rows.lastIndex) {
                    HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairline)
                }
            }
        }
    }
}

private fun buildSpanText(
    spans: List<MdSpan>,
    defaultBold: Boolean = false,
    defaultItalic: Boolean = false,
    codeBg: Color = Color.Transparent,
    codeFg: Color = Color.Unspecified
): AnnotatedString {
    return buildAnnotatedString {
        for (span in spans) {
            val start = length
            append(span.text)
            if (span.bold || defaultBold) {
                addStyle(SpanStyle(fontWeight = FontWeight.SemiBold), start, length)
            }
            if (defaultItalic) {
                addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, length)
            }
            if (span.code) {
                addStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = codeBg,
                        color = codeFg
                    ),
                    start,
                    length
                )
            }
        }
    }
}
