package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val TannuDarkColorScheme =
  darkColorScheme(
    primary = GoldBright,
    onPrimary = ObsidianBg,
    primaryContainer = GoldDarkTint,
    onPrimaryContainer = GoldChampagne,
    secondary = GoldChampagne,
    onSecondary = ObsidianBg,
    secondaryContainer = ObsidianSurfaceHigh,
    onSecondaryContainer = InkLight,
    tertiary = SuccessGreenLight,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = InkLight,
    surface = ObsidianSurface,
    onSurface = InkLight,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = InkMutedDark,
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF262A32),
    error = ErrorCoral,
    onError = ObsidianBg,
    errorContainer = Color(0xFF3E1C1A),
    onErrorContainer = Color(0xFFFFB4AB),
  )

private val TannuLightColorScheme =
  lightColorScheme(
    primary = GoldPrimary,
    onPrimary = Color.White,
    primaryContainer = GoldSoftTint,
    onPrimaryContainer = GoldDeep,
    secondary = InkDark,
    onSecondary = Color.White,
    secondaryContainer = AlabasterSurfaceHigh,
    onSecondaryContainer = InkDark,
    tertiary = SuccessGreen,
    onTertiary = Color.White,
    background = AlabasterBg,
    onBackground = InkDark,
    surface = AlabasterSurface,
    onSurface = InkDark,
    surfaceVariant = AlabasterSurfaceHigh,
    onSurfaceVariant = InkMutedLight,
    outline = AlabasterOutline,
    outlineVariant = Color(0xFFE6DFD2),
    error = ErrorCrimson,
    onError = Color.White,
    errorContainer = Color(0xFFFDECEB),
    onErrorContainer = Color(0xFF7A1C16),
  )

val TannuShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun TannuConstructionTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) TannuDarkColorScheme else TannuLightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = AppTypography,
    shapes = TannuShapes,
    content = content,
  )
}
