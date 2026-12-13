package io.github.raghavsatyadev.cashbackpicker.merchant

/** Text clean-up shared by payee names, VPAs and brand phrases, so all three compare alike. */
object MerchantText {
  private val apostrophes = Regex("['’`]")
  private val separators = Regex("[^a-z0-9]+")
  private val localSeparators = Regex("[._\\-]+")
  private val legalNoise = setOf("pvt", "private", "ltd", "limited", "llp", "www")

  /** Lower-case words only: "McDonald's Pvt. Ltd" becomes "mcdonalds". */
  fun tokens(raw: String?): List<String> =
    raw
      .orEmpty()
      .lowercase()
      .replace(apostrophes, "")
      .replace("&", " and ")
      .split(separators)
      .filter { it.isNotEmpty() && it !in legalNoise }

  fun normalize(raw: String?): String = tokens(raw).joinToString(" ")

  fun vpa(raw: String?): String = raw.orEmpty().trim().lowercase()

  fun vpaLocal(raw: String?): String = vpa(raw).substringBefore('@')

  /** Words of the handle before `@`, without trailing counters: "cafe.rzp12@icici" gives cafe, rzp. */
  fun vpaLocalTokens(raw: String?): List<String> =
    vpaLocal(raw).split(localSeparators).map { it.trimEnd { c -> c.isDigit() } }.filter { it.isNotEmpty() }
}
