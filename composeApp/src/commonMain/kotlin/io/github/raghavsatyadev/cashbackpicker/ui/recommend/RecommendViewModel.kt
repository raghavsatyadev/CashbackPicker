package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.Confidence
import io.github.raghavsatyadev.cashbackpicker.merchant.GuessReason
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeClassifier
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeGuess
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.platform.InstalledApp
import io.github.raghavsatyadev.cashbackpicker.rules.AppMatcher
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.EngineInput
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.rules.WhyNot
import io.github.raghavsatyadev.cashbackpicker.rules.WhyNotItem
import io.github.raghavsatyadev.cashbackpicker.rules.Cycles
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import io.github.raghavsatyadev.cashbackpicker.ui.filter.OptionQuery
import io.github.raghavsatyadev.cashbackpicker.ui.home.CardChoice
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import io.github.raghavsatyadev.cashbackpicker.rules.PayOption
import io.github.raghavsatyadev.cashbackpicker.rules.Recommendation
import io.github.raghavsatyadev.cashbackpicker.rules.RewardEngine
import io.github.raghavsatyadev.cashbackpicker.rules.SpendChannel
import io.github.raghavsatyadev.cashbackpicker.smart.CategoryMemory
import io.github.raghavsatyadev.cashbackpicker.smart.LastTime
import io.github.raghavsatyadev.cashbackpicker.smart.MerchantMemory
import io.github.raghavsatyadev.cashbackpicker.upi.Handoff
import io.github.raghavsatyadev.cashbackpicker.upi.ParseResult
import io.github.raghavsatyadev.cashbackpicker.upi.PaymentResult
import io.github.raghavsatyadev.cashbackpicker.upi.UpiQr
import io.github.raghavsatyadev.cashbackpicker.upi.UpiQrParser
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ParseProblem {
  NOT_UPI,
  MISSING_PAYEE,
}

/** Where a started payment stands. */
enum class PayStage {
  /** Handed to the app; waiting for it to come back. */
  WAITING,
  /** No clear answer (or a scan-in-app payment): ask the user. */
  ASK,
  FAILED,
  COULD_NOT_OPEN,
}

@Immutable data class PendingPayment(val option: PayOption, val stage: PayStage)

@Immutable data class Celebration(val earned: Double, val via: String)

/** "Was this Grocery?" for a logged payment to a payee whose QR has no MCC. */
@Immutable
data class CategoryAsk(val paymentId: String, val guess: Category?, val choices: List<Category>)

@Immutable
data class RecommendUiState(
  val qr: UpiQr? = null,
  val problem: ParseProblem? = null,
  val amountText: String = "",
  val recommendation: Recommendation? = null,
  /** Why each other owned card or app lost; for the "Why not?" sheet. */
  val whyNot: List<WhyNotItem> = emptyList(),
  val pending: PendingPayment? = null,
  val celebration: Celebration? = null,
  val query: OptionQuery = OptionQuery(),
  /** True when the category is the user's remembered pick, not the QR's MCC. */
  val categoryFromUser: Boolean = false,
  /** How this payee was paid before this visit. */
  val lastTime: LastTime? = null,
  val ask: CategoryAsk? = null,
  val channel: SpendChannel = SpendChannel.IN_STORE,
  /** Owned cards available for one-tap "Paid by card swipe" logging from this QR screen. */
  val walletCards: ImmutableList<CardChoice> = persistentListOf(),
  /** Pre-selected card for the swipe sheet (best POS card if any, else top recommended card). */
  val defaultSwipeCardId: String? = null,
) {
  val amountFixed: Boolean
    get() = qr?.amount != null

  val amount: Double?
    get() = amountText.toDoubleOrNull()?.takeIf { it > 0 }
}

sealed interface RecommendEvent {
  data class InstalledApps(val apps: List<InstalledApp>) : RecommendEvent

  data class AmountChanged(val text: String) : RecommendEvent

  data class SetKind(val kind: PayeeKind) : RecommendEvent

  data class Pay(val option: PayOption) : RecommendEvent

  data class Returned(val result: PaymentResult) : RecommendEvent

  data object ConfirmPaid : RecommendEvent

  data object NotPaid : RecommendEvent

  data object SimulateSuccess : RecommendEvent

  data object DismissCelebration : RecommendEvent

  data class Query(val query: OptionQuery) : RecommendEvent

  data class Preset(val amount: Double) : RecommendEvent

  data class PickCategory(val category: Category) : RecommendEvent

  data object DismissAsk : RecommendEvent

  data class SetChannel(val channel: SpendChannel) : RecommendEvent

  /** User scanned a QR but chose to swipe any owned card at POS: log directly with QR details. */
  data class LogCardSwipe(val cardId: String, val amount: Double) : RecommendEvent
}

sealed interface RecommendEffect {
  data class OpenPayment(val uri: String, val packageName: String?) : RecommendEffect

  data class OpenApp(val packageName: String) : RecommendEffect
}

class RecommendViewModel(
  raw: String,
  private val catalogs: CatalogRepository,
  private val walletStore: WalletStore,
  private val paymentLog: PaymentLog,
) : ViewModel() {
  private val _state = MutableStateFlow(RecommendUiState())
  val state: StateFlow<RecommendUiState> = _state.asStateFlow()

  private val _effects = Channel<RecommendEffect>(Channel.BUFFERED)
  val effects: Flow<RecommendEffect> = _effects.receiveAsFlow()

  private val installed = MutableStateFlow<List<InstalledApp>>(emptyList())
  private val amount = MutableStateFlow<Double?>(null)
  private val askDismissed = MutableStateFlow(false)
  private val channel = MutableStateFlow(SpendChannel.IN_STORE)
  private var liveCatalog: Catalog? = null

  init {
    when (val parsed = UpiQrParser.parse(raw)) {
      is ParseResult.Ok -> {
        val qr = parsed.qr
        val text = qr.amount?.let(Handoff::formatAmount).orEmpty()
        _state.update { it.copy(qr = qr, amountText = text) }
        amount.value = qr.amount
        observe(qr)
      }
      ParseResult.NotUpi -> _state.update { it.copy(problem = ParseProblem.NOT_UPI) }
      ParseResult.MissingPayee -> _state.update { it.copy(problem = ParseProblem.MISSING_PAYEE) }
    }
  }

  @OptIn(ExperimentalTime::class)
  private fun observe(qr: UpiQr) {
    viewModelScope.launch {
      val catalog = catalogs.catalog()
      walletStore.keepOneVariant(catalog)
      val openedAt = Clock.System.now().toEpochMilliseconds()
      // Only payments from before this visit count as "last time".
      val lastTime = MerchantMemory.last(qr.payeeVpa, paymentLog.payments.value.filter { it.atEpochMs < openedAt }, catalog)
      _state.update { it.copy(lastTime = lastTime) }
      combine(
          combine(walletStore.wallet, paymentLog.payments, amount) { w, p, a -> Triple(w, p, a) },
          installed,
          askDismissed,
          channel,
        ) { (wallet, payments, amt), apps, dismissed, ch ->
          // Custom cards follow the live wallet, so adding or editing one shows up here at once.
          val catalog = catalog.copy(cards = catalog.cards.filterNot { it.custom }).withCustom(wallet.customCards)
          liveCatalog = catalog
          val override = wallet.payeeOverrides[qr.payeeVpa.lowercase()]
          val now = Clock.System.now().toEpochMilliseconds()
          val pick = CategoryMemory.effective(qr.mcc, qr.payeeVpa, wallet, qr.payeeName, catalog.merchants)
          val input =
            EngineInput(
              guess = PayeeClassifier.classify(qr, override),
              category = pick.category,
              amount = amt,
              wallet = wallet,
              catalog = catalog,
              installed = AppMatcher.resolve(catalog, apps),
              earnedInWindow = Cycles.earnedByCap(wallet, catalog, payments, now),
              yearSpend = Milestones.yearSpend(wallet.cards, payments, now),
              mcc = qr.mcc,
              channel = ch,
              merchantId = pick.merchantId,
            )
          val rec = RewardEngine.recommend(input)
          val ask =
            if (dismissed || input.guess.kind != PayeeKind.SHOP) null
            else
              CategoryMemory.paymentToAsk(qr.payeeVpa, qr.mcc, wallet, payments)?.let { p ->
                val guess = CategoryMemory.guess(qr.payeeVpa, qr.payeeName, payments, catalog.merchants)
                CategoryAsk(p.id, guess, CategoryMemory.choices(guess))
              }
          val posRank =
            rec.options
              .filter { it.mode.isCard && it.appName == null && it.cardId != null }
              .mapNotNull { it.cardId }
              .distinct()
          val anyRank = rec.options.mapNotNull { it.cardId }.distinct()
          val orderedIds = (posRank + anyRank).distinct()
          val swipeCards =
            wallet.cards
              .mapNotNull { owned ->
                val card = catalog.card(owned.cardId) ?: return@mapNotNull null
                if (card.kind == CardKind.BANK_ACCOUNT) return@mapNotNull null
                CardChoice(
                  id = card.id,
                  name = owned.nickname ?: card.name,
                  issuer = card.issuer,
                  network = card.displayNetwork(owned),
                  artColor = card.artColor,
                  last4 = owned.displayLast4,
                  artAccentColor = card.artAccentColor,
                  artMotif = card.artMotif,
                  portrait = card.portrait,
                )
              }
              .sortedBy { choice ->
                val idx = orderedIds.indexOf(choice.id)
                if (idx >= 0) idx else Int.MAX_VALUE
              }
              .toImmutableList()
          val defaultSwipe =
            posRank.firstOrNull { id -> swipeCards.any { it.id == id } }
              ?: anyRank.firstOrNull { id -> swipeCards.any { it.id == id } }
              ?: swipeCards.firstOrNull()?.id
          Derived(rec, WhyNot.explain(input, rec), pick.fromUser, ask, swipeCards, defaultSwipe)
        }
        .collect { d ->
          _state.update {
            it.copy(
              recommendation = d.rec,
              whyNot = d.why,
              categoryFromUser = d.fromUser,
              ask = d.ask,
              walletCards = d.swipeCards,
              defaultSwipeCardId = d.defaultSwipe,
            )
          }
        }
    }
  }

  fun onEvent(event: RecommendEvent) {
    when (event) {
      is RecommendEvent.InstalledApps -> installed.value = event.apps
      is RecommendEvent.AmountChanged -> {
        if (_state.value.amountFixed) return
        val clean = event.text.filter { it.isDigit() || it == '.' }.take(10)
        _state.update { it.copy(amountText = clean) }
        amount.value = _state.value.amount
      }
      is RecommendEvent.SetKind -> {
        val vpa = _state.value.qr?.payeeVpa ?: return
        walletStore.setPayeeOverride(vpa, event.kind)
      }
      is RecommendEvent.Pay -> startPayment(event.option)
      is RecommendEvent.Returned -> onResult(event.result)
      RecommendEvent.ConfirmPaid -> confirm(txnId = null)
      RecommendEvent.SimulateSuccess -> confirm(txnId = "SIMULATED")
      RecommendEvent.NotPaid -> _state.update { it.copy(pending = null) }
      RecommendEvent.DismissCelebration -> _state.update { it.copy(celebration = null) }
      is RecommendEvent.Query -> _state.update { it.copy(query = event.query) }
      is RecommendEvent.Preset -> onEvent(RecommendEvent.AmountChanged(event.amount.toLong().toString()))
      is RecommendEvent.PickCategory -> pickCategory(event.category)
      RecommendEvent.DismissAsk -> askDismissed.value = true
      is RecommendEvent.SetChannel -> {
        channel.value = event.channel
        _state.update { it.copy(channel = event.channel) }
      }
      is RecommendEvent.LogCardSwipe -> logCardSwipe(event.cardId, event.amount)
    }
  }

  /** Remembers the pick for this VPA and files the asked-about payment under it; the ranking re-runs. */
  private fun pickCategory(category: Category) {
    val s = _state.value
    val vpa = s.qr?.payeeVpa ?: return
    s.ask?.let { ask -> paymentLog.update(ask.paymentId) { it.copy(category = category) } }
    walletStore.setCategoryOverride(vpa, category)
  }

  private fun startPayment(option: PayOption) {
    val s = _state.value
    val qr = s.qr ?: return
    val pkg = option.appPackage
    when {
      option.mode == PayMode.HANDOFF -> {
        _state.update { it.copy(pending = PendingPayment(option, PayStage.WAITING)) }
        _effects.trySend(RecommendEffect.OpenPayment(Handoff.uri(qr, s.amount), pkg))
      }
      option.mode.isCard -> {
        _state.update { it.copy(pending = PendingPayment(option, PayStage.ASK)) }
        if (pkg != null) _effects.trySend(RecommendEffect.OpenApp(pkg))
      }
      pkg != null -> {
        _state.update { it.copy(pending = PendingPayment(option, PayStage.ASK)) }
        _effects.trySend(RecommendEffect.OpenApp(pkg))
      }
      else -> _state.update { it.copy(pending = PendingPayment(option, PayStage.COULD_NOT_OPEN)) }
    }
  }

  /** Only a clear SUCCESS logs on its own; anything unclear asks the user first. */
  private fun onResult(result: PaymentResult) {
    val pending = _state.value.pending ?: return
    when (result) {
      is PaymentResult.Success -> confirm(result.txnId)
      is PaymentResult.Submitted,
      PaymentResult.NoResponse ->
        _state.update { it.copy(pending = pending.copy(stage = PayStage.ASK)) }
      is PaymentResult.Failed ->
        _state.update { it.copy(pending = pending.copy(stage = PayStage.FAILED)) }
      PaymentResult.CouldNotOpen ->
        _state.update { it.copy(pending = pending.copy(stage = PayStage.COULD_NOT_OPEN)) }
    }
  }

  /**
   * The one place a payment is logged, and the one place a celebration starts, so the two can't
   * drift apart.
   */
  @OptIn(ExperimentalTime::class)
  private fun confirm(txnId: String?) {
    val s = _state.value
    val option = s.pending?.option ?: return
    val qr = s.qr ?: return
    val now = Clock.System.now().toEpochMilliseconds()
    val earned = option.rewardRupees ?: 0.0
    val best = s.recommendation?.options?.firstOrNull()
    paymentLog.add(
      LoggedPayment(
        id = "$now-${Random.nextInt(1_000_000)}",
        atEpochMs = now,
        month = IndiaTime.monthKey(now),
        payeeVpa = qr.payeeVpa,
        payeeName = qr.payeeName,
        amount = s.amount ?: 0.0,
        earned = earned,
        funding = option.funding,
        cardId = option.cardId,
        appId = option.appId,
        mode = option.mode,
        capKey = option.capKey,
        txnId = txnId,
        category = s.recommendation?.category,
        mcc = qr.mcc,
        bestOptionReward = best?.rewardRupees,
        tookBest = best?.key == option.key,
      )
    )
    val via = option.cardName ?: option.appName ?: ""
    _state.update { it.copy(pending = null, celebration = Celebration(earned, via)) }
  }

  /** Logs a physical POS card swipe directly from the scanned QR without re-entering payee details. */
  @OptIn(ExperimentalTime::class)
  private fun logCardSwipe(cardId: String, swipeAmount: Double) {
    val s = _state.value
    val qr = s.qr ?: return
    if (swipeAmount <= 0.0) return
    val wallet = walletStore.wallet.value
    val catalog = liveCatalog ?: return
    val owned = wallet.cards.firstOrNull { it.cardId == cardId }
    val card = catalog.card(cardId)
    val now = Clock.System.now().toEpochMilliseconds()
    val payments = paymentLog.payments.value
    val pick = CategoryMemory.effective(qr.mcc, qr.payeeVpa, wallet, qr.payeeName, catalog.merchants)
    val posOption =
      if (owned != null) {
        RewardEngine.recommend(
            EngineInput(
              guess = PayeeGuess(PayeeKind.SHOP, Confidence.SURE, GuessReason.USER_SAID),
              category = s.recommendation?.category ?: pick.category,
              amount = swipeAmount,
              wallet = Wallet(cards = listOf(owned)),
              catalog = catalog,
              installed = emptyMap(),
              earnedInWindow = Cycles.earnedByCap(wallet, catalog, payments, now),
              yearSpend = Milestones.yearSpend(wallet.cards, payments, now),
              mcc = qr.mcc,
              channel = SpendChannel.IN_STORE,
              merchantId = pick.merchantId,
            )
          )
          .options
          .firstOrNull { it.cardId == cardId && it.mode.isCard && it.appName == null }
      } else {
        null
      }
    val earned = posOption?.rewardRupees ?: 0.0
    val best = s.recommendation?.options?.firstOrNull()
    val bestReward = if (s.amount == swipeAmount) best?.rewardRupees else null
    val cardName = owned?.nickname ?: card?.name ?: ""
    paymentLog.add(
      LoggedPayment(
        id = "$now-${Random.nextInt(1_000_000)}",
        atEpochMs = now,
        month = IndiaTime.monthKey(now),
        payeeVpa = qr.payeeVpa,
        payeeName = qr.payeeName,
        amount = swipeAmount,
        earned = earned,
        funding = Funding.RUPAY_CREDIT,
        cardId = cardId,
        appId = null,
        mode = PayMode.CARD_POS,
        capKey = posOption?.capKey,
        txnId = null,
        category = s.recommendation?.category ?: pick.category,
        mcc = qr.mcc,
        bestOptionReward = bestReward,
        tookBest = best?.cardId == cardId && best.mode == PayMode.CARD_POS,
      )
    )
    if (!s.amountFixed) {
      _state.update { it.copy(amountText = Handoff.formatAmount(swipeAmount)) }
      amount.value = swipeAmount
    }
    _state.update { it.copy(pending = null, celebration = Celebration(earned, cardName)) }
  }
}

private class Derived(
  val rec: Recommendation,
  val why: List<WhyNotItem>,
  val fromUser: Boolean,
  val ask: CategoryAsk?,
  val swipeCards: ImmutableList<CardChoice>,
  val defaultSwipe: String?,
)
