package io.github.raghavsatyadev.cashbackpicker.rules

import io.github.raghavsatyadev.cashbackpicker.merchant.DonatedMerchant
import kotlinx.serialization.json.Json

/**
 * A prefilled public GitHub issue with shop names to add to the catalogue. Nothing is sent by the
 * app: the user reviews and submits it in the browser.
 */
object MerchantDonationLink {
  const val LABEL = "merchant-donation"
  const val TEMPLATE = "merchant-donation.md"
  /** Encoded length; GitHub breaks around 8 KB. */
  const val MAX_URL = 6_000

  private const val PASTE_BODY =
    "Paste the list CashbackPicker copied to your clipboard below this line."

  private val json = Json { explicitNulls = false }

  /** [fits] false means [url] only asks to paste, so [body] must be copied first. */
  data class Link(val url: String, val fits: Boolean, val body: String)

  /** JSON Lines, so curators and scripts can read it without cleaning up. */
  fun body(merchants: List<DonatedMerchant>, catalogVersion: Int, appVersion: String): String {
    val (corrections, names) = merchants.partition { it.correction == true }
    return buildString {
      appendLine("Merchant names donated from CashbackPicker. Shop names, merchant codes and categories only:")
      appendLine("no amounts, dates, cards, UPI IDs, phone numbers or message text.")
      appendLine("App version: $appVersion · Catalogue version: $catalogVersion")
      if (names.isNotEmpty()) block(names)
      if (corrections.isNotEmpty()) {
        appendLine()
        appendLine("Corrections (known brand, different category):")
        block(corrections)
      }
    }
  }

  private fun StringBuilder.block(merchants: List<DonatedMerchant>) {
    appendLine()
    appendLine("```json")
    merchants.forEach { appendLine(json.encodeToString(DonatedMerchant.serializer(), it)) }
    appendLine("```")
  }

  fun build(merchants: List<DonatedMerchant>, catalogVersion: Int, appVersion: String): Link {
    val body = body(merchants, catalogVersion, appVersion)
    val title = "Merchant names: ${merchants.size} shops"
    val full = url(title, body)
    val fits = full.length <= MAX_URL
    return Link(if (fits) full else url(title, PASTE_BODY), fits, body)
  }

  private fun url(title: String, body: String) =
    "https://github.com/${ReportLink.REPO}/issues/new?template=$TEMPLATE&labels=$LABEL" +
      "&title=${ReportLink.encode(title)}&body=${ReportLink.encode(body)}"
}
