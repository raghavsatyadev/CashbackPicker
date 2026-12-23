package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.filter_clear_all
import io.github.raghavsatyadev.cashbackpicker.resources.filter_installed
import io.github.raghavsatyadev.cashbackpicker.resources.filter_ltf
import io.github.raghavsatyadev.cashbackpicker.resources.filter_search_banks
import io.github.raghavsatyadev.cashbackpicker.resources.filter_search_providers
import io.github.raghavsatyadev.cashbackpicker.resources.filter_sheet_title
import io.github.raghavsatyadev.cashbackpicker.resources.filter_show_results
import io.github.raghavsatyadev.cashbackpicker.resources.filter_upi_capable
import io.github.raghavsatyadev.cashbackpicker.resources.filter_verified
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.ui.filter.CardFormFilter
import io.github.raghavsatyadev.cashbackpicker.ui.filter.SearchField
import io.github.raghavsatyadev.cashbackpicker.ui.filter.WalletFacets
import io.github.raghavsatyadev.cashbackpicker.ui.filter.WalletQuery
import io.github.raghavsatyadev.cashbackpicker.ui.filter.WalletSort
import io.github.raghavsatyadev.cashbackpicker.ui.filter.label
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WalletFilterSheet(
  initialTab: FilterTab,
  query: WalletQuery,
  facets: WalletFacets,
  onQuery: (WalletQuery) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    WalletFilterSheetContent(
      initialTab = initialTab,
      query = query,
      facets = facets,
      onQuery = onQuery,
      onApply = onDismiss,
    )
  }
}

/** Shopping-app two-pane faceted Filter & Sort window with live item counts on every option. */
@Composable
fun WalletFilterSheetContent(
  initialTab: FilterTab,
  query: WalletQuery,
  facets: WalletFacets,
  onQuery: (WalletQuery) -> Unit,
  onApply: () -> Unit,
) {
  val s = MaterialTheme.colorScheme
  var tab by rememberSaveable { mutableStateOf(initialTab) }
  var bankSearch by rememberSaveable { mutableStateOf("") }
  var providerSearch by rememberSaveable { mutableStateOf("") }

  Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
    Row(
      Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        stringResource(Res.string.filter_sheet_title),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
      )
      if (query.activeFilterCount > 0) {
        TextButton(onClick = { onQuery(query.clearFilters()) }) {
          Text(stringResource(Res.string.filter_clear_all))
        }
      }
    }
    HorizontalDivider(color = s.outlineVariant.copy(alpha = 0.5f))

    Row(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 420.dp)) {
      Column(Modifier.width(134.dp).fillMaxHeight().verticalScroll(rememberScrollState()).selectableGroup()) {
        FilterTab.entries.forEach { t ->
          val selected = tab == t
          val activeInTab = query.activeCountFor(t)
          Surface(
            color = if (selected) s.secondaryContainer else s.surfaceContainerLow,
            contentColor = if (selected) s.onSecondaryContainer else s.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().selectable(selected = selected, role = Role.Tab, onClick = { tab = t }),
          ) {
            Row(
              Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                stringResource(t.titleRes),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected || activeInTab > 0) FontWeight.Bold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              if (activeInTab > 0) {
                Text(
                  activeInTab.toString(),
                  style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                  color = s.primary,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }
      VerticalDivider(color = s.outlineVariant.copy(alpha = 0.5f))

      Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 12.dp)) {
        when (tab) {
          FilterTab.BANK -> {
            Spacer(Modifier.height(8.dp))
            SearchField(bankSearch, { bankSearch = it }, stringResource(Res.string.filter_search_banks))
            val shown =
              remember(facets.banks, bankSearch) {
                if (bankSearch.isBlank()) facets.banks
                else facets.banks.filter { it.value.contains(bankSearch.trim(), ignoreCase = true) }
              }
            LazyColumn(contentPadding = PaddingValues(vertical = 6.dp)) {
              items(shown, key = { it.value }) { item ->
                val checked = item.value in query.banks
                CheckFacetRow(item.value, item.count, checked) {
                  onQuery(query.copy(banks = if (checked) query.banks - item.value else query.banks + item.value))
                }
              }
            }
          }
          FilterTab.PROVIDER -> {
            Spacer(Modifier.height(8.dp))
            SearchField(providerSearch, { providerSearch = it }, stringResource(Res.string.filter_search_providers))
            val shown =
              remember(facets.providers, providerSearch) {
                if (providerSearch.isBlank()) facets.providers
                else facets.providers.filter { it.value.contains(providerSearch.trim(), ignoreCase = true) }
              }
            LazyColumn(contentPadding = PaddingValues(vertical = 6.dp)) {
              items(shown, key = { it.value }) { item ->
                val checked = item.value in query.providers
                CheckFacetRow(item.value, item.count, checked) {
                  onQuery(
                    query.copy(
                      providers = if (checked) query.providers - item.value else query.providers + item.value
                    )
                  )
                }
              }
            }
          }
          FilterTab.TYPE -> {
            val selectableKinds = remember { listOf(CardKind.CREDIT, CardKind.DEBIT) }
            LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
              items(selectableKinds, key = { it.name }) { k ->
                val checked = k in query.kinds
                CheckFacetRow(k.filterLabel(), facets.kinds[k] ?: 0, checked) {
                  onQuery(query.copy(kinds = if (checked) query.kinds - k else query.kinds + k))
                }
              }
            }
          }
          FilterTab.FORM -> {
            LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
              items(CardFormFilter.entries, key = { it.name }) { f ->
                val selected = query.formFactor == f
                RadioFacetRow(f.filterLabel(), facets.forms[f] ?: 0, selected) {
                  onQuery(query.copy(formFactor = if (selected) null else f))
                }
              }
            }
          }
          FilterTab.NETWORK -> {
            LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
              items(facets.networks, key = { it.value }) { item ->
                val checked = item.value in query.networks
                CheckFacetRow(item.value, item.count, checked) {
                  onQuery(
                    query.copy(
                      networks = if (checked) query.networks - item.value else query.networks + item.value
                    )
                  )
                }
              }
            }
          }
          FilterTab.FEATURES -> {
            LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
              item(key = "verified") {
                CheckFacetRow(stringResource(Res.string.filter_verified), facets.verifiedCount, query.verifiedOnly) {
                  onQuery(query.copy(verifiedOnly = !query.verifiedOnly))
                }
              }
              item(key = "upi") {
                CheckFacetRow(stringResource(Res.string.filter_upi_capable), facets.upiCount, query.upiOnly) {
                  onQuery(query.copy(upiOnly = !query.upiOnly))
                }
              }
              item(key = "ltf") {
                CheckFacetRow(stringResource(Res.string.filter_ltf), facets.ltfCount, query.ltfOnly) {
                  onQuery(query.copy(ltfOnly = !query.ltfOnly))
                }
              }
              item(key = "installed") {
                CheckFacetRow(
                  stringResource(Res.string.filter_installed),
                  facets.installedAppCount,
                  query.installedOnly,
                ) {
                  onQuery(query.copy(installedOnly = !query.installedOnly))
                }
              }
            }
          }
          FilterTab.SORT -> {
            LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
              items(WalletSort.entries, key = { it.name }) { option ->
                RadioFacetRow(option.label(), facets.totalMatching, query.sort == option) {
                  onQuery(query.copy(sort = option))
                }
              }
            }
          }
        }
      }
    }

    HorizontalDivider(color = s.outlineVariant.copy(alpha = 0.5f))
    Row(
      Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Button(
        onClick = onApply,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
      ) {
        Text(
          pluralStringResource(
            Res.plurals.filter_show_results,
            facets.totalMatching,
            facets.totalMatching.toString(),
          ),
          style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
          fontWeight = FontWeight.SemiBold,
        )
      }
    }
  }
}

@Composable
private fun CheckFacetRow(label: String, count: Int, checked: Boolean, onToggle: () -> Unit) {
  Row(
    Modifier.fillMaxWidth()
      .heightIn(min = 48.dp)
      .clip(MaterialTheme.shapes.medium)
      .toggleable(value = checked, role = Role.Checkbox) { onToggle() }
      .padding(horizontal = 6.dp)
      .alpha(if (count == 0 && !checked) 0.45f else 1f),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Checkbox(checked = checked, onCheckedChange = null)
    Text(
      label,
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    FacetCountBadge(count, checked)
  }
}

@Composable
private fun RadioFacetRow(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
  Row(
    Modifier.fillMaxWidth()
      .heightIn(min = 48.dp)
      .clip(MaterialTheme.shapes.medium)
      .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
      .padding(horizontal = 6.dp)
      .alpha(if (count == 0 && !selected) 0.45f else 1f),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    RadioButton(selected = selected, onClick = null)
    Text(
      label,
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    FacetCountBadge(count, selected)
  }
}

@Composable
private fun FacetCountBadge(count: Int, highlighted: Boolean) {
  val s = MaterialTheme.colorScheme
  Surface(
    shape = MaterialTheme.shapes.small,
    color = if (highlighted) s.primaryContainer else s.surfaceContainerHigh,
    contentColor = if (highlighted) s.onPrimaryContainer else s.onSurfaceVariant,
  ) {
    Text(
      count.toString(),
      style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun WalletFilterSheetLightPreview() {
  PreviewHost(dark = false) {
    val state = sampleWalletState()
    WalletFilterSheetContent(
      initialTab = FilterTab.PROVIDER,
      query = state.query,
      facets = state.facets,
      onQuery = {},
      onApply = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun WalletFilterSheetDarkPreview() {
  PreviewHost(dark = true) {
    val state = sampleWalletState()
    WalletFilterSheetContent(
      initialTab = FilterTab.BANK,
      query = state.query.copy(networks = setOf("Visa")),
      facets = state.facets,
      onQuery = {},
      onApply = {},
    )
  }
}

@Preview(showBackground = true, widthDp = 800, heightDp = 360)
@Composable
private fun WalletFilterSheetLandscapePreview() {
  PreviewHost(dark = false) {
    val state = sampleWalletState()
    WalletFilterSheetContent(
      initialTab = FilterTab.BANK,
      query = state.query,
      facets = state.facets,
      onQuery = {},
      onApply = {},
    )
  }
}
