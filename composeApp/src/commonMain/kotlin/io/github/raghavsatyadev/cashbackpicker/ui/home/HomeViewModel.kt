package io.github.raghavsatyadev.cashbackpicker.ui.home

import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.data.indiaDays
import io.github.raghavsatyadev.cashbackpicker.lookup.LookupCardResult
import io.github.raghavsatyadev.cashbackpicker.lookup.MerchantChannel
import io.github.raghavsatyadev.cashbackpicker.lookup.MerchantLookupEngine
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.MccCategories
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantSuggestion
import io.github.raghavsatyadev.cashbackpicker.platform.InstalledApp
import io.github.raghavsatyadev.cashbackpicker.rules.AppMatcher
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.CardMotif
import io.github.raghavsatyadev.cashbackpicker.rules.CatalogDiff
import io.github.raghavsatyadev.cashbackpicker.track.DismissTag
import io.github.raghavsatyadev.cashbackpicker.track.PendingStore
import io.github.raghavsatyadev.cashbackpicker.track.PendingTxn
import io.github.raghavsatyadev.cashbackpicker.track.Tracker
import io.github.raghavsatyadev.cashbackpicker.ui.components.paymentNames
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** An owned card as the tracking sheets show it. */
@Immutable
data class CardChoice(
  val id: String,
  val name: String,
  val issuer: String,
  val network: String,
  val artColor: String?,
  val last4: String?,
  val artAccentColor: String? = null,
  val artMotif: CardMotif = CardMotif.CLASSIC,
  val portrait: Boolean = false,
)

@Immutable
data class HomeUiState(
  val earnedThisMonth: Double = 0.0,
  val paymentsThisMonth: Int = 0,
  val recent: ImmutableList<LoggedPayment> = persistentListOf(),
  /** Card and app names by id, for the "card · app" line on each recent payment. */
  val names: ImmutableMap<String, String> = persistentMapOf(),
  val walletEmpty: Boolean = true,
  /** True until the card list is downloaded: no best card can be picked, whatever the wallet holds. */
  val catalogMissing: Boolean = false,
  /** Alerts waiting for "Is this yours?". */
  val pending: ImmutableList<PendingTxn> = persistentListOf(),
  val cards: ImmutableList<CardChoice> = persistentListOf(),
  /** What the last catalogue download changed, until the user has seen it. */
  val catalogDiff: CatalogDiff? = null,
  /** Quick category currently ranked for the hero "#1 Best Card" recommendation. */
  val selectedCategory: Category = Category.DINING,
  /** Top recommended card for [selectedCategory], or null when wallet has no matching card. */
  val topPick: LookupCardResult? = null,
  /** Count of additional owned cards that also earn rewards for [selectedCategory]. */
  val runnerUpCount: Int = 0,
  /** Count of similar alerts auto-cleared by the latest feedback tag (0 = hide notice). */
  val lastTrainedCleared: Int = 0,
  /** A reward just logged from Home, flying to its card or landed there. */
  val coin: HomeCoin? = null,
)

sealed interface HomeEvent {
  data class Confirm(val pendingId: String, val cardId: String) : HomeEvent

  data class Dismiss(val pendingId: String, val tag: DismissTag) : HomeEvent

  data object ClearReviewNotice : HomeEvent

  /** A card payment made outside the app, entered by hand. */
  data class AddManual(val cardId: String, val amount: Double, val note: String?) : HomeEvent

  data object DismissDiff : HomeEvent

  data class SelectCategory(val category: Category) : HomeEvent

  data class InstalledApps(val apps: List<InstalledApp>) : HomeEvent

  data class CoinLanded(val id: Long) : HomeEvent
}

sealed interface HomeEffect {
  data object SavedNoReward : HomeEffect
}

/**
 * Powers the focused hero Home screen: instant #1 best card for the selected quick category,
 * plus compact monthly total, pending alerts, and catalogue update notices.
 */
class HomeViewModel(
  private val paymentLog: PaymentLog,
  walletStore: WalletStore,
  pendingStore: PendingStore,
  private val tracker: Tracker,
  private val catalogs: CatalogRepository,
) : ViewModel() {
  private val selectedCategory = MutableStateFlow<Category?>(null)
  private val installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
  private val lastTrainedCleared = MutableStateFlow(0)

  private data class HeroInputs(
    val category: Category?,
    val installed: List<InstalledApp>,
    val diff: CatalogDiff?,
    val trainedCleared: Int,
    /** Unused by the state itself; a new day makes it work out the month and caps again. */
    val day: String,
  )

  private val heroInputs =
    combine(selectedCategory, installedApps, catalogs.pendingDiff, lastTrainedCleared, indiaDays()) {
      cat,
      apps,
      diff,
      cleared,
      day ->
      HeroInputs(cat, apps, diff, cleared, day)
    }

  private val coin = MutableStateFlow<HomeCoin?>(null)
  private val logging = Mutex()
  private val _effects = Channel<HomeEffect>(Channel.BUFFERED)
  val effects: Flow<HomeEffect> = _effects.receiveAsFlow()

  @OptIn(ExperimentalTime::class)
  private val ranked =
    combine(paymentLog.payments, walletStore.wallet, pendingStore.pending, catalogs.catalogsOrEmpty, heroInputs) {
        payments,
        wallet,
        pending,
        catalog,
        (category, installed, diff, trainedCleared) ->
        val nowMs = Clock.System.now().toEpochMilliseconds()
        val month = IndiaTime.monthKey(nowMs)
        val thisMonth = payments.filter { it.month == month }
        val activeCategory = category ?: defaultCategoryFor(payments)
        val ranking =
          if (wallet.cards.isEmpty()) {
            null
          } else {
            val mode = MerchantChannel.defaultFor(null, activeCategory)
            MerchantLookupEngine.rank(
              query = "",
              resolvedMerchant = MerchantSuggestion(null, "", activeCategory),
              category = activeCategory,
              amount = null,
              mode = mode,
              wallet = wallet,
              catalog = catalog,
              payments = payments,
              installed = AppMatcher.resolve(catalog, installed),
              nowMs = nowMs,
            )
          }
        HomeUiState(
          earnedThisMonth = thisMonth.sumOf { it.earned },
          paymentsThisMonth = thisMonth.size,
          recent = payments.take(RECENT).toImmutableList(),
          names = catalog.paymentNames().toImmutableMap(),
          // Saved apps alone can't be ranked without the card list, so ask for cards, not a retry.
          walletEmpty = wallet.cards.isEmpty() && (wallet.apps.isEmpty() || catalog.version == 0),
          catalogMissing = catalog.version == 0,
          pending = pending.sortedByDescending { it.atEpochMs }.toImmutableList(),
          cards =
            wallet.cards
              .mapNotNull { owned ->
                val card = catalog.card(owned.cardId) ?: return@mapNotNull null
                if (card.kind == CardKind.BANK_ACCOUNT) return@mapNotNull null
                CardChoice(
                  card.id,
                  card.name,
                  card.issuer,
                  card.displayNetwork(owned),
                  card.artColor,
                  owned.displayLast4,
                  card.artAccentColor,
                  card.artMotif,
                  card.portrait,
                )
              }
              .toImmutableList(),
          catalogDiff = diff,
          selectedCategory = activeCategory,
          topPick = ranking?.results?.firstOrNull(),
          runnerUpCount = ((ranking?.results?.size ?: 0) - 1).coerceAtLeast(0),
          lastTrainedCleared = trainedCleared,
        )
      }

  val state: StateFlow<HomeUiState> =
    combine(ranked, coin) { shown, flying -> shown.copy(coin = flying) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

  init {
    // Alerts queued before their bank + last four was matched get logged now.
    viewModelScope.launch {
      tracker.autoApproveKnown()
      catalogs.catalogs.distinctUntilChangedBy { it.version }.collect {
        withContext(Dispatchers.Default) { tracker.settleCaps() }
      }
    }
  }

  @OptIn(ExperimentalTime::class)
  fun onEvent(event: HomeEvent) {
    when (event) {
      is HomeEvent.Confirm -> {
        lastTrainedCleared.value = 0
        logAndReward(event.cardId) { tracker.confirm(event.pendingId, event.cardId) }
      }
      is HomeEvent.Dismiss -> {
        val removed = tracker.dismiss(event.pendingId, event.tag)
        lastTrainedCleared.value = if (event.tag.trainsSuppression && removed > 1) removed else 0
      }
      HomeEvent.ClearReviewNotice -> lastTrainedCleared.value = 0
      HomeEvent.DismissDiff -> catalogs.dismissDiff()
      is HomeEvent.SelectCategory -> selectedCategory.value = event.category
      is HomeEvent.InstalledApps -> installedApps.value = event.apps
      is HomeEvent.AddManual ->
        logAndReward(event.cardId) {
          tracker.addManual(event.cardId, event.amount, event.note, Clock.System.now().toEpochMilliseconds())
        }
      is HomeEvent.CoinLanded ->
        coin.update { if (it?.id == event.id) it.copy(landed = true) else it }
    }
  }

  /**
   * Runs [log] and sends a coin for whatever it earned this month. The total on screen is held from
   * before the write, and released again if nothing was earned.
   */
  @OptIn(ExperimentalTime::class)
  private fun logAndReward(cardId: String, log: suspend () -> Unit) {
    val now = Clock.System.now().toEpochMilliseconds()
    val waiting = coin.value?.takeUnless { it.landed }
    // One coin for spends on two cards belongs to neither card's bar.
    coin.value =
      waiting?.let { if (it.cardId == cardId) it else it.copy(cardId = "") }
        ?: HomeCoin(now, cardId, state.value.earnedThisMonth)
    viewModelScope.launch {
      logging.withLock {
        var earned = 0.0
        var written = false
        try {
          val before = paymentLog.getAllFromDb().mapTo(HashSet()) { it.id }
          log()
          val month = IndiaTime.monthKey(now)
          val added = paymentLog.getAllFromDb().filter { it.id !in before }
          written = added.isNotEmpty()
          earned = added.filter { it.month == month }.sumOf { it.earned }
        } finally {
          coin.update { current ->
            current?.let {
              val total = it.earned + earned
              if (total > 0.0) it.copy(earned = total) else null
            }
          }
          if (written && earned == 0.0) {
            _effects.trySend(HomeEffect.SavedNoReward)
          }
        }
      }
    }
  }

  private fun defaultCategoryFor(payments: List<LoggedPayment>): Category {
    val fallback = HOME_QUICK_CATEGORIES.first()
    if (payments.size < MIN_PAYMENTS_FOR_DEFAULT_CATEGORY) return fallback
    val counts =
      payments
        .mapNotNull { it.category ?: MccCategories.of(it.mcc) }
        .filter { it in HOME_QUICK_CATEGORIES }
        .groupingBy { it }
        .eachCount()
    if (counts.isEmpty()) return fallback
    return HOME_QUICK_CATEGORIES.maxBy { counts[it] ?: 0 }
  }

  private companion object {
    const val RECENT = 5
    const val MIN_PAYMENTS_FOR_DEFAULT_CATEGORY = 3
  }
}
