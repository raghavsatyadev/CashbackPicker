package io.github.raghavsatyadev.cashbackpicker.lookup

import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.CatalogTips
import io.github.raghavsatyadev.cashbackpicker.rules.PointValues

/** What one card's points are worth per way of redeeming, from the catalogue's tips. */
internal object PointRedemptions {
  /** [card] is the unscaled catalogue card; [rewardRupees] is already at the user's point value. */
  fun breakdown(tips: CatalogTips, card: CardProduct, owned: OwnedCard?, rewardRupees: Double?): RedemptionBreakdown {
    val value = PointValues.effective(card, owned) ?: return RedemptionBreakdown()
    val info = tips.redemptions.firstOrNull { it.cardId == card.id }
    return RedemptionBreakdown(
      isPoints = true,
      programme = card.pointProgramme,
      pointValue = value,
      userValue = value != card.pointValueRupees,
      points = rewardRupees?.let { if (value > 0.0) it / value else null },
      cashPerPoint = info?.cashPerPoint,
      bestPerPoint = info?.bestPerPoint,
      bestUse = info?.bestUse,
      terms = info?.terms,
    )
  }
}
