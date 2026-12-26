package io.github.raghavsatyadev.cashbackpicker.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.PaymentPanelLinkSample
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.PaymentPanelScanSample
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.RecommendContent
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.RecommendUiState
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.sampleLinkState
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.sampleScanPendingState

/** A small phone with large text. */
@Preview(name = "small-font150", showBackground = true, widthDp = 320, heightDp = 640, fontScale = 1.5f)
annotation class SmallPhonePreview

/** Several panels in one tall picture, in light, dark, and on a small phone with large text. */
@Preview(name = "tall-light", showBackground = true, widthDp = 412, heightDp = 1200)
@Preview(name = "tall-dark", showBackground = true, widthDp = 412, heightDp = 1200, uiMode = UI_MODE_NIGHT_YES)
@Preview(name = "tall-small-font150", showBackground = true, widthDp = 320, heightDp = 2200, fontScale = 1.5f)
annotation class PanelPreviews

/** A scanned code: the steps to follow in the UPI app, and an app that didn't open. */
@PreviewTest
@PanelPreviews
@Composable
fun PaymentPanelScanScreenshot() {
  ComponentHost { PaymentPanelScanSample() }
}

/** A pasted link: waiting, no answer, refused, not opened. */
@PreviewTest
@PanelPreviews
@Composable
fun PaymentPanelLinkScreenshot() {
  ComponentHost { PaymentPanelLinkSample() }
}

/** Back from the UPI app after a scan. */
@PreviewTest
@ScreenPreviews
@SmallPhonePreview
@Composable
fun RecommendScanPendingScreenshot() = Recommend(sampleScanPendingState())

/** A pasted link before paying. */
@PreviewTest
@ScreenPreviews
@SmallPhonePreview
@Composable
fun RecommendLinkScreenshot() = Recommend(sampleLinkState())

/** The pick after a scan, on a small phone with large text. */
@PreviewTest
@SmallPhonePreview
@Composable
fun RecommendScannedSmallScreenshot() = Recommend(sampleScanPendingState().copy(pending = null))

@Composable
private fun Recommend(state: RecommendUiState) {
  ScreenHost {
    RecommendContent(state, isDebug = false, onEvent = {}, onBack = {}, onWallet = {}, onSource = {}, onCard = {})
  }
}
