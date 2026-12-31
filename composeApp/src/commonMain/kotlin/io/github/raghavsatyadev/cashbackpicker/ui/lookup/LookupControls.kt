package io.github.raghavsatyadev.cashbackpicker.ui.lookup

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.theme.ui.controlBorder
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
import io.github.raghavsatyadev.cashbackpicker.ui.energy.filamentPill
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The Home entry point: the "ask anything" pill. Opens the lookup screen. */
@Composable
fun LookupBar(onClick: () -> Unit, modifier: Modifier = Modifier) {
  Row(
    modifier
      .fillMaxWidth()
      .padding(vertical = 4.dp)
      .filamentPill()
      .clip(CircleShape)
      .clickable(role = Role.Button, onClick = onClick)
      .heightIn(min = 56.dp)
      .padding(horizontal = 22.dp, vertical = 14.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(painterResource(Res.drawable.ic_search), null, Modifier.size(24.dp))
    Text(
      stringResource(Res.string.lookup_home_bar),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
internal fun LookupSearchField(query: String, clearable: Boolean, onQuery: (String) -> Unit, focus: FocusRequester) {
  val focusManager = LocalFocusManager.current
  OutlinedTextField(
    value = query,
    onValueChange = onQuery,
    modifier = Modifier.fillMaxWidth().focusRequester(focus),
    singleLine = true,
    shape = CircleShape,
    placeholder = { Text(stringResource(Res.string.lookup_field), maxLines = 1, overflow = TextOverflow.Ellipsis) },
    leadingIcon = { Icon(painterResource(Res.drawable.ic_search), null) },
    trailingIcon =
      if (!clearable) null
      else {
        {
          IconButton(onClick = { onQuery("") }) {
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
  FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
    QUICK_AMOUNTS.forEach { (value, label) ->
      val selected = amountText == value
      FilterChip(
        selected = selected,
        onClick = {
          focusManager.clearFocus()
          onAmount(if (selected) "" else value)
        },
        label = { Text(label) },
      )
    }
  }
  OutlinedTextField(
    value = amountText,
    onValueChange = onAmount,
    modifier = Modifier.fillMaxWidth(),
    singleLine = true,
    label = { Text(stringResource(Res.string.lookup_amount)) },
    prefix = { Text("₹") },
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
  )
}

@Composable
internal fun LookupModeToggle(mode: LookupMode, onMode: (LookupMode) -> Unit) {
  Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
    LookupMode.entries.forEachIndexed { index, entry ->
      val selected = entry == mode
      ToggleButton(
        checked = selected,
        onCheckedChange = { onMode(entry) },
        border = if (selected) null else controlBorder(),
        shapes =
          when (index) {
            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
            LookupMode.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
          },
        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        contentPadding = PaddingValues(horizontal = 8.dp),
      ) {
        val label =
          when (entry) {
            LookupMode.ONLINE -> Res.string.lookup_mode_online
            LookupMode.POS -> Res.string.lookup_mode_pos
            LookupMode.UPI_QR -> Res.string.lookup_mode_upi
          }
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, maxLines = 1)
      }
    }
  }
}

private val QUICK_AMOUNTS = listOf("500" to "₹500", "2000" to "₹2k", "10000" to "₹10k")
