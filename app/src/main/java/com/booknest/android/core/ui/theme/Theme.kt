package com.booknest.android.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val BookNestLightColorScheme = lightColorScheme(
    primary = CharcoalDark,
    onPrimary = SurfaceWhite,
    primaryContainer = InputFill,
    onPrimaryContainer = InkPrimary,
    secondary = CoralAccent,
    onSecondary = SurfaceWhite,
    secondaryContainer = CoralSoft,
    onSecondaryContainer = CoralDarkText,
    tertiary = CoralAccent,
    onTertiary = SurfaceWhite,
    background = CanvasLight,
    onBackground = InkPrimary,
    surface = SurfaceWhite,
    onSurface = InkPrimary,
    surfaceVariant = InputFill,
    onSurfaceVariant = InkSecondary,
    outline = BorderSubtle,
    outlineVariant = DividerLight
)

@Composable
fun BookNestTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BookNestLightColorScheme,
        typography = BookNestTypography,
        content = content
    )
}
