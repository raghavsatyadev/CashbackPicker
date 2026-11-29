package io.github.raghavsatyadev.cashbackpicker.rules

import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard

/**
 * Reward-point cards store rates and rupee caps at the catalogue's assumed point value. When the
 * user sets their own value, every rupee figure on the card scales by the same factor, so the
 * engine, estimates and the wallet all agree.
 */
object PointValues {
  /** User value over catalogue value; 1.0 for cashback cards or when there's no override. */
  fun factor(card: CardProduct, owned: OwnedCard?): Double {
    val base = card.pointValueRupees ?: return 1.0
    val mine = owned?.pointValueOverride ?: return 1.0
    return if (base > 0.0 && mine > 0.0) mine / base else 1.0
  }

  /** The rupee value of one point this user goes by, or null for a cashback card. */
  fun effective(card: CardProduct, owned: OwnedCard?): Double? =
    card.pointValueRupees?.let { base -> owned?.pointValueOverride?.takeIf { it > 0.0 } ?: base }

  /** [card] with rates, tiers, caps and bonus values scaled to the user's point value. */
  fun apply(card: CardProduct, owned: OwnedCard?): CardProduct {
    val f = factor(card, owned)
    if (f == 1.0) return card
    return card.copy(
      upiRules =
        card.upiRules.map { r ->
          r.copy(
            ratePercent = r.ratePercent * f,
            monthlyCap = r.monthlyCap?.times(f),
            tiers = r.tiers.map { it.copy(ratePercent = it.ratePercent * f) },
          )
        },
      milestones =
        card.milestones.map { m ->
          if (m.kind == MilestoneKind.BONUS) m.copy(valueRupees = m.valueRupees?.times(f)) else m
        },
      pointValueRupees = effective(card, owned),
    )
  }
}
