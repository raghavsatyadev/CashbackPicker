package io.github.raghavsatyadev.cashbackpicker.screenshots

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.raghavsatyadev.cashbackpicker.ui.components.PaymentRow
import io.github.raghavsatyadev.cashbackpicker.ui.history.DayHeader
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures

/** The shared payment row (Home Recent and History) with a day header, in light and dark. */
@PreviewTest
@ComponentPreviews
@Composable
fun PaymentRowScreenshot() {
  ComponentHost {
    Column {
      DayHeader("03-12-2026")
      PreviewFixtures.samplePayments.take(2).forEach { PaymentRow(it, PreviewFixtures.sampleNames) }
      DayHeader("01-12-2026")
      PreviewFixtures.samplePayments.drop(3).forEach { PaymentRow(it, PreviewFixtures.sampleNames) }
      PreviewFixtures.refundedPayments.forEach { PaymentRow(it, PreviewFixtures.sampleNames) }
    }
  }
}
