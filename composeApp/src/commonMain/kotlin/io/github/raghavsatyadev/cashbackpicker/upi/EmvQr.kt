package io.github.raghavsatyadev.cashbackpicker.upi

/**
 * EMVCo merchant-presented QR (BharatQR). The payload is a run of `ID(2) LENGTH(2) VALUE` fields.
 * Tags 26-51 hold merchant account info; the UPI one has a sub-field with the VPA. Tag 52 is the
 * MCC, 54 the amount, 59 the merchant name, 62 extra data (sub-field 05 is the reference).
 */
internal object EmvQr {
  fun parse(raw: String): ParseResult {
    val fields = tlv(raw) ?: return ParseResult.NotUpi
    val vpa =
      (26..51)
        .asSequence()
        .mapNotNull { fields[it.pad()] }
        .mapNotNull { account -> tlv(account)?.values?.firstOrNull { looksLikeVpa(it) } }
        .firstOrNull()
        ?.trim() ?: return ParseResult.MissingPayee
    val extra = fields["62"]?.let { tlv(it) }.orEmpty()
    return ParseResult.Ok(
      UpiQr(
        raw = raw,
        format = QrFormat.BHARAT_QR,
        payeeVpa = vpa,
        payeeName = fields["59"]?.trim()?.takeIf { it.isNotEmpty() },
        mcc = UpiQrParser.normaliseMcc(fields["52"]),
        amount = fields["54"]?.trim()?.toDoubleOrNull()?.takeIf { it > 0 },
        transactionRef = (extra["05"] ?: extra["01"])?.takeIf { it.isNotBlank() },
        isSigned = false,
      )
    )
  }

  /** Splits one level of TLV; null when the lengths don't add up. */
  fun tlv(data: String): Map<String, String>? {
    val out = LinkedHashMap<String, String>()
    var i = 0
    while (i < data.length) {
      if (i + 4 > data.length) return null
      val id = data.substring(i, i + 2)
      val len = data.substring(i + 2, i + 4).toIntOrNull() ?: return null
      val start = i + 4
      if (start + len > data.length) return null
      out.putIfAbsent(id, data.substring(start, start + len))
      i = start + len
    }
    return out
  }

  private fun looksLikeVpa(value: String): Boolean {
    val at = value.indexOf('@')
    return at > 0 && at < value.lastIndex && ' ' !in value.trim()
  }

  private fun Int.pad(): String = toString().padStart(2, '0')
}
