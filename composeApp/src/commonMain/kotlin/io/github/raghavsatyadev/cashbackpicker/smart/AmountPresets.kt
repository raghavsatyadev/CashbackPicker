package io.github.raghavsatyadev.cashbackpicker.smart

/** Quick amounts for QRs that carry none, so the ranking can sort by rupees straight away. */
object AmountPresets {
  val values: List<Double> = listOf(100.0, 500.0, 2000.0)

  /** The preset [amount] matches exactly, or null. */
  fun selected(amount: Double?): Double? = values.firstOrNull { it == amount }
}
