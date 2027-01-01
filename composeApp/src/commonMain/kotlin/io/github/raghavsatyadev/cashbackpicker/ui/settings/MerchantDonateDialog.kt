package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyCheckbox
import io.github.raghavsatyadev.appkit.energy.EnergyDivider
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyRow
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergySheet
import io.github.raghavsatyadev.appkit.energy.EnergyTriStateCheckbox
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.cashbackpicker.merchant.DonationRow
import io.github.raghavsatyadev.cashbackpicker.resources.Res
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
import io.github.raghavsatyadev.cashbackpicker.resources.ic_close_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_info_outline
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.components.ThemedLottie
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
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
  EnergySheet(onDismissRequest = onDismiss, hue = EnergyHue.Emerald) {
    MerchantDonateContent(
      rows = rows,
      checked = checked,
      fits = fits,
      copied = copied,
      onToggle = onToggle,
      onToggleAll = onToggleAll,
      onOpen = onOpen,
      onCopy = onCopy,
      onDismiss = onDismiss,
      inSheet = true,
    )
  }
}

/** The donation sheet body; wrapped in a [GlassPanel] when rendered standalone in previews/tests. */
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
  inSheet: Boolean = false,
) {
  val body: @Composable () -> Unit = {
    Column(
      Modifier.fillMaxWidth()
        .then(if (inSheet) Modifier.navigationBarsPadding() else Modifier)
        .padding(top = if (inSheet) 4.dp else 18.dp, bottom = 18.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          stringResource(Res.string.donate_dialog_title),
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        EnergyIconButton(onClick = onDismiss, size = 38.dp) {
          Icon(
            painterResource(Res.drawable.ic_close_filled),
            contentDescription = stringResource(Res.string.donate_close),
            modifier = Modifier.size(18.dp),
          )
        }
      }
      if (rows.isEmpty()) {
        EmptyRows(onDismiss)
      } else {
        PrivacyNote()
        SelectAllRow(checked.size, rows.size, onToggleAll)
        EnergyDivider(Modifier.padding(horizontal = 16.dp))
        // Clipped cleanly between top and bottom hairlines so scrolled rows never float mid-cut.
        LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 360.dp)) {
          items(rows, key = { it.key }) { row ->
            DonateRow(row, row.key in checked) { onToggle(row.key) }
          }
        }
        EnergyDivider(Modifier.padding(horizontal = 16.dp))
        Row(
          Modifier.fillMaxWidth().padding(horizontal = 20.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            stringResource(if (fits) Res.string.donate_fits else Res.string.donate_too_long),
            style = MaterialTheme.typography.bodySmall,
            color =
              if (fits) MaterialTheme.colorScheme.onSurfaceVariant
              else if (isDarkEnergy) EnergyHue.Gold.core else EnergyHue.Gold.ink,
            modifier = Modifier.animateContentSize(AppMotion.spatial<IntSize>()).weight(1f),
          )
          if (copied) {
            Text(
              stringResource(Res.string.donate_copied),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = if (isDarkEnergy) EnergyHue.Emerald.darkInk else EnergyHue.Emerald.ink,
            )
          }
        }
        Actions(checked.isNotEmpty(), onOpen, onCopy)
      }
    }
  }

  if (inSheet) {
    Box(modifier.fillMaxWidth()) { body() }
  } else {
    GlassPanel(
      shape = RoundedCornerShape(28.dp),
      modifier = modifier.fillMaxWidth(),
    ) {
      body()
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
  GlassPanel(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
  ) {
    Row(
      Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.Top,
    ) {
      Icon(
        painterResource(Res.drawable.ic_info_outline),
        contentDescription = null,
        tint = if (isDarkEnergy) EnergyHue.Emerald.darkInk else EnergyHue.Emerald.ink,
        modifier = Modifier.padding(top = 1.dp).size(18.dp),
      )
      Text(
        stringResource(Res.string.donate_privacy),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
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
  EnergyRow(
    title = stringResource(Res.string.donate_select_all),
    subtitle = stringResource(Res.string.donate_selected, selected.toString(), total.toString()),
    leading = { EnergyTriStateCheckbox(state, onClick = null) },
    modifier =
      Modifier.padding(horizontal = 4.dp).triStateToggleable(state, role = Role.Checkbox) {
        onToggleAll(state != ToggleableState.On)
      },
  )
}

@Composable
private fun DonateRow(row: DonationRow, checked: Boolean, onToggle: () -> Unit) {
  val category = row.merchant.category?.let { stringResource(it.label()).capitalized() }
  val mcc = row.merchant.mcc?.let { stringResource(Res.string.donate_mcc, it) }
  val details = listOfNotNull(category, mcc).joinToString(" · ")
  val weakHint = if (!row.strong) stringResource(Res.string.donate_weak_hint) else null
  val subtitle = listOfNotNull(details.ifEmpty { null }, weakHint).joinToString("\n").ifEmpty { null }
  // One TalkBack node for the row: the row toggles, the checkbox only draws.
  EnergyRow(
    title = row.merchant.name.split(' ').joinToString(" ") { it.capitalized() },
    subtitle = subtitle,
    leading = { EnergyCheckbox(checked, onCheckedChange = null) },
    trailing = if (row.correction) ({ CorrectionTag() }) else null,
    modifier = Modifier.padding(horizontal = 4.dp).toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() }),
  )
}

private fun String.capitalized() = replaceFirstChar { it.uppercase() }

@Composable
private fun CorrectionTag() {
  val dark = isDarkEnergy
  Box(
    Modifier.clip(CircleShape)
      .background(EnergyHue.Gold.core.copy(alpha = if (dark) 0.18f else 0.14f))
      .border(1.dp, EnergyHue.Gold.core.copy(alpha = 0.4f), CircleShape)
  ) {
    Text(
      stringResource(Res.string.donate_correction),
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.Medium,
      color = if (dark) EnergyHue.Gold.core else EnergyHue.Gold.ink,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}

@Composable
private fun Actions(canOpen: Boolean, onOpen: () -> Unit, onCopy: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    EnergySecondaryButton(
      onClick = onCopy,
      enabled = canOpen,
      modifier = Modifier.weight(1f),
    ) {
      Text(stringResource(Res.string.donate_copy), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    EnergyButton(
      onClick = onOpen,
      enabled = canOpen,
      modifier = Modifier.weight(1.35f),
    ) {
      Text(stringResource(Res.string.donate_open), maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    EnergyGhostButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
      Text(stringResource(Res.string.donate_close))
    }
  }
}
