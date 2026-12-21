package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import kotlin.math.abs

/**
 * Holds estimated cashback to the card's limits, oldest payment first. A scan reads the newest alerts
 * first, so each estimate can't know what earlier payments had already used up.
 */
internal object CapSettler {
  private const val YEAR_MS = 370L * 86_400_000L
  private const val HALF_PAISA = 0.005
  private val ESTIMATED_SOURCES = setOf(PaymentSource.SMS, PaymentSource.NOTIFICATION, PaymentSource.EMAIL)

  /**
   * The rows whose cashback or cap changes. Rows holding a plain estimate (or matching the estimate
   * under [previous] before a delete/restore/edit) are recomputed, while amounts the user typed or a
   * statement gave stay as they are.
   */
  fun settle(
    wallet: Wallet,
    catalog: Catalog,
    payments: List<LoggedPayment>,
    previous: List<LoggedPayment> = emptyList(),
  ): List<LoggedPayment> {
    val changed = mutableListOf<LoggedPayment>()
    for (owned in wallet.cards) {
      val card = catalog.card(owned.cardId) ?: continue
      val only = catalog.copy(cards = listOf(card))
      val ids = owned.formerIds.toSet() + owned.cardId
      val prevRows = if (previous.isEmpty()) emptyList() else previous.filter { it.cardId in ids }.sortedBy { it.atEpochMs }
      val prevIndex = prevRows.withIndex().associate { (i, row) -> row.id to i }
      val running = ArrayDeque<LoggedPayment>()
      for (p in payments.filter { it.cardId in ids }.sortedBy { it.atEpochMs }) {
        while (running.isNotEmpty() && running.first().atEpochMs < p.atEpochMs - YEAR_MS) running.removeFirst()
        val wasEstimated =
          p.cardId == owned.cardId &&
            p.source in ESTIMATED_SOURCES &&
            (isPlainEstimate(p, wallet, only) ||
              prevIndex[p.id]?.let { idx ->
                val from = p.atEpochMs - YEAR_MS
                isEstimate(p, wallet, only, prevRows.subList(0, idx).filter { it.atEpochMs >= from })
              } == true)
        val next =
          if (wasEstimated) {
            Estimate.onCard(p, wallet, only, running)
          } else {
            p
          }
        if (next != p) changed += next
        running += next
      }
    }
    return changed
  }

  /**
   * The rows that change when [refunded] (new total by payment id) goes in: those payments, and later
   * estimates on the same card that were held back by a limit the refund frees up.
   */
  fun applyRefunds(
    wallet: Wallet,
    catalog: Catalog,
    payments: List<LoggedPayment>,
    refunded: Map<String, Double>,
  ): List<LoggedPayment> {
    val changed = mutableListOf<LoggedPayment>()
    for (owned in wallet.cards) {
      val ids = owned.formerIds.toSet() + owned.cardId
      val rows = payments.filter { it.cardId in ids }.sortedBy { it.atEpochMs }
      if (rows.none { it.id in refunded }) continue
      val only = catalog.card(owned.cardId)?.let { catalog.copy(cards = listOf(it)) }
      val old = ArrayList<LoggedPayment>(rows.size)
      val new = ArrayList<LoggedPayment>(rows.size)
      for (p in rows) {
        val from = p.atEpochMs - YEAR_MS
        // Read before the refund goes in: an amount the user typed or a statement gave is only scaled.
        val estimated =
          only != null &&
            p.cardId == owned.cardId &&
            p.source in ESTIMATED_SOURCES &&
            (isPlainEstimate(p, wallet, only) || isEstimate(p, wallet, only, old.filter { it.atEpochMs >= from }))
        val given = refunded[p.id]?.let(p::withRefund) ?: p
        val next =
          if (estimated && only != null) {
            Estimate.onCard(given, wallet, only, new.filter { it.atEpochMs >= from })
          } else {
            given
          }
        if (next != p) changed += next
        old += p
        new += next
      }
    }
    return changed
  }

  fun isPlainEstimate(p: LoggedPayment, wallet: Wallet, catalog: Catalog): Boolean =
    isEstimate(p, wallet, catalog, emptyList())

  /** True if [p] matches either an uncapped estimate or its estimate under [allPayments]. */
  fun isEstimateIn(
    p: LoggedPayment,
    wallet: Wallet,
    catalog: Catalog,
    allPayments: List<LoggedPayment>,
  ): Boolean {
    if (isPlainEstimate(p, wallet, catalog)) return true
    val cardId = p.cardId ?: return false
    val owned = wallet.cards.firstOrNull { it.cardId == cardId } ?: return false
    val only = catalog.card(cardId)?.let { catalog.copy(cards = listOf(it)) } ?: return false
    val ids = owned.formerIds.toSet() + owned.cardId
    val from = p.atEpochMs - YEAR_MS
    val cardRows = allPayments.filter { it.cardId in ids }.sortedBy { it.atEpochMs }
    val idx = cardRows.indexOfFirst { it.id == p.id }
    val earlier = if (idx >= 0) cardRows.subList(0, idx).filter { it.atEpochMs >= from } else emptyList()
    return isEstimate(p, wallet, only, earlier)
  }

  /** Also true for the card rate that older versions gave payments made by UPI or before a merchant matched. */
  private fun isEstimate(p: LoggedPayment, wallet: Wallet, catalog: Catalog, earlier: List<LoggedPayment>): Boolean {
    fun matches(row: LoggedPayment, ignoreUpi: Boolean) =
      abs(Estimate.onCard(row, wallet, catalog, earlier, ignoreUpi).earned - p.earned) <= HALF_PAISA
    if (matches(p, ignoreUpi = false) || (p.alertSaysUpi && matches(p, ignoreUpi = true))) return true
    // Older catalogues couldn't match some merchants, so those rows were saved at the uncategorized base rate.
    val bare = p.copy(category = null, mcc = null, payeeName = null, payeeVpa = "", spendContextId = null)
    return matches(bare, ignoreUpi = false) || (p.alertSaysUpi && matches(bare, ignoreUpi = true))
  }
}
