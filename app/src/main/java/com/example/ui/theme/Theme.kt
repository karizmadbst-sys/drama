package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DramaMaghrebDarkColorScheme = darkColorScheme(
  primary = RoyalGold,
  onPrimary = ObsidianBlack,
  primaryContainer = GoldContainer,
  onPrimaryContainer = ChampagneGold,
  secondary = BurgundyPrimary,
  onSecondary = IvoryText,
  secondaryContainer = BurgundyContainer,
  onSecondaryContainer = IvoryText,
  tertiary = BurgundyCrimson,
  onTertiary = IvoryText,
  background = ObsidianBlack,
  onBackground = IvoryText,
  surface = VelvetSurface,
  onSurface = IvoryText,
  surfaceVariant = VelvetSurfaceHigh,
  onSurfaceVariant = WarmMutedText,
  surfaceContainerLowest = ObsidianBlack,
  surfaceContainerLow = VelvetSurfaceLow,
  surfaceContainer = VelvetSurface,
  surfaceContainerHigh = VelvetSurfaceHigh,
  surfaceContainerHighest = VelvetSurfaceHighest,
  outline = SubtleOutline,
  outlineVariant = SubtleOutlineVariant,
  error = RoseError,
  onError = ObsidianBlack,
)

private val DramaMaghrebShapes = Shapes(
  extraSmall = RoundedCornerShape(6.dp),
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(20.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun DramaMaghrebTheme(
  isRtl: Boolean = false,
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = DramaMaghrebDarkColorScheme,
    typography = dramaMaghrebTypography(isRtl = isRtl),
    shapes = DramaMaghrebShapes,
    content = content,
  )
}
