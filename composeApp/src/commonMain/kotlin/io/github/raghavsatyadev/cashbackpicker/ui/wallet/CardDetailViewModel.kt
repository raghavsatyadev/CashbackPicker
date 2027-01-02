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
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.insights.CardInsight
import io.github.raghavsatyadev.cashbackpicker.insights.CardInsights
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import io.github.raghavsatyadev.cashbackpicker.rules.ReportLink
import io.github.raghavsatyadev.cashbackpicker.rules.VariantKind
import io.github.raghavsatyadev.cashbackpicker.smart.FeeValue
import io.github.raghavsatyadev.cashbackpicker.smart.FeeValues
import io.github.raghavsatyadev.cashbackpicker.track.CardPasswordRow
import io.github.raghavsatyadev.cashbackpicker.track.CardPasswordState
import io.github.raghavsatyadev.cashbackpicker.track.CardPasswords
import io.github.raghavsatyadev.cashbackpicker.track.LockedStatement
import io.github.raghavsatyadev.cashbackpicker.track.LockedStatements
import io.github.raghavsatyadev.cashbackpicker.track.PasswordResult
import io.github.raghavsatyadev.cashbackpicker.track.SavedStatementPassword
import io.github.raghavsatyadev.cashbackpicker.track.StatementCards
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
  /** Cashback this card has earned this month. */
  val earnedThisMonth: Double = 0.0,
  /** Where its cap and next milestone stand; null when not owned, and for a bank account. */
  val insight: CardInsight? = null,
  /** The statement password of this card; null when it isn't in the wallet. */
  val statementPassword: CardPasswordRow? = null,
) {
  /** True when a saved password, its own or another card's, opens its statements. */
  val hasStatementPassword: Boolean
    get() = statementPassword?.state == CardPasswordState.SAVED || statementPassword?.state == CardPasswordState.SHARED
}

/** One catalogue card with its rules, where each came from, and the user's own settings for it. */
class CardDetailViewModel(
  private val cardId: String,
  catalogs: CatalogRepository,
  private val store: WalletStore,
  private val config: CatalogConfig,
  paymentLog: PaymentLog,
  private val passwordStore: StatementPasswordStore,
  private val unlocker: StatementUnlocker,
  locked: LockedStatements,
) : ViewModel() {
  @OptIn(ExperimentalTime::class)
  val state: StateFlow<CardDetailUiState> =
    combine(catalogs.catalogsOrEmpty, store.wallet, paymentLog.payments, passwordStore.entries, locked.summary) {
        catalog,
        wallet,
        payments,
        passwords,
        waiting ->
        buildState(catalog, wallet, payments, passwords, waiting.items)
      }
      .stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        catalogs.currentCatalog()?.let {
          buildState(it, store.wallet.value, paymentLog.payments.value, passwordStore.entries.value, locked.summary.value.items)
        } ?: CardDetailUiState(),
      )

  @OptIn(ExperimentalTime::class)
  private fun buildState(
    catalog: Catalog,
    wallet: Wallet,
    payments: List<LoggedPayment>,
    passwords: List<SavedStatementPassword>,
    waiting: List<LockedStatement>,
  ): CardDetailUiState {
    val opened = catalog.card(cardId)
    // A group is owned through whichever version the wallet holds, so the page shows that one.
    val owned =
      wallet.cards.firstOrNull { it.cardId == cardId }
        ?: opened?.let { catalog.variantsOf(it) }?.firstNotNullOfOrNull { v -> wallet.cards.firstOrNull { it.cardId == v.id } }
    val card = owned?.let { catalog.card(it.cardId) } ?: opened
    val now = Clock.System.now().toEpochMilliseconds()
    val variants = card?.let { catalog.variantsOf(it) }.orEmpty()
    val passwordRow =
      if (owned == null || card == null) null
      else CardPasswords.row(StatementCards.of(owned, card), StatementCards.of(wallet, catalog), passwords, waiting)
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
      earnedThisMonth =
        if (owned != null) payments.filter { it.cardId == owned.cardId && it.month == IndiaTime.monthKey(now) }.sumOf { it.earned } else 0.0,
      insight = owned?.let { CardInsights.of(listOf(it), catalog, payments, now).firstOrNull() },
      statementPassword = passwordRow,
    )
  }

  /** Edits to the owned card: point value, lifetime free, days, limit, rate, versions, removal. */
  fun onEvent(event: WalletEvent) = store.apply(event)

  /** Tests [password] on the waiting statements of this card and saves it in the on-device vault unless it is wrong. */
  suspend fun saveStatementPassword(row: CardPasswordRow, password: String): PasswordResult = unlocker.saveForCard(row, password)

  /** Clears the saved PDF statement password for this card. */
  fun clearStatementPassword() {
    state.value.statementPassword?.entryId?.let(passwordStore::remove)
  }

  /** Prefilled GitHub issue for rule [ruleIndex]; carries ids and versions only. */
  fun reportUrl(ruleIndex: Int): String {
    val s = state.value
    return ReportLink.url(cardId, s.card?.name ?: cardId, ruleIndex, s.catalogVersion, config.appVersion)
  }
}
