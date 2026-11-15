package com.moamen.pos.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Typography as MaterialTypography

private fun carbonTextStyle(
    size: Int,
    lineHeight: Int,
    weight: FontWeight,
) = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = 0.sp,
)

val Typography =
    MaterialTypography(
        displayLarge = carbonTextStyle(32, 40, FontWeight.Medium),
        displayMedium = carbonTextStyle(28, 36, FontWeight.Medium),
        displaySmall = carbonTextStyle(24, 32, FontWeight.Medium),
        headlineLarge = carbonTextStyle(24, 32, FontWeight.SemiBold),
        headlineMedium = carbonTextStyle(22, 28, FontWeight.SemiBold),
        headlineSmall = carbonTextStyle(20, 26, FontWeight.SemiBold),
        titleLarge = carbonTextStyle(20, 28, FontWeight.SemiBold),
        titleMedium = carbonTextStyle(16, 24, FontWeight.Medium),
        titleSmall = carbonTextStyle(14, 20, FontWeight.Medium),
        bodyLarge = carbonTextStyle(16, 24, FontWeight.Normal),
        bodyMedium = carbonTextStyle(14, 20, FontWeight.Normal),
        bodySmall = carbonTextStyle(12, 18, FontWeight.Normal),
        labelLarge = carbonTextStyle(14, 20, FontWeight.Medium),
        labelMedium = carbonTextStyle(12, 16, FontWeight.Medium),
        labelSmall = carbonTextStyle(11, 16, FontWeight.Medium),
    )
