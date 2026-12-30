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
    fun lightSaasThemeMeetsWcagAaContrast() {
        val p = DesignTokens.Light
        assertContrast("Light ink on canvas", p.ink, p.canvas, 12.0)
        assertContrast("Light ink on surface", p.ink, p.surface, 12.0)
        assertContrast("Light secondary on canvas", p.inkSecondary, p.canvas, 4.5)
        assertContrast("Light secondary on surface", p.inkSecondary, p.surface, 4.5)
        assertContrast("Light onBrand on brand", p.onBrand, p.brand, 4.5)
        assertContrast("Light brandText on brandContainer", p.brandText, p.brandContainer, 4.5)
        assertContrast("Light accentText on accentContainer", p.accentText, p.accentContainer, 4.5)
        assertContrast("Light successText on successContainer", p.successText, p.successContainer, 4.5)
        assertContrast("Light warningText on warningContainer", p.warningText, p.warningContainer, 4.5)
        assertContrast("Light onAccent on accentRecord", p.onAccent, p.accentRecord, 4.5)
    }

    @Test
    fun darkSaasThemeMeetsWcagAaContrast() {
        val p = DesignTokens.Dark
        assertContrast("Dark ink on canvas", p.ink, p.canvas, 12.0)
        assertContrast("Dark ink on surface", p.ink, p.surface, 12.0)
        assertContrast("Dark secondary on canvas", p.inkSecondary, p.canvas, 4.5)
        assertContrast("Dark secondary on surface", p.inkSecondary, p.surface, 4.5)
        assertContrast("Dark onBrand on brand", p.onBrand, p.brand, 4.5)
        assertContrast("Dark brandText on brandContainer", p.brandText, p.brandContainer, 4.5)
        assertContrast("Dark accentText on accentContainer", p.accentText, p.accentContainer, 4.5)
        assertContrast("Dark successText on successContainer", p.successText, p.successContainer, 4.5)
        assertContrast("Dark warningText on warningContainer", p.warningText, p.warningContainer, 4.5)
        assertContrast("Dark onAccent on accentRecord", p.onAccent, p.accentRecord, 4.5)
    }

    @Test
    fun gridGeometryAndTouchTargetInvariantsHold() {
        assertEquals(8f, DesignTokens.Grid1.value, 0.001f)
        assertEquals(16f, DesignTokens.Grid2.value, 0.001f)
        assertEquals(24f, DesignTokens.Grid3.value, 0.001f)
        assertEquals(16f, DesignTokens.RadiusCard.value, 0.001f)
        assertEquals(12f, DesignTokens.RadiusControl.value, 0.001f)
        assertTrue(DesignTokens.MinTouchTarget.value >= 48f)
        assertEquals(0xFF4F46E5L, DesignTokens.BRAND_INDIGO_HEX)
        assertEquals(0xFFE11D48L, DesignTokens.RECORD_ROSE_HEX)
    }

    private fun assertContrast(label: String, fg: Color, bg: Color, minRatio: Double) {
        val ratio = contrastRatio(fg, bg)
        assertTrue("$label contrast %.2f < %.2f".format(ratio, minRatio), ratio >= minRatio)
    }
}
