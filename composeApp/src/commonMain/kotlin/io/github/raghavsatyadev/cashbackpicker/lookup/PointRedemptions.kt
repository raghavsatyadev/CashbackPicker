package io.github.raghavsatyadev.cashbackpicker.lookup

import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.PointValues

/** What one card's points are worth per way of redeeming, taken from its catalogue rule notes. */
internal object PointRedemptions {
  private class Info(
    val cash: Double? = null,
    val best: Double? = null,
    val use: String? = null,
    val terms: String? = null,
  )

  private const val EDGE_TRANSFER = "5:2 partner transfer (vouchers ₹0.20)"

  private val BY_CARD: Map<String, Info> =
    mapOf(
      "hdfc_regalia_gold" to Info(0.20, 0.50, "SmartBuy travel and Gold Catalogue"),
      "hdfc_infinia_metal" to Info(0.30, 1.0, "SmartBuy flights and hotels, 1:1 airmiles"),
      "hdfc_dcb_metal" to Info(best = 1.0, use = "SmartBuy travel, 1:1 airmiles"),
      "hdfc_dcp" to Info(best = 0.50, use = "SmartBuy travel and Dining Catalogue"),
      "hdfc_millennia" to Info(cash = 1.0, terms = "₹50 + GST redemption fee; up to 3,000 points as cash a month"),
      "sbi_simplysave_upi_rupay" to Info(cash = 0.25, terms = "Redeem from 2,000 points; redemption fee applies"),
      "sbi_simplyclick" to Info(terms = "₹99 + GST redemption fee"),
      "sbi_prime" to Info(cash = 0.25),
      "icici_emeralde_private_metal" to Info(0.40, 1.0, "iShop travel, luxury vouchers, 1:1 airmiles"),
      "axis_magnus" to Info(best = 0.40, use = EDGE_TRANSFER),
      "axis_reserve" to Info(best = 0.40, use = EDGE_TRANSFER),
      "amex_mrcc" to Info(best = 0.55, use = "1:1 Marriott transfer (vouchers ₹0.40)"),
      "kotak_league_platinum" to Info(0.07, 0.10, "vouchers"),
      "kotak_solitaire" to Info(best = 1.0, use = "travel (vouchers ₹0.50)"),
      "yes_pop_club_rupay" to Info(cash = 0.10),
    )

  /** [card] is the unscaled catalogue card; [rewardRupees] is already at the user's point value. */
  fun breakdown(card: CardProduct, owned: OwnedCard?, rewardRupees: Double?): RedemptionBreakdown {
    val value = PointValues.effective(card, owned) ?: return RedemptionBreakdown()
    val info = BY_CARD[card.id]
    return RedemptionBreakdown(
      isPoints = true,
      programme = card.pointProgramme,
      pointValue = value,
      userValue = value != card.pointValueRupees,
      points = rewardRupees?.let { if (value > 0.0) it / value else null },
      cashPerPoint = info?.cash,
      bestPerPoint = info?.best,
      bestUse = info?.use,
      terms = info?.terms,
    )
  }
}
