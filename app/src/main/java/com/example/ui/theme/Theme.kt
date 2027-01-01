package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class VyroxExtendedColors(
  val border: Color,
  val borderLight: Color,
  val codeSurface: Color,
  val online: Color,
  val onlineBg: Color,
  val pending: Color,
  val pendingBg: Color,
  val offline: Color,
  val offlineBg: Color,
  val future: Color,
  val futureBg: Color,
  val mutedText: Color,
)

private val LightExtendedColors = VyroxExtendedColors(
  border = VyroxBorder,
  borderLight = VyroxBorderLight,
  codeSurface = VyroxSurfaceCode,
  online = VyroxStatusOnline,
  onlineBg = VyroxStatusOnlineBg,
  pending = VyroxStatusPending,
  pendingBg = VyroxStatusPendingBg,
  offline = VyroxStatusOffline,
  offlineBg = VyroxStatusOfflineBg,
  future = VyroxStatusFuture,
  futureBg = VyroxStatusFutureBg,
  mutedText = VyroxTextMuted,
)

private val DarkExtendedColors = VyroxExtendedColors(
  border = VyroxDarkBorder,
  borderLight = Color(0xFF1F1F23),
  codeSurface = Color(0xFF16161A),
  online = Color(0xFF2DD4BF),
  onlineBg = Color(0xFF0D2624),
  pending = Color(0xFFFBBF24),
  pendingBg = Color(0xFF2A210D),
  offline = Color(0xFFF87171),
  offlineBg = Color(0xFF2A1214),
  future = Color(0xFF94A3B8),
  futureBg = Color(0xFF171E29),
  mutedText = Color(0xFF8A8A94),
)

val LocalVyroxColors = staticCompositionLocalOf { LightExtendedColors }

private val VyroxLightColorScheme = lightColorScheme(
  primary = VyroxInkBlack,
  onPrimary = VyroxPureWhite,
  primaryContainer = VyroxSurfaceSubtle,
  onPrimaryContainer = VyroxInkBlack,
  secondary = VyroxInkCharcoal,
  onSecondary = VyroxPureWhite,
  secondaryContainer = VyroxOffWhite,
  onSecondaryContainer = VyroxInkCharcoal,
  tertiary = VyroxStatusFuture,
  onTertiary = VyroxPureWhite,
  background = VyroxPureWhite,
  onBackground = VyroxInkBlack,
  surface = VyroxPureWhite,
  onSurface = VyroxInkBlack,
  surfaceVariant = VyroxSurfaceSubtle,
  onSurfaceVariant = VyroxTextSecondary,
  outline = VyroxBorder,
  outlineVariant = VyroxBorderLight,
  error = VyroxStatusOffline,
  onError = VyroxPureWhite,
  errorContainer = VyroxStatusOfflineBg,
  onErrorContainer = VyroxStatusOffline,
)

private val VyroxDarkColorScheme = darkColorScheme(
  primary = VyroxDarkTextPrimary,
  onPrimary = VyroxInkBlack,
  primaryContainer = VyroxDarkSurfaceElevated,
  onPrimaryContainer = VyroxDarkTextPrimary,
  secondary = VyroxDarkTextSecondary,
  onSecondary = VyroxInkBlack,
  secondaryContainer = VyroxDarkSurface,
  onSecondaryContainer = VyroxDarkTextPrimary,
  tertiary = Color(0xFF94A3B8),
  onTertiary = VyroxInkBlack,
  background = VyroxDarkCanvas,
  onBackground = VyroxDarkTextPrimary,
  surface = VyroxDarkCanvas,
  onSurface = VyroxDarkTextPrimary,
  surfaceVariant = VyroxDarkSurface,
  onSurfaceVariant = VyroxDarkTextSecondary,
  outline = VyroxDarkBorder,
  outlineVariant = Color(0xFF1F1F23),
  error = Color(0xFFF87171),
  onError = VyroxInkBlack,
  errorContainer = Color(0xFF2A1214),
  onErrorContainer = Color(0xFFFCA5A5),
)

val VyroxShapes = Shapes(
  extraSmall = RoundedCornerShape(6.dp),
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(20.dp),
  extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun VyroxTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) VyroxDarkColorScheme else VyroxLightColorScheme
  val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

  CompositionLocalProvider(LocalVyroxColors provides extendedColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = VyroxTypography,
      shapes = VyroxShapes,
      content = content,
    )
  }
}

object VyroxThemeTokens {
  val colors: VyroxExtendedColors
    @Composable get() = LocalVyroxColors.current
}
