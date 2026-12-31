package io.github.raghavsatyadev.cashbackpicker.smart

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.Confidence
import io.github.raghavsatyadev.cashbackpicker.merchant.GuessReason
import io.github.raghavsatyadev.cashbackpicker.merchant.MccCategories
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantClassifier
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeGuess
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.merchant.SpendPurpose
import io.github.raghavsatyadev.cashbackpicker.rules.CardMotif
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Cycles
import io.github.raghavsatyadev.cashbackpicker.rules.EngineInput
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import io.github.raghavsatyadev.cashbackpicker.rules.RewardEngine
import io.github.raghavsatyadev.cashbackpicker.rules.SpendChannel

/** One simulated payment on a hypothetical [WhatIfCard], comparing against what it actually earned. */
@Immutable
data class WhatIfTxn(
  val paymentId: String,
  val atEpochMs: Long,
  val payee: String,
  val amount: Double,
  val actualEarned: Double,
  val wouldEarn: Double,
  val category: Category? = null,
  val actualCardName: String? = null,
) {
  val delta: Double
    get() = wouldEarn - actualEarned
}

/** One catalogue card the user doesn't hold, replayed over their recent shop payments. */
@Immutable
data class WhatIfCard(
  val cardId: String,
  val name: String,
  val issuer: String,
  val network: String,
  val artColor: String?,
  val artAccentColor: String? = null,
  val artMotif: CardMotif = CardMotif.CLASSIC,
  val portrait: Boolean = false,
  /** Cashback the card would have paid, caps and tiers included. */
  val wouldEarn: Double,
  /** Yearly fee with 18% GST; null for lifetime free. */
  val annualFee: Double?,
  /** The fee's share of the period, so a ₹500 card isn't compared as if free. */
  val feeForPeriod: Double,
  /** Payments the card would have earned something on. */
  val paymentsEarning: Int,
  /** True when part of the value is reward points converted at the catalogue's rupee value. */
  val approx: Boolean,
  /** Per-transaction breakdown (biggest gains first) so the user can inspect each simulated payment. */
  val transactions: List<WhatIfTxn> = emptyList(),
) {
  val net: Double
    get() = wouldEarn - feeForPeriod
}

/** Payments in the window that were left out of the estimate, by reason. */
@Immutable
data class WhatIfSkips(
  /** No MCC on the payment and the payee isn't a known shop. */
  val noMerchantCode: Int = 0,
  /** The user marked the payee as a person. */
  val markedPerson: Int = 0,
) {
  val total: Int
    get() = noMerchantCode + markedPerson
}

@Immutable
data class WhatIfResult(
  val days: Int,
  /** Shop payments replayed. */
  val paymentsCounted: Int,
  val spent: Double,
  /** What the user actually earned on those payments. */
  val actualEarned: Double,
  /** Neutral order: net of the fee share, then gross, then name. No affiliate links. */
  val cards: List<WhatIfCard>,
  /** Payments left out of the replay, so the screen can say why. */
  val skipped: WhatIfSkips = WhatIfSkips(),
)

/**
 * "Cards you don't have would have earned ₹X on your last 90 days." Pure: replays the user's
 * logged shop payments, oldest first, through [RewardEngine] with one hypothetical card at a time,
 * so cap windows (month, statement cycle, card year) and spend tiers fill up as they would have.
 */
object WhatIf {
  const val DAYS = 90
  private const val DAY_MS = 86_400_000L

  fun whatIf(catalog: Catalog, wallet: Wallet, payments: List<LoggedPayment>, nowMs: Long, days: Int = DAYS): WhatIfResult {
    val from = nowMs - days * DAY_MS
    val verdicts =
      payments.filter { it.atEpochMs in from..nowMs && it.netAmount > 0.0 }.map { it to verdict(it, wallet, catalog) }
    val eligible =
      verdicts
        .mapNotNull { (p, v) -> (v as? Verdict.Shop)?.let { Replay(p, it.category, it.merchantId, it.mcc, it.spendPurpose) } }
        .sortedBy { it.p.atEpochMs }
    val skipped =
      WhatIfSkips(
        noMerchantCode = verdicts.count { (_, v) -> v == Verdict.Skip(SkipReason.NO_MERCHANT_CODE) },
        markedPerson = verdicts.count { (_, v) -> v == Verdict.Skip(SkipReason.MARKED_PERSON) },
      )
    val ownedGroups =
      wallet.cards.mapNotNullTo(HashSet()) { owned -> catalog.card(owned.cardId)?.group }
    val cards =
      catalog.cards
        // Cards with no UPI rules (the "Other RuPay" placeholder) can never earn, so they are not a real option.
        // Skip siblings from a card group the user already holds (e.g. Swiggy Ornge when they own Swiggy BLCK).
        .filter { !wallet.ownsCard(it.id) && (it.group == null || it.group !in ownedGroups) && it.upiRules.isNotEmpty() }
        .map { replay(it, catalog, wallet, eligible, days) }
        .sortedWith(compareByDescending<WhatIfCard> { it.net }.thenByDescending { it.wouldEarn }.thenBy { it.name })
    return WhatIfResult(
      days = days,
      paymentsCounted = eligible.size,
      spent = eligible.sumOf { it.p.netAmount },
      actualEarned = eligible.sumOf { it.p.earned },
      cards = cards,
      skipped = skipped,
    )
  }

  private data class Replay(
    val p: LoggedPayment,
    val category: Category?,
    val merchantId: String?,
    val mcc: String? = null,
    val spendPurpose: SpendPurpose? = null,
  )

  private enum class SkipReason { NO_MERCHANT_CODE, MARKED_PERSON }

  /** Either a shop payment (category may be unknown) or a skip with its reason. */
  private sealed interface Verdict {
    class Shop(
      val category: Category?,
      val merchantId: String?,
      val mcc: String? = null,
      val spendPurpose: SpendPurpose? = null,
    ) : Verdict

    data class Skip(val reason: SkipReason) : Verdict
  }

  /**
   * A payment counts only when it was clearly to a shop: it carries a merchant code (the QR's `mc`,
   * recorded on the payment), the user marked the payee as a shop, or the payee is a known brand.
   * Everything else is left out. A payee the user marked as a person is always left out.
   */
  private fun verdict(p: LoggedPayment, wallet: Wallet, catalog: Catalog): Verdict {
    val k = CategoryMemory.key(p.payeeVpa)
    val kind = if (k.isEmpty()) null else wallet.payeeOverrides[k]
    if (kind == PayeeKind.PERSON) return Verdict.Skip(SkipReason.MARKED_PERSON)
    val mcc = p.mcc?.takeIf { it.isNotBlank() }
    // Read even with an MCC: partner-only rules match on the brand, not the category.
    val brand = MerchantClassifier.classify(p.payeeName, p.payeeVpa, catalog.merchants)?.takeIf { it.isBrand }
    if (mcc == null && kind != PayeeKind.SHOP && brand == null) return Verdict.Skip(SkipReason.NO_MERCHANT_CODE)
    // The real QR MCC always wins over user picks and brand defaults.
    MccCategories.of(mcc)?.let { qrCat ->
      val purpose = if (MccCategories.isWalletLoad(mcc)) SpendPurpose.WALLET_LOAD else null
      return Verdict.Shop(qrCat, brand?.entryId, mcc, purpose)
    }
    val entry = MerchantClassifier.entryById(brand?.entryId, catalog.merchants)
    val ctxId = p.spendContextId ?: if (k.isEmpty()) null else wallet.contextOverrides[k]
    val ctx = entry?.contextById(ctxId) ?: entry?.defaultContext()
    val category =
      ctx?.category ?: p.category ?: (if (k.isEmpty()) null else wallet.categoryOverrides[k]) ?: brand?.category
    val effectiveMcc = ctx?.mcc ?: brand?.mcc
    val purpose = ctx?.purpose ?: if (brand != null) SpendPurpose.DIRECT else null
    return Verdict.Shop(category, brand?.entryId, effectiveMcc, purpose)
  }

  private fun replay(
    card: CardProduct,
    catalog: Catalog,
    wallet: Wallet,
    eligible: List<Replay>,
    days: Int,
  ): WhatIfCard {
    val owned = OwnedCard(card.id)
    val alone = Wallet(cards = listOf(owned), apps = wallet.apps)
    // Assume the partner apps would be installed: the question is what the card can earn.
    val installed = catalog.apps.associate { it.id to (it.packages.firstOrNull() ?: it.id) }
    val simulated = ArrayList<LoggedPayment>(eligible.size)
    val txns = ArrayList<WhatIfTxn>(eligible.size)
    var earned = 0.0
    var earning = 0
    var approx = false
    for ((p, category, merchantId, effectiveMcc, spendPurpose) in eligible) {
      val rec =
        RewardEngine.recommend(
          EngineInput(
            guess = PayeeGuess(PayeeKind.SHOP, Confidence.SURE, GuessReason.USER_SAID),
            category = category,
            mcc = effectiveMcc,
            amount = p.netAmount,
            wallet = alone,
            catalog = catalog,
            installed = installed,
            earnedInWindow = Cycles.earnedByCap(alone, catalog, simulated, p.atEpochMs),
            yearSpend = Milestones.yearSpend(listOf(owned), simulated, p.atEpochMs),
            channel = if (p.mode == PayMode.CARD_ONLINE) SpendChannel.ONLINE else null,
            merchantId = merchantId,
            spendPurpose = spendPurpose,
            noCreditOnUpi = CategoryMemory.key(p.payeeVpa) in wallet.noCreditPayees,
          )
        )
      val best = rec.options.firstOrNull { it.cardId == card.id }
      val reward = best?.rewardRupees ?: 0.0
      if (reward > 0.0) {
        earned += reward
        earning++
        if (best?.approx == true) approx = true
      }
      val payeeLabel =
        p.payeeName?.takeIf { it.isNotBlank() }
          ?: p.payeeVpa.takeIf { it.isNotBlank() }
          ?: ""
      txns +=
        WhatIfTxn(
          paymentId = p.id,
          atEpochMs = p.atEpochMs,
          payee = payeeLabel,
          amount = p.netAmount,
          actualEarned = p.earned,
          wouldEarn = reward,
          category = category,
          actualCardName = p.cardId?.let { catalog.card(it)?.name },
        )
      simulated +=
        p.copy(
          month = IndiaTime.monthKey(p.atEpochMs),
          cardId = card.id,
          funding = Funding.RUPAY_CREDIT,
          earned = reward,
          capKey = best?.capKey,
        )
    }
    val orderedTxns =
      txns.sortedWith(
        compareByDescending<WhatIfTxn> { it.delta }
          .thenByDescending { it.wouldEarn }
          .thenByDescending { it.atEpochMs }
      )
    return WhatIfCard(
      cardId = card.id,
      name = card.name,
      issuer = card.issuer,
      network = card.network,
      artColor = card.artColor,
      artAccentColor = card.artAccentColor,
      artMotif = card.artMotif,
      portrait = card.portrait,
      wouldEarn = earned,
      annualFee = card.feeWithGst,
      feeForPeriod = (card.feeWithGst ?: 0.0) * days / 365.0,
      paymentsEarning = earning,
      approx = approx,
      transactions = orderedTxns,
    )
  }
}
