package io.github.raghavsatyadev.cashbackpicker.ui.theme

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import io.github.raghavsatyadev.cashbackpicker.data.AppSettings
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.OwnedApp
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.data.ReminderPrefs
import io.github.raghavsatyadev.cashbackpicker.data.TrackingPrefs
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.insights.CardInsight
import io.github.raghavsatyadev.cashbackpicker.insights.FeeWaiver
import io.github.raghavsatyadev.cashbackpicker.insights.MonthSummary
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.Confidence
import io.github.raghavsatyadev.cashbackpicker.merchant.GuessReason
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeGuess
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.rules.CapPeriod
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Cycles
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.rules.Milestone
import io.github.raghavsatyadev.cashbackpicker.rules.MilestoneKind
import io.github.raghavsatyadev.cashbackpicker.rules.NextMilestone
import io.github.raghavsatyadev.cashbackpicker.rules.OptionWarning
import io.github.raghavsatyadev.cashbackpicker.rules.PayApp
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import io.github.raghavsatyadev.cashbackpicker.rules.PayOption
import io.github.raghavsatyadev.cashbackpicker.rules.RateTier
import io.github.raghavsatyadev.cashbackpicker.rules.Recommendation
import io.github.raghavsatyadev.cashbackpicker.rules.RewardRule
import io.github.raghavsatyadev.cashbackpicker.rules.Source
import io.github.raghavsatyadev.cashbackpicker.smart.FeeValue
import io.github.raghavsatyadev.cashbackpicker.smart.WhatIfCard
import io.github.raghavsatyadev.cashbackpicker.smart.WhatIfResult
import io.github.raghavsatyadev.cashbackpicker.smart.WhatIfSkips
import io.github.raghavsatyadev.cashbackpicker.upi.QrFormat
import io.github.raghavsatyadev.cashbackpicker.upi.UpiQr
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf

@Composable
fun PreviewHost(dark: Boolean = false, content: @Composable () -> Unit) {
  CashbackTheme(dark = dark, animationsEnabled = false, hapticsOn = false) {
    Surface(color = MaterialTheme.colorScheme.background, content = content)
  }
}

object PreviewFixtures {
  private val verifiedSource = Source("https://example.com/terms", "2026-11-28", verified = true)

  val kiwiCard =
    CardProduct(
      id = "kiwi_yes_rupay",
      name = "Kiwi Yes Bank Klick",
      issuer = "YES Bank",
      upiRules =
        listOf(
          RewardRule(
            ratePercent = 2.0,
            viaApps = listOf("kiwi"),
            modes = listOf(PayMode.SCAN),
            minAmount = 50.0,
            monthlyCapPercentOfLimit = 1.0,
            note = "Scan & Pay inside Kiwi app",
            source = verifiedSource,
            lastVerified = "2026-11-28",
            tiers =
              listOf(RateTier(50_000.0, 3.0), RateTier(100_000.0, 4.0), RateTier(150_000.0, 5.0)),
            tiersRetroactive = true,
          )
        ),
      excluded = listOf(Category.FUEL, Category.RENT, Category.UTILITIES, Category.GOVERNMENT),
      source = verifiedSource,
      annualFee = null,
      milestones = listOf(Milestone(150_000.0, MilestoneKind.BONUS, 3000.0, "5% Neon top-up")),
      artColor = "#1E6B52",
      capPeriod = CapPeriod.MONTH,
      network = "RuPay",
    )

  val tataNeuCard =
    CardProduct(
      id = "tata_neu_infinity",
      name = "Tata Neu Infinity",
      issuer = "HDFC Bank",
      upiRules =
        listOf(
          RewardRule(
            ratePercent = 1.5,
            viaApps = listOf("tata-neu"),
            modes = listOf(PayMode.SCAN, PayMode.HANDOFF),
            monthlyCap = 500.0,
            note = "1.5% NeuCoins via Tata Neu UPI",
            source = verifiedSource,
            lastVerified = "2026-11-28",
          )
        ),
      excluded = listOf(Category.FUEL, Category.RENT, Category.JEWELLERY),
      source = verifiedSource,
      annualFee = 1499.0,
      milestones =
        listOf(Milestone(300_000.0, MilestoneKind.FEE_WAIVER, note = "Annual fee reversed")),
      artColor = "#4B1F78",
      artAccentColor = "#9B4DE0",
      portrait = true,
      capPeriod = CapPeriod.MONTH,
      pointValueRupees = 1.0,
      pointProgramme = "NeuCoins",
      network = "RuPay",
    )

  val pixelCard =
    CardProduct(
      id = "hdfc-pixel-play",
      name = "HDFC Pixel Play",
      issuer = "HDFC Bank",
      upiRules =
        listOf(
          RewardRule(
            ratePercent = 1.0,
            monthlyCap = 500.0,
            note = "1% on merchant UPI",
            source = verifiedSource,
            lastVerified = "2026-11-28",
          )
        ),
      excluded = listOf(Category.FUEL, Category.RENT),
      source = verifiedSource,
      annualFee = 500.0,
      milestones = listOf(Milestone(100_000.0, MilestoneKind.FEE_WAIVER)),
      artColor = "#234B7A",
      network = "RuPay",
    )

  val kiwiApp = PayApp("kiwi", "Kiwi", packages = listOf("in.gokiwi.kiwitpap"))
  val phonePeApp = PayApp("phonepe", "PhonePe", packages = listOf("com.phonepe.app"))
  val gpayApp =
    PayApp("gpay", "Google Pay", packages = listOf("com.google.android.apps.nbu.paisa.user"))

  val cards = persistentListOf(kiwiCard, tataNeuCard, pixelCard)
  val apps = persistentListOf(kiwiApp, phonePeApp, gpayApp)
  val catalog = Catalog(version = 12, updatedOn = "2026-11-28", cards = cards, apps = apps)

  val wallet =
    Wallet(
      cards =
        listOf(
          OwnedCard(
            cardId = kiwiCard.id,
            yearStartMonth = 4,
            spentElsewhere = 42_000.0,
            spentElsewhereYear = "2026-04",
            last4 = "4821",
            creditLimit = 100_000.0,
          ),
          OwnedCard(
            cardId = tataNeuCard.id,
            yearStartMonth = 1,
            spentElsewhere = 85_000.0,
            spentElsewhereYear = "2026-01",
            last4 = "9104",
          ),
        ),
      apps = listOf(OwnedApp(kiwiApp.id), OwnedApp(phonePeApp.id)),
    )

  val installedIds = persistentSetOf(kiwiApp.id, phonePeApp.id, gpayApp.id)

  /** One payment given back in full and one in part. */
  val refundedPayments
    get() = listOf(samplePayments[0].withRefund(1250.0), samplePayments[1].withRefund(240.0))

  val samplePayments =
    persistentListOf(
      LoggedPayment(
        id = "p1",
        atEpochMs = 1_796_303_400_000L,
        month = "2026-12",
        payeeVpa = "blinkit@hdfcbank",
        payeeName = "Blinkit Groceries",
        amount = 1250.0,
        earned = 37.5,
        funding = Funding.RUPAY_CREDIT,
        cardId = kiwiCard.id,
        appId = kiwiApp.id,
        mode = PayMode.SCAN,
        source = PaymentSource.IN_APP,
        category = Category.GROCERY,
        bestOptionReward = 37.5,
        tookBest = true,
      ),
      LoggedPayment(
        id = "p2",
        atEpochMs = 1_796_283_300_000L,
        month = "2026-12",
        payeeVpa = "zomato@axisbank",
        payeeName = "Zomato Order",
        amount = 640.0,
        earned = 19.2,
        funding = Funding.RUPAY_CREDIT,
        cardId = kiwiCard.id,
        appId = kiwiApp.id,
        mode = PayMode.SCAN,
        source = PaymentSource.IN_APP,
        category = Category.DINING,
        bestOptionReward = 19.2,
        tookBest = true,
      ),
      LoggedPayment(
        id = "p3",
        atEpochMs = 1_796_184_000_000L,
        month = "2026-12",
        payeeVpa = "bluetokai@okbizaxis",
        payeeName = "Blue Tokai Coffee",
        amount = 380.0,
        earned = 5.7,
        funding = Funding.RUPAY_CREDIT,
        cardId = tataNeuCard.id,
        appId = phonePeApp.id,
        mode = PayMode.HANDOFF,
        source = PaymentSource.IN_APP,
        category = Category.DINING,
        bestOptionReward = 11.4,
        tookBest = false,
      ),
      LoggedPayment(
        id = "p4",
        atEpochMs = 1_796_132_700_000L,
        month = "2026-12",
        payeeVpa = "hpcl@hdfcbank",
        payeeName = "HPCL Petrol Pump",
        amount = 2_000.0,
        earned = 10.0,
        funding = Funding.RUPAY_CREDIT,
        cardId = tataNeuCard.id,
        appId = phonePeApp.id,
        mode = PayMode.HANDOFF,
        source = PaymentSource.IN_APP,
        category = Category.FUEL,
      ),
      LoggedPayment(
        id = "p5",
        atEpochMs = 1_795_843_800_000L,
        month = "2026-11",
        payeeVpa = "irctc@sbi",
        payeeName = "IRCTC Rail",
        amount = 1_480.0,
        earned = 29.6,
        funding = Funding.RUPAY_CREDIT,
        cardId = kiwiCard.id,
        appId = kiwiApp.id,
        mode = PayMode.SCAN,
        source = PaymentSource.IN_APP,
        category = Category.TRAVEL,
      ),
    )

  val sampleQr =
    UpiQr(
      raw = "upi://pay?pa=blinkit@hdfcbank&pn=Blinkit+Groceries&mc=5411&am=1250",
      format = QrFormat.UPI_LINK,
      payeeVpa = "blinkit@hdfcbank",
      payeeName = "Blinkit Groceries",
      mcc = "5411",
      amount = 1250.0,
      transactionRef = null,
      isSigned = false,
    )

  val sampleRecommendation =
    Recommendation(
      guess = PayeeGuess(PayeeKind.SHOP, Confidence.SURE, GuessReason.HAS_MCC),
      category = Category.GROCERY,
      options =
        persistentListOf(
          PayOption(
            key = "rupay:kiwi_yes_rupay:kiwi:scan",
            funding = Funding.RUPAY_CREDIT,
            cardId = kiwiCard.id,
            cardName = kiwiCard.name,
            appId = kiwiApp.id,
            appName = kiwiApp.name,
            appPackage = "in.gokiwi.kiwitpap",
            mode = PayMode.SCAN,
            ratePercent = 3.0,
            rewardRupees = 37.5,
            warnings = persistentListOf(),
            note = "Scan & Pay inside Kiwi app",
            sourceUrl = verifiedSource.url,
            capKey = Cycles.capKey(kiwiCard, 0),
            capLeft = 920.0,
            next = NextMilestone(spendLeft = 18_500.0, ratePercent = 4.0),
            cardIssuer = kiwiCard.issuer,
            cardArtColor = kiwiCard.artColor,
            cardNetwork = kiwiCard.network,
          ),
          PayOption(
            key = "rupay:tata_neu_infinity:tata-neu:handoff",
            funding = Funding.RUPAY_CREDIT,
            cardId = tataNeuCard.id,
            cardName = tataNeuCard.name,
            appId = phonePeApp.id,
            appName = phonePeApp.name,
            appPackage = "com.phonepe.app",
            mode = PayMode.HANDOFF,
            ratePercent = 1.5,
            rewardRupees = 18.75,
            warnings = persistentListOf(OptionWarning.SMALL_SHOP_LIMIT),
            note = "1.5% NeuCoins",
            sourceUrl = verifiedSource.url,
            capKey = Cycles.capKey(tataNeuCard, 0),
            capLeft = 340.0,
            cardIssuer = tataNeuCard.issuer,
            cardArtColor = tataNeuCard.artColor,
            cardNetwork = tataNeuCard.network,
            approx = true,
          ),
        ),
    )

  val sampleMonthSummary =
    MonthSummary(
      month = "2026-11",
      count = 18,
      spent = 24_650.0,
      earned = 612.5,
      missed = 34.0,
      hitRate = 0.89,
      missingApps = 48.0,
    )

  val sampleCardInsights =
    persistentListOf(
      CardInsight(
        cardId = kiwiCard.id,
        name = kiwiCard.name,
        issuer = kiwiCard.issuer,
        network = kiwiCard.network,
        artColor = kiwiCard.artColor,
        last4 = "4821",
        capUsed = 580.0,
        capTotal = 1500.0,
        spentYear = 81_500.0,
        next = NextMilestone(spendLeft = 18_500.0, ratePercent = 4.0),
        nextFraction = 0.815f,
        hasMilestones = true,
        feeWaiver = null,
      ),
      CardInsight(
        cardId = tataNeuCard.id,
        name = tataNeuCard.name,
        issuer = tataNeuCard.issuer,
        network = tataNeuCard.network,
        artColor = tataNeuCard.artColor,
        last4 = "9104",
        capUsed = 160.0,
        capTotal = 500.0,
        spentYear = 142_000.0,
        next = NextMilestone(spendLeft = 158_000.0, kind = MilestoneKind.FEE_WAIVER),
        nextFraction = 0.47f,
        hasMilestones = false,
        feeWaiver =
          FeeWaiver(spent = 142_000.0, target = 300_000.0, daysLeft = 45, reached = false),
      ),
    )

  val sampleWhatIf =
    WhatIfResult(
      days = 90,
      paymentsCounted = 34,
      spent = 58_400.0,
      actualEarned = 980.0,
      cards =
        listOf(
          WhatIfCard(
            cardId = kiwiCard.id,
            name = kiwiCard.name,
            issuer = kiwiCard.issuer,
            network = kiwiCard.network,
            artColor = kiwiCard.artColor,
            wouldEarn = 1752.0,
            annualFee = null,
            feeForPeriod = 0.0,
            paymentsEarning = 31,
            approx = false,
          ),
          WhatIfCard(
            cardId = pixelCard.id,
            name = pixelCard.name,
            issuer = pixelCard.issuer,
            network = pixelCard.network,
            artColor = pixelCard.artColor,
            wouldEarn = 620.0,
            annualFee = 500.0,
            feeForPeriod = 125.0,
            paymentsEarning = 28,
            approx = true,
          ),
        ),
      skipped = WhatIfSkips(noMerchantCode = 12, markedPerson = 3),
    )

  val sampleFeeValue =
    FeeValue(
      rewards = 2840.0,
      bonuses = 0.0,
      fee = 1499.0,
      waived = false,
      waiverSpendLeft = 158_000.0,
    )

  val sampleNames =
    persistentMapOf(
      kiwiCard.id to kiwiCard.name,
      tataNeuCard.id to tataNeuCard.name,
      pixelCard.id to pixelCard.name,
      kiwiApp.id to kiwiApp.name,
      phonePeApp.id to phonePeApp.name,
      gpayApp.id to gpayApp.name,
    )

  val sampleSettings =
    AppSettings(
      onboardingDone = true,
      useWallpaperColours = false,
      hapticsOn = true,
      reminders = ReminderPrefs(billDue = true, nearMilestone = true),
      tracking = TrackingPrefs(sms = true, notifications = true),
    )
}
