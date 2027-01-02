package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.insights.CardInsight
import io.github.raghavsatyadev.cashbackpicker.insights.CardInsights
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.platform.InstalledApp
import io.github.raghavsatyadev.cashbackpicker.rules.AppMatcher
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import io.github.raghavsatyadev.cashbackpicker.rules.PayApp
import io.github.raghavsatyadev.cashbackpicker.ui.filter.WalletFacets
import io.github.raghavsatyadev.cashbackpicker.ui.filter.WalletQuery
import kotlin.time.Clock
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val RECENT_PER_CARD = 4

@Immutable
data class WalletUiState(
  val catalog: Catalog? = null,
  val wallet: Wallet = Wallet(),
  /** Catalog app ids found on this phone. */
  val installedIds: ImmutableSet<String> = persistentSetOf(),
  val query: WalletQuery = WalletQuery(),
  /** The cards the user owns, in wallet order. */
  val ownedCards: ImmutableList<CardProduct> = persistentListOf(),
  /** Catalogue cards not owned (no version of the group either), after search, filters and sort. */
  val cards: ImmutableList<CardProduct> = persistentListOf(),
  val apps: ImmutableList<PayApp> = persistentListOf(),
  /** Live shopping-app faceted counts for every filter dimension. */
  val facets: WalletFacets = WalletFacets(),
  /** Spend on each owned card this card year, logged plus entered. */
  val yearSpend: ImmutableMap<String, Double> = persistentMapOf(),
  /** Cap, milestone and fee standing of each owned card, for the details under the shelf. */
  val cardInsights: ImmutableMap<String, CardInsight> = persistentMapOf(),
  val earnedThisMonthByCard: ImmutableMap<String, Double> = persistentMapOf(),
  /** The latest few payments logged on each card, newest first. */
  val recentByCard: ImmutableMap<String, ImmutableList<LoggedPayment>> = persistentMapOf(),
  val appNames: ImmutableMap<String, String> = persistentMapOf(),
  val merchantNames: ImmutableMap<String, String> = persistentMapOf(),
  val loaded: Boolean = true,
)

sealed interface WalletEvent {
  data class InstalledApps(val apps: List<InstalledApp>) : WalletEvent

  data class ToggleCard(val cardId: String) : WalletEvent

  /** Switches an owned card to another version of it. */
  data class SelectVariant(val fromId: String, val toId: String) : WalletEvent

  data class CardRate(val cardId: String, val rate: Double?) : WalletEvent

  data class YearStart(val cardId: String, val month: Int?, val day: Int? = null) : WalletEvent

  data class SpentElsewhere(val cardId: String, val amount: Double?) : WalletEvent

  data class StatementDay(val cardId: String, val day: Int?) : WalletEvent

  data class CreditLimit(val cardId: String, val limit: Double?) : WalletEvent

  data class SelectNetworks(val cardId: String, val networks: List<String>) : WalletEvent

  data class DueDay(val cardId: String, val day: Int?) : WalletEvent

  data class PointValue(val cardId: String, val value: Double?) : WalletEvent

  data class LifetimeFree(val cardId: String, val free: Boolean) : WalletEvent

  /** Adds or updates a card the user built. */
  data class SaveCustomCard(val card: CardProduct) : WalletEvent

  data class DeleteCustomCard(val cardId: String) : WalletEvent

  data class ToggleApp(val appId: String) : WalletEvent

  data class AppRate(val appId: String, val rate: Double?, val peopleToo: Boolean) : WalletEvent

  data class Query(val query: WalletQuery) : WalletEvent
}

class WalletViewModel(
  catalogs: CatalogRepository,
  private val store: WalletStore,
  paymentLog: PaymentLog,
) : ViewModel() {
  private val catalog = MutableStateFlow(catalogs.currentCatalog())
  private val installed = MutableStateFlow<List<InstalledApp>>(emptyList())
  private val query = MutableStateFlow(WalletQuery())

  val state: StateFlow<WalletUiState> =
    combine(catalog, store.wallet, installed, query, paymentLog.payments) { c, w, apps, q, payments ->
        buildState(c, w, apps, q, payments)
      }
      .flowOn(Dispatchers.Default)
      .stateIn(
        viewModelScope,
        SharingStarted.Lazily,
        WalletUiState(catalog = catalog.value, wallet = store.wallet.value, loaded = false),
      )

  private fun buildState(
    c: Catalog?,
    w: Wallet,
    apps: List<InstalledApp>,
    q: WalletQuery,
    payments: List<LoggedPayment>,
  ): WalletUiState {
    val ids = c?.let { AppMatcher.resolve(it, apps).keys } ?: emptySet()
    val nowMs = Clock.System.now().toEpochMilliseconds()
    val month = IndiaTime.monthKey(nowMs)
    val byCard = payments.filter { it.cardId != null }.groupBy { it.cardId.orEmpty() }
    return WalletUiState(
      catalog = c,
      wallet = w,
      installedIds = ids.toImmutableSet(),
      query = q,
      ownedCards = c?.let { cat -> w.cards.mapNotNull { cat.card(it.cardId) } }.orEmpty().toImmutableList(),
      cards =
        c?.let { cat ->
            q.cards(cat.cards, w, cat.groups).filter { card -> cat.variantsOf(card).none { w.ownsCard(it.id) } }
          }
          .orEmpty()
          .toImmutableList(),
      apps = c?.let { q.apps(it.apps, w, ids) }.orEmpty().toImmutableList(),
      facets = c?.let { WalletFacets.compute(it, w, ids, q) } ?: WalletFacets(),
      yearSpend = Milestones.yearSpend(w.cards, payments, nowMs).toImmutableMap(),
      cardInsights =
        c?.let { cat -> CardInsights.of(w.cards, cat, payments, nowMs).associateBy { it.cardId } }
          .orEmpty()
          .toImmutableMap(),
      earnedThisMonthByCard =
        byCard.mapValues { (_, list) -> list.filter { it.month == month }.sumOf { it.earned } }.toImmutableMap(),
      recentByCard =
        byCard
          .mapValues { (_, list) -> list.sortedByDescending { it.atEpochMs }.take(RECENT_PER_CARD).toImmutableList() }
          .toImmutableMap(),
      appNames = c?.apps?.associate { it.id to it.name }.orEmpty().toImmutableMap(),
      merchantNames = c?.let { merchantNames(it.merchants) }.orEmpty().toImmutableMap(),
    )
  }

  init {
    viewModelScope.launch {
      catalogs.catalogsOrEmpty.collect {
        if (it.version > 0) store.keepOneVariant(it)
        catalog.value = it
      }
    }
  }

  fun onEvent(event: WalletEvent) {
    when (event) {
      is WalletEvent.InstalledApps -> installed.value = event.apps
      is WalletEvent.Query -> query.value = event.query
      else -> store.apply(event)
    }
  }
}

/** Applies a wallet edit; shared by Wallet and first-run setup. View-only events are ignored. */
internal fun WalletStore.apply(event: WalletEvent, nowMs: Long = Clock.System.now().toEpochMilliseconds()) {
  when (event) {
    is WalletEvent.ToggleCard -> toggleCard(event.cardId)
    is WalletEvent.SelectVariant -> selectVariant(event.fromId, event.toId)
    is WalletEvent.CardRate -> setCardRate(event.cardId, event.rate)
    is WalletEvent.YearStart -> setCardYearStart(event.cardId, event.month, event.day, nowMs)
    is WalletEvent.SpentElsewhere -> setSpentElsewhere(event.cardId, event.amount, nowMs)
    is WalletEvent.StatementDay -> setStatementDay(event.cardId, event.day)
    is WalletEvent.CreditLimit -> setCreditLimit(event.cardId, event.limit)
    is WalletEvent.SelectNetworks -> setNetworks(event.cardId, event.networks)
    is WalletEvent.DueDay -> setDueDay(event.cardId, event.day)
    is WalletEvent.PointValue -> setPointValue(event.cardId, event.value)
    is WalletEvent.LifetimeFree -> setLifetimeFree(event.cardId, event.free)
    is WalletEvent.SaveCustomCard -> saveCustomCard(event.card)
    is WalletEvent.DeleteCustomCard -> deleteCustomCard(event.cardId)
    is WalletEvent.ToggleApp -> toggleApp(event.appId)
    is WalletEvent.AppRate -> setAppBankRate(event.appId, event.rate, event.peopleToo)
    is WalletEvent.InstalledApps, is WalletEvent.Query -> Unit
  }
}
