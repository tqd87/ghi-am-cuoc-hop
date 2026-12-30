package com.tqd.tinyasrmeeting.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class DesignTokensContrastTest {

    private fun linearize(c: Float): Double {
        val v = c.toDouble()
        return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }

    private fun relativeLuminance(color: Color): Double {
        return 0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)
    }

    private fun contrastRatio(fg: Color, bg: Color): Double {
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(bg)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    @Test
    fun darkObsidianStudioMeetsWcagAaContrast() {
        val p = DesignTokens.Dark
        assertContrast("Dark ink on canvas", p.ink, p.canvas, 12.0)
        assertContrast("Dark ink on surface", p.ink, p.surface, 12.0)
        assertContrast("Dark ink on surfaceTop", p.ink, p.surfaceTop, 12.0)
        assertContrast("Dark ink on surfaceSubtle", p.ink, p.surfaceSubtle, 10.0)
        assertContrast("Dark secondary on canvas", p.inkSecondary, p.canvas, 4.5)
        assertContrast("Dark secondary on surface", p.inkSecondary, p.surface, 4.5)
        assertContrast("Dark secondary on surfaceTop", p.inkSecondary, p.surfaceTop, 4.5)
        assertContrast("Dark secondary on surfaceSubtle", p.inkSecondary, p.surfaceSubtle, 4.5)
        assertContrast("Dark tertiary on canvas", p.inkTertiary, p.canvas, 4.5)
        assertContrast("Dark tertiary on surface", p.inkTertiary, p.surface, 4.5)
        assertContrast("Dark tertiary on surfaceTop", p.inkTertiary, p.surfaceTop, 4.5)
        assertContrast("Dark tertiary on surfaceSubtle", p.inkTertiary, p.surfaceSubtle, 4.5)
        assertContrast("Dark onBrand on brand", p.onBrand, p.brand, 4.5)
        assertContrast("Dark brandText on brandContainer", p.brandText, p.brandContainer, 4.5)
        assertContrast("Dark brandText on surface", p.brandText, p.surface, 4.5)
        assertContrast("Dark champagne on champagneContainer", p.champagne, p.champagneContainer, 4.5)
        assertContrast("Dark onCtaPrimary on ctaPrimary", p.onCtaPrimary, p.ctaPrimary, 10.0)
        assertContrast("Dark accentText on accentContainer", p.accentText, p.accentContainer, 4.5)
        assertContrast("Dark onAccent on accentRecord", p.onAccent, p.accentRecord, 4.5)
        assertContrast("Dark successText on successContainer", p.successText, p.successContainer, 4.5)
        assertContrast("Dark warningText on warningContainer", p.warningText, p.warningContainer, 4.5)
    }

    @Test
    fun lightWarmStoneStudioMeetsWcagAaContrast() {
        val p = DesignTokens.Light
        assertContrast("Light ink on canvas", p.ink, p.canvas, 12.0)
        assertContrast("Light ink on surface", p.ink, p.surface, 12.0)
        assertContrast("Light ink on surfaceTop", p.ink, p.surfaceTop, 12.0)
        assertContrast("Light ink on surfaceSubtle", p.ink, p.surfaceSubtle, 10.0)
        assertContrast("Light secondary on canvas", p.inkSecondary, p.canvas, 4.5)
        assertContrast("Light secondary on surface", p.inkSecondary, p.surface, 4.5)
        assertContrast("Light secondary on surfaceTop", p.inkSecondary, p.surfaceTop, 4.5)
        assertContrast("Light secondary on surfaceSubtle", p.inkSecondary, p.surfaceSubtle, 4.5)
        assertContrast("Light tertiary on canvas", p.inkTertiary, p.canvas, 4.5)
        assertContrast("Light tertiary on surface", p.inkTertiary, p.surface, 4.5)
        assertContrast("Light tertiary on surfaceTop", p.inkTertiary, p.surfaceTop, 4.5)
        assertContrast("Light tertiary on surfaceSubtle", p.inkTertiary, p.surfaceSubtle, 4.5)
        assertContrast("Light onBrand on brand", p.onBrand, p.brand, 4.5)
        assertContrast("Light brandText on brandContainer", p.brandText, p.brandContainer, 4.5)
        assertContrast("Light brandText on surface", p.brandText, p.surface, 4.5)
        assertContrast("Light champagne on champagneContainer", p.champagne, p.champagneContainer, 4.5)
        assertContrast("Light onCtaPrimary on ctaPrimary", p.onCtaPrimary, p.ctaPrimary, 10.0)
        assertContrast("Light accentText on accentContainer", p.accentText, p.accentContainer, 4.5)
        assertContrast("Light onAccent on accentRecord", p.onAccent, p.accentRecord, 4.5)
        assertContrast("Light successText on successContainer", p.successText, p.successContainer, 4.5)
        assertContrast("Light warningText on warningContainer", p.warningText, p.warningContainer, 4.5)
    }

    @Test
    fun gridGeometryAndTouchTargetInvariantsHold() {
        assertEquals(8f, DesignTokens.Grid1.value, 0.001f)
        assertEquals(16f, DesignTokens.Grid2.value, 0.001f)
        assertEquals(24f, DesignTokens.Grid3.value, 0.001f)
        assertEquals(18f, DesignTokens.RadiusCard.value, 0.001f)
        assertEquals(12f, DesignTokens.RadiusControl.value, 0.001f)
        assertEquals(24f, DesignTokens.RadiusDock.value, 0.001f)
        assertEquals(28f, DesignTokens.RadiusGlassDock.value, 0.001f)
        assertTrue(DesignTokens.MinTouchTarget.value >= 48f)
        assertEquals(0xFF38D9B9L, DesignTokens.BRAND_TEAL_DARK_HEX)
        assertEquals(0xFF0D7A6EL, DesignTokens.BRAND_TEAL_LIGHT_HEX)
        assertEquals(0xFFD4363CL, DesignTokens.RECORD_CORAL_DARK_HEX)
        assertEquals(0xFFC83E32L, DesignTokens.RECORD_CORAL_LIGHT_HEX)
    }

    @Test
    fun liquidGlassSurfacesCompositeToWcagAaContrast() {
        listOf("Dark" to DesignTokens.Dark, "Light" to DesignTokens.Light).forEach { (name, p) ->
            val backdrops = listOf("canvas" to p.canvas, "surface" to p.surface)
            val layers = listOf(
                "glassTop" to p.glassTop,
                "glassBottom" to p.glassBottom,
                "glassLensTop" to p.glassLensTop,
                "glassLensBottom" to p.glassLensBottom
            )
            for ((bgName, bg) in backdrops) {
                for ((layerName, fgLayer) in layers) {
                    val composited = compositeOver(fgLayer, bg)
                    assertContrast("$name ink on $layerName/$bgName", p.ink, composited, 10.0)
                    assertContrast("$name secondary on $layerName/$bgName", p.inkSecondary, composited, 4.5)
                    assertContrast("$name tertiary on $layerName/$bgName", p.inkTertiary, composited, 4.5)
                    assertContrast("$name brandText on $layerName/$bgName", p.brandText, composited, 4.5)
                    val washAlpha = if (p.isDark) 0.10f else 0.06f
                    val tinted = compositeOver(p.accentRecord.copy(alpha = washAlpha), composited)
                    assertContrast("$name ink on tinted $layerName/$bgName", p.ink, tinted, 10.0)
                    assertContrast("$name secondary on tinted $layerName/$bgName", p.inkSecondary, tinted, 4.5)
                }
            }
            val offWashAlpha = if (p.isDark) 0.06f else 0.04f
            val offTintedTop = compositeOver(p.accentRecord.copy(alpha = offWashAlpha), p.surfaceTop)
            val offTintedBottom = compositeOver(p.accentRecord.copy(alpha = offWashAlpha), p.surface)
            assertContrast("$name ink on OFF tinted surfaceTop", p.ink, offTintedTop, 10.0)
            assertContrast("$name secondary on OFF tinted surfaceTop", p.inkSecondary, offTintedTop, 4.5)
            assertContrast("$name ink on OFF tinted surface", p.ink, offTintedBottom, 10.0)
            assertContrast("$name secondary on OFF tinted surface", p.inkSecondary, offTintedBottom, 4.5)
        }
    }

    private fun compositeOver(fg: Color, bg: Color): Color {
        val a = fg.alpha
        return Color(
            red = fg.red * a + bg.red * (1f - a),
            green = fg.green * a + bg.green * (1f - a),
            blue = fg.blue * a + bg.blue * (1f - a),
            alpha = 1f
        )
    }

    private fun assertContrast(label: String, fg: Color, bg: Color, minRatio: Double) {
        val ratio = contrastRatio(fg, bg)
        assertTrue("$label contrast %.2f < %.2f".format(ratio, minRatio), ratio >= minRatio)
    }
}
