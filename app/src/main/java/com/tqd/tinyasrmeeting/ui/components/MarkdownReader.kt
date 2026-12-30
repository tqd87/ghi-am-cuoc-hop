package com.tqd.tinyasrmeeting.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tqd.tinyasrmeeting.data.export.MarkdownAst
import com.tqd.tinyasrmeeting.data.export.MdBlock
import com.tqd.tinyasrmeeting.data.export.MdSpan
import com.tqd.tinyasrmeeting.ui.theme.DesignTokens
import com.tqd.tinyasrmeeting.ui.theme.SoHopTheme

/**
 * Editorial flush-left Vietnamese Markdown reader tuned for Obsidian / Warm Stone Studio:
 * - H1 crisp bold display heading
 * - H2 vertical 3dp brand accent bar + hairline divider
 * - Teal bullet glyphs & emerald task checkboxes
 */
@Composable
fun MarkdownReader(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val palette = SoHopTheme.palette
    val blocks = remember(markdown) { MarkdownAst.parse(markdown) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)
    ) {
        for (block in blocks) {
            when (block) {
                is MdBlock.Heading -> {
                    when (block.level) {
                        1 -> {
                            Text(
                                text = buildSpanText(block.spans, defaultBold = true),
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.ink,
                                textAlign = TextAlign.Start,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        2 -> {
                            Spacer(Modifier.height(DesignTokens.GridHalf))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(18.dp)
                                        .background(palette.brand, RoundedCornerShape(DesignTokens.RadiusPill))
                                )
                                Text(
                                    text = buildSpanText(block.spans, defaultBold = true),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.ink,
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairlineStrong)
                        }
                        else -> {
                            Text(
                                text = buildSpanText(block.spans, defaultBold = true),
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.brandText,
                                textAlign = TextAlign.Start,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                is MdBlock.BulletItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "▪",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.brandText,
                            modifier = Modifier.padding(end = DesignTokens.Grid1, top = 2.dp)
                        )
                        Text(
                            text = buildSpanText(block.spans),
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
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = block.marker,
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.inkSecondary,
                            modifier = Modifier.padding(end = DesignTokens.Grid1, top = 2.dp)
                        )
                        Text(
                            text = buildSpanText(block.spans),
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.ink,
                            textAlign = TextAlign.Start,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is MdBlock.TaskItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = if (block.checked) "☑" else "☐",
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (block.checked) palette.successText else palette.brandText,
                            modifier = Modifier.width(DesignTokens.Grid3)
                        )
                        Text(
                            text = buildSpanText(block.spans),
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.ink,
                            textAlign = TextAlign.Start,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is MdBlock.Paragraph -> {
                    Text(
                        text = buildSpanText(block.spans),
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
                        modifier = Modifier.padding(vertical = DesignTokens.Grid1)
                    )
                }
            }
        }
    }
}

private fun buildSpanText(spans: List<MdSpan>, defaultBold: Boolean = false): AnnotatedString {
    return buildAnnotatedString {
        for (span in spans) {
            val start = length
            append(span.text)
            if (span.bold || defaultBold) {
                addStyle(SpanStyle(fontWeight = FontWeight.SemiBold), start, length)
            }
        }
    }
}
