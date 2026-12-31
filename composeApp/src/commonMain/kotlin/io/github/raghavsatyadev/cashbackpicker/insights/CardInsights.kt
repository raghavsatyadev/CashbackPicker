package io.github.raghavsatyadev.cashbackpicker.insights

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.rules.CapPeriod
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.CardMotif
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Cycles
import io.github.raghavsatyadev.cashbackpicker.rules.Fees
import io.github.raghavsatyadev.cashbackpicker.rules.MilestoneKind
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import io.github.raghavsatyadev.cashbackpicker.rules.NextMilestone

/** Where one owned card stands right now: cap, next milestone and fee waiver. */
@Immutable
data class CardInsight(
  val cardId: String,
  val name: String,
  val issuer: String,
  val network: String,
  val artColor: String?,
  val artAccentColor: String? = null,
  val artMotif: CardMotif = CardMotif.CLASSIC,
  val portrait: Boolean = false,
  val last4: String?,
  /** Cashback counted against the card's monthly caps this month; null when no rule is capped. */
  val capUsed: Double?,
  val capTotal: Double?,
  val capPeriod: CapPeriod = CapPeriod.MONTH,
  val spentYear: Double,
  val next: NextMilestone?,
  /** 0..1 toward [next]. */
  val nextFraction: Float,
  /** False when the card has no spend tiers or milestones besides a fee waiver. */
  val hasMilestones: Boolean,
  val feeWaiver: FeeWaiver?,
)

@Immutable
data class FeeWaiver(val spent: Double, val target: Double, val daysLeft: Int, val reached: Boolean)

object CardInsights {
  /** One entry per owned card the catalogue knows, in wallet order; based on [nowMs], not a picked month. */
  fun of(cards: List<OwnedCard>, catalog: Catalog, payments: List<LoggedPayment>, nowMs: Long): List<CardInsight> {
    // The cap ring shows the current window (month, statement cycle or card year), not a picked month.
    val earnedByCap = Cycles.earnedByCap(Wallet(cards = cards), catalog, payments, nowMs)
    val yearSpend = Milestones.yearSpend(cards, payments, nowMs)
    return cards.mapNotNull { owned ->
      val card = catalog.card(owned.cardId)?.let { Fees.apply(it, owned) } ?: return@mapNotNull null
      if (card.kind == CardKind.BANK_ACCOUNT) return@mapNotNull null
      // Rules that share a cap group count once.
      val caps =
        card.upiRules.indices
          .mapNotNull { i -> Cycles.effectiveCap(card, i, earnedByCap, owned)?.let { i to it } }
          .distinctBy { (i, _) -> Cycles.capKey(card, i) }
      val capTotal = caps.sumOf { it.second }.takeIf { caps.isNotEmpty() }
      val capUsed = capTotal?.let { caps.sumOf { (i, _) -> earnedByCap[Cycles.capKey(card, i)] ?: 0.0 } }
      val spent = yearSpend[owned.cardId] ?: 0.0
      val rule = card.upiRules.firstOrNull { it.tiers.isNotEmpty() }
      val next = Milestones.next(card, rule, spent)
      val fraction = next?.let { (spent / (spent + it.spendLeft)).toFloat().coerceIn(0f, 1f) } ?: 1f
      val start = Milestones.cardYearStart(nowMs, owned.yearStartMonth, owned.yearStartDay)
      val waiver =
        card.milestones.firstOrNull { it.kind == MilestoneKind.FEE_WAIVER }?.let {
          FeeWaiver(spent, it.spend, Insights.daysLeftInCardYear(nowMs, start), spent >= it.spend)
        }
      CardInsight(
        cardId = card.id,
        name = card.name,
        issuer = card.issuer,
        network = card.displayNetwork(owned),
        artColor = card.artColor,
        artAccentColor = card.artAccentColor,
        artMotif = card.artMotif,
        portrait = card.portrait,
        last4 = owned.displayLast4,
        capUsed = capUsed,
        capTotal = capTotal,
        capPeriod = card.capPeriod,
        spentYear = spent,
        next = next,
        nextFraction = fraction,
        hasMilestones = rule != null || card.milestones.any { it.kind != MilestoneKind.FEE_WAIVER },
        feeWaiver = waiver,
      )
    }
  }
}

/** Payments as CSV for the user's own export. Cells are quoted and guarded against spreadsheet formulas. */
object PaymentsCsv {
  private val HEADER =
    listOf("date", "month", "payee", "vpa", "amount", "refunded", "earned", "best_reward", "took_best", "card", "app", "funding", "category", "source", "txn_id", "missing_app", "missing_app_reward")

  fun build(payments: List<LoggedPayment>, names: (String) -> String?): String = buildString {
    appendLine(HEADER.joinToString(","))
    payments.sortedBy { it.atEpochMs }.forEach { p ->
      val cells =
        listOf(
          IndiaTime.dayKey(p.atEpochMs),
          p.month,
          p.payeeName.orEmpty(),
          p.payeeVpa,
          money(p.amount),
          money(p.refunded),
          money(p.earned),
          p.bestOptionReward?.let(::money).orEmpty(),
          p.tookBest?.toString().orEmpty(),
          p.cardId?.let { names(it) ?: it }.orEmpty(),
          p.appId?.let { names(it) ?: it }.orEmpty(),
          p.funding.name,
          p.category?.name.orEmpty(),
          p.source.name,
          p.txnId.orEmpty(),
          p.missingAppId?.let { names(it) ?: it }.orEmpty(),
          p.missingAppReward?.let(::money).orEmpty(),
        )
      appendLine(cells.joinToString(",") { cell(it) })
    }
  }

  /** Two decimals without locale, e.g. 12.5 -> "12.50". */
  internal fun money(v: Double): String {
    val paise = kotlin.math.round(v * 100).toLong()
    val sign = if (paise < 0) "-" else ""
    val abs = kotlin.math.abs(paise)
    return "$sign${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
  }

  /** Quotes when needed; a leading = + - @ (from untrusted QR or SMS text) is defused with '. */
  internal fun cell(raw: String): String {
    val safe = if (raw.isNotEmpty() && raw[0] in "=+-@\t\r" && raw.toDoubleOrNull() == null) "'$raw" else raw
    val needsQuotes = safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' } || safe != safe.trim()
    return if (needsQuotes) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
  }
}
