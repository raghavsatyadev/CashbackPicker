@file:OptIn(ExperimentalTextApi::class)

package io.github.raghavsatyadev.cashbackpicker.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.gflex_variable
import org.jetbrains.compose.resources.Font

/**
 * Material 3 Expressive typography on bundled `Google Sans Flex` (`gflex_variable.ttf`).
 *
 * Hero currency totals use dense, high-impact proportions (`opsz = 96`, `wght = 700`, `wdth = 95`,
 * `ROND = 55`, `"tnum"`), dark mode steps optical grade to `GRAD = -25` to prevent halation, and
 * tabular numerals (`"tnum"`) are enabled across every rupee, percentage, and count style.
 */
@Composable
internal fun rememberAppTypography(dark: Boolean): Typography {
  val grad = if (dark) -25 else 0
  val displayFamily = rememberFlexFamily(opsz = 96f, wdth = 95f, rond = 55f, grad = grad)
  val headlineFamily = rememberFlexFamily(opsz = 32f, wdth = 98f, rond = 45f, grad = grad)
  val bodyFamily = rememberFlexFamily(opsz = 16f, wdth = 100f, rond = 15f, grad = grad)

  return remember(displayFamily, headlineFamily, bodyFamily) {
    val base = Typography()
    fun TextStyle.withRole(
      family: FontFamily,
      weight: FontWeight = fontWeight ?: FontWeight.Normal,
      tabular: Boolean = true,
    ): TextStyle =
      copy(
        fontFamily = family,
        fontWeight = weight,
        fontFeatureSettings = if (tabular) "tnum" else fontFeatureSettings,
      )

    base.copy(
      displayLarge =
        base.displayLarge.withRole(displayFamily, FontWeight.Bold).copy(letterSpacing = (-0.6).sp),
      displayMedium =
        base.displayMedium.withRole(displayFamily, FontWeight.Bold).copy(letterSpacing = (-0.5).sp),
      displaySmall =
        base.displaySmall.withRole(displayFamily, FontWeight.Bold).copy(letterSpacing = (-0.35).sp),
      headlineLarge =
        base.headlineLarge
          .withRole(headlineFamily, FontWeight.Bold)
          .copy(letterSpacing = (-0.25).sp),
      headlineMedium =
        base.headlineMedium
          .withRole(headlineFamily, FontWeight.SemiBold)
          .copy(letterSpacing = (-0.15).sp),
      headlineSmall = base.headlineSmall.withRole(headlineFamily, FontWeight.SemiBold),
      titleLarge = base.titleLarge.withRole(headlineFamily, FontWeight.SemiBold),
      titleMedium = base.titleMedium.withRole(bodyFamily, FontWeight.SemiBold),
      titleSmall = base.titleSmall.withRole(bodyFamily, FontWeight.Medium),
      bodyLarge = base.bodyLarge.withRole(bodyFamily, FontWeight.Normal),
      bodyMedium = base.bodyMedium.withRole(bodyFamily, FontWeight.Normal),
      bodySmall = base.bodySmall.withRole(bodyFamily, FontWeight.Normal),
      labelLarge = base.labelLarge.withRole(bodyFamily, FontWeight.Medium),
      labelMedium = base.labelMedium.withRole(bodyFamily, FontWeight.Medium),
      labelSmall = base.labelSmall.withRole(bodyFamily, FontWeight.Medium),
    )
  }
}

@Composable
private fun rememberFlexFamily(
  opsz: Float,
  wdth: Float,
  rond: Float,
  grad: Int,
): FontFamily {
  val regular = flexFont(FontWeight.Normal, opsz, wdth, rond, grad)
  val medium = flexFont(FontWeight.Medium, opsz, wdth, rond, grad)
  val semiBold = flexFont(FontWeight.SemiBold, opsz, wdth, rond, grad)
  val bold = flexFont(FontWeight.Bold, opsz, wdth, rond, grad)
  val extraBold = flexFont(FontWeight.ExtraBold, opsz, wdth, rond, grad)
  return remember(regular, medium, semiBold, bold, extraBold) {
    FontFamily(regular, medium, semiBold, bold, extraBold)
  }
}

@Composable
private fun flexFont(
  weight: FontWeight,
  opsz: Float,
  wdth: Float,
  rond: Float,
  grad: Int,
) =
  Font(
    resource = Res.font.gflex_variable,
    weight = weight,
    style = FontStyle.Normal,
    variationSettings =
      FontVariation.Settings(
        FontVariation.weight(weight.weight),
        FontVariation.width(wdth),
        FontVariation.grade(grad),
        FontVariation.Setting("opsz", opsz),
        FontVariation.Setting("ROND", rond),
      ),
  )
