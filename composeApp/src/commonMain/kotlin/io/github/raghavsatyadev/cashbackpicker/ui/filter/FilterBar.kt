package io.github.raghavsatyadev.cashbackpicker.ui.filter

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.theme.ui.assistChipEdge
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.filter_clear
import io.github.raghavsatyadev.cashbackpicker.resources.filter_no_match
import io.github.raghavsatyadev.cashbackpicker.resources.filter_reset
import io.github.raghavsatyadev.cashbackpicker.resources.filter_sort
import io.github.raghavsatyadev.cashbackpicker.resources.ic_check_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_close_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_search
import io.github.raghavsatyadev.cashbackpicker.resources.ic_sort
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyKey
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** A pill-shaped search box with a clear button once there's text. */
@Composable
fun SearchField(text: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
  OutlinedTextField(
    value = text,
    onValueChange = onChange,
    modifier = modifier.fillMaxWidth(),
    singleLine = true,
    placeholder = { Text(placeholder) },
    leadingIcon = { Icon(painterResource(Res.drawable.ic_search), contentDescription = null) },
    trailingIcon =
      if (text.isEmpty()) null
      else {
        {
          val clearLabel = stringResource(Res.string.filter_clear)
          IconTooltip(clearLabel) {
            IconButton(onClick = { onChange("") }) {
              Icon(painterResource(Res.drawable.ic_close_filled), clearLabel)
            }
          }
        }
      },
    shape = MaterialTheme.shapes.extraLarge,
  )
}

/** A horizontally scrolling row of chips. */
@Composable
fun ChipRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
  Row(
    modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
    content = content,
  )
}

/** An on/off filter chip that shows a tick while on. */
@Composable
fun ToggleChip(selected: Boolean, label: String, onClick: () -> Unit) {
  val isOn = selected
  EnergyKey(
    onClick = onClick,
    modifier = Modifier.minimumInteractiveComponentSize().heightIn(min = 36.dp).semantics { this.selected = isOn },
    on = selected,
    role = Role.Checkbox,
  ) {
    Text(
      label,
      style = MaterialTheme.typography.labelLarge,
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
    )
  }
}

/** A chip that shows the current sort and opens a menu of the others. */
@Composable
fun <T> SortChip(selected: T, options: List<T>, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
  var open by remember { mutableStateOf(false) }
  Box {
    AssistChip(
      onClick = { open = true },
      label = { Text(stringResource(Res.string.filter_sort, label(selected))) },
      border = assistChipEdge(),
      leadingIcon = {
        Icon(painterResource(Res.drawable.ic_sort), null, Modifier.size(AssistChipDefaults.IconSize))
      },
    )
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
      options.forEach { option ->
        DropdownMenuItem(
          text = { Text(label(option)) },
          onClick = {
            onSelect(option)
            open = false
          },
          leadingIcon =
            if (option != selected) null
            else {
              { Icon(painterResource(Res.drawable.ic_check_filled), null) }
            },
        )
      }
    }
  }
}

/** Shown when filters hide everything, with a way back. */
@Composable
fun NoMatch(onReset: () -> Unit, modifier: Modifier = Modifier) {
  Column(
    modifier.fillMaxWidth().padding(vertical = 16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      stringResource(Res.string.filter_no_match),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    TextButton(onClick = onReset) { Text(stringResource(Res.string.filter_reset)) }
  }
}
