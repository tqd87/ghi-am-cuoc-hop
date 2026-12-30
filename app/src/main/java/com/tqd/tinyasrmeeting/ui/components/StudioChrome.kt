package com.tqd.tinyasrmeeting.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tqd.tinyasrmeeting.data.llm.GlassStyle
import com.tqd.tinyasrmeeting.ui.theme.DesignTokens
import com.tqd.tinyasrmeeting.ui.theme.SoHopTheme
import kotlin.math.abs
import kotlin.math.sin

/**
 * Full-screen atmospheric refraction silk mesh behind the viewport so Liquid Glass
 * controls visibly bend subtle cool/warm luminance instead of turning flat grey.
 */
@Composable
fun StudioBackdrop(
    modifier: Modifier = Modifier,
    isRecording: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = SoHopTheme.palette
    val glassStyle = SoHopTheme.glassStyle
    val intensity = when (glassStyle) {
        GlassStyle.LIQUID -> 1.0f
        GlassStyle.SUBTLE -> 0.55f
        GlassStyle.OFF -> 0.22f
    }
    val topOrb = if (isRecording) {
        palette.accentRecord.copy(alpha = (if (palette.isDark) 0.20f else 0.13f) * intensity)
    } else {
        palette.glowBrand.copy(alpha = palette.glowBrand.alpha * intensity)
    }
    val sideOrb = if (isRecording) {
        palette.champagne.copy(alpha = (if (palette.isDark) 0.14f else 0.08f) * intensity)
    } else {
        palette.glowSapphire.copy(alpha = palette.glowSapphire.alpha * intensity)
    }
    val warmOrb = palette.glowWarm.copy(alpha = palette.glowWarm.alpha * intensity)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvas)
            .drawBehind {
                // Top-center primary aurora orb
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(topOrb, Color.Transparent),
                        center = Offset(size.width * 0.50f, size.height * 0.03f),
                        radius = size.width * 0.96f
                    )
                )
                // Mid-left sapphire refraction orb
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(sideOrb, Color.Transparent),
                        center = Offset(size.width * 0.10f, size.height * 0.42f),
                        radius = size.width * 0.85f
                    )
                )
                // Bottom-right warm champagne counter-orb (feeds the bottom Liquid Glass dock)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(warmOrb, Color.Transparent),
                        center = Offset(size.width * 0.86f, size.height * 0.90f),
                        radius = size.width * 0.82f
                    )
                )
            },
        content = content
    )
}

/**
 * Authentic Apple Liquid Glass surface reserved STRICTLY for floating control layers:
 * toolbars, segmented lens tracks, capsule docks, search pills, and icon action buttons.
 *
 * Honours user-selected [GlassStyle] (`LIQUID` / `SUBTLE` / `OFF`) for Reduced Transparency,
 * renders inner specular sheen + diagonal chromatic rim, and applies tactile spring press
 * scale solely in the graphics layer phase (zero idle animation loops).
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(DesignTokens.RadiusPill),
    accentTint: Color? = null,
    borderWidth: Dp = DesignTokens.Hairline,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = SoHopTheme.palette
    val glassStyle = SoHopTheme.glassStyle
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressed && onClick != null && enabled) 0.968f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "glass_press_scale"
    )

    val baseTopFill: Color
    val baseBottomFill: Color
    val tintWashAlpha: Float
    val rimTopLeft: Color
    val rimBottomRight: Color
    val sheenAlpha: Float

    when (glassStyle) {
        GlassStyle.LIQUID -> {
            baseTopFill = palette.glassTop
            baseBottomFill = palette.glassBottom
            tintWashAlpha = if (palette.isDark) 0.10f else 0.06f
            rimTopLeft = accentTint?.copy(alpha = 0.65f) ?: palette.glassRimBright
            rimBottomRight = accentTint?.copy(alpha = 0.30f) ?: palette.glassRimChromatic
            sheenAlpha = 1f
        }
        GlassStyle.SUBTLE -> {
            baseTopFill = palette.surfaceTop.copy(alpha = 0.94f)
            baseBottomFill = palette.surface.copy(alpha = 0.96f)
            tintWashAlpha = if (palette.isDark) 0.07f else 0.05f
            rimTopLeft = accentTint?.copy(alpha = 0.48f) ?: palette.specularBorder
            rimBottomRight = palette.hairlineStrong
            sheenAlpha = 0.45f
        }
        GlassStyle.OFF -> {
            baseTopFill = palette.surfaceTop
            baseBottomFill = palette.surface
            tintWashAlpha = if (palette.isDark) 0.06f else 0.04f
            rimTopLeft = accentTint?.copy(alpha = 0.48f) ?: palette.hairlineStrong
            rimBottomRight = palette.hairline
            sheenAlpha = 0f
        }
    }

    val clickableMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                if (onClick != null) {
                    val s = scaleState.value
                    scaleX = s
                    scaleY = s
                }
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(baseTopFill, baseBottomFill)), shape)
            .drawBehind {
                if (accentTint != null && tintWashAlpha > 0f) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                accentTint.copy(alpha = tintWashAlpha),
                                Color.Transparent
                            )
                        )
                    )
                }
                if (sheenAlpha > 0f) {
                    // Inner concave top-edge specular crescent highlight
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                palette.glassSheen.copy(alpha = palette.glassSheen.alpha * sheenAlpha),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = size.height * 0.46f
                        )
                    )
                    // Subtle lower edge counter-caustic bounce
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                palette.glassRimChromatic.copy(alpha = palette.glassRimChromatic.alpha * 0.45f * sheenAlpha)
                            ),
                            startY = size.height * 0.65f,
                            endY = size.height
                        )
                    )
                }
            }
            .border(
                width = borderWidth,
                brush = Brush.linearGradient(
                    colors = listOf(
                        rimTopLeft,
                        palette.hairline,
                        rimBottomRight
                    )
                ),
                shape = shape
            )
            .then(clickableMod),
        content = content
    )
}

/**
 * Floating concentric Liquid Glass bottom dock with a soft ambient aura underneath.
 */
@Composable
fun LiquidGlassDock(
    modifier: Modifier = Modifier,
    glowColor: Color? = null,
    accentRim: Color? = null,
    shape: Shape = RoundedCornerShape(DesignTokens.RadiusGlassDock),
    content: @Composable BoxScope.() -> Unit
) {
    val palette = SoHopTheme.palette
    val glassStyle = SoHopTheme.glassStyle
    val resolvedGlow = glowColor ?: palette.glowBrand
    val auraAlpha = when (glassStyle) {
        GlassStyle.LIQUID -> if (palette.isDark) 0.42f else 0.24f
        GlassStyle.SUBTLE -> if (palette.isDark) 0.22f else 0.14f
        GlassStyle.OFF -> 0f
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .drawBehind {
                if (auraAlpha > 0f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(resolvedGlow.copy(alpha = auraAlpha), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.90f),
                            radius = size.width * 0.68f
                        )
                    )
                }
            }
    ) {
        LiquidGlassSurface(
            shape = shape,
            accentTint = accentRim,
            modifier = Modifier.fillMaxWidth(),
            content = content
        )
    }
}

/**
 * Circular Liquid Glass icon button maintaining a strict 48×48dp touch target.
 * Optionally renders a crisp status [badgeDotColor] (e.g. subtle emerald dot when AI is enabled).
 */
@Composable
fun LiquidGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    badgeDotColor: Color? = null
) {
    val palette = SoHopTheme.palette
    Box(
        modifier = modifier
            .size(DesignTokens.MinTouchTarget)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            shape = CircleShape,
            modifier = Modifier.size(42.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint ?: palette.ink,
                modifier = Modifier
                    .size(19.dp)
                    .align(Alignment.Center)
            )
            if (badgeDotColor != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp, end = 8.dp)
                        .size(7.dp)
                        .background(badgeDotColor, CircleShape)
                        .border(1.dp, palette.surface, CircleShape)
                )
            }
        }
    }
}

/**
 * Shared floating Liquid Glass capsule grouping related icon-only actions
 * separated by a hairline (per `liquid-glass-ui`: avoid melting separate glass buttons < 8dp apart).
 */
@Composable
fun LiquidGlassActionGroup(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(DesignTokens.RadiusPill),
        modifier = modifier.heightIn(min = DesignTokens.MinTouchTarget)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = content
        )
    }
}

@Composable
fun LiquidGlassActionGroupItem(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    enabled: Boolean = true
) {
    val palette = SoHopTheme.palette
    Box(
        modifier = modifier
            .size(DesignTokens.MinTouchTarget)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) (tint ?: palette.ink) else palette.inkTertiary,
            modifier = Modifier.size(19.dp)
        )
    }
}

/**
 * Uniform 48dp capsule button for Liquid Glass floating docks.
 * Use [luminousFillColor] ONLY for the single primary call to action on a row/screen.
 */
@Composable
fun LiquidGlassCapsuleButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    luminousFillColor: Color? = null,
    contentColor: Color? = null,
    accentTint: Color? = null,
    enabled: Boolean = true
) {
    val palette = SoHopTheme.palette
    val resolvedFg = contentColor ?: if (luminousFillColor != null) palette.onBrand else palette.ink
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressed && enabled) 0.968f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "capsule_press_scale"
    )
    val pillShape = RoundedCornerShape(DesignTokens.RadiusPill)

    if (luminousFillColor != null) {
        Box(
            modifier = modifier
                .heightIn(min = DesignTokens.MinTouchTarget)
                .widthIn(min = DesignTokens.MinTouchTarget)
                .graphicsLayer {
                    val s = scaleState.value
                    scaleX = s
                    scaleY = s
                }
                .clip(pillShape)
                .background(luminousFillColor.copy(alpha = if (enabled) 1f else 0.55f), pillShape)
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                            startY = 0f,
                            endY = size.height * 0.50f
                        )
                    )
                }
                .border(
                    width = DesignTokens.Hairline,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.34f), Color.Transparent)
                    ),
                    shape = pillShape
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick
                )
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = resolvedFg,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = resolvedFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    } else {
        LiquidGlassSurface(
            shape = pillShape,
            accentTint = accentTint,
            enabled = enabled,
            onClick = onClick,
            modifier = modifier
                .heightIn(min = DesignTokens.MinTouchTarget)
                .widthIn(min = DesignTokens.MinTouchTarget)
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = resolvedFg,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = resolvedFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Calm editorial content card framed by a refined 1dp hairline rim.
 * Used for meeting rows, transcripts, MarkdownReader, and Settings panels so long-form
 * reading stays razor sharp while floating controls shine in Liquid Glass.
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
 * Hero acoustic console card combining calm editorial SpecularCard with L-shaped viewfinder
 * corner brackets and an internal clipped radial stage glow.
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
        palette.accentRecord.copy(alpha = 0.80f)
    } else {
        palette.brand.copy(alpha = 0.56f)
    }
    val innerGlow = if (isRecording) {
        palette.accentRecord.copy(alpha = if (palette.isDark) 0.16f else 0.09f)
    } else {
        palette.brand.copy(alpha = if (palette.isDark) 0.12f else 0.07f)
    }

    SpecularCard(
        modifier = modifier,
        shape = shape,
        accentBorderColor = if (isRecording) palette.accentRecord.copy(alpha = 0.48f) else palette.specularBorder,
        innerUnderlay = {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(innerGlow, Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.36f),
                    radius = size.width * 0.68f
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
 * Symmetric 28-bar centerline capsule waveform visualizer.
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

        drawLine(
            color = palette.hairlineStrong,
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 1.dp.toPx()
        )

        for (i in 0 until barCount) {
            val norm = (i.toFloat() / (barCount - 1)) * 2f - 1f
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
                    palette.brand.copy(alpha = 0.74f)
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
 * Compact 5-bar deterministic equalizer thumbnail inside a tonal squircle.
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
 * Minimalist Liquid Glass brand emblem (5-bar acoustic crest + champagne peak dot).
 */
@Composable
fun StudioBrandEmblem(modifier: Modifier = Modifier) {
    val palette = SoHopTheme.palette
    LiquidGlassSurface(
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.size(38.dp)
    ) {
        Canvas(
            modifier = Modifier
                .size(20.dp)
                .align(Alignment.Center)
        ) {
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
 * Sleek studio input. Set [asGlassPill] = true for floating search bars (Liquid Glass control layer);
 * keep false for dense form inputs inside Settings and dialogs.
 */
@Composable
fun StudioTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    singleLine: Boolean = true,
    asGlassPill: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    val palette = SoHopTheme.palette
    val glassStyle = SoHopTheme.glassStyle
    var focused by remember { mutableStateOf(false) }
    val fieldShape = RoundedCornerShape(
        if (asGlassPill) DesignTokens.RadiusPill else DesignTokens.RadiusControl
    )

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
                val bgBrush = when {
                    !asGlassPill -> SolidColor(palette.surfaceSubtle)
                    glassStyle == GlassStyle.LIQUID -> Brush.verticalGradient(listOf(palette.glassTop, palette.glassBottom))
                    glassStyle == GlassStyle.SUBTLE -> Brush.verticalGradient(
                        listOf(palette.surfaceTop.copy(alpha = 0.94f), palette.surface.copy(alpha = 0.96f))
                    )
                    else -> Brush.verticalGradient(listOf(palette.surfaceTop, palette.surface))
                }
                val sheenAlpha = when {
                    !asGlassPill -> 0f
                    glassStyle == GlassStyle.LIQUID -> 1f
                    glassStyle == GlassStyle.SUBTLE -> 0.45f
                    else -> 0f
                }
                val borderBrush = when {
                    focused -> SolidColor(palette.brand)
                    asGlassPill && glassStyle == GlassStyle.LIQUID -> Brush.linearGradient(
                        listOf(palette.glassRimBright, palette.hairline, palette.glassRimChromatic)
                    )
                    asGlassPill && glassStyle == GlassStyle.SUBTLE -> Brush.linearGradient(
                        listOf(palette.specularBorder, palette.hairlineStrong)
                    )
                    else -> SolidColor(palette.hairlineStrong)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = DesignTokens.MinTouchTarget)
                        .clip(fieldShape)
                        .background(bgBrush, fieldShape)
                        .drawBehind {
                            if (sheenAlpha > 0f) {
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            palette.glassSheen.copy(alpha = palette.glassSheen.alpha * sheenAlpha),
                                            Color.Transparent
                                        ),
                                        startY = 0f,
                                        endY = size.height * 0.45f
                                    )
                                )
                            }
                        }
                        .border(
                            width = if (focused) 1.5.dp else DesignTokens.Hairline,
                            brush = borderBrush,
                            shape = fieldShape
                        )
                        .padding(
                            start = if (leadingIcon != null) 14.dp else 16.dp,
                            end = if (trailingIcon != null) 4.dp else 16.dp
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
 * Animated Liquid Glass sliding-lens capsule segmented control (`GlassTabs` motif).
 * Reads the animated lens offset strictly in the graphics layer phase (zero recomposition per frame).
 */
@Composable
fun StudioSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (options.isEmpty()) return
    val palette = SoHopTheme.palette
    val glassStyle = SoHopTheme.glassStyle
    val clampedIndex = selectedIndex.coerceIn(0, options.lastIndex)
    val lensPositionState = animateFloatAsState(
        targetValue = clampedIndex.toFloat(),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "glass_lens_index"
    )
    val trackPad = 4.dp
    val pillShape = RoundedCornerShape(DesignTokens.RadiusPill)

    LiquidGlassSurface(
        shape = pillShape,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(trackPad)
        ) {
            val density = LocalDensity.current
            val slotWidth = maxWidth / options.size
            val slotWidthPx = with(density) { slotWidth.toPx() }
            val lensFill = when (glassStyle) {
                GlassStyle.LIQUID -> Brush.verticalGradient(listOf(palette.glassLensTop, palette.glassLensBottom))
                GlassStyle.SUBTLE -> Brush.verticalGradient(
                    listOf(palette.surfaceTop.copy(alpha = 0.96f), palette.surface.copy(alpha = 0.98f))
                )
                GlassStyle.OFF -> Brush.verticalGradient(listOf(palette.surfaceTop, palette.surfaceSubtle))
            }
            val lensSheenAlpha = when (glassStyle) {
                GlassStyle.LIQUID -> 1f
                GlassStyle.SUBTLE -> 0.45f
                GlassStyle.OFF -> 0f
            }
            val lensBorder = when (glassStyle) {
                GlassStyle.LIQUID -> Brush.linearGradient(
                    listOf(palette.glassRimBright, palette.hairline, palette.glassRimChromatic)
                )
                GlassStyle.SUBTLE -> Brush.linearGradient(
                    listOf(palette.specularBorder, palette.hairlineStrong)
                )
                GlassStyle.OFF -> SolidColor(palette.hairlineStrong)
            }

            // Sliding translucent glass lens indicator
            Box(
                modifier = Modifier
                    .width(slotWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = lensPositionState.value * slotWidthPx
                    }
                    .clip(pillShape)
                    .background(lensFill, pillShape)
                    .drawBehind {
                        if (lensSheenAlpha > 0f) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        palette.glassSheen.copy(alpha = palette.glassSheen.alpha * lensSheenAlpha),
                                        Color.Transparent
                                    ),
                                    startY = 0f,
                                    endY = size.height * 0.52f
                                )
                            )
                        }
                    }
                    .border(DesignTokens.Hairline, lensBorder, pillShape)
            )

            Row(modifier = Modifier.fillMaxSize()) {
                options.forEachIndexed { idx, label ->
                    val selected = idx == clampedIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = DesignTokens.MinTouchTarget)
                            .widthIn(min = DesignTokens.MinTouchTarget)
                            .clip(pillShape)
                            .selectable(
                                selected = selected,
                                role = Role.Tab,
                                onClick = { onSelect(idx) }
                            )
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
    }
}

/**
 * Monospace pill telemetry chip. When clickable, preserves a strict >= 48×48dp hitbox.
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
 * Backward-compatible alias delegating top-bar circular buttons to [LiquidGlassIconButton].
 */
@Composable
fun HairlineIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null
) {
    LiquidGlassIconButton(
        icon = icon,
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = modifier,
        tint = tint
    )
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
 * Compact monospace section eyebrow used consistently across screens.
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
 * Precision numbered step header for optional setup sections.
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
 * Vertical hairline spacer helper for compact telemetry rows and glass action groups.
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
