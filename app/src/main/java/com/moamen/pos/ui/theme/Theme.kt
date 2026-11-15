package com.moamen.pos.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// ==========================================
// IBM Carbon Design System - Color Schemes
// ==========================================

private val CarbonDarkColorScheme =
    darkColorScheme(
        primary = CarbonBlue50,
        onPrimary = CarbonGray100,
        primaryContainer = CarbonBlue80,
        onPrimaryContainer = CarbonBlue10,
        secondary = CarbonCyan40,
        onSecondary = CarbonGray100,
        secondaryContainer = CarbonBlue90,
        tertiary = CarbonGreen40,
        onTertiary = CarbonGray100,
        background = BackgroundDark,
        onBackground = TextPrimaryDark,
        surface = SurfaceDark,
        onSurface = TextPrimaryDark,
        surfaceVariant = SurfaceVariantDark,
        onSurfaceVariant = TextSecondaryDark,
        outline = CarbonGray60,
        outlineVariant = CardBorderDark,
        error = CarbonRed50,
        onError = CarbonGray100,
        errorContainer = CarbonRed80,
        onErrorContainer = ErrorContainerRose,
    )

private val CarbonLightColorScheme =
    lightColorScheme(
        primary = CarbonBlue60,
        onPrimary = Color.White,
        primaryContainer = CarbonBlue10,
        onPrimaryContainer = CarbonBlue80,
        secondary = CarbonCyan50,
        onSecondary = CarbonGray100,
        secondaryContainer = CarbonBlue20,
        tertiary = CarbonGreen60,
        onTertiary = Color.White,
        background = BackgroundLight,
        onBackground = TextPrimary,
        surface = SurfaceLight,
        onSurface = TextPrimary,
        surfaceVariant = SurfaceVariantLight,
        onSurfaceVariant = TextSecondary,
        outline = CarbonGray50,
        outlineVariant = CardBorder,
        error = CarbonRed60,
        onError = Color.White,
        errorContainer = ErrorContainerRose,
        onErrorContainer = CarbonRed90,
    )

private val CarbonShapes =
    Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(8.dp),
        large = RoundedCornerShape(12.dp),
        extraLarge = RoundedCornerShape(16.dp),
    )

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) CarbonDarkColorScheme else CarbonLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = CarbonShapes,
        content = content,
    )
}
