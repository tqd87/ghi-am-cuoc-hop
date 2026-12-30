package com.tqd.tinyasrmeeting.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Obsidian Acoustic Studio design tokens synthesized from the top 5 Qiaomu UI Learn
 * references quantitatively filtered by `gemini-decisions`:
 * - Kestrel — Voice (7.48/9): deep obsidian stage, specular hairline dock, warm under-glow, ivory CTA
 * - Overdrive Audio (7.20/9): precision segmented level meters & restrained monospace telemetry
 * - Windlass Studio (7.04/9): symmetric centerline pill-dot waveform & coral REC pulse
 * - Vaultic (6.93/9): L-shaped viewfinder corner brackets, signal teal badges, warm stone light mode
 * - Almanac (6.84/9): carbon-obsidian layered surfaces, warm-ivory hairlines, micro-bar signatures
 *
 * All foreground/background pairs are verified WCAG AA (>= 4.5:1) by DesignTokensContrastTest.
 */
object DesignTokens {
    val GridHalf = 4.dp
    val Grid1 = 8.dp
    val Grid1_5 = 12.dp
    val Grid2 = 16.dp
    val Grid3 = 24.dp
    val Grid4 = 32.dp
    val MinTouchTarget = 48.dp
    val Hairline = 1.dp

    val RadiusCard = 18.dp
    val RadiusControl = 12.dp
    val RadiusChip = 8.dp
    val RadiusDock = 24.dp
    val RadiusPill = 999.dp

    const val BRAND_TEAL_DARK_HEX = 0xFF38D9B9L
    const val BRAND_TEAL_LIGHT_HEX = 0xFF0D7A6EL
    const val RECORD_CORAL_DARK_HEX = 0xFFD4363CL
    const val RECORD_CORAL_LIGHT_HEX = 0xFFC83E32L

    data class Palette(
        val isDark: Boolean,
        val canvas: Color,
        val surface: Color,
        val surfaceTop: Color,
        val surfaceSubtle: Color,
        val surfaceDock: Color,
        val specularBorder: Color,
        val hairline: Color,
        val hairlineStrong: Color,
        val glowBrand: Color,
        val glowWarm: Color,
        val brand: Color,
        val onBrand: Color,
        val brandContainer: Color,
        val brandText: Color,
        val champagne: Color,
        val champagneContainer: Color,
        val ctaPrimary: Color,
        val onCtaPrimary: Color,
        val ink: Color,
        val inkSecondary: Color,
        val inkTertiary: Color,
        val onInk: Color,
        val accentRecord: Color,
        val accentText: Color,
        val accentContainer: Color,
        val onAccent: Color,
        val successText: Color,
        val successContainer: Color,
        val warningText: Color,
        val warningContainer: Color
    )

    // Obsidian Acoustic Studio (Dark — Default)
    val Dark = Palette(
        isDark = true,
        canvas = Color(0xFF0B0A0C),
        surface = Color(0xFF141316),
        surfaceTop = Color(0xFF1A181D),
        surfaceSubtle = Color(0xFF1D1B21),
        surfaceDock = Color(0xFF18161C),
        specularBorder = Color(0x24F4F1EC),
        hairline = Color(0x14F4F1EC),
        hairlineStrong = Color(0x24F4F1EC),
        glowBrand = Color(0x2638D9B9),
        glowWarm = Color(0x2EE4AD62),
        brand = Color(BRAND_TEAL_DARK_HEX),
        onBrand = Color(0xFF071A16),
        brandContainer = Color(0xFF0F2924),
        brandText = Color(0xFF5EEAD4),
        champagne = Color(0xFFE4AD62),
        champagneContainer = Color(0xFF292014),
        ctaPrimary = Color(0xFFF4F1EC),
        onCtaPrimary = Color(0xFF111013),
        ink = Color(0xFFF4F1EC),
        inkSecondary = Color(0xFFA6A09B),
        inkTertiary = Color(0xFF7D7772),
        onInk = Color(0xFF0B0A0C),
        accentRecord = Color(RECORD_CORAL_DARK_HEX),
        accentText = Color(0xFFFF8A8E),
        accentContainer = Color(0xFF331215),
        onAccent = Color(0xFFFFFFFF),
        successText = Color(0xFF4ADE9B),
        successContainer = Color(0xFF0D281D),
        warningText = Color(0xFFF2B866),
        warningContainer = Color(0xFF2B1F0F)
    )

    // Warm Stone Studio (Light — Vaultic + Windlass)
    val Light = Palette(
        isDark = false,
        canvas = Color(0xFFF2EFE8),
        surface = Color(0xFFFCFBF8),
        surfaceTop = Color(0xFFFFFFFF),
        surfaceSubtle = Color(0xFFE8E3D8),
        surfaceDock = Color(0xFFFAF8F4),
        specularBorder = Color(0xFFFFFFFF),
        hairline = Color(0x1A161513),
        hairlineStrong = Color(0x29161513),
        glowBrand = Color(0x1A0D7A6E),
        glowWarm = Color(0x1F87510C),
        brand = Color(BRAND_TEAL_LIGHT_HEX),
        onBrand = Color(0xFFFFFFFF),
        brandContainer = Color(0xFFDFF1EC),
        brandText = Color(0xFF095C53),
        champagne = Color(0xFF87510C),
        champagneContainer = Color(0xFFF6ECD9),
        ctaPrimary = Color(0xFF161513),
        onCtaPrimary = Color(0xFFFCFBF8),
        ink = Color(0xFF161513),
        inkSecondary = Color(0xFF57524A),
        inkTertiary = Color(0xFF787168),
        onInk = Color(0xFFFCFBF8),
        accentRecord = Color(RECORD_CORAL_LIGHT_HEX),
        accentText = Color(0xFFA8291E),
        accentContainer = Color(0xFFFDECE9),
        onAccent = Color(0xFFFFFFFF),
        successText = Color(0xFF0B6B51),
        successContainer = Color(0xFFE1F4EC),
        warningText = Color(0xFF8C5311),
        warningContainer = Color(0xFFFBF0DC)
    )
}
