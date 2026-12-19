package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.data.db.AlertEvidenceEntity
import kotlin.math.abs

/**
 * Tells two purchases of the same amount on one card apart from two alerts about one purchase. A bank
 * sends one SMS (and one mail) per purchase, so a second one from the same source is a new purchase.
 */
internal object RepeatPurchase {
  /** A bank that sends an alert twice does it at once; a real repeat purchase takes longer. */
  private const val MIN_GAP_MS = 2 * 60 * 1000L

  private const val LIVE_PREFIX = "live:"

  /**
   * True when [incoming] reports another purchase than [owner] does. [sentAtEpochMs] is the sent time
   * of an incoming inbox SMS, whose own time is when the phone received it.
   */
  fun isSeparate(owner: AlertEvidenceEntity, incoming: AlertEvidenceEntity, sentAtEpochMs: Long?): Boolean {
    if (owner.sourceItemId == incoming.sourceItemId || owner.source != incoming.source) return false
    if (incoming.source != PaymentSource.SMS.name && incoming.source != PaymentSource.EMAIL.name) return false
    if (owner.kind != TxnKind.DEBIT.name || incoming.kind != TxnKind.DEBIT.name) return false
    if (owner.last4 == null || owner.last4 != incoming.last4) return false
    if (owner.bank == null || owner.bank != incoming.bank) return false
    val ownerLive = owner.sourceItemId.startsWith(LIVE_PREFIX)
    val incomingLive = incoming.sourceItemId.startsWith(LIVE_PREFIX)
    return when {
      // The inbox copy of an SMS already seen live: only its sent time can tell.
      ownerLive && !incomingLive ->
        sentAtEpochMs != null && abs(sentAtEpochMs - owner.atEpochMs) >= MIN_GAP_MS
      // An SMS can't be sent after the phone already has it, so a later one is new.
      !ownerLive && incomingLive -> incoming.atEpochMs - owner.atEpochMs >= MIN_GAP_MS
      else -> abs(incoming.atEpochMs - owner.atEpochMs) >= MIN_GAP_MS
    }
  }

  /** The alert from [source] that [payment] stands for: of its [linked] alerts, the one closest in time. */
  fun owner(payment: LoggedPayment, linked: List<AlertEvidenceEntity>, source: String): AlertEvidenceEntity? =
    linked.filter { it.source == source }.minByOrNull { abs(it.atEpochMs - payment.atEpochMs) }
}
