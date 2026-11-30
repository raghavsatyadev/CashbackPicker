package io.github.raghavsatyadev.cashbackpicker.ui.home

import androidx.compose.runtime.Composable
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_days_ago
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_today
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_yesterday
import org.jetbrains.compose.resources.stringResource

private const val DAY_MS = 86_400_000L
private const val IST_OFFSET_MS = (5 * 60 + 30) * 60 * 1000L
private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** "9:05 pm", India time. */
internal fun clockTime(epochMs: Long): String {
  val minutes = ((epochMs + IST_OFFSET_MS).mod(DAY_MS) / 60_000L).toInt()
  val h = minutes / 60
  val m = minutes % 60
  val h12 = if (h % 12 == 0) 12 else h % 12
  return "$h12:${m.toString().padStart(2, '0')} ${if (h < 12) "am" else "pm"}"
}

/** "28 Nov, 9:05 pm", India time. */
internal fun dateTime(epochMs: Long): String {
  val (_, m, d) = IndiaTime.date(epochMs)
  return "$d ${MONTHS[m - 1]}, ${clockTime(epochMs)}"
}

/** Whole calendar days (India time) between [epochMs] and [nowMs]; 0 = today. */
internal fun daysBefore(epochMs: Long, nowMs: Long): Int {
  fun day(t: Long) = (t + IST_OFFSET_MS).floorDiv(DAY_MS)
  return (day(nowMs) - day(epochMs)).toInt().coerceAtLeast(0)
}

/** When an alert arrived, the way people recall it: "Today, 9:05 pm", "3 days ago · 27 Nov, 9:05 pm". */
@Composable
internal fun alertWhen(epochMs: Long, nowMs: Long): String =
  when (val days = daysBefore(epochMs, nowMs)) {
    0 -> stringResource(Res.string.track_review_today, clockTime(epochMs))
    1 -> stringResource(Res.string.track_review_yesterday, clockTime(epochMs))
    else -> stringResource(Res.string.track_review_days_ago, days.toString(), dateTime(epochMs))
  }
