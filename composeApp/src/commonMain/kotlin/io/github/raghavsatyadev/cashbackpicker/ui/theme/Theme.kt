package io.github.raghavsatyadev.cashbackpicker.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.material3.dynamicColorScheme
import com.materialkolor.material3.rememberDynamicColorScheme
import io.github.raghavsatyadev.appkit.components.LocalHapticsOn
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.LocalAppEnergyHue
import io.github.raghavsatyadev.appkit.motion.LocalReduceMotion
import io.github.raghavsatyadev.appkit.theme.ui.expressiveTypography
import io.github.raghavsatyadev.appkit.theme.ui.withContrastFloor
import io.github.raghavsatyadev.cashbackpicker.ui.energy.energy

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
fun brandColorScheme(dark: Boolean): ColorScheme =
  dynamicColorScheme(
      seedColor = Seed,
      isDark = dark,
      secondary = SecondarySeed,
      tertiary = RewardGold,
      style = PaletteStyle.TonalSpot,
      specVersion = ColorSpec.SpecVersion.SPEC_2025,
    )
    .harmonizeSurfaces(dark = dark)
    .withContrastFloor()

@Composable
fun CashbackTheme(
  dark: Boolean = true,
  animationsEnabled: Boolean = true,
  wallpaperColours: Boolean = false,
  hapticsOn: Boolean = true,
  content: @Composable () -> Unit,
) {
  val wallpaper = if (wallpaperColours) wallpaperColorScheme(dark) else null
  val rawBrand =
    rememberDynamicColorScheme(
      seedColor = Seed,
      isDark = dark,
      secondary = SecondarySeed,
      tertiary = RewardGold,
      style = PaletteStyle.TonalSpot,
      specVersion = ColorSpec.SpecVersion.SPEC_2025,
    )
  val brand = rawBrand.harmonizeSurfaces(dark = dark)
  // Pages and glass panels stay pure black/white obsidian/frost even when wallpaper colours are on;
  // rewards always stay gold.
  val scheme =
    wallpaper?.copy(
      tertiary = brand.tertiary,
      onTertiary = brand.onTertiary,
      tertiaryContainer = brand.tertiaryContainer,
      onTertiaryContainer = brand.onTertiaryContainer,
      secondaryContainer = brand.secondaryContainer,
      onSecondaryContainer = brand.onSecondaryContainer,
      background = brand.background,
      onBackground = brand.onBackground,
      surface = brand.surface,
      onSurface = brand.onSurface,
      surfaceVariant = brand.surfaceVariant,
      onSurfaceVariant = brand.onSurfaceVariant,
      outline = brand.outline,
      outlineVariant = brand.outlineVariant,
      surfaceDim = brand.surfaceDim,
      surfaceBright = brand.surfaceBright,
      surfaceContainerLowest = brand.surfaceContainerLowest,
      surfaceContainerLow = brand.surfaceContainerLow,
      surfaceContainer = brand.surfaceContainer,
      surfaceContainerHigh = brand.surfaceContainerHigh,
      surfaceContainerHighest = brand.surfaceContainerHighest,
    )?.withContrastFloor() ?: brand.withContrastFloor()
  val typography = expressiveTypography(darkTheme = dark)
  CompositionLocalProvider(
    LocalAppEnergyHue provides EnergyHue.Emerald,
    LocalContentColor provides scheme.onBackground,
    LocalAnimationsEnabled provides animationsEnabled,
    // AppKit components (shelf pager, flying tokens) follow the same switch.
    LocalReduceMotion provides !animationsEnabled,
    LocalHapticsOn provides hapticsOn,
  ) {
    MaterialExpressiveTheme(
      colorScheme = scheme,
      motionScheme = EnergyMotion,
      shapes = AppShapes,
      typography = typography,
      content = content,
    )
  }
}

/**
 * Pins the brand roles to the logo's card green and coin gold on a pure black or pure white page.
 * Panels stay quiet and nearly colourless: colour is energy, and it is spent on the few things
 * that act or pay (see `ui/energy`).
 */
private fun ColorScheme.harmonizeSurfaces(dark: Boolean): ColorScheme =
  if (dark) {
    copy(
      primary = Color(0xFF4FE09A),
      onPrimary = Color(0xFF00210F),
      primaryContainer = Color(0xFF07341F),
      onPrimaryContainer = Color(0xFFB4F7D0),
      inversePrimary = Color(0xFF00713A),
      surfaceTint = Color(0xFF4FE09A),
      surfaceVariant = Color(0xFF1D2422),
      secondary = Color(0xFF9CCFEA),
      onSecondary = Color(0xFF04202D),
      secondaryContainer = Color(0xFF16262B),
      onSecondaryContainer = Color(0xFFD2ECF6),
      tertiary = Color(0xFFFFD04A),
      onTertiary = Color(0xFF2E1F00),
      tertiaryContainer = Color(0xFF33270A),
      onTertiaryContainer = Color(0xFFFFE9B0),
      error = Color(0xFFFF8A94),
      onError = Color(0xFF3A0008),
      errorContainer = Color(0xFF3D0E16),
      onErrorContainer = Color(0xFFFFD9DD),
      background = Color(0xFF000000),
      onBackground = Color(0xFFF4F9F6),
      surface = Color(0xFF000000),
      onSurface = Color(0xFFF4F9F6),
      onSurfaceVariant = Color(0xFFB0BFB8),
      outline = Color(0xFF7C8B84),
      outlineVariant = Color(0xFF29322E),
      surfaceDim = Color(0xFF000000),
      surfaceContainerLowest = Color(0xFF060908),
      surfaceContainerLow = Color(0xFF0C1110),
      surfaceContainer = Color(0xFF111716),
      surfaceContainerHigh = Color(0xFF171F1D),
      surfaceContainerHighest = Color(0xFF212A27),
      surfaceBright = Color(0xFF2B3532),
    )
  } else {
    copy(
      primary = Color(0xFF00713A),
      onPrimary = Color(0xFFFFFFFF),
      primaryContainer = Color(0xFFC4F6D8),
      onPrimaryContainer = Color(0xFF00290F),
      inversePrimary = Color(0xFF4FE09A),
      surfaceTint = Color(0xFF00713A),
      surfaceVariant = Color(0xFFE4ECE8),
      secondary = Color(0xFF2F6479),
      onSecondary = Color(0xFFFFFFFF),
      secondaryContainer = Color(0xFFE0F1F6),
      onSecondaryContainer = Color(0xFF062A36),
      tertiary = Color(0xFF8A5A00),
      onTertiary = Color(0xFFFFFFFF),
      tertiaryContainer = Color(0xFFFFEFC7),
      onTertiaryContainer = Color(0xFF382500),
      error = Color(0xFFB3261E),
      onError = Color(0xFFFFFFFF),
      errorContainer = Color(0xFFFFE3E6),
      onErrorContainer = Color(0xFF5E0A16),
      background = Color(0xFFFFFFFF),
      onBackground = Color(0xFF0D1A14),
      surface = Color(0xFFFFFFFF),
      onSurface = Color(0xFF0D1A14),
      onSurfaceVariant = Color(0xFF47564F),
      outline = Color(0xFF6C7B74),
      outlineVariant = Color(0xFFD5DFDA),
      surfaceBright = Color(0xFFFFFFFF),
      surfaceContainerLowest = Color(0xFFFFFFFF),
      surfaceContainerLow = Color(0xFFF5F9F7),
      surfaceContainer = Color(0xFFF0F5F3),
      surfaceContainerHigh = Color(0xFFE9F0ED),
      surfaceContainerHighest = Color(0xFFDFE8E4),
      surfaceDim = Color(0xFFD5DFDA),
    )
  }

/** Shorthand for the theme's colour roles. */
val colors
  @Composable get() = MaterialTheme.colorScheme
