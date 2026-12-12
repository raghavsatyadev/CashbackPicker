package io.github.raghavsatyadev.cashbackpicker.ui.theme

import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.rules.CapPeriod
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Milestone
import io.github.raghavsatyadev.cashbackpicker.rules.MilestoneKind
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import io.github.raghavsatyadev.cashbackpicker.rules.RateTier
import io.github.raghavsatyadev.cashbackpicker.rules.RewardRule
import io.github.raghavsatyadev.cashbackpicker.rules.Source

/** Fictional multi-rule card for the Card detail states: category, merchant-code, limit and general rules. */
object PreviewWalletFixtures {
  private val source = Source("https://example.com/terms", "2026-11-28", verified = true)

  val multiRuleCard =
    CardProduct(
      id = "sample_multi_rule",
      name = "Sample Multi Rule Card",
      issuer = "Sample Bank",
      upiRules =
        listOf(
          RewardRule(
            ratePercent = 10.0,
            viaApps = listOf("tata-neu"),
            modes = listOf(PayMode.HANDOFF),
            categories = listOf(Category.GROCERY),
            minAmount = 100.0,
            blockRupees = 100.0,
            monthlyCap = 500.0,
            capGroup = "bonus",
            source = source,
            lastVerified = "2026-11-28",
          ),
          RewardRule(
            ratePercent = 5.0,
            categories = listOf(Category.DINING),
            mccs = listOf("5812", "5814"),
            monthlyCap = 1_000.0,
            capGroup = "bonus",
            tiers = listOf(RateTier(100_000.0, 7.5)),
            tiersRetroactive = true,
            source = source,
            lastVerified = "2026-11-28",
          ),
          RewardRule(
            ratePercent = 2.0,
            viaApps = listOf("kiwi"),
            modes = listOf(PayMode.SCAN),
            monthlyCapPercentOfLimit = 1.0,
            note = "Scan inside the Kiwi app",
            source = source,
            lastVerified = "2026-11-28",
          ),
          RewardRule(ratePercent = 1.0, source = source, lastVerified = "2026-11-28"),
        ),
      excluded = listOf(Category.RENT, Category.FUEL),
      excludedMccs = listOf("5541", "5542", "9399", "6540", "4900"),
      source = source,
      annualFee = 1_500.0,
      milestones =
        listOf(
          Milestone(200_000.0, MilestoneKind.FEE_WAIVER, note = "Annual fee reversed"),
          Milestone(300_000.0, MilestoneKind.BONUS, valueRupees = 2_500.0),
        ),
      artColor = "#5B3A29",
      capPeriod = CapPeriod.STATEMENT_CYCLE,
      network = "RuPay",
    )

  /** Owned with a limit (so the limit cap shows a rupee figure) and lifetime free on. */
  val multiRuleOwnedLifetimeFree =
    OwnedCard(
      cardId = multiRuleCard.id,
      statementDay = 12,
      dueDay = 3,
      creditLimit = 150_000.0,
      lifetimeFree = true,
      last4 = "7312",
      nickname = "Travel card",
      yearStartMonth = 4,
      spentElsewhere = 60_000.0,
      spentElsewhereYear = "2026-04",
    )

  /** Owned at the full fee, with no limit set yet, so the limit cap asks for one. */
  val multiRuleOwnedFee = OwnedCard(cardId = multiRuleCard.id, statementDay = 12, dueDay = 3, last4 = "7312")

  /** Non-RuPay vertical Visa card fixture covering portrait HSBC Live+ art and POS/online rules. */
  val hsbcLivePlusCard =
    CardProduct(
      id = "hsbc_live_plus_visa",
      name = "HSBC Live+ credit card",
      issuer = "HSBC",
      network = "Visa",
      artColor = "#C41E48",
      artAccentColor = "#1B3A6B",
      portrait = true,
      capPeriod = CapPeriod.MONTH,
      annualFee = 999.0,
      milestones = listOf(Milestone(200_000.0, MilestoneKind.FEE_WAIVER, note = "Fee waived above ₹2L")),
      excluded = listOf(Category.FUEL, Category.RENT, Category.FINANCIAL, Category.INSURANCE),
      upiRules =
        listOf(
          RewardRule(
            ratePercent = 10.0,
            modes = listOf(PayMode.CARD_POS, PayMode.CARD_ONLINE),
            categories = listOf(Category.DINING, Category.GROCERY, Category.SHOPPING, Category.UTILITIES),
            monthlyCap = 1_200.0,
            note = "10% up to ₹1,200 a month on dining, grocery, shopping and utility card spends.",
            source = source,
            lastVerified = "2026-12-12",
          ),
          RewardRule(
            ratePercent = 1.5,
            modes = listOf(PayMode.CARD_POS, PayMode.CARD_ONLINE),
            note = "1.5% unlimited cashback on other eligible card spends.",
            source = source,
            lastVerified = "2026-12-12",
          ),
        ),
      source = source,
    )
}
