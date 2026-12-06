package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.cashbackpicker.data.ThemeMode
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.theme_dark
import io.github.raghavsatyadev.cashbackpicker.resources.theme_light
import io.github.raghavsatyadev.cashbackpicker.resources.theme_system
import io.github.raghavsatyadev.cashbackpicker.ui.theme.CashbackTheme
import io.github.raghavsatyadev.cashbackpicker.ui.theme.rememberThemeRevealTrigger
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val ThemeMode.label: StringResource
  get() =
    when (this) {
      ThemeMode.SYSTEM -> Res.string.theme_system
      ThemeMode.LIGHT -> Res.string.theme_light
      ThemeMode.DARK -> Res.string.theme_dark
    }

/**
 * Light, dark or follow phone, one row each. A pick that changes the colours uncovers them with a
 * circle from the picked row.
 */
@Composable
fun ThemePicker(selected: ThemeMode, onPick: (ThemeMode) -> Unit, modifier: Modifier = Modifier) {
  val systemDark = isSystemInDarkTheme()
  Column(modifier.selectableGroup()) {
    ThemeMode.entries.forEach { mode ->
      val reveal = rememberThemeRevealTrigger()
      ListItem(
        headlineContent = { Text(stringResource(mode.label)) },
        leadingContent = { RadioButton(selected = mode == selected, onClick = null, modifier = reveal.modifier) },
        modifier =
          Modifier.fillMaxWidth().selectable(selected = mode == selected, role = Role.RadioButton) {
            if (mode != selected) reveal.run(mode.isDark(systemDark)) { onPick(mode) }
          },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
      )
    }
  }
}

@Preview
@Composable
private fun ThemePickerLightPreview() {
  CashbackTheme(dark = false) {
    Surface {
      var mode by remember { mutableStateOf(ThemeMode.LIGHT) }
      ThemePicker(mode, { mode = it })
    }
  }
}

@Preview
@Composable
private fun ThemePickerDarkPreview() {
  CashbackTheme(dark = true) {
    Surface {
      var mode by remember { mutableStateOf(ThemeMode.DARK) }
      ThemePicker(mode, { mode = it })
    }
  }
}
