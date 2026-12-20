package io.github.raghavsatyadev.cashbackpicker.rules

import kotlinx.serialization.Serializable

/** An offer on top of the reward rate, matched by card, brand and network. */
@Serializable
data class PerkTip(
  val cardId: String,
  val merchantIds: List<String>,
  /** Empty means any network of the card. */
  val networks: List<String> = emptyList(),
  val title: String,
  val detail: String,
  /** False when the offer could not be confirmed on a current issuer page. */
  val verified: Boolean = true,
)

/** A nudge to buy a brand voucher first on this card. */
@Serializable
data class VoucherTip(
  val cardId: String,
  val title: String,
  val detail: String,
  /** Direct rates at or above this already match what a voucher would add. */
  val beatsBelowPercent: Double,
  /** The spend already earns the voucher's rate online, so the tip is for counters and QRs only. */
  val notOnline: Boolean = false,
)

/** What one point of a card is worth per way of redeeming it. */
@Serializable
data class RedemptionTip(
  val cardId: String,
  val cashPerPoint: Double? = null,
  val bestPerPoint: Double? = null,
  val bestUse: String? = null,
  /** Redemption fee, minimum or ceiling. */
  val terms: String? = null,
)

/** Lookup hints shipped with the catalogue, so they change without an app update. */
@Serializable
data class CatalogTips(
  val perks: List<PerkTip> = emptyList(),
  /** Merchant ids widely sold as gift vouchers. */
  val voucherBrands: List<String> = emptyList(),
  val vouchers: List<VoucherTip> = emptyList(),
  val redemptions: List<RedemptionTip> = emptyList(),
)
