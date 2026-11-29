package io.github.raghavsatyadev.cashbackpicker.rules

/**
 * A prefilled "wrong rate" GitHub issue. It carries only catalogue ids and version numbers, never
 * anything about the user's wallet or payments. The user reviews and submits it in the browser.
 */
object ReportLink {
  const val REPO = "raghavsatyadev/CashbackPicker"

  fun url(cardId: String, cardName: String, ruleIndex: Int?, catalogVersion: Int, appVersion: String): String {
    val rule = ruleIndex?.let { "$cardId#$it" } ?: cardId
    val title = "Wrong rate: $cardName"
    val body =
      buildString {
        appendLine("Card: $cardId")
        appendLine("Rule: $rule")
        appendLine("Catalogue version: $catalogVersion")
        appendLine("App version: $appVersion")
        appendLine()
        appendLine("What the bank's page says (link if you can):")
        appendLine()
      }
    return "https://github.com/$REPO/issues/new?labels=rate&title=${encode(title)}&body=${encode(body)}"
  }

  /** RFC 3986 percent-encoding of UTF-8 bytes; only unreserved characters pass through. */
  fun encode(s: String): String = buildString {
    for (b in s.encodeToByteArray()) {
      val c = b.toInt() and 0xFF
      val ch = c.toChar()
      if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch in "-_.~") append(ch)
      else append('%').append(HEX[c shr 4]).append(HEX[c and 0xF])
    }
  }

  private const val HEX = "0123456789ABCDEF"
}
