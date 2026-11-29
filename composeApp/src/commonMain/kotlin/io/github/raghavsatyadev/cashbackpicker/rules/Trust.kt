package io.github.raghavsatyadev.cashbackpicker.rules

import androidx.compose.runtime.Immutable

/** How far a rule can be trusted: checked against the issuer's own terms, and when. */
@Immutable
data class RuleTrust(
  val verified: Boolean,
  /** `yyyy-MM` the rule was last checked, or null when nobody recorded it. */
  val checkedMonth: String?,
  val sourceUrl: String?,
)

object Trust {
  /** Uses the rule's own source, else the card's: the same fallback the engine uses. */
  fun of(rule: RewardRule, card: CardProduct): RuleTrust {
    val source = rule.source ?: card.source
    val checked = rule.lastVerified ?: source?.checkedOn
    return RuleTrust(
      verified = source?.verified == true,
      checkedMonth = checked?.takeIf { it.length >= 7 }?.substring(0, 7),
      sourceUrl = source?.url,
    )
  }
}
