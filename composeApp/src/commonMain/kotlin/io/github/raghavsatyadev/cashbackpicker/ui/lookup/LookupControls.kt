package io.github.raghavsatyadev.cashbackpicker.ui.lookup

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergySegmentedRow
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.FourPointSparkIcon
import io.github.raghavsatyadev.appkit.energy.filamentPill
import io.github.raghavsatyadev.cashbackpicker.lookup.LookupMode
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_close_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_search
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_amount
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_clear
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_field
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_home_bar
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_mode_online
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_mode_pos
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_mode_upi
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The Home entry point: the "ask anything" pill. Opens the lookup screen. */
@Composable
fun LookupBar(onClick: () -> Unit, modifier: Modifier = Modifier) {
  Row(
    modifier
      .fillMaxWidth()
      .padding(vertical = 4.dp)
      .filamentPill(continuous = true)
      .clip(CircleShape)
      .clickable(role = Role.Button, onClick = onClick)
      .heightIn(min = 56.dp)
      .padding(horizontal = 22.dp, vertical = 14.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    FourPointSparkIcon(size = 20.dp, spectral = true)
    Text(
      stringResource(Res.string.lookup_home_bar),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(1f),
    )
    Icon(
      painterResource(Res.drawable.ic_search),
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(20.dp),
    )
  }
}

@Composable
internal fun LookupSearchField(query: String, clearable: Boolean, onQuery: (String) -> Unit, focus: FocusRequester) {
  val focusManager = LocalFocusManager.current
  EnergyTextField(
    value = query,
    onValueChange = onQuery,
    modifier = Modifier.fillMaxWidth().focusRequester(focus),
    singleLine = true,
    placeholder = stringResource(Res.string.lookup_field),
    leadingIcon = { Icon(painterResource(Res.drawable.ic_search), null) },
    trailingIcon =
      if (!clearable) null
      else {
        {
          EnergyIconButton(onClick = { onQuery("") }, size = 36.dp) {
            Icon(painterResource(Res.drawable.ic_close_filled), stringResource(Res.string.lookup_clear))
          }
        }
      },
    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
  )
}

/** Quick amounts plus a free field; tapping the selected chip clears the amount. */
@Composable
internal fun LookupAmount(amountText: String, onAmount: (String) -> Unit) {
  val focusManager = LocalFocusManager.current
  FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
  ) {
    QUICK_AMOUNTS.forEach { (value, label) ->
      val selected = amountText == value
      EnergyChip(
        onClick = {
          focusManager.clearFocus()
          onAmount(if (selected) "" else value)
        },
        selected = selected,
      ) {
        Text(label)
      }
    }
  }
  EnergyTextField(
    value = amountText,
    onValueChange = onAmount,
    modifier = Modifier.fillMaxWidth(),
    singleLine = true,
    label = stringResource(Res.string.lookup_amount),
    prefix = "₹",
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
  )
}

@Composable
internal fun LookupModeToggle(mode: LookupMode, onMode: (LookupMode) -> Unit) {
  val entries = LookupMode.entries
  val labels =
    entries.map { entry ->
      stringResource(
        when (entry) {
          LookupMode.ONLINE -> Res.string.lookup_mode_online
          LookupMode.POS -> Res.string.lookup_mode_pos
          LookupMode.UPI_QR -> Res.string.lookup_mode_upi
        }
      )
    }
  EnergySegmentedRow(
    options = labels,
    selectedIndex = entries.indexOf(mode),
    onSelect = { onMode(entries[it]) },
  )
}

private val QUICK_AMOUNTS = listOf("500" to "₹500", "2000" to "₹2k", "10000" to "₹10k")
