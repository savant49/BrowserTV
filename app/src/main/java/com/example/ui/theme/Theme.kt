package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val BrowserTvColorScheme =
  darkColorScheme(
    primary = CinemaGold,
    onPrimary = ObsidianBg,
    primaryContainer = CarbonElevated,
    onPrimaryContainer = IvoryPrimary,
    secondary = EmeraldAccent,
    onSecondary = ObsidianBg,
    tertiary = InfoCyan,
    background = ObsidianBg,
    onBackground = IvoryPrimary,
    surface = CarbonSurface,
    onSurface = IvoryPrimary,
    surfaceVariant = CarbonElevated,
    onSurfaceVariant = SlateSecondary,
    outline = HairlineBorder,
    error = CoralError,
    onError = ObsidianBg,
    errorContainer = CoralSurface,
    onErrorContainer = IvoryPrimary,
  )

private val BrowserTvShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
  )

@Composable
fun BrowserTvTheme(content: @Composable () -> Unit) {
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
    MaterialTheme(
      colorScheme = BrowserTvColorScheme,
      typography = BrowserTvTypography,
      shapes = BrowserTvShapes,
      content = content,
    )
  }
}
