package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.data.db.AlertEvidenceDao
import io.github.raghavsatyadev.cashbackpicker.data.db.AlertEvidenceEntity
import io.github.raghavsatyadev.cashbackpicker.data.db.amountToPaise
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantClassifier
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import kotlin.math.abs

/**
 * Ties card refunds to the purchases they give back, so a purchase stops counting as spend and its
 * cashback stops using up a limit. A refund with no clear purchase waits and changes nothing.
 */
internal object RefundMatcher {
  /** [AlertEvidenceEntity.kind] of a trusted card refund. Plain `REFUND` rows are never applied. */
  const val KIND = "CARD_REFUND"

  /** Banks post a refund up to a few months after the purchase. */
  private const val LOOKBACK_MS = 180L * 86_400_000L

  /** Two refund alerts from one source this far apart are two refunds. */
  private const val REPEAT_GAP_MS = 2 * 60 * 1000L

  private const val LIVE_PREFIX = "live:"

  class Plan(
    /** Purchase id by refund evidence id, for refunds that had none yet. */
    val links: Map<String, String>,
    /** New total refunded by purchase id. */
    val refunded: Map<String, Double>,
  )

  /** Only a refund that names a credit card can be tied to a card purchase. */
  fun isUsable(parsed: ParsedTxn): Boolean =
    parsed.kind == TxnKind.REFUND &&
      when (parsed.instrument) {
        Instrument.CREDIT_CARD -> true
        Instrument.UNKNOWN -> parsed.last4 != null
        Instrument.BANK_ACCOUNT,
        Instrument.DEBIT_CARD -> false
      }

  /** Links waiting refunds and updates the purchases they touch. Safe to run again at any time. */
  suspend fun apply(dao: AlertEvidenceDao, log: PaymentLog, wallet: Wallet, catalog: Catalog) {
    val refunds = dao.getByKind(KIND)
    if (refunds.isEmpty()) return
    val before = log.getAllFromDb()
    val plan = plan(refunds, before, wallet, catalog)
    plan.links.forEach { (evidenceId, paymentId) -> dao.linkPayment(evidenceId, paymentId) }
    if (plan.refunded.isNotEmpty()) {
      log.saveSettled(before, CapSettler.applyRefunds(wallet, catalog, before, plan.refunded))
    }
  }

  fun plan(refunds: List<AlertEvidenceEntity>, payments: List<LoggedPayment>, wallet: Wallet, catalog: Catalog): Plan {
    val links = HashMap<String, String>()
    val givenBack = HashMap<String, Long>()
    val events = groupCopies(refunds)
    for (event in events) {
      val paymentId = event.paymentId ?: continue
      // Copies of a refund already used up, even when the user has since deleted that purchase.
      event.alerts.filter { it.matchedPaymentId == null }.forEach { links[it.id] = paymentId }
      givenBack[paymentId] = (givenBack[paymentId] ?: 0L) + event.amountPaise
    }
    for (event in events) {
      if (event.paymentId != null) continue
      val card = cardOf(event, wallet) ?: continue
      val purchase = purchaseFor(event, card, payments, givenBack, catalog) ?: continue
      event.alerts.forEach { links[it.id] = purchase.id }
      givenBack[purchase.id] = (givenBack[purchase.id] ?: 0L) + event.amountPaise
    }
    val refunded = HashMap<String, Double>()
    for (p in payments) {
      val total = minOf(givenBack[p.id] ?: continue, amountToPaise(p.amount))
      if (total > amountToPaise(p.refunded)) refunded[p.id] = total / 100.0
    }
    return Plan(links, refunded)
  }

  private class Event(first: AlertEvidenceEntity) {
    val alerts = mutableListOf(first)
    val atEpochMs = first.atEpochMs
    val amountPaise = first.amountPaise
    val last4
      get() = alerts.firstNotNullOfOrNull { it.last4 }

    val bank
      get() = alerts.firstNotNullOfOrNull { it.bank }

    val merchant
      get() = alerts.firstNotNullOfOrNull { it.merchant }

    val vpa
      get() = alerts.firstNotNullOfOrNull { it.vpa }

    val paymentId
      get() = alerts.firstNotNullOfOrNull { it.matchedPaymentId }
  }

  /** One refund can arrive as an SMS, a notification and a mail; those count once. */
  private fun groupCopies(refunds: List<AlertEvidenceEntity>): List<Event> {
    val events = mutableListOf<Event>()
    for (r in refunds.sortedWith(compareBy({ it.atEpochMs }, { it.id }))) {
      val same = events.filter { isCopy(it, r) }.minByOrNull { abs(it.atEpochMs - r.atEpochMs) }
      if (same != null) same.alerts += r else events += Event(r)
    }
    return events
  }

  private fun isCopy(event: Event, r: AlertEvidenceEntity): Boolean {
    if (event.amountPaise != r.amountPaise) return false
    if (abs(event.atEpochMs - r.atEpochMs) > AlertReconciler.WIDE_WINDOW_MS) return false
    if (conflict(event.last4, r.last4) || conflict(event.bank, r.bank) || conflict(event.paymentId, r.matchedPaymentId)) {
      return false
    }
    val bothNamed = event.merchant != null && r.merchant != null
    if (bothNamed && !AlertReconciler.sameMerchant(event.merchant, r.merchant)) return false
    return event.alerts.none { a ->
      a.source == r.source && isLive(a) == isLive(r) && abs(a.atEpochMs - r.atEpochMs) >= REPEAT_GAP_MS
    }
  }

  private fun isLive(r: AlertEvidenceEntity) = r.sourceItemId.startsWith(LIVE_PREFIX)

  private fun conflict(a: String?, b: String?) = a != null && b != null && a != b

  private fun cardOf(event: Event, wallet: Wallet): OwnedCard? {
    val bank = event.bank
    return when {
      event.last4 != null -> Tracking.learnedCard(event.last4, bank, wallet)
      bank != null -> wallet.cards.filter { it.alertBank == bank }.singleOrNull()
      else -> null
    }
  }

  private fun purchaseFor(
    event: Event,
    card: OwnedCard,
    payments: List<LoggedPayment>,
    givenBack: Map<String, Long>,
    catalog: Catalog,
  ): LoggedPayment? {
    val ids = card.formerIds.toSet() + card.cardId
    val refundBrand = brandOf(event.merchant, event.vpa, catalog)
    return payments
      .filter { it.cardId in ids && it.atEpochMs <= event.atEpochMs && it.atEpochMs >= event.atEpochMs - LOOKBACK_MS }
      .mapNotNull { p ->
        val left = amountToPaise(p.amount) - maxOf(givenBack[p.id] ?: 0L, amountToPaise(p.refunded))
        if (left < event.amountPaise) return@mapNotNull null
        val exact = left == event.amountPaise
        val score =
          when (sameShop(event, refundBrand, p, catalog)) {
            true -> if (exact) 3 else 2
            // One side has no name, so only the exact amount can tell.
            null -> if (exact) 1 else 0
            false -> 0
          }
        if (score == 0) null else p to score
      }
      .maxWithOrNull(compareBy({ it.second }, { it.first.atEpochMs }))
      ?.first
  }

  /** Null when the refund or the purchase doesn't say which shop it was. */
  private fun sameShop(event: Event, refundBrand: String?, p: LoggedPayment, catalog: Catalog): Boolean? {
    if (AlertReconciler.sameMerchant(event.merchant, p.payeeName) || AlertReconciler.sameVpa(event.vpa, p.payeeVpa)) return true
    val brand = brandOf(p.payeeName, p.payeeVpa, catalog)
    if (refundBrand != null && refundBrand == brand) return true
    val refundNamed = event.merchant != null || event.vpa != null
    val purchaseNamed = !p.payeeName.isNullOrBlank() || p.payeeVpa.isNotBlank()
    return if (refundNamed && purchaseNamed) false else null
  }

  private fun brandOf(name: String?, vpa: String?, catalog: Catalog): String? =
    MerchantClassifier.classify(name, vpa, catalog.merchants)?.takeIf { it.isBrand }?.entryId
}

/**
 * Saves the rows [CapSettler] changed, leaving out any row the user changed since [before] was read.
 */
internal suspend fun PaymentLog.saveSettled(before: List<LoggedPayment>, changed: List<LoggedPayment>) {
  if (changed.isEmpty()) return
  val read = before.associateBy { it.id }
  updateAllSuspend(
    changed.associate { next ->
      next.id to
        { now: LoggedPayment ->
          val was = read[now.id]
          if (now.earned == was?.earned && now.cardId == was.cardId && now.refunded == was.refunded) {
            now.copy(
              earned = next.earned,
              capKey = next.capKey,
              refunded = next.refunded,
              bestOptionReward = next.bestOptionReward,
              missingAppReward = next.missingAppReward,
            )
          } else {
            now
          }
        }
    }
  )
}
