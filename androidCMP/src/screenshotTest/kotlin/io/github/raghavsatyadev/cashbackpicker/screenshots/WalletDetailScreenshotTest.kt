package io.github.raghavsatyadev.cashbackpicker.screenshots

import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewWalletFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.CardDetailContent
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.WalletContent
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.sampleMultiRuleDetailState
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.sampleUnownedDetailState
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.sampleWalletState

/** Wallet with "Add more cards" expanded: search, sort, and the catalogue rows to add. */
@PreviewTest
@ScreenPreviews
@Composable
fun WalletAddMoreScreenshot() {
  ScreenHost { WalletContent(sampleWalletState(), onEvent = {}, onBack = {}, onSource = {}, addMoreInitiallyOpen = true) }
}

/** Card detail for a lifetime-free card with a limit-based cap: owned settings, net value, and each rule by category. */
@PreviewTest
@ScreenPreviews
@Composable
fun CardDetailLifetimeFreeScreenshot() {
  ScreenHost { CardDetailContent(sampleMultiRuleDetailState(), onBack = {}, onSource = {}, onReport = {}, onEvent = {}) }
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
  ScreenHost { CardDetailContent(sampleUnownedDetailState(), onBack = {}, onSource = {}, onReport = {}, onEvent = {}) }
}

/** The multi-rule detail taller than a phone, so the rules, exclusions and milestones below the fold are in the golden. */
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
  ScreenHost { CardDetailContent(sampleMultiRuleDetailState(), onBack = {}, onSource = {}, onReport = {}, onEvent = {}) }
}
