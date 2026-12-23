package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.Confidence
import io.github.raghavsatyadev.cashbackpicker.merchant.GuessReason
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantContext
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeGuess
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.platform.InstalledApp
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.EngineInput
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.rules.WhyNotItem
import io.github.raghavsatyadev.cashbackpicker.rules.Cycles
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import io.github.raghavsatyadev.cashbackpicker.ui.filter.OptionQuery
import io.github.raghavsatyadev.cashbackpicker.ui.home.CardChoice
import io.github.raghavsatyadev.cashbackpicker.rules.OptionWarning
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
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.onEach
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
  /** True until the card list is downloaded: rewards can't be worked out, whatever the wallet holds. */
  val catalogMissing: Boolean = false,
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
  /** Spend contexts for a multi-MCC brand when the QR has no real MCC. */
  val availableContexts: ImmutableList<MerchantContext> = persistentListOf(),
  val selectedContextId: String? = null,
  /** The plain pay button and the preferred payment app behind it. */
  val plainPay: PlainPay = PlainPay(),
) {
  val amountFixed: Boolean
    get() = qr?.amount != null

  val amount: Double?
    get() = amountText.toDoubleOrNull()?.takeIf { it > 0 }
}

class RecommendViewModel(
  private val raw: String,
  private val catalogs: CatalogRepository,
  private val walletStore: WalletStore,
  private val paymentLog: PaymentLog,
  private val settingsStore: SettingsStore,
  settings: Settings,
) : ViewModel() {
  private val draftStore = PendingPaymentDraftStore(settings)
  private var pendingRestore: PendingPaymentDraft? = null
  private var deferredResult: PaymentResult? = null
  private val _state = MutableStateFlow(RecommendUiState())
  val state: StateFlow<RecommendUiState> = _state.asStateFlow()

  private val _effects = Channel<RecommendEffect>(Channel.BUFFERED)
  val effects: Flow<RecommendEffect> = _effects.receiveAsFlow()

  /** Null until the phone has answered, so the first pick is never through a missing app. */
  private val installed = MutableStateFlow<List<InstalledApp>?>(null)
  private val amount = MutableStateFlow<Double?>(null)
  private val askDismissed = MutableStateFlow(false)
  private val channel = MutableStateFlow(SpendChannel.IN_STORE)
  private var liveCatalog: Catalog? = null

  @OptIn(ExperimentalTime::class)
  private fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()

  init {
    when (val parsed = UpiQrParser.parse(raw)) {
      is ParseResult.Ok -> {
        val qr = parsed.qr
        val saved = draftStore.load(raw, nowMs())
        val text = qr.amount?.let(Handoff::formatAmount) ?: saved?.amountText.orEmpty()
        val savedChannel = saved?.channel ?: SpendChannel.IN_STORE
        channel.value = savedChannel
        _state.update { it.copy(qr = qr, amountText = text, channel = savedChannel) }
        amount.value = qr.amount ?: text.toDoubleOrNull()?.takeIf { it > 0 }
        pendingRestore = saved
        observe(qr)
      }
      ParseResult.NotUpi -> _state.update { it.copy(problem = ParseProblem.NOT_UPI) }
      ParseResult.MissingPayee -> _state.update { it.copy(problem = ParseProblem.MISSING_PAYEE) }
    }
  }

  @OptIn(ExperimentalTime::class)
  private fun observe(qr: UpiQr) {
    viewModelScope.launch {
      // A restored payment can be logged at once, so the reward caps need the history first.
      if (pendingRestore != null) paymentLog.awaitLoaded()
      val openedAt = Clock.System.now().toEpochMilliseconds()
      // Live, so a card list that arrives while this screen is open ranks the options at once.
      val liveList =
        catalogs.catalogsOrEmpty.onEach { list ->
          walletStore.keepOneVariant(list)
          // Only payments from before this visit count as "last time".
          val before = paymentLog.payments.value.filter { it.atEpochMs < openedAt }
          _state.update { it.copy(lastTime = MerchantMemory.last(qr.payeeVpa, before, list)) }
        }
      combine(
          liveList,
          combine(walletStore.wallet, paymentLog.payments, amount) { w, p, a -> Triple(w, p, a) },
          combine(installed.filterNotNull(), settingsStore.settings) { apps, s -> apps to s.payAppPackage },
          askDismissed,
          channel,
        ) { list, (wallet, payments, amt), (apps, payApp), dismissed, ch ->
          // Custom cards follow the live wallet, so adding or editing one shows up here at once.
          val catalog = list.copy(cards = list.cards.filterNot { it.custom }).withCustom(wallet.customCards)
          liveCatalog = catalog
          computeRecommendDerived(
            qr = qr,
            wallet = wallet,
            payments = payments,
            amount = amt,
            apps = apps,
            dismissed = dismissed,
            channel = ch,
            catalog = catalog,
            nowMs = Clock.System.now().toEpochMilliseconds(),
            payAppPackage = payApp,
          )
        }
        .collect { d ->
          val draft = pendingRestore
          val restoredPending =
            if (draft != null) {
              pendingRestore = null
              val option = draftStore.resolveOption(draft, d, liveCatalog)
              if (option != null) PendingPayment(option, PayStage.ASK)
              else {
                draftStore.clear()
                null
              }
            } else null
          _state.update {
            it.copy(
              recommendation = d.rec,
              catalogMissing = d.catalogMissing,
              whyNot = d.why,
              categoryFromUser = d.fromUser,
              ask = d.ask,
              walletCards = d.swipeCards,
              defaultSwipeCardId = d.defaultSwipe,
              availableContexts = d.availableContexts,
              selectedContextId = d.selectedContextId,
              plainPay = d.plainPay,
              pending = restoredPending ?: it.pending,
            )
          }
          if (draft != null) {
            val pendingResult = deferredResult
            deferredResult = null
            if (pendingResult != null && restoredPending != null) onResult(pendingResult)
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
        walletStore.setPayeeOverride(vpa, event.kind, event.noCredit)
      }
      is RecommendEvent.Pay -> startPayment(event.option)
      RecommendEvent.PayPlain -> startPayment(PlainPay.option(_state.value.plainPay.app, liveCatalog))
      is RecommendEvent.PickPayApp -> {
        settingsStore.update { it.copy(payAppPackage = event.packageName) }
        val app = installed.value?.firstOrNull { it.packageName == event.packageName }
        if (event.payNow) startPayment(PlainPay.option(app, liveCatalog))
      }
      is RecommendEvent.Returned -> onResult(event.result)
      RecommendEvent.ConfirmPaid -> confirm(txnId = null)
      RecommendEvent.SimulateSuccess -> confirm(txnId = "SIMULATED")
      RecommendEvent.NotPaid -> {
        draftStore.clear()
        _state.update { it.copy(pending = null) }
      }
      RecommendEvent.DismissCelebration -> _state.update { it.copy(celebration = null) }
      is RecommendEvent.Query -> _state.update { it.copy(query = event.query) }
      is RecommendEvent.Preset -> onEvent(RecommendEvent.AmountChanged(event.amount.toLong().toString()))
      is RecommendEvent.PickCategory -> pickCategory(event.category)
      is RecommendEvent.PickContext -> {
        val vpa = _state.value.qr?.payeeVpa ?: return
        walletStore.setContextOverride(vpa, event.contextId)
      }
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
      // Nothing can be paid through a missing app, so nothing is logged: the tap only leads to it.
      OptionWarning.NOT_INSTALLED in option.warnings ->
        _effects.trySend(RecommendEffect.OpenStore(storeUrl(liveCatalog?.app(option.appId.orEmpty()), option.appName)))
      option.mode == PayMode.HANDOFF -> {
        setPending(option, PayStage.WAITING)
        _effects.trySend(RecommendEffect.OpenPayment(Handoff.uri(qr, s.amount), pkg))
      }
      option.mode.isCard -> {
        setPending(option, PayStage.ASK)
        if (pkg != null) _effects.trySend(RecommendEffect.OpenApp(pkg))
      }
      pkg != null -> {
        setPending(option, PayStage.ASK)
        _effects.trySend(RecommendEffect.OpenApp(pkg))
      }
      else -> _state.update { it.copy(pending = PendingPayment(option, PayStage.COULD_NOT_OPEN)) }
    }
  }

  private fun setPending(option: PayOption, stage: PayStage) {
    _state.update { it.copy(pending = PendingPayment(option, stage)) }
    draftStore.save(
      PendingPaymentDraft(
        raw = raw,
        amountText = _state.value.amountText,
        optionKey = option.key,
        plainAppPackage = option.appPackage,
        channel = _state.value.channel,
        stage = stage,
        savedAtEpochMs = nowMs(),
      )
    )
  }

  /** Only a clear SUCCESS logs on its own; anything unclear asks the user first. */
  private fun onResult(result: PaymentResult) {
    val pending = _state.value.pending
    if (pending == null) {
      if (pendingRestore != null) deferredResult = result
      return
    }
    when (result) {
      is PaymentResult.Success -> confirm(result.txnId)
      is PaymentResult.Submitted,
      PaymentResult.NoResponse -> setPending(pending.option, PayStage.ASK)
      is PaymentResult.Failed -> {
        draftStore.clear()
        _state.update { it.copy(pending = pending.copy(stage = PayStage.FAILED)) }
      }
      PaymentResult.CouldNotOpen -> {
        draftStore.clear()
        _state.update { it.copy(pending = pending.copy(stage = PayStage.COULD_NOT_OPEN)) }
      }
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
    val missing = s.recommendation?.betterMissing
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
        // With nothing earning here there was no pick to take or miss.
        tookBest = best?.let { it.key == option.key },
        spendContextId = s.selectedContextId,
        missingAppId = missing?.appId,
        missingAppReward = missing?.rewardRupees,
      )
    )
    val via = option.cardName ?: option.appName ?: ""
    finish(earned, via)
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
              mcc = pick.mcc,
              channel = SpendChannel.IN_STORE,
              merchantId = pick.merchantId,
              spendPurpose = pick.spendPurpose,
            )
          )
          .options
          .firstOrNull { it.cardId == cardId && it.mode.isCard && it.appName == null }
      } else {
        null
      }
    val earned = posOption?.rewardRupees ?: 0.0
    val best = s.recommendation?.options?.firstOrNull()
    val missing = s.recommendation?.betterMissing?.takeIf { s.amount == swipeAmount }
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
        spendContextId = s.selectedContextId,
      )
    )
    if (!s.amountFixed) {
      _state.update { it.copy(amountText = Handoff.formatAmount(swipeAmount)) }
      amount.value = swipeAmount
    }
    finish(earned, cardName)
  }

  private fun finish(earned: Double, via: String) {
    draftStore.clear()
    _state.update { it.copy(pending = null, celebration = if (earned > 0.0) Celebration(earned, via) else null) }
    if (earned <= 0.0) _effects.trySend(RecommendEffect.SavedNoReward)
  }
}
