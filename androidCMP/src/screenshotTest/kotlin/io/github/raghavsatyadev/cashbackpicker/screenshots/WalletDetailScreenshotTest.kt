package io.github.raghavsatyadev.cashbackpicker.screenshots

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewWalletFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.CardDetailContent
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.FilterTab
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.ManageWalletContent
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.WalletFilterSheetContent
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.sampleMultiRuleDetailState
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.sampleUnownedDetailState
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.sampleWalletState

/**
 * Manage wallet: owned cards, then search, sort, and the catalogue rows to add, and the UPI apps.
 */
@PreviewTest
@ScreenPreviews
@Composable
fun WalletAddMoreScreenshot() {
  ScreenHost { ManageWalletContent(sampleWalletState(), onEvent = {}, onBack = {}, onSource = {}) }
}

/**
 * Card detail for a lifetime-free card with a limit-based cap: owned settings, net value, and each
 * rule by category.
 */
@PreviewTest
@ScreenPreviews
@Composable
fun CardDetailLifetimeFreeScreenshot() {
  ScreenHost {
    CardDetailContent(
      sampleMultiRuleDetailState(),
      onBack = {},
      onSource = {},
      onReport = {},
      onEvent = {},
    )
  }
}

/** Card detail at the full fee with no credit limit yet, so the limit cap asks for one. */
@PreviewTest
@ScreenPreviews
@Composable
fun CardDetailFeeNoLimitScreenshot() {
  ScreenHost {
    CardDetailContent(
      sampleMultiRuleDetailState(PreviewWalletFixtures.multiRuleOwnedFee),
      onBack = {},
      onSource = {},
      onReport = {},
      onEvent = {},
    )
  }
}

/** Card detail for a card the user doesn't own: the rules and an add button. */
@PreviewTest
@ScreenPreviews
@Composable
fun CardDetailNotOwnedScreenshot() {
  ScreenHost {
    CardDetailContent(
      sampleUnownedDetailState(),
      onBack = {},
      onSource = {},
      onReport = {},
      onEvent = {},
    )
  }
}

/** Card detail for a non-RuPay Visa card (HSBC Live+) showing drawn Visa art and card-only rules. */
@PreviewTest
@ScreenPreviews
@Composable
fun CardDetailNonRupayScreenshot() {
  ScreenHost {
    CardDetailContent(
      sampleUnownedDetailState(PreviewWalletFixtures.hsbcLivePlusCard),
      onBack = {},
      onSource = {},
      onReport = {},
      onEvent = {},
    )
  }
}

/** Shopping-app Filter & Sort sheet showing Bank/Provider facet counts and active selection. */
@PreviewTest
@ScreenPreviews
@Composable
fun WalletFilterSheetScreenshot() {
  ScreenHost {
    val state = sampleWalletState()
    WalletFilterSheetContent(
      initialTab = FilterTab.PROVIDER,
      query = state.query.copy(networks = setOf("RuPay")),
      facets = state.facets,
      onQuery = {},
      onApply = {},
    )
  }
}

/**
 * The multi-rule detail taller than a phone, so the rules, exclusions and milestones below the fold
 * are in the golden.
 */
@PreviewTest
@Preview(name = "tall-light", showBackground = true, widthDp = 412, heightDp = 2600)
@Preview(
  name = "tall-dark",
  showBackground = true,
  widthDp = 412,
  heightDp = 2600,
  uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun CardDetailTallScreenshot() {
  ScreenHost {
    CardDetailContent(
      sampleMultiRuleDetailState(),
      onBack = {},
      onSource = {},
      onReport = {},
      onEvent = {},
    )
  }
}
