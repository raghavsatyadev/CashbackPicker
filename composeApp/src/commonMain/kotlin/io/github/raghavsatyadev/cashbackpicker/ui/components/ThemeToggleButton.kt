package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.cashbackpicker.data.ThemeMode
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_dark_mode
import io.github.raghavsatyadev.cashbackpicker.resources.ic_light_mode
import io.github.raghavsatyadev.cashbackpicker.resources.theme_switch_to_dark
import io.github.raghavsatyadev.cashbackpicker.resources.theme_switch_to_light
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.rememberThemeRevealTrigger
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * A top-bar sun/moon button: shows the sun in dark colours and the moon in light ones, and one tap
 * switches to the other. The new colours are uncovered by a circle growing from the button.
 */
@Composable
fun ThemeToggleButton(mode: ThemeMode, onPick: (ThemeMode) -> Unit, modifier: Modifier = Modifier) {
  val dark = mode.isDark(isSystemInDarkTheme())
  val reveal = rememberThemeRevealTrigger()
  val label =
    stringResource(if (dark) Res.string.theme_switch_to_light else Res.string.theme_switch_to_dark)
  IconTooltip(label) {
    IconButton(
      onClick = {
        val next = if (dark) ThemeMode.LIGHT else ThemeMode.DARK
        reveal.run(!dark) { onPick(next) }
      },
      modifier = modifier.then(reveal.modifier),
    ) {
      Icon(
        painter = painterResource(if (dark) Res.drawable.ic_light_mode else Res.drawable.ic_dark_mode),
        contentDescription = label,
      )
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun ThemeToggleButtonLightPreview() {
  PreviewHost(dark = false) { ThemeToggleButton(ThemeMode.LIGHT, {}) }
}

@Preview(showBackground = true)
@Composable
private fun ThemeToggleButtonDarkPreview() {
  PreviewHost(dark = true) { ThemeToggleButton(ThemeMode.DARK, {}) }
}
