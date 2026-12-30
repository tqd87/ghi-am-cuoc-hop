package com.tqd.tinyasrmeeting.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Modern Mobile SaaS design tokens grounded in Qiaomu UI Learn
 * (`Bento Grid`, `Toggle Group`, `Badge/Chip/Pill`, `Tabs`, calm `Minimalism`,
 * referencing `Approva`, `Loomwork`, `Prism`, and `Capsule`).
 *
 * - 8dp spacing grid (12dp bento gutter, 16dp card padding)
 * - Soft rounded SaaS geometry (16dp cards, 12dp controls, pill badges)
 * - Indigo primary brand action + Rose crimson reserved for live recording
 * - Subtle stepped elevation paired with soft slate borders
 * - >= 4.5:1 WCAG AA contrast for all foreground/background pairs (verified by unit test)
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

    val RadiusCard = 16.dp
    val RadiusControl = 12.dp
    val RadiusChip = 8.dp
    val RadiusPill = 999.dp

    val ElevationCard = 1.dp
    val ElevationDock = 8.dp

    const val BRAND_INDIGO_HEX = 0xFF4F46E5L
    const val RECORD_ROSE_HEX = 0xFFE11D48L

    data class Palette(
        val canvas: Color,
        val surface: Color,
        val surfaceSubtle: Color,
        val brand: Color,
        val onBrand: Color,
        val brandContainer: Color,
        val brandText: Color,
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

    // Light Slate + Indigo SaaS Workspace
    val Light = Palette(
        canvas = Color(0xFFF6F7FB),
        surface = Color(0xFFFFFFFF),
        surfaceSubtle = Color(0xFFEEF1F7),
        brand = Color(BRAND_INDIGO_HEX),
        onBrand = Color(0xFFFFFFFF),
        brandContainer = Color(0xFFEEF2FF),
        brandText = Color(0xFF3730A3),
        ink = Color(0xFF0F172A),
        inkSecondary = Color(0xFF475569),
        hairline = Color(0xFFE2E8F0),
        accentRecord = Color(RECORD_ROSE_HEX),
        accentText = Color(0xFFBE123C),
        accentContainer = Color(0xFFFFF1F2),
        successText = Color(0xFF047857),
        successContainer = Color(0xFFECFDF5),
        warningText = Color(0xFF9A3412),
        warningContainer = Color(0xFFFFFBEB),
        onAccent = Color(0xFFFFFFFF),
        onInk = Color(0xFFFFFFFF)
    )

    // Dark Midnight Slate + Indigo SaaS Workspace
    val Dark = Palette(
        canvas = Color(0xFF0B0F19),
        surface = Color(0xFF131A2A),
        surfaceSubtle = Color(0xFF1C2538),
        brand = Color(BRAND_INDIGO_HEX),
        onBrand = Color(0xFFFFFFFF),
        brandContainer = Color(0xFF1E1B4B),
        brandText = Color(0xFFA5B4FC),
        ink = Color(0xFFF8FAFC),
        inkSecondary = Color(0xFF94A3B8),
        hairline = Color(0xFF253047),
        accentRecord = Color(RECORD_ROSE_HEX),
        accentText = Color(0xFFFDA4AF),
        accentContainer = Color(0xFF3B101D),
        successText = Color(0xFF34D399),
        successContainer = Color(0xFF0B2921),
        warningText = Color(0xFFFBBF24),
        warningContainer = Color(0xFF2D210B),
        onAccent = Color(0xFFFFFFFF),
        onInk = Color(0xFF0F172A)
    )
}
