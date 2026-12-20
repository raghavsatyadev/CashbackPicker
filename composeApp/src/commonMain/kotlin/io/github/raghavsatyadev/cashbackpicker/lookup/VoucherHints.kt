package io.github.raghavsatyadev.cashbackpicker.lookup

import io.github.raghavsatyadev.cashbackpicker.merchant.SpendPurpose
import io.github.raghavsatyadev.cashbackpicker.rules.CatalogTips

/** A nudge to buy a brand voucher first, where a card pays more that way than on the direct spend. */
object VoucherHints {
  private val NON_VOUCHER_PURPOSES =
    setOf(
      SpendPurpose.WALLET_LOAD,
      SpendPurpose.GIFT_VOUCHER,
      SpendPurpose.RENT,
      SpendPurpose.GOVERNMENT,
      SpendPurpose.UTILITIES,
    )

  fun forSpend(
    tips: CatalogTips,
    cardId: String,
    merchantId: String?,
    mode: LookupMode,
    directRatePercent: Double,
    spendPurpose: SpendPurpose? = null,
  ): VoucherHint? {
    if (merchantId == null || merchantId !in tips.voucherBrands) return null
    if (spendPurpose in NON_VOUCHER_PURPOSES) return null
    return tips.vouchers
      .firstOrNull {
        it.cardId == cardId && directRatePercent < it.beatsBelowPercent && !(it.notOnline && mode == LookupMode.ONLINE)
      }
      ?.let { VoucherHint(it.title, it.detail) }
  }
}
