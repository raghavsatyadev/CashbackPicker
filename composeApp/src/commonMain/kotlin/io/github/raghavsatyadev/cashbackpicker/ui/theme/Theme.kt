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

/**
 * "Charcoal Dust": a near-black seed (hue 280). The Expressive style keeps its indigo-periwinkle
 * hue, distinct from every UPI app's brand colour.
 */
private val Seed = Color(0xFF1B1B1F)

/**
 * Explicit warm slate-violet secondary seed so `PaletteStyle.Expressive` never auto-rotates 120°
 * into muddy swamp-olive (`#262F13`) next to indigo-periwinkle.
 */
private val SecondarySeed = Color(0xFF5E5B7D)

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
      style = PaletteStyle.Expressive,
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
      style = PaletteStyle.Expressive,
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
 * Tames MaterialKolor `PaletteStyle.Expressive` pitfalls:
 * - Clamps light canvas to calm warm ivory (`#FAF9F6`) with soft charcoal ink (`#1A1B22`).
 * - Steps dark dusk surfaces smoothly (`#13141D`, lowest `#0E0F17` instead of `#000000` pits unless
 *   [amoled] is enabled) and softens dark foreground ink to `#E6E5EE` / `#B8B6C8` to eliminate pure
 *   `#FFFFFF` small-text halation while keeping >6:1–14:1 contrast across every container step.
 * - Guarantees non-olive slate-violet secondary containers and high-contrast marigold reward ink.
 */
private fun ColorScheme.harmonizeSurfaces(dark: Boolean, amoled: Boolean): ColorScheme =
  if (dark) {
    copy(
      secondary = Color(0xFFCAC4E8),
      onSecondary = Color(0xFF312E4B),
      secondaryContainer = Color(0xFF3B3857),
      onSecondaryContainer = Color(0xFFE6E1FF),
      tertiary = Color(0xFFFFCA4B),
      onTertiary = Color(0xFF3F2A00),
      tertiaryContainer = Color(0xFF4F3800),
      onTertiaryContainer = Color(0xFFFFE094),
      background = if (amoled) Color(0xFF000000) else Color(0xFF13141D),
      onBackground = Color(0xFFE6E5EE),
      surface = if (amoled) Color(0xFF000000) else Color(0xFF13141D),
      onSurface = Color(0xFFE6E5EE),
      onSurfaceVariant = Color(0xFFB8B6C8),
      outline = Color(0xFF8B899C),
      outlineVariant = Color(0xFF3E4155),
      surfaceDim = if (amoled) Color(0xFF000000) else Color(0xFF13141D),
      surfaceContainerLowest = if (amoled) Color(0xFF000000) else Color(0xFF0E0F17),
      surfaceContainerLow = Color(0xFF191B26),
      surfaceContainer = Color(0xFF1E202D),
      surfaceContainerHigh = Color(0xFF252837),
      surfaceContainerHighest = Color(0xFF2C3042),
      surfaceBright = Color(0xFF373B50),
    )
  } else {
    copy(
      secondary = Color(0xFF5E5B7D),
      onSecondary = Color(0xFFFFFFFF),
      secondaryContainer = Color(0xFFE5E1F8),
      onSecondaryContainer = Color(0xFF211E3A),
      tertiary = Color(0xFF825B00),
      onTertiary = Color(0xFFFFFFFF),
      tertiaryContainer = Color(0xFFFFE094),
      onTertiaryContainer = Color(0xFF2A1B00),
      background = Color(0xFFFAF9F6),
      onBackground = Color(0xFF1A1B22),
      surface = Color(0xFFFAF9F6),
      onSurface = Color(0xFF1A1B22),
      onSurfaceVariant = Color(0xFF4A4B57),
      outline = Color(0xFF767683),
      outlineVariant = Color(0xFFD2D0C8),
      surfaceBright = Color(0xFFFAF9F6),
      surfaceContainerLowest = Color(0xFFFFFFFF),
      surfaceContainerLow = Color(0xFFF4F2ED),
      surfaceContainer = Color(0xFFEEECE6),
      surfaceContainerHigh = Color(0xFFE8E6DF),
      surfaceContainerHighest = Color(0xFFE2DFD8),
      surfaceDim = Color(0xFFDAD7CF),
    )
  }

/** Shorthand for the theme's colour roles. */
val colors
  @Composable get() = MaterialTheme.colorScheme
