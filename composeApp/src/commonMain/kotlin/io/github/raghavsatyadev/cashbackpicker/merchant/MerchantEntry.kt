package io.github.raghavsatyadev.cashbackpicker.merchant

import kotlinx.serialization.Serializable

/** One brand the classifier knows, built in ([MerchantSeeds]) or shipped with the catalogue. */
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
)
