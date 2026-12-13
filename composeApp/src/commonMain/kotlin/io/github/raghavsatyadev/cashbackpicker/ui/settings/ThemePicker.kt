package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.data.ThemeMode
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.theme_dark
import io.github.raghavsatyadev.cashbackpicker.resources.theme_light
import io.github.raghavsatyadev.cashbackpicker.resources.theme_system
import io.github.raghavsatyadev.cashbackpicker.ui.theme.CashbackTheme
import io.github.raghavsatyadev.cashbackpicker.ui.theme.controlBorder
import io.github.raghavsatyadev.cashbackpicker.ui.theme.rememberAppHaptics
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
 * M3E connected pill-shaped segmented radio buttons for Follow phone / Light / Dark. A pick that
 * changes the colours uncovers them with a circular reveal from the tapped pill.
 */
@Composable
fun ThemePicker(selected: ThemeMode, onPick: (ThemeMode) -> Unit, modifier: Modifier = Modifier) {
  val systemDark = isSystemInDarkTheme()
  val haptics = rememberAppHaptics()
  val entries = ThemeMode.entries
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 8.dp)
        .selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
  ) {
    entries.forEachIndexed { index, mode ->
      val checked = mode == selected
      val reveal = rememberThemeRevealTrigger()
      val shapes =
        when (index) {
          0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
          entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
          else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
        }
      ToggleButton(
        checked = checked,
        onCheckedChange = {
          if (!checked) {
            haptics.tick()
            reveal.run(mode.isDark(systemDark)) { onPick(mode) }
          }
        },
        shapes = shapes,
        border = if (checked) null else controlBorder(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        modifier =
          Modifier.weight(if (mode == ThemeMode.SYSTEM) 1.45f else 1f)
            .heightIn(min = 44.dp)
            .then(reveal.modifier)
            .semantics { role = Role.RadioButton },
      ) {
        Text(
          stringResource(mode.label),
          style = MaterialTheme.typography.labelLarge,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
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
