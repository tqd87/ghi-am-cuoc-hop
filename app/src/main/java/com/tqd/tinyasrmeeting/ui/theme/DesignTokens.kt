package com.tqd.tinyasrmeeting.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Design tokens grounded in Qiaomu UI Learn (`swiss-style` + `minimalism`,
 * informed by Cinnabar, Basalt, and Fieldnote references).
 *
 * - Mathematical 8dp spacing grid
 * - Flush-left, ragged-right editorial Vietnamese typography
 * - Warm paper light theme + dark meeting-room theme
 * - Flat surfaces with 1dp hairline borders and zero heavy drop shadows
 * - Single Swiss Crimson accent (#E30613) reserved for recording controls
 * - >=4.5:1 WCAG AA contrast for all text/badge combinations (verified by unit test)
 */
object DesignTokens {
    // 8dp architectural spacing grid
    val GridHalf = 4.dp
    val Grid1 = 8.dp
    val Grid2 = 16.dp
    val Grid3 = 24.dp
    val Grid4 = 32.dp
    val MinTouchTarget = 48.dp
    val Hairline = 1.dp

    // Crisp Swiss geometry (circles reserved strictly for the recording disc)
    val RadiusCard = 8.dp
    val RadiusControl = 6.dp
    val RadiusChip = 4.dp

    // Iconic Swiss Red (recording control & live dot)
    const val SWISS_RED_HEX = 0xFFE30613L

    data class Palette(
        val canvas: Color,
        val surface: Color,
        val surfaceSubtle: Color,
        val ink: Color,
        val inkSecondary: Color,
        val hairline: Color,
        val accentRecord: Color,
        val accentText: Color,
        val accentContainer: Color,
        val successText: Color,
        val successContainer: Color,
        val warningText: Color,
        val warningContainer: Color,
        val onAccent: Color,
        val onInk: Color
    )

    // Light Warm Paper (Fieldnote / Swiss Editorial)
    val Light = Palette(
        canvas = Color(0xFFFAF9F6),
        surface = Color(0xFFFFFFFF),
        surfaceSubtle = Color(0xFFF2F0EB),
        ink = Color(0xFF111111),
        inkSecondary = Color(0xFF575550),
        hairline = Color(0xFFE2DFD7),
        accentRecord = Color(SWISS_RED_HEX),
        accentText = Color(0xFFB80510), // Darker crimson for guaranteed >= 5.9:1 on paper/tint
        accentContainer = Color(0xFFFCECEE),
        successText = Color(0xFF14653F),
        successContainer = Color(0xFFE8F4EE),
        warningText = Color(0xFF8C4106),
        warningContainer = Color(0xFFFBF1E4),
        onAccent = Color(0xFFFFFFFF),
        onInk = Color(0xFFFFFFFF)
    )

    // Dark Meeting Room (Basalt / Cinnabar inspired)
    val Dark = Palette(
        canvas = Color(0xFF111214),
        surface = Color(0xFF1B1C20),
        surfaceSubtle = Color(0xFF24262B),
        ink = Color(0xFFF4F4F5),
        inkSecondary = Color(0xFFA1A1AA),
        hairline = Color(0xFF2E3036),
        accentRecord = Color(SWISS_RED_HEX),
        accentText = Color(0xFFFF6B73), // Lighter crimson for >= 5.6:1 on dark card
        accentContainer = Color(0xFF331518),
        successText = Color(0xFF5FD39B),
        successContainer = Color(0xFF142A20),
        warningText = Color(0xFFFBBF58),
        warningContainer = Color(0xFF2F2312),
        onAccent = Color(0xFFFFFFFF),
        onInk = Color(0xFF111214)
    )
}
