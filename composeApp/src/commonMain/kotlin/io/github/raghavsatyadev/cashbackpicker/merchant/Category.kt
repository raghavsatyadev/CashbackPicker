package io.github.raghavsatyadev.cashbackpicker.merchant

import kotlinx.serialization.Serializable

/**
 * Broad spend groups card terms talk about. Card rules name these instead of raw MCCs, so one
 * table here keeps every rule in step.
 */
@Serializable
enum class Category {
  TRAVEL,
  FUEL,
  GROCERY,
  DINING,
  UTILITIES,
  TELECOM,
  INSURANCE,
  GOVERNMENT,
  EDUCATION,
  RENT,
  FINANCIAL,
  GAMBLING,
  HEALTH,
  SHOPPING,
  ELECTRONICS,
  JEWELLERY,
  ENTERTAINMENT,
  SERVICES,
  OTHER,
}

object MccCategories {
  /** Null MCC (person QR or `0000`) has no category. */
  fun of(mcc: String?): Category? {
    val code = mcc?.toIntOrNull() ?: return null
    return when (code) {
      in 3000..3999,
      4111,
      4112,
      4121,
      4131,
      4411,
      4511,
      4722,
      4784,
      7011,
      7512 -> Category.TRAVEL
      5541,
      5542,
      5983,
      5172,
      5552 -> Category.FUEL
      in 5411..5499 -> Category.GROCERY
      in 5811..5814 -> Category.DINING
      4900 -> Category.UTILITIES
      4812,
      4814,
      4816,
      4899 -> Category.TELECOM
      5960,
      6300,
      6381,
      6399 -> Category.INSURANCE
      in 9211..9405 -> Category.GOVERNMENT
      in 8211..8299,
      8351 -> Category.EDUCATION
      6513 -> Category.RENT
      in 6010..6051,
      6211,
      6540,
      6541,
      4829 -> Category.FINANCIAL
      7995,
      in 7800..7802 -> Category.GAMBLING
      5122,
      5912,
      5975,
      5976,
      in 8011..8099 -> Category.HEALTH
      5732,
      5734,
      5045,
      5722 -> Category.ELECTRONICS
      5094,
      5944 -> Category.JEWELLERY
      5815,
      5816,
      in 7829..7841,
      in 7911..7999 -> Category.ENTERTAINMENT
      5817,
      5818,
      in 5300..5399,
      in 5600..5699,
      in 5200..5299,
      in 5700..5799,
      in 5900..5999 -> Category.SHOPPING
      in 7200..7299,
      in 7300..7399,
      in 7500..7549,
      in 7600..7699,
      in 8100..8999 -> Category.SERVICES
      else -> Category.OTHER
    }
  }

  /** Wallet reload / POI funding MCCs (`6540`, `6541`). */
  fun isWalletLoad(mcc: String?): Boolean = mcc == "6540" || mcc == "6541"
}
