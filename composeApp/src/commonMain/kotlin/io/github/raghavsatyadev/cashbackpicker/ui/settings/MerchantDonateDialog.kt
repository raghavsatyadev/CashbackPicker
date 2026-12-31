package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.merchant.DonationRow
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.donate_cancel
import io.github.raghavsatyadev.cashbackpicker.resources.donate_close
import io.github.raghavsatyadev.cashbackpicker.resources.donate_copied
import io.github.raghavsatyadev.cashbackpicker.resources.donate_copy
import io.github.raghavsatyadev.cashbackpicker.resources.donate_correction
import io.github.raghavsatyadev.cashbackpicker.resources.donate_dialog_title
import io.github.raghavsatyadev.cashbackpicker.resources.donate_empty
import io.github.raghavsatyadev.cashbackpicker.resources.donate_fits
import io.github.raghavsatyadev.cashbackpicker.resources.donate_mcc
import io.github.raghavsatyadev.cashbackpicker.resources.donate_open
import io.github.raghavsatyadev.cashbackpicker.resources.donate_privacy
import io.github.raghavsatyadev.cashbackpicker.resources.donate_select_all
import io.github.raghavsatyadev.cashbackpicker.resources.donate_selected
import io.github.raghavsatyadev.cashbackpicker.resources.donate_too_long
import io.github.raghavsatyadev.cashbackpicker.resources.donate_weak_hint
import io.github.raghavsatyadev.cashbackpicker.resources.ic_info_outline
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.components.ThemedLottie
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyButton
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun MerchantDonateDialog(
  rows: ImmutableList<DonationRow>,
  checked: Set<String>,
  fits: Boolean,
  copied: Boolean,
  onToggle: (String) -> Unit,
  onToggleAll: (Boolean) -> Unit,
  onOpen: () -> Unit,
  onCopy: () -> Unit,
  onDismiss: () -> Unit,
) {
  BasicAlertDialog(onDismissRequest = onDismiss) {
    MerchantDonateContent(rows, checked, fits, copied, onToggle, onToggleAll, onOpen, onCopy, onDismiss)
  }
}

/** The dialog card itself, so previews and screenshots need no dialog window. */
@Composable
fun MerchantDonateContent(
  rows: ImmutableList<DonationRow>,
  checked: Set<String>,
  fits: Boolean,
  copied: Boolean,
  onToggle: (String) -> Unit,
  onToggleAll: (Boolean) -> Unit,
  onOpen: () -> Unit,
  onCopy: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(
        stringResource(Res.string.donate_dialog_title),
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.padding(horizontal = 24.dp),
      )
      if (rows.isEmpty()) {
        EmptyRows(onDismiss)
      } else {
        PrivacyNote()
        SelectAllRow(checked.size, rows.size, onToggleAll)
        // Shrinks first, so the buttons stay on screen at large font sizes.
        LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 320.dp)) {
          items(rows, key = { it.key }) { row -> DonateRow(row, row.key in checked) { onToggle(row.key) } }
        }
        Text(
          stringResource(if (fits) Res.string.donate_fits else Res.string.donate_too_long),
          style = MaterialTheme.typography.bodySmall,
          color =
            if (fits) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.tertiary,
          modifier = Modifier.animateContentSize(AppMotion.spatial<IntSize>()).padding(horizontal = 24.dp),
        )
        if (copied) {
          Text(
            stringResource(Res.string.donate_copied),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 24.dp),
          )
        }
        Actions(checked.isNotEmpty(), onOpen, onCopy, onDismiss)
      }
    }
  }
}

@Composable
private fun DonatePreview(
  dark: Boolean,
  rows: ImmutableList<DonationRow> = MerchantDonatePreviewData.rows,
  fits: Boolean = true,
) {
  PreviewHost(dark = dark) {
    MerchantDonateContent(
      rows = rows,
      checked = MerchantDonatePreviewData.checked,
      fits = fits,
      copied = false,
      onToggle = {},
      onToggleAll = {},
      onOpen = {},
      onCopy = {},
      onDismiss = {},
      modifier = Modifier.padding(16.dp),
    )
  }
}

@Preview
@Composable
private fun MerchantDonateLightPreview() = DonatePreview(dark = false)

@Preview
@Composable
private fun MerchantDonateDarkPreview() = DonatePreview(dark = true)

@Preview
@Composable
private fun MerchantDonateEmptyLightPreview() = DonatePreview(dark = false, rows = persistentListOf())

@Preview
@Composable
private fun MerchantDonateEmptyDarkPreview() = DonatePreview(dark = true, rows = persistentListOf())

@Preview
@Composable
private fun MerchantDonateOverLimitPreview() = DonatePreview(dark = false, fits = false)

@Composable
private fun PrivacyNote() {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.secondaryContainer,
    modifier = Modifier.padding(horizontal = 16.dp),
  ) {
    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Icon(painterResource(Res.drawable.ic_info_outline), contentDescription = null, Modifier.size(20.dp))
      Text(stringResource(Res.string.donate_privacy), style = MaterialTheme.typography.bodySmall)
    }
  }
}

@Composable
private fun SelectAllRow(selected: Int, total: Int, onToggleAll: (Boolean) -> Unit) {
  val state =
    when (selected) {
      0 -> ToggleableState.Off
      total -> ToggleableState.On
      else -> ToggleableState.Indeterminate
    }
  ListItem(
    headlineContent = { Text(stringResource(Res.string.donate_select_all)) },
    supportingContent = {
      Text(stringResource(Res.string.donate_selected, selected.toString(), total.toString()))
    },
    leadingContent = { TriStateCheckbox(state, onClick = null) },
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    modifier =
      Modifier.triStateToggleable(state, role = Role.Checkbox) {
        onToggleAll(state != ToggleableState.On)
      },
  )
}

@Composable
private fun DonateRow(row: DonationRow, checked: Boolean, onToggle: () -> Unit) {
  val category = row.merchant.category?.let { stringResource(it.label()).capitalized() }
  val mcc = row.merchant.mcc?.let { stringResource(Res.string.donate_mcc, it) }
  val details = listOfNotNull(category, mcc).joinToString(" · ")
  // One TalkBack node for the row: the row toggles, the Checkbox only draws.
  ListItem(
    headlineContent = { Text(row.merchant.name.split(' ').joinToString(" ") { it.capitalized() }) },
    supportingContent = {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (details.isNotEmpty()) Text(details)
        if (!row.strong) {
          Text(
            stringResource(Res.string.donate_weak_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (row.correction) CorrectionTag()
      }
    },
    leadingContent = { Checkbox(checked, onCheckedChange = null) },
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    modifier = Modifier.toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() }),
  )
}

private fun String.capitalized() = replaceFirstChar { it.uppercase() }

@Composable
private fun CorrectionTag() {
  Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.tertiaryContainer) {
    Text(
      stringResource(Res.string.donate_correction),
      style = MaterialTheme.typography.labelSmall,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
    )
  }
}

@Composable
private fun Actions(canOpen: Boolean, onOpen: () -> Unit, onCopy: () -> Unit, onDismiss: () -> Unit) {
  FlowRow(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
    itemVerticalAlignment = Alignment.CenterVertically,
  ) {
    TextButton(onClick = onDismiss) { Text(stringResource(Res.string.donate_cancel)) }
    TextButton(onClick = onCopy, enabled = canOpen) { Text(stringResource(Res.string.donate_copy)) }
    EnergyButton(onClick = onOpen, enabled = canOpen) {
      Text(stringResource(Res.string.donate_open))
    }
  }
}

@Composable
private fun EmptyRows(onDismiss: () -> Unit) {
  Column(
    Modifier.fillMaxWidth().padding(horizontal = 24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    ThemedLottie(LottieFiles.EMPTY_HISTORY, Modifier.size(96.dp), loop = false)
    Text(stringResource(Res.string.donate_empty), style = MaterialTheme.typography.bodyMedium)
    TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
      Text(stringResource(Res.string.donate_close))
    }
  }
}
