package io.github.raghavsatyadev.cashbackpicker.ui.lookup

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.lookup.LookupMode
import io.github.raghavsatyadev.cashbackpicker.lookup.LookupRanking
import io.github.raghavsatyadev.cashbackpicker.lookup.MerchantChannel
import io.github.raghavsatyadev.cashbackpicker.lookup.MerchantLookupEngine
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantClassifier
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantContext
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantSuggestion
import io.github.raghavsatyadev.cashbackpicker.merchant.search
import io.github.raghavsatyadev.cashbackpicker.platform.InstalledApp
import io.github.raghavsatyadev.cashbackpicker.rules.AppMatcher
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class LookupUiState(
  val query: String = "",
  val amountText: String = "",
  val suggestions: ImmutableList<MerchantSuggestion> = persistentListOf(),
  /** What is being ranked: the tapped brand, the best match for [query], or a kind of spend (blank label). */
  val merchant: MerchantSuggestion? = null,
  val mode: LookupMode = LookupMode.POS,
  val ranking: LookupRanking = LookupRanking(),
  val hasCards: Boolean = true,
  /** False until the catalogue is loaded. */
  val ready: Boolean = true,
  val availableContexts: ImmutableList<MerchantContext> = persistentListOf(),
  val selectedContextId: String? = null,
) {
  val amount: Double?
    get() = amountText.toDoubleOrNull()?.takeIf { it > 0 }
}

sealed interface LookupEvent {
  data class Query(val text: String) : LookupEvent

  data class Pick(val merchant: MerchantSuggestion) : LookupEvent

  data class PickCategory(val category: Category) : LookupEvent

  data class Amount(val text: String) : LookupEvent

  data class Mode(val mode: LookupMode) : LookupEvent

  data class PickContext(val contextId: String) : LookupEvent

  data class InstalledApps(val apps: List<InstalledApp>) : LookupEvent
}

class LookupViewModel(
  catalogs: CatalogRepository,
  walletStore: WalletStore,
  paymentLog: PaymentLog,
  startCategory: Category? = null,
) : ViewModel() {
  private var catalog: Catalog? = catalogs.currentCatalog()
  private var wallet: Wallet = walletStore.wallet.value
  private var payments: List<LoggedPayment> = paymentLog.payments.value
  private var installed: List<InstalledApp> = emptyList()
  private var picked: MerchantSuggestion? = startCategory?.let { MerchantSuggestion(null, "", it) }
  private var modeOverride: LookupMode? = null
  private var contextOverride: String? = null

  private val _state = MutableStateFlow(derive(LookupUiState()))
  val state: StateFlow<LookupUiState> = _state.asStateFlow()

  init {
    viewModelScope.launch {
      combine(catalogs.catalogs, walletStore.wallet, paymentLog.payments) { c, w, p -> Triple(c, w, p) }
        .collect { (c, w, p) ->
          catalog = c
          wallet = w
          payments = p
          _state.update(::derive)
        }
    }
  }

  fun onEvent(event: LookupEvent) {
    val current = _state.value
    val next =
      when (event) {
        is LookupEvent.Query -> {
          picked = null
          modeOverride = null
          contextOverride = null
          current.copy(query = event.text)
        }
        is LookupEvent.Pick -> {
          picked = event.merchant
          modeOverride = null
          contextOverride = null
          current.copy(query = event.merchant.label)
        }
        is LookupEvent.PickCategory -> {
          picked = MerchantSuggestion(null, "", event.category)
          modeOverride = null
          contextOverride = null
          current.copy(query = "")
        }
        is LookupEvent.Amount -> current.copy(amountText = event.text.filter { it.isDigit() || it == '.' }.take(9))
        is LookupEvent.Mode -> {
          modeOverride = event.mode
          current
        }
        is LookupEvent.PickContext -> {
          contextOverride = event.contextId
          current
        }
        is LookupEvent.InstalledApps -> {
          installed = event.apps
          current
        }
      }
    _state.value = derive(next)
  }

  @OptIn(ExperimentalTime::class)
  private fun derive(state: LookupUiState): LookupUiState {
    val catalog = catalog
    val suggestions = MerchantClassifier.search(state.query, catalog?.merchants.orEmpty())
    val merchant = picked ?: suggestions.firstOrNull()
    val entry = MerchantClassifier.entryById(merchant?.entryId, catalog?.merchants.orEmpty())
    val contexts = entry?.contexts.orEmpty()
    val activeCtx = entry?.contextById(contextOverride) ?: entry?.defaultContext()
    val mode =
      modeOverride
        ?: merchant?.let { MerchantChannel.defaultFor(it.entryId, activeCtx?.category ?: it.category, it.mcc) }
        ?: state.mode
    val ranking =
      if (catalog == null || merchant == null) {
        LookupRanking()
      } else {
        MerchantLookupEngine.rank(
          query = state.query,
          resolvedMerchant = merchant,
          category = activeCtx?.category ?: merchant.category,
          amount = state.amount,
          mode = mode,
          wallet = wallet,
          catalog = catalog,
          payments = payments,
          installed = AppMatcher.resolve(catalog, installed),
          nowMs = Clock.System.now().toEpochMilliseconds(),
          spendContextId = activeCtx?.id,
        )
      }
    return state.copy(
      suggestions = suggestions.toImmutableList(),
      merchant = merchant,
      mode = mode,
      ranking = ranking,
      hasCards = wallet.cards.isNotEmpty(),
      ready = catalog != null,
      availableContexts = contexts.toImmutableList(),
      selectedContextId = activeCtx?.id,
    )
  }
}
