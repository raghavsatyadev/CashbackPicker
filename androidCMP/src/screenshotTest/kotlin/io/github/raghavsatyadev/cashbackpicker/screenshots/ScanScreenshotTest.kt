package io.github.raghavsatyadev.cashbackpicker.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import io.github.raghavsatyadev.cashbackpicker.scan.ScanContentSample
import io.github.raghavsatyadev.cashbackpicker.scan.ScanControls

/** The QR scanner around a stand-in picture. */
@PreviewTest
@ScreenPreviews
@Composable
fun ScanScreenshot() {
  ScreenHost { ScanContentSample(ScanControls(zoom = 1f, maxZoom = 10f, lightOn = false)) }
}

@PreviewTest
@Preview(name = "landscape", showBackground = true, widthDp = 915, heightDp = 412)
@Composable
fun ScanLandscapeScreenshot() {
  ScreenHost { ScanContentSample(ScanControls(zoom = 2f, maxZoom = 10f, lightOn = true)) }
}

/** No light and no zoom: only the hint and the photo button. */
@PreviewTest
@Preview(name = "plain", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun ScanPlainScreenshot() {
  ScreenHost { ScanContentSample(ScanControls()) }
}
