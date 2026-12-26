package io.github.raghavsatyadev.cashbackpicker.rules

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind

enum class LossReason {
  /** Non-RuPay credit card (Visa, Mastercard, Amex, Diners Club) cannot pay on UPI. */
  NOT_RUPAY_UPI,
  /** Debit cards don't earn card rewards on UPI (UPI debits the bank account directly). */
  DEBIT_NO_UPI,
  /** Credit cards can't pay people over UPI. */
  PERSON_NO_CREDIT,
  /** The user said this shop refuses credit cards on UPI. */
  SHOP_NO_CREDIT,
  /** The card earns nothing in this category. */
  EXCLUDED_CATEGORY,
  /** The amount is under the rule's minimum. */
  BELOW_MINIMUM,
  /** This period's cap is used up. */
  CAP_USED,
  /** The app doesn't take RuPay credit cards. */
  APP_NO_CREDIT,
  /** It only earns through an app this phone doesn't have. */
  NOT_INSTALLED,
  /** It earns only when the QR is scanned inside its app, and a link has no QR. */
  SCAN_ONLY,
  /** The card has no UPI reward the catalogue knows of. */
  NO_UPI_RATE,
  /** It earns, just less than the pick. */
  LOWER_REWARD,
}

/** One card or app that lost, and the main reason. */
@Immutable
data class WhyNotItem(
  val name: String,
  val reason: LossReason,
  val cardId: String? = null,
  val category: Category? = null,
  val minAmount: Double? = null,
  /** For [LossReason.LOWER_REWARD]: its best rate and reward against the pick's. */
  val ratePercent: Double? = null,
  val rewardRupees: Double? = null,
  /** For [LossReason.NOT_INSTALLED]: the app it needs. */
  val appName: String? = null,
  /** For [LossReason.NOT_RUPAY_UPI]: the card's active network(s), e.g. "Visa" or "Mastercard + Amex". */
  val network: String? = null,
)

/**
 * Explains every owned card and app the pick beat. Recomputed from the engine's input rather than
 * widening the engine, so ranking stays the single source of truth for what wins.
 */
object WhyNot {
  fun explain(input: EngineInput, rec: Recommendation): List<WhyNotItem> {
    val best = rec.options.firstOrNull()
    val isShop = input.guess.kind == PayeeKind.SHOP
    val cards =
      input.wallet.cards.mapNotNull { owned ->
        val card = input.catalog.card(owned.cardId) ?: return@mapNotNull null
        val mine = rec.options.filter { it.cardId == card.id }
        if (best != null && mine.firstOrNull()?.key == best.key) return@mapNotNull null
        val missing = rec.notInstalled.firstOrNull { it.cardId == card.id }
        if (mine.isEmpty() && missing != null) {
          return@mapNotNull WhyNotItem(card.name, LossReason.NOT_INSTALLED, cardId = card.id, appName = missing.appName)
        }
        cardReason(input, PointValues.apply(card, owned), owned, mine, isShop)
      }
    val apps =
      if (!isShop || input.noCreditOnUpi) emptyList()
      else
        input.wallet.apps.mapNotNull { owned ->
          val app = input.catalog.app(owned.appId) ?: return@mapNotNull null
          if (app.acceptsRupayCredit || input.wallet.cards.isEmpty()) null
          else WhyNotItem(app.name, LossReason.APP_NO_CREDIT)
        }
    return cards + apps
  }

  private fun cardReason(
    input: EngineInput,
    card: CardProduct,
    owned: OwnedCard,
    mine: List<PayOption>,
    isShop: Boolean,
  ): WhyNotItem {
    fun item(reason: LossReason, min: Double? = null) =
      WhyNotItem(card.name, reason, cardId = card.id, category = input.category, minAmount = min)
    if (input.upiOnly && !card.supportsUpiFor(owned)) {
      return when (card.kind) {
        CardKind.DEBIT -> item(LossReason.DEBIT_NO_UPI)
        else -> item(LossReason.NOT_RUPAY_UPI).copy(network = card.displayNetwork(owned))
      }
    }
    if (!isShop && card.kind == CardKind.CREDIT) return item(LossReason.PERSON_NO_CREDIT)
    if (isShop && card.excludesShop(input.category, input.mcc)) return item(LossReason.EXCLUDED_CATEGORY)
    val top = mine.firstOrNull()
    if (top == null && input.noCreditOnUpi && card.kind == CardKind.CREDIT && card.supportsUpiFor(owned)) {
      return item(LossReason.SHOP_NO_CREDIT)
    }
    if (top == null && !card.supportsUpiFor(owned)) {
      return when (card.kind) {
        CardKind.DEBIT -> item(LossReason.DEBIT_NO_UPI)
        else -> item(LossReason.NOT_RUPAY_UPI).copy(network = card.displayNetwork(owned))
      }
    }
    val userRate = owned.userRatePercent
    val activeNetworks = card.effectiveNetworks(owned)
    val rules =
      card.upiRules.filter { r ->
        r.appliesToNetworks(activeNetworks) && (!input.upiOnly || r.modes.any { it.isUpi })
      }
    if (top == null) {
      val min = input.amount?.let { amt -> rules.mapNotNull { it.minAmount }.filter { amt < it }.minOrNull() }
      return when {
        min != null -> item(LossReason.BELOW_MINIMUM, min)
        rules.isEmpty() && (userRate == null || userRate <= 0.0) -> item(LossReason.NO_UPI_RATE)
        rules.isNotEmpty() &&
          card.supportsUpiFor(owned) &&
          rules.filter { r -> r.modes.any { it.isUpi } }.flatMap { it.viaApps }.let { ids ->
            ids.isNotEmpty() && ids.all { input.catalog.app(it)?.acceptsRupayCredit == false }
          } -> item(LossReason.APP_NO_CREDIT)
        input.upiMode == PayMode.HANDOFF && rules.isNotEmpty() && rules.none { PayMode.HANDOFF in it.modes } ->
          item(LossReason.SCAN_ONLY)
        else -> item(LossReason.NO_UPI_RATE)
      }
    }
    return when {
      OptionWarning.CAP_REACHED in top.warnings && top.usedUpCapKey == null -> item(LossReason.CAP_USED)
      OptionWarning.BELOW_MINIMUM in top.warnings ->
        item(LossReason.BELOW_MINIMUM, rules.mapNotNull { it.minAmount }.minOrNull())
      else -> item(LossReason.LOWER_REWARD).copy(ratePercent = top.ratePercent, rewardRupees = top.rewardRupees)
    }
  }
}
