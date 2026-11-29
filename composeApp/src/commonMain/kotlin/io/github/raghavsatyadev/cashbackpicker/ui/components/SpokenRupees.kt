package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.spoken_about
import io.github.raghavsatyadev.cashbackpicker.resources.spoken_minus
import io.github.raghavsatyadev.cashbackpicker.resources.spoken_rupee_one
import io.github.raghavsatyadev.cashbackpicker.resources.spoken_rupees
import io.github.raghavsatyadev.cashbackpicker.resources.spoken_rupees_paise
import kotlin.math.abs
import kotlin.math.roundToLong
import org.jetbrains.compose.resources.stringResource

/**
 * Screen-reader wording for rupee amounts, from string resources so Hindi speaks Hindi:
 * `₹1,23,456.50` → "123456 rupees 50 paise". Plain digits (no grouping commas) let the speech
 * engine read the number in its own locale.
 */
@Immutable
class RupeeSpeech(
  private val many: String,
  private val one: String,
  private val withPaise: String,
  private val minus: String,
  private val about: String,
) {
  fun speak(value: Double, paise: Boolean = true): String {
    val totalPaise = (abs(value) * 100).roundToLong()
    val rupees = if (paise) totalPaise / 100 else (totalPaise + 50) / 100
    val p = if (paise) totalPaise % 100 else 0L
    val body =
      when {
        p != 0L -> withPaise.replace(R, rupees.toString()).replace(P, p.toString())
        rupees == 1L -> one
        else -> many.replace(R, rupees.toString())
      }
    return if (value < 0 && totalPaise != 0L) minus.replace(R, body) else body
  }

  /** Rewrites every `₹…` figure (and a leading `≈`) in on-screen [text] for speech. */
  fun speakIn(text: String): String {
    val spoken =
      AMOUNT.replace(text) { m ->
        val digits = m.groupValues[1].replace(",", "")
        val value = (digits + (m.groupValues[2].ifEmpty { "" })).toDoubleOrNull() ?: return@replace m.value
        speak(value, paise = m.groupValues[2].isNotEmpty())
      }
    return if (spoken.startsWith("≈ ")) about.replace(R, spoken.removePrefix("≈ ")) else spoken
  }

  private companion object {
    const val R = "\u0001"
    const val P = "\u0002"
    val AMOUNT = Regex("₹([0-9][0-9,]*)(\\.[0-9]{2})?")
  }
}

@Composable
fun rememberRupeeSpeech(): RupeeSpeech {
  val many = stringResource(Res.string.spoken_rupees, "\u0001")
  val one = stringResource(Res.string.spoken_rupee_one)
  val withPaise = stringResource(Res.string.spoken_rupees_paise, "\u0001", "\u0002")
  val minus = stringResource(Res.string.spoken_minus, "\u0001")
  val about = stringResource(Res.string.spoken_about, "\u0001")
  return remember(many, one, withPaise, minus, about) { RupeeSpeech(many, one, withPaise, minus, about) }
}

/** Tells screen readers [description] instead of the on-screen text. */
fun Modifier.spokenAs(description: String): Modifier = semantics { contentDescription = description }
