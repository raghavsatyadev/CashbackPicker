package io.github.raghavsatyadev.cashbackpicker.track

import kotlin.math.abs

/**
 * ICICI Sapphiro statements print two amounts on top of each other, so their text comes out mixed: "1X0Y0G.G0G0".
 * The letters are the amount the reader sees (120.00); the digits are a hidden one (100.00), always the real one ÷ 1.2.
 */
internal object MaskedAmounts {
  /** Each letter's place is its digit. */
  private const val LETTERS = "GXYZABCDEF"
  /** Real to hidden amount is 6 to 5. */
  private const val REAL = 6
  private const val HIDDEN = 5
  /** Both amounts are rounded to a paisa, so `real * 5` and `hidden * 6` can be this far apart. */
  private const val ROUNDING = 6

  private val token = Regex("""(?<=[\s`₹])[\dA-GX-Z,.]{7,}(?=(?:\s*[CD][Rr])?$)""")

  /** [line] with the amount at its end made readable. It stays as it is when the two amounts don't fit each other. */
  fun reveal(line: String): String = token.replace(line) { decode(it.value) ?: it.value }

  private fun decode(mixed: String): String? {
    if ('.' !in mixed) return null
    val real = mixed.filter { it in LETTERS }.map { LETTERS.indexOf(it) }.joinToString("")
    val hidden = mixed.filter { it.isDigit() }
    if (real.length < 3 || hidden.length < 3) return null
    val realPaise = real.toLongOrNull() ?: return null
    val hiddenPaise = hidden.toLongOrNull() ?: return null
    if (abs(realPaise * HIDDEN - hiddenPaise * REAL) > ROUNDING) return null
    return "${real.dropLast(2)}.${real.takeLast(2)}"
  }
}
