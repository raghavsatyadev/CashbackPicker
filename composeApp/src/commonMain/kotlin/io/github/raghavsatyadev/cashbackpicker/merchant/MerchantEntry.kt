package io.github.raghavsatyadev.cashbackpicker.merchant

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/** What kind of spend is happening at a multi-purpose brand (direct purchase vs wallet load, etc.). */
@Serializable
enum class SpendPurpose {
  DIRECT,
  WALLET_LOAD,
  GIFT_VOUCHER,
  GROCERY,
  UTILITIES,
  RECHARGE,
  TRAVEL,
  RENT,
  EDUCATION,
  DINING,
  ELECTRONICS,
  GOVERNMENT,
  ENTERTAINMENT,
}

/** One spend context for a brand that posts different MCCs depending on where you spend. */
@Immutable
@Serializable
data class MerchantContext(
  val id: String,
  val purpose: SpendPurpose,
  val category: Category,
  /** Likely 4-digit MCC for this context; a real QR MCC always wins over this. */
  val mcc: String? = null,
  val default: Boolean = false,
)

/** One brand the classifier knows, built in ([MerchantSeeds]) or shipped with the catalogue. */
@Immutable
@Serializable
data class MerchantEntry(
  /** A catalogue entry with a built-in id replaces that seed. */
  val id: String,
  val category: Category,
  /** Brand phrases, matched as whole words; the longest match wins. */
  val names: List<String> = emptyList(),
  /** A full handle `x@bank` (exact), or a prefix of one such as `x@` or `x.rzp`. */
  val vpas: List<String> = emptyList(),
  /** Hint only: what banks usually code this brand as. */
  val mcc: String? = null,
  /** Tie-break between matches of the same length. */
  val priority: Int = 0,
  /** Optional spend contexts when this brand uses different MCCs (e.g. direct vs wallet reload). */
  val contexts: List<MerchantContext> = emptyList(),
  /** Source URL for MCC facts (optional; ignored by older app builds). */
  val source: String? = null,
  /** ISO date `YYYY-MM-DD` when MCC facts were checked (optional; ignored by older app builds). */
  val checkedOn: String? = null,
) {
  val hasMultipleContexts: Boolean
    get() = contexts.size > 1

  fun defaultContext(): MerchantContext? = contexts.firstOrNull { it.default } ?: contexts.firstOrNull()

  fun contextById(contextId: String?): MerchantContext? =
    contextId?.let { id -> contexts.firstOrNull { it.id == id } }

  fun effectiveCategory(contextId: String? = null): Category =
    contextById(contextId)?.category ?: defaultContext()?.category ?: category

  fun effectiveMcc(contextId: String? = null): String? =
    contextById(contextId)?.mcc ?: defaultContext()?.mcc ?: mcc

  fun effectivePurpose(contextId: String? = null): SpendPurpose =
    contextById(contextId)?.purpose ?: defaultContext()?.purpose ?: SpendPurpose.DIRECT
}
