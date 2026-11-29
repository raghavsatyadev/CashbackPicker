package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.cashbackpicker.data.CatalogConfig
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.smart.FeeValue
import io.github.raghavsatyadev.cashbackpicker.smart.FeeValues
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.ReportLink
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

@Immutable
data class CardDetailUiState(
  val loading: Boolean = true,
  val card: CardProduct? = null,
  /** Null when the card isn't in the wallet; the point override needs it owned. */
  val owned: OwnedCard? = null,
  /** App id to display name, for "Through Kiwi". */
  val appNames: ImmutableMap<String, String> = persistentMapOf(),
  val catalogVersion: Int = 0,
  /** Rewards minus fee this card year; only for an owned card. */
  val feeValue: FeeValue? = null,
)

/** One catalogue card with its rules, where each came from, and the user's point value. */
class CardDetailViewModel(
  private val cardId: String,
  catalogs: CatalogRepository,
  private val store: WalletStore,
  private val config: CatalogConfig,
  paymentLog: PaymentLog,
) : ViewModel() {
  @OptIn(ExperimentalTime::class)
  val state: StateFlow<CardDetailUiState> =
    combine(catalogs.catalogs, store.wallet, paymentLog.payments) { catalog, wallet, payments ->
        val card = catalog.card(cardId)
        val owned = wallet.cards.firstOrNull { it.cardId == cardId }
        val now = Clock.System.now().toEpochMilliseconds()
        CardDetailUiState(
          loading = false,
          card = card,
          owned = owned,
          feeValue = if (card != null && owned != null) FeeValues.of(card, owned, payments, now) else null,
          appNames = catalog.apps.associate { it.id to it.name }.toImmutableMap(),
          catalogVersion = catalog.version,
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CardDetailUiState())

  fun setPointValue(value: Double?) = store.setPointValue(cardId, value)

  /** Prefilled GitHub issue for rule [ruleIndex]; carries ids and versions only. */
  fun reportUrl(ruleIndex: Int): String {
    val s = state.value
    return ReportLink.url(cardId, s.card?.name ?: cardId, ruleIndex, s.catalogVersion, config.appVersion)
  }
}
