package io.github.raghavsatyadev.cashbackpicker.smart

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Fees
import io.github.raghavsatyadev.cashbackpicker.rules.MilestoneKind
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones

/** What an owned card is worth this card year once its fee is counted. Fee includes 18% GST. */
@Immutable
data class FeeValue(
  /** Cashback logged on the card this card year. */
  val rewards: Double,
  /** Bonus milestones already reached this card year. */
  val bonuses: Double,
  val fee: Double,
  /** True when the fee-waiver spend is reached, so the fee comes back. */
  val waived: Boolean,
  /** Spend still needed for the waiver; null when there is no waiver or it is reached. */
  val waiverSpendLeft: Double?,
) {
  /** rewards + bonuses − fee (+ fee when waived). */
  val net: Double
    get() = rewards + bonuses - fee + if (waived) fee else 0.0
}

object FeeValues {
  fun of(base: CardProduct, owned: OwnedCard, payments: List<LoggedPayment>, nowMs: Long): FeeValue {
    val card = Fees.apply(base, owned)
    val startMs = Milestones.cardYearStartMs(nowMs, owned.yearStartMonth, owned.yearStartDay)
    val rewards = payments.filter { (it.cardId == card.id || it.cardId in owned.formerIds) && it.atEpochMs >= startMs && it.atEpochMs <= nowMs }.sumOf { it.earned }
    val spent = Milestones.yearSpend(listOf(owned), payments, nowMs)[card.id] ?: 0.0
    val bonuses = card.milestones.filter { it.kind == MilestoneKind.BONUS && spent >= it.spend }.sumOf { it.valueRupees ?: 0.0 }
    val fee = card.feeWithGst ?: 0.0
    val waiver = card.milestones.filter { it.kind == MilestoneKind.FEE_WAIVER }.minByOrNull { it.spend }
    val waived = fee > 0.0 && waiver != null && spent >= waiver.spend
    val left = if (fee > 0.0 && waiver != null && !waived) waiver.spend - spent else null
    return FeeValue(rewards, bonuses, fee, waived, left)
  }
}
