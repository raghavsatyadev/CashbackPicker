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
   * The rows whose cashback or cap changes. Only rows still holding the plain estimate (no limit
   * applied yet) are touched, so amounts the user typed or a statement gave stay as they are.
   */
  fun settle(wallet: Wallet, catalog: Catalog, payments: List<LoggedPayment>): List<LoggedPayment> {
    val changed = mutableListOf<LoggedPayment>()
    for (owned in wallet.cards) {
      val card = catalog.card(owned.cardId) ?: continue
      val only = catalog.copy(cards = listOf(card))
      val ids = owned.formerIds.toSet() + owned.cardId
      val running = ArrayDeque<LoggedPayment>()
      for (p in payments.filter { it.cardId in ids }.sortedBy { it.atEpochMs }) {
        while (running.isNotEmpty() && running.first().atEpochMs < p.atEpochMs - YEAR_MS) running.removeFirst()
        val next =
          if (p.cardId == owned.cardId && p.source in ESTIMATED_SOURCES && isPlainEstimate(p, wallet, only)) {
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

  fun isPlainEstimate(p: LoggedPayment, wallet: Wallet, catalog: Catalog): Boolean =
    abs(Estimate.onCard(p, wallet, catalog, emptyList()).earned - p.earned) <= HALF_PAISA
}
