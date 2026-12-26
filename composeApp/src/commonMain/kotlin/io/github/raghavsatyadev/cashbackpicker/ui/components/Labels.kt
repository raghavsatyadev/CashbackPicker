package io.github.raghavsatyadev.cashbackpicker.ui.components

import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.Confidence
import io.github.raghavsatyadev.cashbackpicker.merchant.GuessReason
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.cat_dining
import io.github.raghavsatyadev.cashbackpicker.resources.cat_education
import io.github.raghavsatyadev.cashbackpicker.resources.cat_electronics
import io.github.raghavsatyadev.cashbackpicker.resources.cat_entertainment
import io.github.raghavsatyadev.cashbackpicker.resources.cat_financial
import io.github.raghavsatyadev.cashbackpicker.resources.cat_fuel
import io.github.raghavsatyadev.cashbackpicker.resources.cat_gambling
import io.github.raghavsatyadev.cashbackpicker.resources.cat_government
import io.github.raghavsatyadev.cashbackpicker.resources.cat_grocery
import io.github.raghavsatyadev.cashbackpicker.resources.cat_health
import io.github.raghavsatyadev.cashbackpicker.resources.cat_insurance
import io.github.raghavsatyadev.cashbackpicker.resources.cat_jewellery
import io.github.raghavsatyadev.cashbackpicker.resources.cat_other
import io.github.raghavsatyadev.cashbackpicker.resources.cat_rent
import io.github.raghavsatyadev.cashbackpicker.resources.cat_services
import io.github.raghavsatyadev.cashbackpicker.resources.cat_shopping
import io.github.raghavsatyadev.cashbackpicker.resources.cat_telecom
import io.github.raghavsatyadev.cashbackpicker.resources.cat_travel
import io.github.raghavsatyadev.cashbackpicker.resources.cat_utilities
import io.github.raghavsatyadev.cashbackpicker.resources.confidence_guess
import io.github.raghavsatyadev.cashbackpicker.resources.confidence_likely
import io.github.raghavsatyadev.cashbackpicker.resources.confidence_sure
import io.github.raghavsatyadev.cashbackpicker.resources.reason_bharat_qr
import io.github.raghavsatyadev.cashbackpicker.resources.reason_business_name
import io.github.raghavsatyadev.cashbackpicker.resources.reason_has_mcc
import io.github.raghavsatyadev.cashbackpicker.resources.reason_merchant_handle
import io.github.raghavsatyadev.cashbackpicker.resources.reason_no_shop_signs
import io.github.raghavsatyadev.cashbackpicker.resources.reason_signed
import io.github.raghavsatyadev.cashbackpicker.resources.reason_user_said
import io.github.raghavsatyadev.cashbackpicker.resources.warn_below_minimum
import io.github.raghavsatyadev.cashbackpicker.resources.warn_cap_partial
import io.github.raghavsatyadev.cashbackpicker.resources.warn_cap_reached
import io.github.raghavsatyadev.cashbackpicker.resources.warn_no_merchant_code
import io.github.raghavsatyadev.cashbackpicker.resources.warn_not_installed
import io.github.raghavsatyadev.cashbackpicker.resources.warn_small_shop
import io.github.raghavsatyadev.cashbackpicker.resources.warn_unknown_category
import io.github.raghavsatyadev.cashbackpicker.resources.warn_unverified
import io.github.raghavsatyadev.cashbackpicker.resources.warn_user_rate
import io.github.raghavsatyadev.cashbackpicker.rules.OptionWarning
import org.jetbrains.compose.resources.StringResource

fun Category.label(): StringResource =
  when (this) {
    Category.TRAVEL -> Res.string.cat_travel
    Category.FUEL -> Res.string.cat_fuel
    Category.GROCERY -> Res.string.cat_grocery
    Category.DINING -> Res.string.cat_dining
    Category.UTILITIES -> Res.string.cat_utilities
    Category.TELECOM -> Res.string.cat_telecom
    Category.INSURANCE -> Res.string.cat_insurance
    Category.GOVERNMENT -> Res.string.cat_government
    Category.EDUCATION -> Res.string.cat_education
    Category.RENT -> Res.string.cat_rent
    Category.FINANCIAL -> Res.string.cat_financial
    Category.GAMBLING -> Res.string.cat_gambling
    Category.HEALTH -> Res.string.cat_health
    Category.SHOPPING -> Res.string.cat_shopping
    Category.ELECTRONICS -> Res.string.cat_electronics
    Category.JEWELLERY -> Res.string.cat_jewellery
    Category.ENTERTAINMENT -> Res.string.cat_entertainment
    Category.SERVICES -> Res.string.cat_services
    Category.OTHER -> Res.string.cat_other
  }

fun Confidence.label(): StringResource =
  when (this) {
    Confidence.SURE -> Res.string.confidence_sure
    Confidence.LIKELY -> Res.string.confidence_likely
    Confidence.GUESS -> Res.string.confidence_guess
  }

fun GuessReason.label(): StringResource =
  when (this) {
    GuessReason.USER_SAID -> Res.string.reason_user_said
    GuessReason.HAS_MCC -> Res.string.reason_has_mcc
    GuessReason.BHARAT_QR -> Res.string.reason_bharat_qr
    GuessReason.SIGNED_OR_REF -> Res.string.reason_signed
    GuessReason.MERCHANT_HANDLE -> Res.string.reason_merchant_handle
    GuessReason.BUSINESS_NAME -> Res.string.reason_business_name
    GuessReason.NO_SHOP_SIGNS -> Res.string.reason_no_shop_signs
  }

fun OptionWarning.label(): StringResource =
  when (this) {
    OptionWarning.UNKNOWN_CATEGORY -> Res.string.warn_unknown_category
    OptionWarning.UNVERIFIED -> Res.string.warn_unverified
    OptionWarning.CAP_REACHED -> Res.string.warn_cap_reached
    OptionWarning.CAP_PARTIAL -> Res.string.warn_cap_partial
    OptionWarning.BELOW_MINIMUM -> Res.string.warn_below_minimum
    OptionWarning.NOT_INSTALLED -> Res.string.warn_not_installed
    OptionWarning.SMALL_SHOP_LIMIT -> Res.string.warn_small_shop
    OptionWarning.NO_MERCHANT_CODE -> Res.string.warn_no_merchant_code
    OptionWarning.USER_RATE -> Res.string.warn_user_rate
  }

/** Warnings that mean the reward may not arrive, shown in the error colour. */
val OptionWarning.isSerious: Boolean
  get() =
    this == OptionWarning.CAP_REACHED ||
      this == OptionWarning.BELOW_MINIMUM ||
      this == OptionWarning.SMALL_SHOP_LIMIT ||
      this == OptionWarning.NO_MERCHANT_CODE
