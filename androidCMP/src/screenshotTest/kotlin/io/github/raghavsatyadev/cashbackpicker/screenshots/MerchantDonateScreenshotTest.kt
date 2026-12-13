package io.github.raghavsatyadev.cashbackpicker.screenshots

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.raghavsatyadev.cashbackpicker.ui.settings.MerchantDonateContent
import io.github.raghavsatyadev.cashbackpicker.ui.settings.MerchantDonatePreviewData

@Composable
private fun Donate(empty: Boolean = false, fits: Boolean = true) {
  val rows = if (empty) MerchantDonatePreviewData.emptyRows else MerchantDonatePreviewData.rows
  ComponentHost {
    MerchantDonateContent(
      rows = rows,
      checked = MerchantDonatePreviewData.checked,
      fits = fits,
      copied = false,
      onToggle = {},
      onToggleAll = {},
      onOpen = {},
      onCopy = {},
      onDismiss = {},
    )
  }
}

@PreviewTest
@ComponentPreviews
@Composable
fun MerchantDonateScreenshot() = Donate()

@PreviewTest
@ComponentPreviews
@Composable
fun MerchantDonateEmptyScreenshot() = Donate(empty = true)

@PreviewTest
@ComponentPreviews
@Composable
fun MerchantDonateOverLimitScreenshot() = Donate(fits = false)
