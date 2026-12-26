package io.github.raghavsatyadev.cashbackpicker.rules

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeGuess
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

enum class OptionWarning {
  /** No MCC, so the card might exclude this shop. */
  UNKNOWN_CATEGORY,
  /** The rate comes from a source we haven't checked against the bank's terms. */
  UNVERIFIED,
  /** The best rate's cap is used up for this window; the option earns a lower rate or nothing. */
  CAP_REACHED,
  /** Only part of the reward fits under the cap. */
  CAP_PARTIAL,
  BELOW_MINIMUM,
  NOT_INSTALLED,
  /** Credit-card UPI above ₹2,000 costs small shops a fee, so some refuse it. */
  SMALL_SHOP_LIMIT,
  /** The QR has no merchant code, so it may be a personal one, where credit cards don't work. */
  NO_MERCHANT_CODE,
  /** Rate typed by the user. */
  USER_RATE,
}

@Immutable
data class PayOption(
  /** Stable id: funding, card, app and mode. */
  val key: String,
  val funding: Funding,
  val cardId: String?,
  val cardName: String?,
  /** Null means "any UPI app" (system chooser). */
  val appId: String?,
  val appName: String?,
  /** Installed package to open, when known. */
  val appPackage: String?,
  val mode: PayMode,
  val ratePercent: Double,
  /** Null while the amount is unknown. */
  val rewardRupees: Double?,
  val warnings: ImmutableList<OptionWarning>,
  val note: String?,
  val sourceUrl: String?,
  val capKey: String?,
  /** Cashback still under this rule's cap before this payment; null when uncapped. */
  val capLeft: Double? = null,
  /** The higher-rate rule's cap, when it is used up and this option earns under a lower rule instead. */
  val usedUpCapKey: String? = null,
  /** One-off top-up this payment earns by crossing a retroactive tier; already in [rewardRupees]. */
  val milestoneBonus: Double? = null,
  /** What more spend on this card unlocks next. */
  val next: NextMilestone? = null,
  /** For the card art: issuer name and the catalogue colour, when this pays by card. */
  val cardIssuer: String? = null,
  val cardArtColor: String? = null,
  val cardArtAccentColor: String? = null,
  val cardArtMotif: CardMotif = CardMotif.CLASSIC,
  val cardNetwork: String? = null,
  val cardPortrait: Boolean = false,
  val cardKind: CardKind = CardKind.CREDIT,
  /** True when the reward is points valued in rupees, shown with "≈". */
  val approx: Boolean = false,
)

@Immutable
data class CardSkip(val cardName: String, val category: Category)

@Immutable
data class Recommendation(
  val guess: PayeeGuess,
  val category: Category?,
  val options: ImmutableList<PayOption> = persistentListOf(),
  /** Owned cards that earn nothing here because the card excludes the category. */
  val skipped: ImmutableList<CardSkip> = persistentListOf(),
  /** True for a person: credit cards can't pay people over UPI. */
  val creditNotAllowed: Boolean = false,
  /** True for a shop the user said refuses credit cards on UPI. */
  val shopRefusesCredit: Boolean = false,
  /** Ways that need an app this phone doesn't have. Split off so everything in [options] works now. */
  val notInstalled: ImmutableList<PayOption> = persistentListOf(),
) {
  /** The best way through a missing app, when it earns more than every way that works now. */
  val betterMissing: PayOption?
    get() {
      val best = options.firstOrNull()
      val byReward = notInstalled.filter { it.rewardRupees != null }.maxByOrNull { it.rewardRupees ?: 0.0 }
      if (byReward != null) {
        return byReward.takeIf { (it.rewardRupees ?: 0.0) - (best?.rewardRupees ?: 0.0) >= 0.01 }
      }
      return notInstalled.maxByOrNull { it.ratePercent }?.takeIf { it.ratePercent > (best?.ratePercent ?: 0.0) }
    }

  /** This result with ways through apps missing from the phone moved to [notInstalled]. */
  fun splitMissingApps(): Recommendation {
    val (missing, usable) = options.partition { OptionWarning.NOT_INSTALLED in it.warnings }
    return copy(options = usable.toImmutableList(), notInstalled = missing.toImmutableList())
  }
}
