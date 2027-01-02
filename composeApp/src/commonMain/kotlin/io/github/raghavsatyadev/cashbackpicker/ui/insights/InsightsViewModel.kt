package io.github.raghavsatyadev.cashbackpicker.ui.insights

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.cashbackpicker.data.AppSettings
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.data.indiaDays
import io.github.raghavsatyadev.cashbackpicker.insights.CardInsight
import io.github.raghavsatyadev.cashbackpicker.insights.CardInsights
import io.github.raghavsatyadev.cashbackpicker.insights.Insights
import io.github.raghavsatyadev.cashbackpicker.insights.MonthSummary
import io.github.raghavsatyadev.cashbackpicker.insights.PaymentsCsv
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@Immutable
data class InsightsUiState(
  val month: String = "",
  val summary: MonthSummary? = null,
  /** Names of [MonthSummary.missingAppIds]. */
  val missingAppNames: ImmutableList<String> = persistentListOf(),
  val categories: ImmutableList<Pair<Category, Double>> = persistentListOf(),
  val cards: ImmutableList<CardInsight> = persistentListOf(),
  /** Best-pick streak over every payment, not just this month. */
  val streak: Int = 0,
  /** A streak milestone reached and not yet celebrated; the screen plays the streak animation once. */
  val celebrate: Int? = null,
  val canGoBack: Boolean = false,
  val canGoForward: Boolean = false,
  val hasAnyPayments: Boolean = false,
  val loaded: Boolean = true,
) {
  val monthEmpty: Boolean
    get() = (summary?.count ?: 0) == 0
}

sealed interface InsightsEvent {
  data object PrevMonth : InsightsEvent

  data object NextMonth : InsightsEvent

  data class Celebrated(val milestone: Int) : InsightsEvent
}

/** Month summary, card progress, categories and streak, all worked out on the device. */
@OptIn(ExperimentalTime::class)
class InsightsViewModel(
  private val paymentLog: PaymentLog,
  walletStore: WalletStore,
  catalogs: CatalogRepository,
  private val settingsStore: SettingsStore,
) : ViewModel() {
  private val catalog = MutableStateFlow(catalogs.currentCatalog())
  /** The month picked with the arrows; null follows the current month, past midnight too. */
  private val month = MutableStateFlow<String?>(null)
  private val shownMonth = combine(month, indiaDays()) { picked, day -> (picked ?: day.take(7)) to day }

  val state: StateFlow<InsightsUiState> =
    combine(paymentLog.payments, walletStore.wallet, catalog, shownMonth, settingsStore.settings) {
        payments,
        wallet,
        c,
        (m, _),
        s ->
        buildState(payments, wallet, c, m, s)
      }
      .flowOn(Dispatchers.Default)
      .stateIn(
        viewModelScope,
        SharingStarted.Lazily,
        InsightsUiState(
          month = IndiaTime.monthKey(Clock.System.now().toEpochMilliseconds()),
          hasAnyPayments = paymentLog.payments.value.isNotEmpty(),
          loaded = false,
        ),
      )

  private fun buildState(
    payments: List<LoggedPayment>,
    wallet: Wallet,
    c: Catalog?,
    m: String,
    s: AppSettings,
  ): InsightsUiState {
    val now = Clock.System.now().toEpochMilliseconds()
    val currentMonth = IndiaTime.monthKey(now)
    val inMonth = payments.filter { it.month == m }
    val earliest = payments.minOfOrNull { it.month } ?: currentMonth
    val streak = Insights.streak(payments)
    val summary = Insights.monthSummary(payments, m)
    val merchants = c?.merchants.orEmpty()
    return InsightsUiState(
      month = m,
      summary = summary,
      missingAppNames = summary.missingAppIds.map { c?.app(it)?.name ?: it }.toImmutableList(),
      categories = Insights.byCategory(inMonth) { Insights.effectiveCategory(it, wallet, merchants) }.toImmutableList(),
      cards = c?.let { CardInsights.of(wallet.cards, it, payments, now) }.orEmpty().toImmutableList(),
      streak = streak,
      celebrate = Insights.streakToCelebrate(streak, s.streakCelebrated),
      canGoBack = m > earliest,
      canGoForward = m < currentMonth,
      hasAnyPayments = payments.isNotEmpty(),
    )
  }

  init {
    viewModelScope.launch { catalogs.catalogsOrEmpty.collect { catalog.value = it } }
  }

  fun onEvent(event: InsightsEvent) {
    when (event) {
      InsightsEvent.PrevMonth -> if (state.value.canGoBack) shiftMonth(-1)
      InsightsEvent.NextMonth -> if (state.value.canGoForward) shiftMonth(1)
      is InsightsEvent.Celebrated ->
        settingsStore.update { it.copy(streakCelebrated = maxOf(it.streakCelebrated, event.milestone)) }
    }
  }

  private fun shiftMonth(by: Int) {
    val target = Insights.shiftMonth(state.value.month, by)
    month.value = target.takeIf { it != IndiaTime.monthKey(Clock.System.now().toEpochMilliseconds()) }
  }

  /** Every logged payment as CSV, with card and app names from the catalogue. */
  fun csv(): String {
    val c = catalog.value
    val names = c?.let { cat -> cat.cards.associate { it.id to it.name } + cat.apps.associate { it.id to it.name } }.orEmpty()
    return PaymentsCsv.build(paymentLog.payments.value, names::get)
  }

  fun csvFileName(): String = "cashbackpicker-payments-${IndiaTime.dayKey(Clock.System.now().toEpochMilliseconds())}.csv"
}
