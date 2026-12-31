package io.github.raghavsatyadev.cashbackpicker.ui.history

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.filter.HistorySort
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost

/** The payments of one India-time day, in the order they are listed. */
data class PaymentDay(val label: String, val payments: List<LoggedPayment>)

/** Groups payments by `dd-MM-yyyy`. Keeps the list order, so the groups follow the sort. */
fun paymentDays(payments: List<LoggedPayment>): List<PaymentDay> =
  payments.groupBy { IndiaTime.dayLabel(it.atEpochMs) }.map { (label, list) -> PaymentDay(label, list) }

/** Day headers only read well when the list runs by date; amount or reward sorts stay flat. */
fun HistorySort.groupsByDay(): Boolean = this == HistorySort.NEWEST || this == HistorySort.OLDEST

/** A sticky day header. An opaque piece of the lit floor, so rows scroll cleanly under it. */
@Composable
fun DayHeader(label: String) {
  Text(
    label,
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier =
      Modifier.fillMaxWidth()
        .background(MaterialTheme.colorScheme.background)
        .padding(start = 4.dp, top = 12.dp, bottom = 4.dp)
        .semantics { heading() },
  )
}

@Preview(showBackground = true)
@Composable
private fun DayHeaderLightPreview() {
  PreviewHost(dark = false) { DayHeader("03-12-2026") }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DayHeaderDarkPreview() {
  PreviewHost(dark = true) { DayHeader("03-12-2026") }
}
