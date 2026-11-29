package io.github.raghavsatyadev.cashbackpicker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.material3.dynamicColorScheme
import com.materialkolor.material3.rememberDynamicColorScheme

/**
 * "Charcoal Dust": a near-black seed (hue 280). The Expressive style keeps only its hue, so primary
 * comes out a periwinkle blue, distinct from every UPI app's brand colour. Matches the MaterialKolor
 * theme https://materialkolor.com/t/ARsbHxMEABEE4KEADEQgSW5rICsgR29sZJA
 */
private val Seed = Color(0xFF1B1B1F)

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

/** Tabular figures on the styles that show amounts, so digits don't jitter while counting up. */
private fun TextStyle.tnum() = copy(fontFeatureSettings = "tnum")

private fun appTypography(): Typography {
  val base = Typography()
  return base.copy(
    displayLarge = base.displayLarge.tnum(),
    displayMedium = base.displayMedium.tnum(),
    displaySmall = base.displaySmall.tnum(),
    headlineLarge = base.headlineLarge.tnum(),
    headlineMedium = base.headlineMedium.tnum(),
    headlineSmall = base.headlineSmall.tnum(),
    titleLarge = base.titleLarge.tnum(),
    labelLarge = base.labelLarge.tnum(),
  )
}

/** The brand scheme outside composition: the widget's colours below Android 12. */
fun brandColorScheme(dark: Boolean): ColorScheme =
  dynamicColorScheme(
    seedColor = Seed,
    isDark = dark,
    style = PaletteStyle.Expressive,
    tertiary = RewardGold,
    specVersion = ColorSpec.SpecVersion.SPEC_2025,
  )

@Composable
fun CashbackTheme(
  dark: Boolean = isSystemInDarkTheme(),
  animationsEnabled: Boolean = true,
  wallpaperColours: Boolean = false,
  hapticsOn: Boolean = true,
  content: @Composable () -> Unit,
) {
  val wallpaper = if (wallpaperColours) wallpaperColorScheme(dark) else null
  val brand =
    rememberDynamicColorScheme(
      seedColor = Seed,
      isDark = dark,
      style = PaletteStyle.Expressive,
      tertiary = RewardGold,
      specVersion = ColorSpec.SpecVersion.SPEC_2025,
    )
  // Rewards keep the marigold even on wallpaper colours, so earned money always reads the same.
  val scheme =
    wallpaper?.copy(
      tertiary = brand.tertiary,
      onTertiary = brand.onTertiary,
      tertiaryContainer = brand.tertiaryContainer,
      onTertiaryContainer = brand.onTertiaryContainer,
    ) ?: brand
  val typography = remember { appTypography() }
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

/** Shorthand for the theme's colour roles. */
val colors
  @Composable get() = MaterialTheme.colorScheme
