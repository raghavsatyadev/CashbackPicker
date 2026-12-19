package io.github.raghavsatyadev.cashbackpicker.upi

/** What came back from a UPI app after we handed it a payment. */
sealed interface PaymentResult {
  val txnId: String?

  data class Success(override val txnId: String?) : PaymentResult

  data class Failed(override val txnId: String?, val code: String?) : PaymentResult

  /** The app took the payment but has not settled it yet. */
  data class Submitted(override val txnId: String?) : PaymentResult

  /** The app closed without saying anything; ask the user. */
  data object NoResponse : PaymentResult {
    override val txnId: String? = null
  }

  /** No app could open the link, or the chosen app is gone. */
  data object CouldNotOpen : PaymentResult {
    override val txnId: String? = null
  }

  companion object {
    /**
     * Parses the `response` extra, e.g. `txnId=..&responseCode=00&Status=SUCCESS&txnRef=..`. Keys
     * vary in case between apps, so they are compared lower-cased.
     */
    fun parse(response: String?): PaymentResult {
      if (response.isNullOrBlank()) return NoResponse
      val params = UpiQrParser.queryParams("?$response")
      val txnId = params["txnid"]?.takeIf { it.isNotBlank() }
      return when (params["status"]?.trim()?.uppercase()) {
        "SUCCESS" -> Success(txnId)
        "SUBMITTED",
        "PENDING" -> Submitted(txnId)
        "FAILURE",
        "FAILED" -> Failed(txnId, params["responsecode"])
        else -> NoResponse
      }
    }
  }
}

object Handoff {
  /**
   * The link to open in a UPI app. A scanned link goes through unchanged except `tez://` becomes
   * `upi://`, and the amount is added only when the QR has none and is unsigned (adding a field to a
   * signed QR breaks its signature). BharatQR has no link, so one is built from its fields.
   */
  fun uri(qr: UpiQr, amount: Double?): String {
    val am = amount?.takeIf { it > 0 }?.let(::formatAmount)
    return when (qr.format) {
      QrFormat.UPI_LINK -> {
        val base =
          if (qr.raw.lowercase().startsWith("tez://upi/")) {
            "upi://" + qr.raw.substring("tez://upi/".length)
          } else {
            qr.raw
          }
        if (am != null && qr.amount == null && !qr.isSigned) {
          val cleaned =
            if ('?' in base) {
              val schemeAndPath = base.substringBefore('?')
              val params = base.substringAfter('?').split('&').filter { part ->
                val key = part.substringBefore('=').lowercase()
                part.isNotEmpty() && key != "am"
              }
              if (params.isEmpty()) schemeAndPath else "$schemeAndPath?${params.joinToString("&")}"
            } else {
              base
            }
          val sep = if ('?' in cleaned) "&" else "?"
          "$cleaned${sep}am=$am"
        } else {
          base
        }
      }
      QrFormat.BHARAT_QR ->
        buildString {
          append("upi://pay?pa=").append(encode(qr.payeeVpa))
          qr.payeeName?.let { append("&pn=").append(encode(it)) }
          qr.mcc?.let { append("&mc=").append(it) }
          qr.transactionRef?.let { append("&tr=").append(encode(it)) }
          (qr.amount?.let(::formatAmount) ?: am)?.let { append("&am=").append(it) }
          append("&cu=INR")
        }
    }
  }

  /** Two decimals, no grouping: `150.00`. */
  fun formatAmount(value: Double): String {
    val paise = kotlin.math.round(value * 100).toLong()
    val rupees = paise / 100
    val rest = (paise % 100).toString().padStart(2, '0')
    return "$rupees.$rest"
  }

  private const val UNRESERVED =
    "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~@"

  internal fun encode(text: String): String = buildString {
    for (b in text.encodeToByteArray()) {
      val c = (b.toInt() and 0xFF).toChar()
      if (c in UNRESERVED) {
        append(c)
      } else {
        append('%')
        append((b.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0'))
      }
    }
  }
}
