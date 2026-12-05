package io.github.raghavsatyadev.cashbackpicker.rules

import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard

/**
 * A lifetime-free card has no annual fee and nothing to waive, so its fee reads as nil everywhere:
 * net value, the card's milestones, the fee-waiver reminder and Insights. Applying this once to the
 * card keeps every fee consumer in step.
 */
object Fees {
  fun apply(card: CardProduct, owned: OwnedCard?): CardProduct {
    if (owned?.lifetimeFree != true) return card
    return card.copy(
      annualFee = null,
      milestones = card.milestones.filter { it.kind != MilestoneKind.FEE_WAIVER },
    )
  }
}
