package com.tqd.tinyasrmeeting.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Liquid Glass + Editorial Minimalism design tokens synthesized from Qiaomu UI Learn
 * (`liquid-glass`, `vibrancy`, `minimalism`, `toolbar`, `tabs`) and `liquid-glass-ui`:
 * - Glass is reserved strictly for floating control layers (top icon capsules, sliding glass
 *   lens tabs, floating concentric bottom docks, glass search pill).
 * - Content panels, meeting rows, transcripts, and Settings forms stay calm and high-contrast.
 * - Multi-orb ambient silk meshes behind the viewport give clear glass luminance to refract.
 *
 * All foreground/background pairs — including alpha-composited Liquid Glass layers over both
 * `canvas` and `surface` — are verified WCAG AA (>= 4.5:1) by DesignTokensContrastTest.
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
    val RadiusGlassDock = 28.dp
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
        val glassTop: Color,
        val glassBottom: Color,
        val glassLensTop: Color,
        val glassLensBottom: Color,
        val glassRimBright: Color,
        val glassRimChromatic: Color,
        val glassSheen: Color,
        val specularBorder: Color,
        val hairline: Color,
        val hairlineStrong: Color,
        val glowBrand: Color,
        val glowSapphire: Color,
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

    // Midnight Obsidian Glass (Dark — Default)
    val Dark = Palette(
        isDark = true,
        canvas = Color(0xFF07090D),
        surface = Color(0xFF101319),
        surfaceTop = Color(0xFF161B23),
        surfaceSubtle = Color(0xFF1A202B),
        surfaceDock = Color(0xFF121720),
        glassTop = Color(0xD81D2532),
        glassBottom = Color(0xEB10151E),
        glassLensTop = Color(0xE8242F40),
        glassLensBottom = Color(0xF218202D),
        glassRimBright = Color(0x59FFFFFF),
        glassRimChromatic = Color(0x3366F0D8),
        glassSheen = Color(0x22FFFFFF),
        specularBorder = Color(0x2BFFFFFF),
        hairline = Color(0x16FFFFFF),
        hairlineStrong = Color(0x26FFFFFF),
        glowBrand = Color(0x2938D9B9),
        glowSapphire = Color(0x224F86FF),
        glowWarm = Color(0x26E8B86D),
        brand = Color(BRAND_TEAL_DARK_HEX),
        onBrand = Color(0xFF051814),
        brandContainer = Color(0xFF0C2622),
        brandText = Color(0xFF66F0D8),
        champagne = Color(0xFFE8B86D),
        champagneContainer = Color(0xFF281F12),
        ctaPrimary = Color(0xFFF5F7FA),
        onCtaPrimary = Color(0xFF0B0E14),
        ink = Color(0xFFF5F7FA),
        inkSecondary = Color(0xFFA8B1C2),
        inkTertiary = Color(0xFF8C96A8),
        onInk = Color(0xFF07090D),
        accentRecord = Color(RECORD_CORAL_DARK_HEX),
        accentText = Color(0xFFFF9296),
        accentContainer = Color(0xFF311216),
        onAccent = Color(0xFFFFFFFF),
        successText = Color(0xFF52E5A8),
        successContainer = Color(0xFF0B271D),
        warningText = Color(0xFFF4BF72),
        warningContainer = Color(0xFF2B2010)
    )

    // Luminous Pearl Glass (Light)
    val Light = Palette(
        isDark = false,
        canvas = Color(0xFFEEF2F7),
        surface = Color(0xFFFBFCFE),
        surfaceTop = Color(0xFFFFFFFF),
        surfaceSubtle = Color(0xFFE3E9F1),
        surfaceDock = Color(0xFFF5F8FC),
        glassTop = Color(0xEBF8FBFF),
        glassBottom = Color(0xE0EAF0F8),
        glassLensTop = Color(0xFAFFFFFF),
        glassLensBottom = Color(0xF0F1F6FC),
        glassRimBright = Color(0xEBFFFFFF),
        glassRimChromatic = Color(0x330D7A6E),
        glassSheen = Color(0x7AFFFFFF),
        specularBorder = Color(0xFFFFFFFF),
        hairline = Color(0x1810151E),
        hairlineStrong = Color(0x2610151E),
        glowBrand = Color(0x220D7A6E),
        glowSapphire = Color(0x1C3B82F6),
        glowWarm = Color(0x1FD4A359),
        brand = Color(BRAND_TEAL_LIGHT_HEX),
        onBrand = Color(0xFFFFFFFF),
        brandContainer = Color(0xFFD9F0EB),
        brandText = Color(0xFF07574E),
        champagne = Color(0xFF854E09),
        champagneContainer = Color(0xFFF6EBD7),
        ctaPrimary = Color(0xFF10151E),
        onCtaPrimary = Color(0xFFFAFCFF),
        ink = Color(0xFF10151E),
        inkSecondary = Color(0xFF4C5667),
        inkTertiary = Color(0xFF5B6678),
        onInk = Color(0xFFFBFCFE),
        accentRecord = Color(RECORD_CORAL_LIGHT_HEX),
        accentText = Color(0xFFA6261B),
        accentContainer = Color(0xFFFDECE9),
        onAccent = Color(0xFFFFFFFF),
        successText = Color(0xFF09664C),
        successContainer = Color(0xFFDEF3EB),
        warningText = Color(0xFF874E0D),
        warningContainer = Color(0xFFFBF0DA)
    )
}
