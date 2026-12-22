package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.cashbackpicker.data.CatalogConfig
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import io.github.raghavsatyadev.cashbackpicker.rules.ReportLink
import io.github.raghavsatyadev.cashbackpicker.rules.VariantKind
import io.github.raghavsatyadev.cashbackpicker.smart.FeeValue
import io.github.raghavsatyadev.cashbackpicker.smart.FeeValues
import io.github.raghavsatyadev.cashbackpicker.track.SavedStatementPassword
import io.github.raghavsatyadev.cashbackpicker.track.StatementPasswordStore
import io.github.raghavsatyadev.cashbackpicker.track.StatementUnlocker
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

@Immutable
data class CardDetailUiState(
  val loading: Boolean = true,
  /** The catalogue card: the version the user owns when the group has one, else the one opened. */
  val card: CardProduct? = null,
  /** Null when the card isn't in the wallet. */
  val owned: OwnedCard? = null,
  /** App id to display name, for "Through Kiwi". */
  val appNames: ImmutableMap<String, String> = persistentMapOf(),
  /** Display names of catalogue brands, by id, for partner-only rule titles. */
  val merchantNames: ImmutableMap<String, String> = persistentMapOf(),
  val catalogVersion: Int = 0,
  /** Rewards minus fee this card year; only for an owned card. */
  val feeValue: FeeValue? = null,
  /** Every version of the card's group, when it has more than one. */
  val variants: ImmutableList<CardProduct> = persistentListOf(),
  val variantKind: VariantKind = VariantKind.ONE_OF,
  /** Spend on this card this card year, logged plus entered; 0 when not owned. */
  val yearSpend: Double = 0.0,
  /** True when an encrypted PDF statement password is saved for this card in the device vault. */
  val hasStatementPassword: Boolean = false,
)

/** One catalogue card with its rules, where each came from, and the user's own settings for it. */
class CardDetailViewModel(
  private val cardId: String,
  catalogs: CatalogRepository,
  private val store: WalletStore,
  private val config: CatalogConfig,
  paymentLog: PaymentLog,
  private val passwordStore: StatementPasswordStore,
  private val unlocker: StatementUnlocker,
) : ViewModel() {
  @OptIn(ExperimentalTime::class)
  val state: StateFlow<CardDetailUiState> =
    combine(catalogs.catalogs, store.wallet, paymentLog.payments, passwordStore.entries) {
        catalog,
        wallet,
        payments,
        passwords ->
        buildState(catalog, wallet, payments, passwords)
      }
      .stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        catalogs.currentCatalog()?.let {
          buildState(it, store.wallet.value, paymentLog.payments.value, passwordStore.entries.value)
        } ?: CardDetailUiState(),
      )

  @OptIn(ExperimentalTime::class)
  private fun buildState(
    catalog: Catalog,
    wallet: Wallet,
    payments: List<LoggedPayment>,
    passwords: List<SavedStatementPassword>,
  ): CardDetailUiState {
    val opened = catalog.card(cardId)
    // A group is owned through whichever version the wallet holds, so the page shows that one.
    val owned =
      wallet.cards.firstOrNull { it.cardId == cardId }
        ?: opened?.let { catalog.variantsOf(it) }?.firstNotNullOfOrNull { v -> wallet.cards.firstOrNull { it.cardId == v.id } }
    val card = owned?.let { catalog.card(it.cardId) } ?: opened
    val now = Clock.System.now().toEpochMilliseconds()
    val variants = card?.let { catalog.variantsOf(it) }.orEmpty()
    val effectiveCardId = owned?.cardId ?: card?.id
    val hasPw = effectiveCardId != null && passwords.any { it.cardId == effectiveCardId }
    return CardDetailUiState(
      loading = false,
      card = card,
      owned = owned,
      feeValue = if (card != null && owned != null) FeeValues.of(card, owned, payments, now) else null,
      appNames = catalog.apps.associate { it.id to it.name }.toImmutableMap(),
      merchantNames = merchantNames(catalog.merchants).toImmutableMap(),
      catalogVersion = catalog.version,
      variants = if (variants.size > 1) variants.toImmutableList() else persistentListOf(),
      variantKind = catalog.group(card?.group)?.kind ?: VariantKind.ONE_OF,
      yearSpend = if (owned != null) Milestones.yearSpend(listOf(owned), payments, now)[owned.cardId] ?: 0.0 else 0.0,
      hasStatementPassword = hasPw,
    )
  }

  /** Edits to the owned card: point value, lifetime free, days, limit, rate, versions, removal. */
  fun onEvent(event: WalletEvent) = store.apply(event)

  /** Saves or updates the encrypted PDF statement password for this card in the on-device vault. */
  fun saveStatementPassword(password: String) {
    val s = state.value
    val targetId = s.owned?.cardId ?: s.card?.id ?: cardId
    val label = s.owned?.nickname ?: s.card?.name ?: targetId
    passwordStore.save(label = label, password = password, cardId = targetId)
    unlocker.retrySaved()
  }

  /** Clears the saved PDF statement password for this card. */
  fun clearStatementPassword() {
    val s = state.value
    val targetId = s.owned?.cardId ?: s.card?.id ?: cardId
    passwordStore.removeForCard(targetId)
  }

  /** Prefilled GitHub issue for rule [ruleIndex]; carries ids and versions only. */
  fun reportUrl(ruleIndex: Int): String {
    val s = state.value
    return ReportLink.url(cardId, s.card?.name ?: cardId, ruleIndex, s.catalogVersion, config.appVersion)
  }
}
