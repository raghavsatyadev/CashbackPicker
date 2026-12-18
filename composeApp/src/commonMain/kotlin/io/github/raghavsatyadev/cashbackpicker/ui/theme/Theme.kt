package io.github.raghavsatyadev.cashbackpicker.ui.theme

import io.github.raghavsatyadev.appkit.components.LocalHapticsOn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.material3.dynamicColorScheme
import com.materialkolor.material3.rememberDynamicColorScheme
import io.github.raghavsatyadev.appkit.theme.ui.expressiveTypography
import io.github.raghavsatyadev.appkit.theme.ui.withContrastFloor

/** Card green, from the CashbackPicker logo. */
private val Seed = Color(0xFF005D31)

/** A quiet sage, so secondary controls never compete with the card green. */
private val SecondarySeed = Color(0xFF4F644F)

/** Marigold, kept for rewards so earned money always reads the same. */
private val RewardGold = Color(0xFFE0A100)

private val AppShapes =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
  )

/** The brand scheme outside composition: the widget's colours below Android 12. */
fun brandColorScheme(dark: Boolean, amoled: Boolean = false): ColorScheme =
  dynamicColorScheme(
      seedColor = Seed,
      isDark = dark,
      isAmoled = amoled,
      secondary = SecondarySeed,
      tertiary = RewardGold,
      style = PaletteStyle.TonalSpot,
      specVersion = ColorSpec.SpecVersion.SPEC_2025,
    )
    .harmonizeSurfaces(dark = dark, amoled = amoled)
    .withContrastFloor()

@Composable
fun CashbackTheme(
  dark: Boolean = true,
  animationsEnabled: Boolean = true,
  wallpaperColours: Boolean = false,
  hapticsOn: Boolean = true,
  amoled: Boolean = false,
  content: @Composable () -> Unit,
) {
  val wallpaper = if (wallpaperColours) wallpaperColorScheme(dark) else null
  val rawBrand =
    rememberDynamicColorScheme(
      seedColor = Seed,
      isDark = dark,
      isAmoled = amoled,
      secondary = SecondarySeed,
      tertiary = RewardGold,
      style = PaletteStyle.TonalSpot,
      specVersion = ColorSpec.SpecVersion.SPEC_2025,
    )
  val brand = rawBrand.harmonizeSurfaces(dark = dark, amoled = amoled)
  // Rewards keep the marigold even on wallpaper colours, so earned money always reads the same.
  val scheme =
    wallpaper?.copy(
      tertiary = brand.tertiary,
      onTertiary = brand.onTertiary,
      tertiaryContainer = brand.tertiaryContainer,
      onTertiaryContainer = brand.onTertiaryContainer,
    )?.withContrastFloor() ?: brand.withContrastFloor()
  val typography = expressiveTypography(darkTheme = dark)
  CompositionLocalProvider(
    LocalAnimationsEnabled provides animationsEnabled,
    LocalHapticsOn provides hapticsOn,
  ) {
    MaterialExpressiveTheme(
      colorScheme = scheme,
      motionScheme = MotionScheme.expressive(),
      shapes = AppShapes,
      typography = typography,
      content = content,
    )
  }
}

/**
 * Pins the brand roles to the logo's card green and coin gold, with tinted surfaces that step evenly.
 * Pure black is used only when [amoled] is on.
 */
private fun ColorScheme.harmonizeSurfaces(dark: Boolean, amoled: Boolean): ColorScheme =
  if (dark) {
    copy(
      primary = Color(0xFF79DA98),
      onPrimary = Color(0xFF002F16),
      primaryContainer = Color(0xFF004D28),
      onPrimaryContainer = Color(0xFFB4F4C3),
      inversePrimary = Color(0xFF005D31),
      surfaceTint = Color(0xFF79DA98),
      surfaceVariant = Color(0xFF303C34),
      secondary = Color(0xFFB6CDB3),
      onSecondary = Color(0xFF192C1B),
      secondaryContainer = Color(0xFF334734),
      onSecondaryContainer = Color(0xFFD4ECD1),
      tertiary = Color(0xFFFFBB1A),
      onTertiary = Color(0xFF362500),
      tertiaryContainer = Color(0xFF583D00),
      onTertiaryContainer = Color(0xFFFFE1B1),
      background = if (amoled) Color(0xFF000000) else Color(0xFF0F1611),
      onBackground = Color(0xFFE3E6E1),
      surface = if (amoled) Color(0xFF000000) else Color(0xFF0F1611),
      onSurface = Color(0xFFE3E6E1),
      onSurfaceVariant = Color(0xFFBBC3BB),
      outline = Color(0xFF858E86),
      outlineVariant = Color(0xFF3C473F),
      surfaceDim = if (amoled) Color(0xFF000000) else Color(0xFF0C140F),
      surfaceContainerLowest = if (amoled) Color(0xFF000000) else Color(0xFF0A0F0C),
      surfaceContainerLow = Color(0xFF151C17),
      surfaceContainer = Color(0xFF19221B),
      surfaceContainerHigh = Color(0xFF202A23),
      surfaceContainerHighest = Color(0xFF29332B),
      surfaceBright = Color(0xFF313C34),
    )
  } else {
    copy(
      primary = Color(0xFF005D31),
      onPrimary = Color(0xFFFFFFFF),
      primaryContainer = Color(0xFFB1F1C1),
      onPrimaryContainer = Color(0xFF002A13),
      inversePrimary = Color(0xFF79DA98),
      surfaceTint = Color(0xFF005D31),
      surfaceVariant = Color(0xFFE9E6D4),
      secondary = Color(0xFF4F644F),
      onSecondary = Color(0xFFFFFFFF),
      secondaryContainer = Color(0xFFD1E9CE),
      onSecondaryContainer = Color(0xFF152817),
      tertiary = Color(0xFF7C5800),
      onTertiary = Color(0xFFFFFFFF),
      tertiaryContainer = Color(0xFFFFDEA7),
      onTertiaryContainer = Color(0xFF312100),
      background = Color(0xFFFDF9F0),
      onBackground = Color(0xFF1E1E16),
      surface = Color(0xFFFDF9F0),
      onSurface = Color(0xFF1E1E16),
      onSurfaceVariant = Color(0xFF48473A),
      outline = Color(0xFF797869),
      outlineVariant = Color(0xFFCAC7B6),
      surfaceBright = Color(0xFFFDF9F0),
      surfaceContainerLowest = Color(0xFFFFFFFF),
      surfaceContainerLow = Color(0xFFF7F3EA),
      surfaceContainer = Color(0xFFF1EEE3),
      surfaceContainerHigh = Color(0xFFECE8DC),
      surfaceContainerHighest = Color(0xFFE6E2D6),
      surfaceDim = Color(0xFFDDDACE),
    )
  }

/** Shorthand for the theme's colour roles. */
val colors
  @Composable get() = MaterialTheme.colorScheme
