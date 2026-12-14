package io.github.raghavsatyadev.cashbackpicker.lookup

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.a2ui.A2uiCardFaceTemplate
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.rules.CapPeriod
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.MilestoneKind
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import io.github.raghavsatyadev.cashbackpicker.rules.PayOption
import io.github.raghavsatyadev.cashbackpicker.rules.SpendChannel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** How the user is about to pay at the looked-up merchant. */
enum class LookupMode {
  ONLINE,
  POS,
  UPI_QR;

  val channel: SpendChannel
    get() = if (this == ONLINE) SpendChannel.ONLINE else SpendChannel.IN_STORE

  fun allows(mode: PayMode): Boolean =
    when (this) {
      ONLINE -> mode == PayMode.CARD_ONLINE || mode == PayMode.CARD
      POS -> mode == PayMode.CARD_POS || mode == PayMode.CARD
      UPI_QR -> mode.isUpi
    }
}

/** The matched rule's cap in the current window, before this payment. */
@Immutable
data class CapStatus(
  val limit: Double,
  val remaining: Double,
  val window: CapPeriod,
  /** When the cap is used up: the rate the card still pays here, 0 for none. Null while under the cap. */
  val fallbackRatePercent: Double? = null,
) {
  val reached: Boolean
    get() = remaining <= 0.0
}

/** What the reward is made of: straight cashback, or points and what they redeem for. */
@Immutable
data class RedemptionBreakdown(
  /** False for direct cashback, where every other field is empty. */
  val isPoints: Boolean = false,
  val programme: String? = null,
  /** Rupees per point the ranking uses (the user's own value when set). */
  val pointValue: Double? = null,
  val userValue: Boolean = false,
  /** Points this payment earns; null without an amount. */
  val points: Double? = null,
  val cashPerPoint: Double? = null,
  val bestPerPoint: Double? = null,
  val bestUse: String? = null,
  /** Redemption fee, minimum or ceiling, when the terms state one. */
  val terms: String? = null,
)

@Immutable
data class CardPerk(
  val title: String,
  val detail: String,
  /** False when the offer could not be confirmed on a current issuer page. */
  val verified: Boolean = true,
)

@Immutable data class VoucherHint(val title: String, val detail: String)

/** The next yearly target spend on this card moves towards. */
@Immutable
data class MilestoneBoost(
  val spendLeft: Double,
  /** Set for a fee waiver or bonus. */
  val kind: MilestoneKind? = null,
  /** Set for a rate tier. */
  val ratePercent: Double? = null,
  val valueRupees: Double? = null,
  /** The target's value spread over all the spend it takes, as a percent. */
  val boostPercent: Double? = null,
  val unlockedByThis: Boolean = false,
)

@Immutable
data class LookupCardResult(
  /** The card at the user's point value. */
  val card: CardProduct,
  val owned: OwnedCard,
  val option: PayOption,
  /** What the card really pays now: the fallback rate once [option]'s cap is used up. */
  val ratePercent: Double,
  val rewardRupees: Double?,
  val cap: CapStatus? = null,
  val redemption: RedemptionBreakdown = RedemptionBreakdown(),
  val milestone: MilestoneBoost? = null,
  val perks: ImmutableList<CardPerk> = persistentListOf(),
  val voucher: VoucherHint? = null,
  /** Server-driven A2UI face cached in Room, or null for the native card art. */
  val face: A2uiCardFaceTemplate? = null,
)

@Immutable
data class LookupRanking(
  val results: ImmutableList<LookupCardResult> = persistentListOf(),
  /** Owned cards that could pay this way but earn nothing here. */
  val noReward: ImmutableList<String> = persistentListOf(),
)
