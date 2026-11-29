package io.github.raghavsatyadev.cashbackpicker.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.back
import io.github.raghavsatyadev.cashbackpicker.resources.filter_bank
import io.github.raghavsatyadev.cashbackpicker.resources.filter_cards
import io.github.raghavsatyadev.cashbackpicker.resources.filter_search_history
import io.github.raghavsatyadev.cashbackpicker.resources.empty_history_body
import io.github.raghavsatyadev.cashbackpicker.resources.empty_history_title
import io.github.raghavsatyadev.cashbackpicker.resources.history_summary
import io.github.raghavsatyadev.cashbackpicker.resources.history_title
import io.github.raghavsatyadev.cashbackpicker.resources.ic_arrow_back_filled
import io.github.raghavsatyadev.cashbackpicker.resources.option_any_app
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.ui.components.EmptyState
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.filter.ChipRow
import io.github.raghavsatyadev.cashbackpicker.ui.filter.HistoryQuery
import io.github.raghavsatyadev.cashbackpicker.ui.filter.HistorySort
import io.github.raghavsatyadev.cashbackpicker.ui.filter.NoMatch
import io.github.raghavsatyadev.cashbackpicker.ui.filter.SearchField
import io.github.raghavsatyadev.cashbackpicker.ui.filter.SortChip
import io.github.raghavsatyadev.cashbackpicker.ui.filter.ToggleChip
import io.github.raghavsatyadev.cashbackpicker.ui.filter.label
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.staggerIn
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun HistoryScreen(viewModel: HistoryViewModel, onBack: () -> Unit) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  HistoryContent(state, onQuery = { viewModel.onEvent(HistoryEvent.Query(it)) }, onBack = onBack)
}

@Composable
fun HistoryContent(state: HistoryUiState, onQuery: (HistoryQuery) -> Unit, onBack: () -> Unit) {
  val q = state.query
  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(stringResource(Res.string.history_title)) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(painterResource(Res.drawable.ic_arrow_back_filled), stringResource(Res.string.back))
          }
        },
      )
    }
  ) { padding ->
    LazyColumn(
      contentPadding =
        PaddingValues(
          start = 16.dp,
          end = 16.dp,
          top = padding.calculateTopPadding(),
          bottom = padding.calculateBottomPadding() + 24.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (!state.hasAny) {
        item(key = "empty") {
          EmptyState(
            lottie = LottieFiles.EMPTY_HISTORY,
            title = stringResource(Res.string.empty_history_title),
            body = stringResource(Res.string.empty_history_body),
            modifier = Modifier.padding(vertical = 24.dp),
          )
        }
        return@LazyColumn
      }
      item(key = "search") {
        SearchField(q.text, { onQuery(q.copy(text = it)) }, stringResource(Res.string.filter_search_history))
      }
      item(key = "chips") {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          ChipRow {
            SortChip(q.sort, HistorySort.entries, { it.label() }) { onQuery(q.copy(sort = it)) }
            FundingChip(Funding.RUPAY_CREDIT, stringResource(Res.string.filter_cards), q, onQuery)
            FundingChip(Funding.BANK_ACCOUNT, stringResource(Res.string.filter_bank), q, onQuery)
          }
          if (state.months.size > 1) {
            ChipRow {
              state.months.forEach { month ->
                ToggleChip(q.month == month, month) {
                  onQuery(q.copy(month = if (q.month == month) null else month))
                }
              }
            }
          }
        }
      }
      item(key = "summary") { Summary(state) }
      if (state.payments.isEmpty()) {
        item(key = "no-match") { NoMatch(onReset = { onQuery(HistoryQuery()) }) }
      }
      items(state.payments, key = { it.id }) { p ->
        PaymentRow(p, state.names, Modifier.animateItem().staggerIn(0))
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun HistoryLightPreview() {
  PreviewHost(dark = false) {
    HistoryContent(state = sampleHistoryState(), onQuery = {}, onBack = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun HistoryDarkPreview() {
  PreviewHost(dark = true) {
    HistoryContent(state = sampleHistoryState(), onQuery = {}, onBack = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun HistoryEmptyPreview() {
  PreviewHost(dark = false) {
    HistoryContent(state = HistoryUiState(hasAny = false), onQuery = {}, onBack = {})
  }
}

private fun sampleHistoryState() =
  HistoryUiState(
    payments = PreviewFixtures.samplePayments,
    hasAny = true,
    months = persistentListOf("2026-11", "2026-10"),
    names = PreviewFixtures.sampleNames,
  )

@Composable
private fun FundingChip(funding: Funding, label: String, q: HistoryQuery, onQuery: (HistoryQuery) -> Unit) {
  val on = q.funding == funding
  ToggleChip(on, label) { onQuery(q.copy(funding = if (on) null else funding)) }
}

@Composable
private fun Summary(state: HistoryUiState) {
  Surface(
    color = MaterialTheme.colorScheme.primaryContainer,
    shape = MaterialTheme.shapes.extraLarge,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
      Text(
        stringResource(
          Res.string.history_summary,
          state.payments.size.toString(),
          formatRupees(state.totalSpent, paise = false),
        ),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.weight(1f),
      )
      Text(
        "+" + formatRupees(state.totalEarned),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
      )
    }
  }
}

@Composable
private fun PaymentRow(p: LoggedPayment, names: Map<String, String>, modifier: Modifier) {
  val via =
    listOfNotNull(p.cardId?.let { names[it] ?: it }, p.appId?.let { names[it] ?: it })
      .ifEmpty { listOf(stringResource(Res.string.option_any_app)) }
      .joinToString(" · ")
  ListItem(
    modifier = modifier,
    headlineContent = { Text(p.payeeName ?: p.payeeVpa, maxLines = 1) },
    supportingContent = { Text("${IndiaTime.dayKey(p.atEpochMs)} · ${formatRupees(p.amount)}\n$via", maxLines = 2) },
    trailingContent = {
      Text("+" + formatRupees(p.earned), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
    },
    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
  )
}
