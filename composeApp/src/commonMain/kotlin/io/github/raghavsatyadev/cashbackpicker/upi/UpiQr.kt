package io.github.raghavsatyadev.cashbackpicker.upi

import androidx.compose.runtime.Immutable

enum class QrFormat {
  /** `upi://pay?pa=...` (also `tez://upi/pay?...`). */
  UPI_LINK,
  /** EMVCo merchant-presented QR (BharatQR), starting `000201`. */
  BHARAT_QR,
}

/**
 * What a payment QR says. [raw] is kept exactly as scanned: dynamic and signed QRs carry `sign`,
 * `tr`, `mode` and `orgid`, and a UPI app rejects the payment if any of them change.
 */
@Immutable
data class UpiQr(
  val raw: String,
  val format: QrFormat,
  val payeeVpa: String,
  val payeeName: String?,
  /** Four-digit merchant category code, or null when missing or the `0000` placeholder. */
  val mcc: String?,
  val amount: Double?,
  val transactionRef: String?,
  /** True when the QR carries a `sign` (signed dynamic QR). */
  val isSigned: Boolean,
) {
  /** The part after `@`, lower-cased: `ybl`, `paytm`, `okbizaxis`... */
  val vpaHandle: String
    get() = payeeVpa.substringAfter('@', "").lowercase()

  /** The part before `@`, lower-cased. */
  val vpaLocal: String
    get() = payeeVpa.substringBefore('@').lowercase()
}

sealed interface ParseResult {
  data class Ok(val qr: UpiQr) : ParseResult

  /** Not a UPI payment QR (a website, a Wi-Fi code, a mandate...). */
  data object NotUpi : ParseResult

  /** Looks like UPI but has no payee address. */
  data object MissingPayee : ParseResult
}

object UpiQrParser {
  private val linkPrefixes = listOf("upi://pay", "tez://upi/pay")

  fun parse(text: String): ParseResult {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return ParseResult.NotUpi
    val lower = trimmed.lowercase()
    return when {
      linkPrefixes.any { lower.startsWith(it) } -> parseLink(trimmed)
      trimmed.startsWith("000201") -> EmvQr.parse(trimmed)
      else -> ParseResult.NotUpi
    }
  }

  private fun parseLink(raw: String): ParseResult {
    val params = queryParams(raw)
    val vpa = params["pa"]?.trim().orEmpty()
    if (vpa.isEmpty() || '@' !in vpa) return ParseResult.MissingPayee
    return ParseResult.Ok(
      UpiQr(
        raw = raw,
        format = QrFormat.UPI_LINK,
        payeeVpa = vpa,
        payeeName = params["pn"]?.trim()?.takeIf { it.isNotEmpty() },
        mcc = normaliseMcc(params["mc"]),
        amount = params["am"]?.trim()?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 },
        transactionRef = params["tr"]?.takeIf { it.isNotBlank() },
        isSigned = !params["sign"].isNullOrBlank(),
      )
    )
  }

  /** Keys lower-cased; the first value wins when a key repeats. */
  internal fun queryParams(raw: String): Map<String, String> {
    val query = raw.substringAfter('?', "")
    if (query.isEmpty()) return emptyMap()
    val out = LinkedHashMap<String, String>()
    for (pair in query.split('&')) {
      if (pair.isEmpty()) continue
      val key = percentDecode(pair.substringBefore('=')).lowercase().trim()
      val value = percentDecode(pair.substringAfter('=', ""))
      if (key.isNotEmpty() && key !in out) out[key] = value
    }
    return out
  }

  fun normaliseMcc(value: String?): String? {
    val digits = value?.trim()?.filter { it.isDigit() } ?: return null
    if (digits.length != 4 || digits == "0000") return null
    return digits
  }

  /** `%XX` as UTF-8 bytes and `+` as a space; a broken escape is kept as typed. */
  internal fun percentDecode(text: String): String {
    if ('%' !in text && '+' !in text) return text
    val bytes = ArrayList<Byte>(text.length)
    var i = 0
    while (i < text.length) {
      val c = text[i]
      when {
        c == '+' -> {
          bytes += ' '.code.toByte()
          i++
        }
        c == '%' && i + 2 < text.length -> {
          // Two hex digits only: toIntOrNull(16) would also take a sign ("%-1", "%+5").
          val hex =
            text.substring(i + 1, i + 3).takeIf { s -> s.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' } }?.toInt(16)
          if (hex != null) {
            bytes += hex.toByte()
            i += 3
          } else {
            bytes += c.toString().encodeToByteArray().toList()
            i++
          }
        }
        else -> {
          bytes += c.toString().encodeToByteArray().toList()
          i++
        }
      }
    }
    return bytes.toByteArray().decodeToString()
  }
}
