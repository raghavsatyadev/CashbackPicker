package io.github.raghavsatyadev.cashbackpicker.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.raghavsatyadev.cashbackpicker.rules.MilestoneKind
import io.github.raghavsatyadev.cashbackpicker.rules.NextMilestone
import io.github.raghavsatyadev.cashbackpicker.rules.OptionWarning
import io.github.raghavsatyadev.cashbackpicker.ui.components.BackArrow
import io.github.raghavsatyadev.cashbackpicker.ui.components.CelebrationOverlay
import io.github.raghavsatyadev.cashbackpicker.ui.components.EmptyState
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieLine
import io.github.raghavsatyadev.cashbackpicker.ui.components.MilestoneBadge
import io.github.raghavsatyadev.cashbackpicker.ui.components.MilestoneLine
import io.github.raghavsatyadev.cashbackpicker.ui.components.OptionCard
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.CardGroupCard
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.cardGroups
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.sampleOtherWays
import io.github.raghavsatyadev.cashbackpicker.ui.components.RateBadge
import io.github.raghavsatyadev.cashbackpicker.ui.components.RupeeText
import io.github.raghavsatyadev.cashbackpicker.ui.components.ScanHero
import io.github.raghavsatyadev.cashbackpicker.ui.components.WarningChips
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import kotlinx.collections.immutable.persistentListOf

/** Rate cookies and milestone suns, reached and not yet reached. */
@PreviewTest
@ComponentPreviews
@Composable
fun BadgesScreenshot() {
  ComponentHost {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      RateBadge(3.0)
      RateBadge(1.5)
      MilestoneBadge("₹50k", reached = true)
      MilestoneBadge("₹1.5L", reached = false)
    }
  }
}

/** The empty History screen: themed Lottie still, title, hint and action. */
@PreviewTest
@ComponentPreviews
@Composable
fun EmptyStateScreenshot() {
  ComponentHost {
    EmptyState(
      lottie = LottieFiles.EMPTY_HISTORY,
      title = "No payments yet",
      body = "Scan a QR to see which card earns the most.",
      action = "Scan a QR",
    )
  }
}

/** The best pick (hero) above a runner-up with a warning chip and an approximate rate. */
@PreviewTest
@ComponentPreviews
@Composable
fun OptionCardScreenshot() {
  ComponentHost {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      val options = PreviewFixtures.sampleRecommendation.options
      OptionCard(options[0], hero = true, onPay = {}, onSource = {})
      OptionCard(options[1], hero = false, onPay = {}, onSource = {})
    }
  }
}

/** The best pick with a long card name: the full name wraps and the caveat sits behind the info icon. */
@PreviewTest
@ComponentPreviews
@Composable
fun HeroFullNameScreenshot() {
  ComponentHost {
    val hero = PreviewFixtures.sampleRecommendation.options[0]
    OptionCard(
      hero.copy(cardName = "Axis Bank SUPERMONEY RuPay credit card (SuperMoney edition)"),
      hero = true,
      onPay = {},
      onSource = {},
    )
  }
}

/** "Other ways" grouped by card: each card once, its UPI apps as chips (one not installed, one scan-in-app). */
@PreviewTest
@ComponentPreviews
@Composable
fun OtherWaysGroupedScreenshot() {
  ComponentHost {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      for (group in cardGroups(sampleOtherWays())) CardGroupCard(group, onPay = {}, onSource = {})
    }
  }
}

/** Every option warning as a chip row. */
@PreviewTest
@ComponentPreviews
@Composable
fun WarningChipsScreenshot() {
  ComponentHost { WarningChips(persistentListOf(*OptionWarning.entries.toTypedArray())) }
}

/** Next-milestone lines: a rate tier with a top-up, and a fee waiver. */
@PreviewTest
@ComponentPreviews
@Composable
fun MilestoneLineScreenshot() {
  ComponentHost {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      MilestoneLine(NextMilestone(spendLeft = 18_500.0, ratePercent = 4.0), bonus = 250.0)
      MilestoneLine(NextMilestone(spendLeft = 42_000.0, kind = MilestoneKind.FEE_WAIVER, valueRupees = 1499.0), null)
    }
  }
}

/** Rupee amounts with and without paise. */
@PreviewTest
@ComponentPreviews
@Composable
fun RupeeTextScreenshot() {
  ComponentHost {
    Column {
      RupeeText(612.5)
      RupeeText(24_650.0, style = MaterialTheme.typography.titleMedium, paise = false)
    }
  }
}

/** One-shot Lottie lines: milestone reached and a failed hand-off. */
@PreviewTest
@ComponentPreviews
@Composable
fun LottieLineScreenshot() {
  ComponentHost {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      LottieLine(LottieFiles.MILESTONE_UNLOCKED, "Every milestone reached this year")
      LottieLine(LottieFiles.HANDOFF_FAILED, "Kiwi didn't open. Try another app.", size = 56.dp)
    }
  }
}

/** The Home scan illustration's still frame, next to the top-bar back arrow. */
@PreviewTest
@ComponentPreviews
@Composable
fun ScanHeroScreenshot() {
  ComponentHost {
    Row {
      BackArrow(onBack = {})
      ScanHero(Modifier.size(200.dp))
    }
  }
}

/** The pay celebration's finished frame (animations are off in previews). */
@PreviewTest
@ScreenPreviews
@Composable
fun CelebrationOverlayScreenshot() {
  ScreenHost { CelebrationOverlay(earned = 37.5, via = "Kiwi", onDismiss = {}) }
}
