package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.filter_button
import io.github.raghavsatyadev.cashbackpicker.resources.filter_button_count
import io.github.raghavsatyadev.cashbackpicker.resources.filter_clear_all
import io.github.raghavsatyadev.cashbackpicker.resources.filter_form_online
import io.github.raghavsatyadev.cashbackpicker.resources.filter_form_physical
import io.github.raghavsatyadev.cashbackpicker.resources.filter_installed
import io.github.raghavsatyadev.cashbackpicker.resources.filter_kind_bank
import io.github.raghavsatyadev.cashbackpicker.resources.filter_kind_credit
import io.github.raghavsatyadev.cashbackpicker.resources.filter_kind_debit
import io.github.raghavsatyadev.cashbackpicker.resources.filter_ltf
import io.github.raghavsatyadev.cashbackpicker.resources.filter_sort
import io.github.raghavsatyadev.cashbackpicker.resources.filter_tab_bank
import io.github.raghavsatyadev.cashbackpicker.resources.filter_tab_features
import io.github.raghavsatyadev.cashbackpicker.resources.filter_tab_form
import io.github.raghavsatyadev.cashbackpicker.resources.filter_tab_network
import io.github.raghavsatyadev.cashbackpicker.resources.filter_tab_provider
import io.github.raghavsatyadev.cashbackpicker.resources.filter_tab_sort
import io.github.raghavsatyadev.cashbackpicker.resources.filter_tab_type
import io.github.raghavsatyadev.cashbackpicker.resources.filter_upi_capable
import io.github.raghavsatyadev.cashbackpicker.resources.filter_verified
import io.github.raghavsatyadev.cashbackpicker.resources.ic_check_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_close_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_sort
import io.github.raghavsatyadev.cashbackpicker.resources.ic_tune
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.ui.filter.CardFormFilter
import io.github.raghavsatyadev.cashbackpicker.ui.filter.WalletFacets
import io.github.raghavsatyadev.cashbackpicker.ui.filter.WalletQuery
import io.github.raghavsatyadev.cashbackpicker.ui.filter.WalletSort
import io.github.raghavsatyadev.cashbackpicker.ui.filter.label
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import io.github.raghavsatyadev.cashbackpicker.ui.theme.controlBorder

enum class FilterTab(val titleRes: StringResource) {
  BANK(Res.string.filter_tab_bank),
  PROVIDER(Res.string.filter_tab_provider),
  TYPE(Res.string.filter_tab_type),
  FORM(Res.string.filter_tab_form),
  NETWORK(Res.string.filter_tab_network),
  FEATURES(Res.string.filter_tab_features),
  SORT(Res.string.filter_tab_sort),
}

/**
 * Compact filter & sort bar replacing horizontal chip rows: a Filters button (showing active count)
 * that opens [WalletFilterSheet], a Sort dropdown button, and removable applied-filter pills with
 * live shopping-app item counts (`"HSBC (5)"`, `"Visa (82)"`).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WalletFilterTriggerBar(
  query: WalletQuery,
  facets: WalletFacets,
  onQuery: (WalletQuery) -> Unit,
  onOpenSheet: (FilterTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  var sortOpen by remember { mutableStateOf(false) }
  val activeCount = query.activeFilterCount
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val filterText =
        if (activeCount > 0) stringResource(Res.string.filter_button_count, activeCount)
        else stringResource(Res.string.filter_button)
      if (activeCount > 0) {
        FilledTonalButton(
          onClick = { onOpenSheet(FilterTab.BANK) },
          border = controlBorder(),
          shapes = ButtonDefaults.shapes(),
          modifier = Modifier.weight(1f).heightIn(min = 44.dp),
        ) {
          Icon(painterResource(Res.drawable.ic_tune), null, Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(filterText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      } else {
        OutlinedButton(
          onClick = { onOpenSheet(FilterTab.BANK) },
          shapes = ButtonDefaults.shapes(),
          border = controlBorder(),
          modifier = Modifier.weight(1f).heightIn(min = 44.dp),
        ) {
          Icon(painterResource(Res.drawable.ic_tune), null, Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(filterText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }

      Box(Modifier.weight(1f)) {
        OutlinedButton(
          onClick = { sortOpen = true },
          shapes = ButtonDefaults.shapes(),
          border = controlBorder(),
          modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
        ) {
          Icon(painterResource(Res.drawable.ic_sort), null, Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(
            stringResource(Res.string.filter_sort, query.sort.label()),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
          WalletSort.entries.forEach { option ->
            DropdownMenuItem(
              text = { Text("${option.label()} (${facets.totalMatching})") },
              onClick = {
                onQuery(query.copy(sort = option))
                sortOpen = false
              },
              leadingIcon =
                if (option != query.sort) null
                else {
                  { Icon(painterResource(Res.drawable.ic_check_filled), null) }
                },
            )
          }
        }
      }
    }

    if (activeCount > 0) {
      val bankCounts = remember(facets.banks) { facets.banks.associate { it.value to it.count } }
      val providerCounts = remember(facets.providers) { facets.providers.associate { it.value to it.count } }
      val netCounts = remember(facets.networks) { facets.networks.associate { it.value to it.count } }
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        query.kinds.forEach { k ->
          AppliedFilterPill("${k.filterLabel()} (${facets.kinds[k] ?: 0})") {
            onQuery(query.copy(kinds = query.kinds - k))
          }
        }
        query.formFactor?.let { f ->
          AppliedFilterPill("${f.filterLabel()} (${facets.forms[f] ?: 0})") {
            onQuery(query.copy(formFactor = null))
          }
        }
        query.banks.forEach { b ->
          AppliedFilterPill("$b (${bankCounts[b] ?: 0})") {
            onQuery(query.copy(banks = query.banks - b))
          }
        }
        query.providers.forEach { p ->
          AppliedFilterPill("$p (${providerCounts[p] ?: 0})") {
            onQuery(query.copy(providers = query.providers - p))
          }
        }
        query.networks.forEach { n ->
          AppliedFilterPill("$n (${netCounts[n] ?: 0})") {
            onQuery(query.copy(networks = query.networks - n))
          }
        }
        if (query.verifiedOnly) {
          AppliedFilterPill("${stringResource(Res.string.filter_verified)} (${facets.verifiedCount})") {
            onQuery(query.copy(verifiedOnly = false))
          }
        }
        if (query.upiOnly) {
          AppliedFilterPill("${stringResource(Res.string.filter_upi_capable)} (${facets.upiCount})") {
            onQuery(query.copy(upiOnly = false))
          }
        }
        if (query.ltfOnly) {
          AppliedFilterPill("${stringResource(Res.string.filter_ltf)} (${facets.ltfCount})") {
            onQuery(query.copy(ltfOnly = false))
          }
        }
        if (query.installedOnly) {
          AppliedFilterPill("${stringResource(Res.string.filter_installed)} (${facets.installedAppCount})") {
            onQuery(query.copy(installedOnly = false))
          }
        }
        if (activeCount > 1) {
          TextButton(onClick = { onQuery(query.clearFilters()) }) {
            Text(stringResource(Res.string.filter_clear_all))
          }
        }
      }
    }
  }
}

@Composable
private fun AppliedFilterPill(label: String, onRemove: () -> Unit) {
  InputChip(
    selected = true,
    onClick = onRemove,
    label = { Text(label, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")) },
    trailingIcon = {
      Icon(painterResource(Res.drawable.ic_close_filled), null, Modifier.size(InputChipDefaults.AvatarSize))
    },
  )
}

internal fun WalletQuery.activeCountFor(tab: FilterTab): Int =
  when (tab) {
    FilterTab.BANK -> banks.size
    FilterTab.PROVIDER -> providers.size
    FilterTab.TYPE -> kinds.size
    FilterTab.FORM -> if (formFactor != null) 1 else 0
    FilterTab.NETWORK -> networks.size
    FilterTab.FEATURES ->
      (if (verifiedOnly) 1 else 0) +
        (if (upiOnly) 1 else 0) +
        (if (ltfOnly) 1 else 0) +
        (if (installedOnly) 1 else 0)
    FilterTab.SORT -> 0
  }

@Composable
internal fun CardKind.filterLabel(): String =
  stringResource(
    when (this) {
      CardKind.CREDIT -> Res.string.filter_kind_credit
      CardKind.DEBIT -> Res.string.filter_kind_debit
      CardKind.BANK_ACCOUNT -> Res.string.filter_kind_bank
    }
  )

@Composable
internal fun CardFormFilter.filterLabel(): String =
  stringResource(
    when (this) {
      CardFormFilter.PHYSICAL -> Res.string.filter_form_physical
      CardFormFilter.ONLINE_ONLY -> Res.string.filter_form_online
    }
  )

@Preview(showBackground = true)
@Composable
private fun WalletFilterTriggerBarLightPreview() {
  PreviewHost(dark = false) {
    val state = sampleWalletState()
    WalletFilterTriggerBar(
      query = state.query.copy(networks = setOf("RuPay"), verifiedOnly = true),
      facets = state.facets,
      onQuery = {},
      onOpenSheet = {},
      modifier = Modifier.padding(16.dp),
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun WalletFilterTriggerBarDarkPreview() {
  PreviewHost(dark = true) {
    val state = sampleWalletState()
    WalletFilterTriggerBar(
      query = state.query,
      facets = state.facets,
      onQuery = {},
      onOpenSheet = {},
      modifier = Modifier.padding(16.dp),
    )
  }
}
