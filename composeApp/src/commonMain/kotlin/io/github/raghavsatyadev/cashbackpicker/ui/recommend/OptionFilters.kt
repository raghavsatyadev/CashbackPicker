package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.filter_bank
import io.github.raghavsatyadev.cashbackpicker.resources.filter_cards
import io.github.raghavsatyadev.cashbackpicker.resources.filter_installed
import io.github.raghavsatyadev.cashbackpicker.resources.filter_search_options
import io.github.raghavsatyadev.cashbackpicker.resources.filter_verified
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.ui.filter.ChipRow
import io.github.raghavsatyadev.cashbackpicker.ui.filter.OptionQuery
import io.github.raghavsatyadev.cashbackpicker.ui.filter.OptionSort
import io.github.raghavsatyadev.cashbackpicker.ui.filter.SearchField
import io.github.raghavsatyadev.cashbackpicker.ui.filter.SortChip
import io.github.raghavsatyadev.cashbackpicker.ui.filter.ToggleChip
import io.github.raghavsatyadev.cashbackpicker.ui.filter.label
import org.jetbrains.compose.resources.stringResource

/** Search, filter chips and sort for the "other ways" list. The best pick above it never moves. */
@Composable
fun OptionFilters(query: OptionQuery, onQuery: (OptionQuery) -> Unit, modifier: Modifier = Modifier) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SearchField(query.text, { onQuery(query.copy(text = it)) }, stringResource(Res.string.filter_search_options))
    ChipRow {
      SortChip(query.sort, OptionSort.entries, { it.label() }) { onQuery(query.copy(sort = it)) }
      FundingChip(Funding.RUPAY_CREDIT, stringResource(Res.string.filter_cards), query, onQuery)
      FundingChip(Funding.BANK_ACCOUNT, stringResource(Res.string.filter_bank), query, onQuery)
      ToggleChip(query.installedOnly, stringResource(Res.string.filter_installed)) {
        onQuery(query.copy(installedOnly = !query.installedOnly))
      }
      ToggleChip(query.verifiedOnly, stringResource(Res.string.filter_verified)) {
        onQuery(query.copy(verifiedOnly = !query.verifiedOnly))
      }
    }
  }
}

@Composable
private fun FundingChip(funding: Funding, label: String, query: OptionQuery, onQuery: (OptionQuery) -> Unit) {
  val on = query.funding == funding
  ToggleChip(on, label) { onQuery(query.copy(funding = if (on) null else funding)) }
}
