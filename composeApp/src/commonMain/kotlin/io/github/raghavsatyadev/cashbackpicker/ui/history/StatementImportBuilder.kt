package io.github.raghavsatyadev.cashbackpicker.ui.history

import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.track.Estimate
import io.github.raghavsatyadev.cashbackpicker.track.NewImportedTxn
import io.github.raghavsatyadev.cashbackpicker.track.ReconcileMatch
import io.github.raghavsatyadev.cashbackpicker.track.StatementReconciler
import kotlin.random.Random
import kotlin.time.Clock

/** Turns parsed statement rows into payments, each counted under the cap its card gives it. */
internal class StatementImportBuilder(private val catalog: Catalog?, private val wallet: Wallet) {

  /** Works oldest first so earlier rows use up a cap before later ones; keeps the given order. */
  fun newPayments(
    unmatched: List<NewImportedTxn>,
    selectedCardId: String?,
    existing: List<LoggedPayment>,
  ): List<ImportNewPayment> {
    if (unmatched.isEmpty()) return emptyList()
    val nowMs = Clock.System.now().toEpochMilliseconds()
    val running = existing.toMutableList()
    val built = arrayOfNulls<ImportNewPayment>(unmatched.size)
    for ((index, item) in unmatched.withIndex().sortedBy { it.value.txn.dateEpochMs ?: nowMs }) {
      val txn = item.txn
      val explicit = txn.cashback?.takeIf { it >= 0.0 }
      var counted: LoggedPayment? = null
      if (selectedCardId != null && catalog != null) {
        val atMs = txn.dateEpochMs ?: nowMs
        val draft =
          LoggedPayment(
            id = "draft-$index",
            atEpochMs = atMs,
            month = IndiaTime.monthKey(atMs),
            payeeName = txn.merchant,
            amount = txn.amount,
            funding = fundingOf(selectedCardId),
            cardId = selectedCardId,
            source = PaymentSource.MANUAL,
            dedupeKey = item.dedupeKey,
          )
        counted =
          if (explicit == null) Estimate.onCard(draft, wallet, catalog, running)
          else draft.copy(earned = explicit, capKey = Estimate.capKeyFor(draft, wallet, catalog))
        running += counted
      }
      val earned = explicit ?: counted?.earned ?: 0.0
      built[index] =
        ImportNewPayment(
          id = "${item.dedupeKey}#$index",
          txn = txn,
          dedupeKey = item.dedupeKey,
          displayEarned = earned,
          isEstimated = explicit == null && earned > 0.0,
          capKey = counted?.capKey,
        )
    }
    return built.filterNotNull()
  }

  /** The change each matched statement row makes to its logged payment, by payment id. */
  fun matchUpdates(
    matches: List<ReconcileMatch>,
    existing: List<LoggedPayment>,
  ): Map<String, (LoggedPayment) -> LoggedPayment> = matches.associate { m ->
    m.payment.id to { p: LoggedPayment -> applyMatch(p, m, existing) }
  }

  private fun applyMatch(p: LoggedPayment, m: ReconcileMatch, existing: List<LoggedPayment>): LoggedPayment {
    val next =
      p.copy(
        payeeName = m.proposedPayee ?: p.payeeName,
        earned = m.proposedEarned ?: p.earned,
        cardId = m.proposedCardId ?: p.cardId,
        funding = m.proposedCardId?.let { catalog?.card(it)?.funding } ?: p.funding,
      )
    if (catalog == null || next.cardId == null) return next
    return when {
      // Had no card, so nothing was ever worked out for it.
      m.proposedEarned == null && p.cardId == null && p.earned == 0.0 ->
        Estimate.onCard(next, wallet, catalog, existing.filter { it.id != p.id })
      next.cardId != p.cardId || next.capKey == null ->
        next.copy(capKey = Estimate.capKeyFor(next, wallet, catalog))
      else -> next
    }
  }

  fun entries(items: List<ImportNewPayment>, selectedCardId: String?): List<LoggedPayment> {
    val nowMs = Clock.System.now().toEpochMilliseconds()
    val funding = fundingOf(selectedCardId)
    return items.mapIndexed { index, item ->
      val atMs = item.txn.dateEpochMs ?: nowMs
      LoggedPayment(
        id = "$atMs-${Random.nextInt(1_000_000)}-$index",
        atEpochMs = atMs,
        month = IndiaTime.monthKey(atMs),
        payeeName = item.txn.merchant?.trim()?.takeIf { it.isNotBlank() && !StatementReconciler.isPolicyText(it) },
        amount = item.txn.amount,
        earned = item.displayEarned,
        funding = funding,
        cardId = selectedCardId,
        capKey = item.capKey,
        source = PaymentSource.MANUAL,
        dedupeKey = item.dedupeKey,
      )
    }
  }

  private fun fundingOf(cardId: String?): Funding =
    cardId?.let { catalog?.card(it)?.funding } ?: Funding.RUPAY_CREDIT
}
