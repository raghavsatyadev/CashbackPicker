package io.github.raghavsatyadev.cashbackpicker.lookup

import io.github.raghavsatyadev.cashbackpicker.merchant.SpendPurpose

/** A nudge to buy a brand voucher first, where a card pays more that way than on the direct spend. */
object VoucherHints {
  /** Brands widely sold as GyFTR or Amazon Pay gift vouchers. */
  private val VOUCHER_BRANDS =
    setOf(
      "amazon", "flipkart", "swiggy", "swiggy_instamart", "zomato", "bigbasket", "blinkit", "zepto", "myntra",
      "ajio", "nykaa", "tata_cliq", "bookmyshow", "pvr_inox", "uber", "makemytrip", "croma",
      "reliance_digital", "decathlon", "ikea", "starbucks", "dominos",
    )

  private val SMARTBUY =
    mapOf(
      "hdfc_infinia_metal" to
        VoucherHint("HDFC SmartBuy GyFTR", "Up to 16.67% back in points, capped at 3,000 bonus points a month."),
      "hdfc_dcb_metal" to
        VoucherHint("HDFC SmartBuy GyFTR", "Accelerated points on vouchers, capped at 3,000 bonus points a month."),
      "hdfc_regalia_gold" to
        VoucherHint("HDFC SmartBuy GyFTR", "Vouchers bought on SmartBuy can earn bonus points. Check today's multiplier."),
      "hdfc_millennia" to
        VoucherHint("HDFC SmartBuy GyFTR", "Vouchers bought on SmartBuy can earn extra CashPoints. Check today's rate."),
    )

  private val AMEX =
    mapOf(
      "amex_gold_charge" to VoucherHint("Amex Reward Multiplier", "5X points (4.5%) on brand vouchers."),
      "amex_platinum_reserve" to VoucherHint("Amex Reward Multiplier", "3X points on brand vouchers."),
    )

  private val NON_VOUCHER_PURPOSES =
    setOf(
      SpendPurpose.WALLET_LOAD,
      SpendPurpose.GIFT_VOUCHER,
      SpendPurpose.RENT,
      SpendPurpose.GOVERNMENT,
      SpendPurpose.UTILITIES,
    )

  fun forSpend(
    cardId: String,
    merchantId: String?,
    mode: LookupMode,
    directRatePercent: Double,
    spendPurpose: SpendPurpose? = null,
  ): VoucherHint? {
    if (merchantId == null || merchantId !in VOUCHER_BRANDS) return null
    if (spendPurpose in NON_VOUCHER_PURPOSES) return null
    SMARTBUY[cardId]?.let { return it.takeIf { directRatePercent < SMARTBUY_BEATS_BELOW } }
    AMEX[cardId]?.let { return it.takeIf { directRatePercent < AMEX_BEATS_BELOW } }
    // SBI Cashback pays 5% online but 1% at a counter; a gift card moves the spend online.
    return if (cardId == "sbi_cashback" && mode != LookupMode.ONLINE && directRatePercent < 5.0) {
      VoucherHint("Amazon Pay gift card", "Buying one online first may earn 5%. Check SBI excludes no gift cards.")
    } else null
  }

  /** Direct rates at or above these already match what a voucher would add. */
  private const val SMARTBUY_BEATS_BELOW = 5.0
  private const val AMEX_BEATS_BELOW = 4.5
}
