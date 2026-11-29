package io.github.raghavsatyadev.cashbackpicker.ui.components

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Indian digit grouping: the last three digits, then pairs. `123456.5` → `₹1,23,456.50`. With
 * [paise] false the value is rounded to whole rupees.
 */
fun formatRupees(value: Double, paise: Boolean = true): String {
  val totalPaise = (abs(value) * 100).roundToLong()
  val rupees = if (paise) totalPaise / 100 else (totalPaise + 50) / 100
  val digits = rupees.toString()
  val grouped =
    if (digits.length <= 3) digits
    else {
      val head = digits.dropLast(3)
      val pairs = head.reversed().chunked(2).joinToString(",").reversed()
      "$pairs,${digits.takeLast(3)}"
    }
  val sign = if (value < 0 && totalPaise != 0L) "-" else ""
  val tail = if (paise) "." + (totalPaise % 100).toString().padStart(2, '0') else ""
  return "$sign₹$grouped$tail"
}

/** A rate like `3.0` → `3`, `1.5` → `1.5`. */
fun formatRate(rate: Double): String {
  val hundredths = (rate * 100).roundToLong()
  return if (hundredths % 100 == 0L) (hundredths / 100).toString()
  else (hundredths / 100.0).toString().trimEnd('0').trimEnd('.')
}
