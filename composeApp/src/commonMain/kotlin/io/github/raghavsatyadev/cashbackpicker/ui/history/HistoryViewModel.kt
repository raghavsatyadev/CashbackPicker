package io.github.raghavsatyadev.cashbackpicker.ui.history

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.ui.components.paymentNames
import io.github.raghavsatyadev.cashbackpicker.ui.filter.HistoryQuery
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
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
}

/** Every logged payment, searchable and sortable. */
class HistoryViewModel(private val paymentLog: PaymentLog, catalogs: CatalogRepository) : ViewModel() {
  private val catalog = MutableStateFlow<Catalog?>(null)
  private val query = MutableStateFlow(HistoryQuery())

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

  fun onEvent(event: HistoryEvent) {
    when (event) {
      is HistoryEvent.Query -> query.value = event.query
      is HistoryEvent.Update -> paymentLog.update(event.payment)
      is HistoryEvent.Delete -> paymentLog.remove(event.payment.id)
      is HistoryEvent.Restore -> paymentLog.restore(event.payment)
    }
  }
}
