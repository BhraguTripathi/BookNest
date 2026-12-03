package com.booknest.android.core.ui.theme

import androidx.compose.ui.graphics.Color

// Core BookNest palette (aligned with BookNest editorial coral + charcoal aesthetic)
val SurfaceWhite = Color(0xFFFFFFFF)
val CanvasLight = Color(0xFFF7F8FA)
val CharcoalDark = Color(0xFF1B1B1B)
val CharcoalElevated = Color(0xFF252528)
val CharcoalPressed = Color(0xFF2F2F33)
val CoralAccent = Color(0xFFF26B4E)
val CoralSoft = Color(0xFFFDEEEB)
val CoralDarkText = Color(0xFFB54128)
val InputFill = Color(0xFFF3F4F6)
val BorderSubtle = Color(0xFFE5E7EB)
val DividerLight = Color(0xFFECEEF2)

val InkPrimary = Color(0xFF181818)
val InkSecondary = Color(0xFF6B7280)
val InkMuted = Color(0xFF9CA3AF)

// Reader Theme Palettes
data class ReaderPalette(
    val background: Color,
    val page: Color,
    val ink: Color,
    val dim: Color,
    val edge: Color,
    val isDark: Boolean
)

enum class ReaderTone(val label: String) {
    WHITE("White"),
    PAPER("Paper"),
    NIGHT("Night");

    fun palette(): ReaderPalette = when (this) {
        WHITE -> ReaderPalette(
            background = Color(0xFFECEEF2),
            page = Color(0xFFFFFFFF),
            ink = Color(0xFF1D1F24),
            dim = Color(0xFF8A8F99),
            edge = Color(0xFFDBDDE3),
            isDark = false
        )
        PAPER -> ReaderPalette(
            background = Color(0xFFE7DEC9),
            page = Color(0xFFFAF5E8),
            ink = Color(0xFF2B241C),
            dim = Color(0xFF8D8272),
            edge = Color(0xFFD9CEB8),
            isDark = false
        )
        NIGHT -> ReaderPalette(
            background = Color(0xFF0E0F13),
            page = Color(0xFF1A1B20),
            ink = Color(0xFFD9D5CC),
            dim = Color(0xFF727684),
            edge = Color(0xFF2B2E36),
            isDark = true
        )
    }
}

enum class HighlightColor(
    val key: String,
    val label: String,
    val lightFill: Color,
    val darkFill: Color,
    val swatch: Color
) {
    CORAL("coral", "Coral", Color(0x55F26B4E), Color(0x88D95A3E), Color(0xFFF26B4E)),
    YELLOW("yellow", "Yellow", Color(0x88FFE45C), Color(0x88A88B1F), Color(0xFFFFD84D)),
    GREEN("green", "Sage", Color(0x5535C48D), Color(0x882F7A4C), Color(0xFF35C48D)),
    BLUE("blue", "Sky", Color(0x5560A5FA), Color(0x882F5F8F), Color(0xFF60A5FA));

    fun fillFor(isDark: Boolean): Color = if (isDark) darkFill else lightFill

    companion object {
        fun fromKey(key: String?): HighlightColor =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: YELLOW
    }
}
