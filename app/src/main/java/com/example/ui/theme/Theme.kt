package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val AmoledGamingColorScheme = darkColorScheme(
  primary = NeonGreen,
  onPrimary = OnNeonGreen,
  primaryContainer = NeonGreenContainer,
  onPrimaryContainer = OnNeonGreenContainer,
  secondary = ElectricBlue,
  onSecondary = OnElectricBlue,
  secondaryContainer = ElectricBlueContainer,
  onSecondaryContainer = OnElectricBlueContainer,
  tertiary = CyberAmber,
  onTertiary = OnCyberAmber,
  tertiaryContainer = CyberAmberContainer,
  onTertiaryContainer = CyberAmber,
  error = CyberCrimson,
  onError = OnCyberCrimson,
  errorContainer = CyberCrimsonContainer,
  onErrorContainer = CyberCrimson,
  background = AmoledBlack,
  onBackground = TextPrimaryDark,
  surface = ObsidianSurface,
  onSurface = TextPrimaryDark,
  surfaceVariant = ObsidianCardElevated,
  onSurfaceVariant = TextSecondaryDark,
  outline = ObsidianBorder,
  surfaceContainerLow = ObsidianCard,
  surfaceContainerHigh = ObsidianCardElevated,
)

private val LightGamingColorScheme = lightColorScheme(
  primary = LightPrimary,
  onPrimary = LightSurface,
  primaryContainer = NeonGreenContainer,
  onPrimaryContainer = OnNeonGreenContainer,
  secondary = LightSecondary,
  onSecondary = LightSurface,
  secondaryContainer = ElectricBlueContainer,
  onSecondaryContainer = OnElectricBlueContainer,
  tertiary = CyberAmber,
  onTertiary = OnCyberAmber,
  error = CyberCrimson,
  onError = OnCyberCrimson,
  background = LightBg,
  onBackground = TextPrimaryLight,
  surface = LightSurface,
  onSurface = TextPrimaryLight,
  surfaceVariant = LightCard,
  onSurfaceVariant = TextSecondaryLight,
  outline = LightCard,
  surfaceContainerLow = LightSurface,
  surfaceContainerHigh = LightCard,
)

val AppShapes = Shapes(
  small = RoundedCornerShape(12.dp),
  medium = RoundedCornerShape(18.dp),
  large = RoundedCornerShape(24.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun UltraGameBoosterTheme(
  amoledDark: Boolean = true,
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (amoledDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }
      amoledDark -> AmoledGamingColorScheme
      else -> LightGamingColorScheme
    }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    shapes = AppShapes,
    content = content,
  )
}
