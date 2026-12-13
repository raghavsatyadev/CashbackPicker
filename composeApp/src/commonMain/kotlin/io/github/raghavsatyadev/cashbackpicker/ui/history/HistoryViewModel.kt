package io.github.raghavsatyadev.cashbackpicker.ui.history

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.track.ReconcileMatch
import io.github.raghavsatyadev.cashbackpicker.track.StatementReadResult
import io.github.raghavsatyadev.cashbackpicker.track.StatementReconciler
import io.github.raghavsatyadev.cashbackpicker.ui.components.paymentNames
import io.github.raghavsatyadev.cashbackpicker.ui.filter.HistoryQuery
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class HistoryUiState(
  val query: HistoryQuery = HistoryQuery(),
  /** Payments after search, filters and sort. */
  val payments: ImmutableList<LoggedPayment> = persistentListOf(),
  /** True when the log has anything at all, so "no match" and "nothing yet" read differently. */
  val hasAny: Boolean = false,
  /** Months that have payments, newest first. */
  val months: ImmutableList<String> = persistentListOf(),
  /** Card and app names by id. */
  val names: ImmutableMap<String, String> = persistentMapOf(),
) {
  val totalEarned: Double
    get() = payments.sumOf { it.earned }

  val totalSpent: Double
    get() = payments.sumOf { it.amount }
}

sealed interface HistoryEvent {
  data class Query(val query: HistoryQuery) : HistoryEvent

  data class Update(val payment: LoggedPayment) : HistoryEvent

  data class Delete(val payment: LoggedPayment) : HistoryEvent

  /** Undo of [Delete]. */
  data class Restore(val payment: LoggedPayment) : HistoryEvent

  data class ImportReading(val reading: Boolean) : HistoryEvent

  data class ImportResult(val result: StatementReadResult) : HistoryEvent

  data class ToggleImportMatch(val paymentId: String) : HistoryEvent

  data object SelectAllImportMatches : HistoryEvent

  data object ClearImportMatches : HistoryEvent

  data object ResetImport : HistoryEvent

  data class ApplyReconcile(val matches: List<ReconcileMatch>) : HistoryEvent
}

/** Every logged payment, searchable and sortable. */
class HistoryViewModel(private val paymentLog: PaymentLog, catalogs: CatalogRepository) : ViewModel() {
  private val catalog = MutableStateFlow<Catalog?>(null)
  private val query = MutableStateFlow(HistoryQuery())
  private val _importState = MutableStateFlow(StatementImportUiState())

  val importState: StateFlow<StatementImportUiState> = _importState.asStateFlow()

  val state: StateFlow<HistoryUiState> =
    combine(paymentLog.payments, catalog, query) { payments, c, q ->
        val names = c?.paymentNames().orEmpty()
        HistoryUiState(
          query = q,
          payments = q.apply(payments, names::get).toImmutableList(),
          hasAny = payments.isNotEmpty(),
          months = payments.map { it.month }.distinct().sortedDescending().toImmutableList(),
          names = names.toImmutableMap(),
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

  init {
    viewModelScope.launch { catalogs.catalogs.collect { catalog.value = it } }
  }

  fun applySelectedImport(): Int {
    val current = _importState.value
    val selected = current.matches.filter { it.payment.id in current.selectedIds }
    if (selected.isEmpty()) return 0
    val updated = applyMatches(selected)
    _importState.value = StatementImportUiState()
    return updated
  }

  fun onEvent(event: HistoryEvent) {
    when (event) {
      is HistoryEvent.Query -> query.value = event.query
      is HistoryEvent.Update -> paymentLog.update(event.payment)
      is HistoryEvent.Delete -> paymentLog.remove(event.payment.id)
      is HistoryEvent.Restore -> paymentLog.restore(event.payment)
      is HistoryEvent.ImportReading ->
        _importState.update { it.copy(reading = event.reading, failure = if (event.reading) null else it.failure) }
      is HistoryEvent.ImportResult -> handleImportResult(event.result)
      is HistoryEvent.ToggleImportMatch ->
        _importState.update { s ->
          val next =
            if (event.paymentId in s.selectedIds) s.selectedIds - event.paymentId
            else s.selectedIds + event.paymentId
          s.copy(selectedIds = next.toImmutableSet())
        }
      HistoryEvent.SelectAllImportMatches ->
        _importState.update { s -> s.copy(selectedIds = s.matches.map { it.payment.id }.toImmutableSet()) }
      HistoryEvent.ClearImportMatches ->
        _importState.update { s -> s.copy(selectedIds = persistentSetOf()) }
      HistoryEvent.ResetImport -> _importState.value = StatementImportUiState()
      is HistoryEvent.ApplyReconcile -> applyMatches(event.matches)
    }
  }

  private fun handleImportResult(result: StatementReadResult) {
    when (result) {
      is StatementReadResult.Unavailable ->
        _importState.value = StatementImportUiState(failure = result.reason)
      is StatementReadResult.Text -> {
        val parsed = StatementReconciler.parse(result.content)
        val matches = StatementReconciler.reconcile(paymentLog.payments.value, parsed)
        _importState.value =
          StatementImportUiState(
            fileName = result.displayName,
            parsedLoaded = true,
            matches = matches.toImmutableList(),
            selectedIds = matches.map { it.payment.id }.toImmutableSet(),
          )
      }
    }
  }

  private fun applyMatches(matches: List<ReconcileMatch>): Int {
    val updates =
      matches.associate { m ->
        m.payment.id to { p: LoggedPayment ->
          p.copy(
            payeeName = m.proposedPayee ?: p.payeeName,
            earned = m.proposedEarned ?: p.earned,
          )
        }
      }
    return paymentLog.updateAll(updates)
  }
}
