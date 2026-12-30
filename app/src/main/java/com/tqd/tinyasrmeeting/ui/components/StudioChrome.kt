package com.tqd.tinyasrmeeting.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tqd.tinyasrmeeting.ui.theme.DesignTokens
import com.tqd.tinyasrmeeting.ui.theme.SoHopTheme
import kotlin.math.abs
import kotlin.math.sin

/**
 * Full-screen atmospheric studio canvas with a soft top radial spotlight (Kestrel motif).
 */
@Composable
fun StudioBackdrop(
    modifier: Modifier = Modifier,
    isRecording: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = SoHopTheme.palette
    val spotColor = if (isRecording) {
        palette.accentRecord.copy(alpha = if (palette.isDark) 0.16f else 0.10f)
    } else {
        palette.glowBrand
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvas)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(spotColor, Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.04f),
                        radius = size.width * 0.95f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.glowWarm.copy(alpha = if (palette.isDark) 0.10f else 0.06f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.86f),
                        radius = size.width * 0.72f
                    )
                )
            },
        content = content
    )
}

/**
 * Vertical-gradient obsidian/stone card framed by a 1dp top-lit specular hairline rim.
 */
@Composable
fun SpecularCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(DesignTokens.RadiusCard),
    accentBorderColor: Color? = null,
    containerTopColor: Color? = null,
    containerBottomColor: Color? = null,
    borderWidth: Dp = DesignTokens.Hairline,
    onClick: (() -> Unit)? = null,
    innerUnderlay: (DrawScope.() -> Unit)? = null,
    innerOverlay: (DrawScope.() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = SoHopTheme.palette
    val topFill = containerTopColor ?: palette.surfaceTop
    val bottomFill = containerBottomColor ?: palette.surface
    val rimTop = accentBorderColor ?: palette.specularBorder
    val rimBottom = if (accentBorderColor != null) {
        accentBorderColor.copy(alpha = 0.25f)
    } else {
        palette.hairline
    }

    val clickableMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(topFill, bottomFill)), shape)
            .then(if (innerUnderlay != null) Modifier.drawBehind(innerUnderlay) else Modifier)
            .border(
                width = borderWidth,
                brush = Brush.verticalGradient(listOf(rimTop, rimBottom)),
                shape = shape
            )
            .then(clickableMod)
    ) {
        content()
        if (innerOverlay != null) {
            Spacer(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind(innerOverlay)
            )
        }
    }
}

/**
 * Hero acoustic console card combining SpecularCard with L-shaped viewfinder corner brackets
 * (`Vaultic` motif) and an internal clipped radial stage glow (`Kestrel` motif).
 */
@Composable
fun ViewfinderStageCard(
    modifier: Modifier = Modifier,
    isRecording: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = SoHopTheme.palette
    val shape = RoundedCornerShape(DesignTokens.RadiusCard)
    val bracketColor = if (isRecording) {
        palette.accentRecord.copy(alpha = 0.78f)
    } else {
        palette.brand.copy(alpha = 0.60f)
    }
    val innerGlow = if (isRecording) {
        palette.accentRecord.copy(alpha = if (palette.isDark) 0.16f else 0.09f)
    } else {
        palette.brand.copy(alpha = if (palette.isDark) 0.12f else 0.07f)
    }

    SpecularCard(
        modifier = modifier,
        shape = shape,
        accentBorderColor = if (isRecording) palette.accentRecord.copy(alpha = 0.45f) else palette.specularBorder,
        innerUnderlay = {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(innerGlow, Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.36f),
                    radius = size.width * 0.65f
                )
            )
        },
        innerOverlay = {
            val arm = 12.dp.toPx()
            val inset = 9.dp.toPx()
            val stroke = 1.4.dp.toPx()
            // Top-left
            drawLine(bracketColor, Offset(inset, inset), Offset(inset + arm, inset), stroke, StrokeCap.Square)
            drawLine(bracketColor, Offset(inset, inset), Offset(inset, inset + arm), stroke, StrokeCap.Square)
            // Top-right
            drawLine(bracketColor, Offset(size.width - inset - arm, inset), Offset(size.width - inset, inset), stroke, StrokeCap.Square)
            drawLine(bracketColor, Offset(size.width - inset, inset), Offset(size.width - inset, inset + arm), stroke, StrokeCap.Square)
            // Bottom-left
            drawLine(bracketColor, Offset(inset, size.height - inset), Offset(inset + arm, size.height - inset), stroke, StrokeCap.Square)
            drawLine(bracketColor, Offset(inset, size.height - inset - arm), Offset(inset, size.height - inset), stroke, StrokeCap.Square)
            // Bottom-right
            drawLine(bracketColor, Offset(size.width - inset - arm, size.height - inset), Offset(size.width - inset, size.height - inset), stroke, StrokeCap.Square)
            drawLine(bracketColor, Offset(size.width - inset, size.height - inset - arm), Offset(size.width - inset, size.height - inset), stroke, StrokeCap.Square)
        },
        content = content
    )
}

/**
 * Symmetric 28-bar centerline capsule waveform visualizer (`Windlass` + `Overdrive Audio`).
 * Only ticks an infinite phase loop while [isRecording] is true, and reads animation states
 * strictly inside the Canvas draw block to avoid per-frame recomposition.
 */
@Composable
fun AcousticWaveformCanvas(
    isRecording: Boolean,
    level: Float,
    modifier: Modifier = Modifier
) {
    val palette = SoHopTheme.palette
    val phaseState = if (isRecording) rememberWavePhaseState() else null
    val smoothLevelState = animateFloatAsState(
        targetValue = if (isRecording) level.coerceIn(0.10f, 1f) else 0f,
        animationSpec = spring(stiffness = 220f),
        label = "wave_level"
    )

    Canvas(modifier = modifier) {
        val barCount = 28
        val midY = size.height / 2f
        val step = size.width / barCount
        val barWidth = (step * 0.44f).coerceIn(2.dp.toPx(), 4.dp.toPx())
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
        val phase = phaseState?.value ?: 0.65f
        val smoothLevel = smoothLevelState.value

        // Subtle centerline axis
        drawLine(
            color = palette.hairlineStrong,
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 1.dp.toPx()
        )

        for (i in 0 until barCount) {
            val norm = (i.toFloat() / (barCount - 1)) * 2f - 1f // -1..1
            val envelope = (1f - norm * norm * 0.72f).coerceIn(0.22f, 1f)
            val ripple = abs(sin(phase + i * 0.48f))
            val harmonic = abs(sin(phase * 1.4f - i * 0.27f))

            val ratio = if (isRecording) {
                (0.18f + smoothLevel * (0.48f + 0.52f * ripple) * envelope * (0.75f + 0.25f * harmonic))
                    .coerceIn(0.10f, 0.96f)
            } else {
                (0.14f + 0.28f * envelope * (0.55f + 0.45f * ripple))
                    .coerceIn(0.08f, 0.44f)
            }

            val halfH = (size.height * 0.46f * ratio).coerceAtLeast(2.dp.toPx())
            val x = i * step + (step - barWidth) / 2f

            val color = if (isRecording) {
                when {
                    ratio > 0.74f -> palette.accentRecord
                    ratio > 0.48f -> palette.champagne
                    else -> palette.brand
                }
            } else {
                if (i in 10..17) {
                    palette.brand.copy(alpha = 0.72f)
                } else {
                    palette.inkTertiary.copy(alpha = 0.58f)
                }
            }

            drawRoundRect(
                color = color,
                topLeft = Offset(x, midY - halfH),
                size = Size(barWidth, halfH * 2f),
                cornerRadius = corner
            )
        }
    }
}

@Composable
private fun rememberWavePhaseState(): State<Float> {
    val infinite = rememberInfiniteTransition(label = "acoustic_wave")
    return infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
}

/**
 * Compact 5-bar deterministic equalizer thumbnail inside a dark squircle (`Almanac` motif).
 */
@Composable
fun MicroBarSignature(
    seed: Int,
    barColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = SoHopTheme.palette
    val heights = remember(seed) {
        val h = abs(seed)
        listOf(
            0.34f + ((h % 5) * 0.11f),
            0.52f + (((h / 3) % 5) * 0.09f),
            0.70f + (((h / 7) % 4) * 0.07f),
            0.40f + (((h / 11) % 5) * 0.10f),
            0.28f + (((h / 13) % 5) * 0.12f)
        )
    }

    Box(
        modifier = modifier
            .size(42.dp)
            .background(palette.surfaceSubtle, RoundedCornerShape(DesignTokens.RadiusControl))
            .border(DesignTokens.Hairline, palette.hairlineStrong, RoundedCornerShape(DesignTokens.RadiusControl)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(width = 22.dp, height = 20.dp)) {
            val count = heights.size
            val gap = 2.5.dp.toPx()
            val bw = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2.dp.toPx())
            val midY = size.height / 2f
            heights.forEachIndexed { idx, frac ->
                val x = idx * (bw + gap)
                val clamped = frac.coerceIn(0.24f, 0.96f)
                val half = size.height * 0.46f * clamped
                drawRoundRect(
                    color = if (idx == 2 || idx == 1) barColor else trackColor,
                    topLeft = Offset(x, midY - half),
                    size = Size(bw, half * 2f),
                    cornerRadius = CornerRadius(bw / 2f, bw / 2f)
                )
            }
        }
    }
}

/**
 * Minimalist custom studio logo emblem (5-bar acoustic crest + champagne peak dot).
 */
@Composable
fun StudioBrandEmblem(modifier: Modifier = Modifier) {
    val palette = SoHopTheme.palette
    Box(
        modifier = modifier
            .size(36.dp)
            .background(
                Brush.verticalGradient(listOf(palette.surfaceTop, palette.surfaceSubtle)),
                RoundedCornerShape(10.dp)
            )
            .border(
                DesignTokens.Hairline,
                Brush.verticalGradient(listOf(palette.specularBorder, palette.hairline)),
                RoundedCornerShape(10.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val bars = listOf(0.38f, 0.68f, 0.92f, 0.56f, 0.34f)
            val gap = 2.dp.toPx()
            val bw = (size.width - gap * 4) / 5f
            val midY = size.height / 2f + 1.dp.toPx()
            bars.forEachIndexed { i, f ->
                val h = size.height * 0.64f * f
                drawRoundRect(
                    color = if (i == 2) palette.brand else palette.ink,
                    topLeft = Offset(i * (bw + gap), midY - h / 2f),
                    size = Size(bw, h),
                    cornerRadius = CornerRadius(bw / 2f, bw / 2f)
                )
            }
            drawCircle(
                color = palette.champagne,
                radius = 1.6.dp.toPx(),
                center = Offset(size.width / 2f, 1.8.dp.toPx())
            )
        }
    }
}

/**
 * Sleek dark-glass hairline input replacing bulky stock OutlinedTextField.
 */
@Composable
fun StudioTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    singleLine: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    val palette = SoHopTheme.palette
    var focused by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (focused) palette.brandText else palette.inkSecondary
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = palette.ink,
                fontFamily = if (visualTransformation != VisualTransformation.None) FontFamily.Monospace else FontFamily.SansSerif
            ),
            cursorBrush = SolidColor(palette.brand),
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused },
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = DesignTokens.MinTouchTarget)
                        .clip(RoundedCornerShape(DesignTokens.RadiusControl))
                        .background(palette.surfaceSubtle)
                        .border(
                            width = if (focused) 1.5.dp else DesignTokens.Hairline,
                            color = if (focused) palette.brand else palette.hairlineStrong,
                            shape = RoundedCornerShape(DesignTokens.RadiusControl)
                        )
                        .padding(
                            start = if (leadingIcon != null) 10.dp else 14.dp,
                            end = if (trailingIcon != null) 4.dp else 14.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (leadingIcon != null) {
                        leadingIcon()
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                    if (trailingIcon != null) {
                        trailingIcon()
                    }
                }
            }
        )
    }
}

/**
 * Hairline-bordered segmented pill toggle (`Kestrel` / studio track).
 */
@Composable
fun StudioSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = SoHopTheme.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.surfaceSubtle, RoundedCornerShape(DesignTokens.RadiusControl))
            .border(DesignTokens.Hairline, palette.hairline, RoundedCornerShape(DesignTokens.RadiusControl))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = DesignTokens.MinTouchTarget)
                    .widthIn(min = DesignTokens.MinTouchTarget)
                    .clip(RoundedCornerShape(DesignTokens.RadiusChip))
                    .then(
                        if (selected) {
                            Modifier
                                .background(palette.surfaceTop, RoundedCornerShape(DesignTokens.RadiusChip))
                                .border(
                                    DesignTokens.Hairline,
                                    Brush.verticalGradient(listOf(palette.specularBorder, palette.hairline)),
                                    RoundedCornerShape(DesignTokens.RadiusChip)
                                )
                        } else {
                            Modifier
                        }
                    )
                    .clickable { onSelect(idx) }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) palette.brandText else palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Monospace pill telemetry chip. When clickable, preserves a strict >= 48×48dp hitbox
 * while rendering a crisp compact inner pill.
 */
@Composable
fun TelemetryChip(
    text: String,
    bgColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
    dotColor: Color? = null,
    borderColor: Color? = null,
    pulsing: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val palette = SoHopTheme.palette
    val pillContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .background(bgColor, RoundedCornerShape(DesignTokens.RadiusPill))
                .border(
                    DesignTokens.Hairline,
                    borderColor ?: palette.hairline,
                    RoundedCornerShape(DesignTokens.RadiusPill)
                )
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (dotColor != null) {
                PulsingBeacon(color = dotColor, active = pulsing, size = 6.dp)
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp
                ),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (onClick != null) {
        Box(
            modifier = modifier
                .heightIn(min = DesignTokens.MinTouchTarget)
                .widthIn(min = DesignTokens.MinTouchTarget)
                .clip(RoundedCornerShape(DesignTokens.RadiusPill))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            pillContent()
        }
    } else {
        Box(modifier = modifier) {
            pillContent()
        }
    }
}

/**
 * Circular hairline studio icon button (`Kestrel` motif) with strict 48dp touch target.
 */
@Composable
fun HairlineIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null
) {
    val palette = SoHopTheme.palette
    Box(
        modifier = modifier
            .size(DesignTokens.MinTouchTarget)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(palette.surfaceSubtle, CircleShape)
                .border(DesignTokens.Hairline, palette.hairlineStrong, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint ?: palette.ink,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

/**
 * Crisp status dot with an animated radial pulse ring ONLY while [active] is true.
 * Animated alpha is applied in the graphics layer phase to avoid per-frame recomposition.
 */
@Composable
fun PulsingBeacon(
    color: Color,
    active: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 8.dp
) {
    val haloSize = size * 2.1f
    Box(
        modifier = modifier.size(if (active) haloSize else size),
        contentAlignment = Alignment.Center
    ) {
        if (active) {
            PulsingHalo(color = color, haloSize = haloSize)
        }
        Box(
            modifier = Modifier
                .size(size)
                .background(color, CircleShape)
        )
    }
}

@Composable
private fun PulsingHalo(color: Color, haloSize: Dp) {
    val infinite = rememberInfiniteTransition(label = "beacon")
    val pulseState = infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "beacon_pulse"
    )
    Box(
        modifier = Modifier
            .size(haloSize)
            .graphicsLayer { alpha = 0.28f * pulseState.value }
            .background(color, CircleShape)
    )
}

/**
 * Compact monospace section eyebrow used consistently across Studio screens.
 */
@Composable
fun StudioSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null
) {
    val palette = SoHopTheme.palette
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (!trailing.isNullOrBlank()) Modifier.weight(1f, fill = false) else Modifier
        )
        if (!trailing.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Precision numbered step header for zero-friction setup cards.
 */
@Composable
fun StudioStepHeader(
    step: String,
    title: String,
    modifier: Modifier = Modifier
) {
    val palette = SoHopTheme.palette
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .background(palette.brandContainer, RoundedCornerShape(DesignTokens.RadiusPill))
                .border(DesignTokens.Hairline, palette.brand.copy(alpha = 0.55f), RoundedCornerShape(DesignTokens.RadiusPill)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = step,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.brandText
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Vertical hairline spacer helper for compact telemetry rows.
 */
@Composable
fun VerticalHairline(
    modifier: Modifier = Modifier,
    height: Dp = 28.dp
) {
    val palette = SoHopTheme.palette
    Spacer(
        modifier = modifier
            .width(DesignTokens.Hairline)
            .height(height)
            .background(palette.hairlineStrong)
    )
}
