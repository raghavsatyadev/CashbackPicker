package io.github.raghavsatyadev.cashbackpicker.merchant

import androidx.compose.runtime.Immutable

/**
 * A brand (or, with a null [entryId], a kind of shop) offered for a typed search. [mcc] is set when
 * the user searched by merchant category code.
 */
@Immutable
data class MerchantSuggestion(
  val entryId: String?,
  val label: String,
  val category: Category,
  val mcc: String? = null,
)

/**
 * How people type brands into a search bar. Read only by [search]: short forms such as "bb" or
 * "district" would misread real payee names, so they never join [MerchantEntry.names].
 */
private class Brand(val label: String, vararg val aliases: String)

private val BRANDS: Map<String, Brand> =
  mapOf(
    "swiggy_instamart" to Brand("Instamart", "swiggy instamart"),
    "bigbasket" to Brand("BigBasket", "bb", "bbnow"),
    "milkbasket" to Brand("Milkbasket", "milk basket"),
    "blinkit" to Brand("Blinkit"),
    "zepto" to Brand("Zepto"),
    "jiomart" to Brand("JioMart"),
    "dmart" to Brand("DMart", "d mart"),
    "reliance_grocery" to Brand("Reliance Smart", "reliance", "reliance fresh"),
    "reliance_digital" to Brand("Reliance Digital"),
    "amazon" to Brand("Amazon", "amzn"),
    "amazon_fresh" to Brand("Amazon Fresh"),
    "flipkart" to Brand("Flipkart", "fk"),
    "flipkart_minutes" to Brand("Flipkart Minutes"),
    "myntra" to Brand("Myntra"),
    "nykaa" to Brand("Nykaa"),
    "tata_cliq" to Brand("Tata CLiQ"),
    "swiggy" to Brand("Swiggy"),
    "swiggy_dineout" to Brand("Swiggy Dineout"),
    "zomato" to Brand("Zomato"),
    "mcdonalds" to Brand("McDonald's", "mcd", "mcdonald"),
    "dominos" to Brand("Domino's"),
    "kfc" to Brand("KFC"),
    "makemytrip" to Brand("MakeMyTrip", "mmt"),
    "easemytrip" to Brand("EaseMyTrip", "emt"),
    "irctc" to Brand("IRCTC", "indian railways", "train tickets"),
    "indigo" to Brand("IndiGo"),
    "air_india" to Brand("Air India"),
    "redbus" to Brand("redBus"),
    "uber" to Brand("Uber"),
    "ola" to Brand("Ola"),
    "oyo" to Brand("OYO", "oyo"),
    "indian_oil" to Brand("IndianOil", "iocl"),
    "bharat_petroleum" to Brand("Bharat Petroleum", "bpcl"),
    "hindustan_petroleum" to Brand("HP Petrol", "hpcl"),
    "jio_bp" to Brand("Jio-bp"),
    "jio" to Brand("Jio"),
    "airtel" to Brand("Airtel"),
    "vi" to Brand("Vi", "vi", "vodafone"),
    "bsnl" to Brand("BSNL"),
    "bookmyshow" to Brand("BookMyShow", "bms"),
    "district" to Brand("District", "district", "zomato district"),
    "pvr_inox" to Brand("PVR INOX", "pvr", "inox"),
    "sony_liv" to Brand("Sony LIV"),
    "cult_fit" to Brand("Cult.fit", "cult"),
    "tata_1mg" to Brand("Tata 1mg"),
    "apollo" to Brand("Apollo", "apollo"),
  )

private const val MIN_SUBSTRING = 3

/** "5732", "mcc 5732", or the picked label "MCC 5732 · Electronics stores". */
private val MCC_QUERY = Regex("""^(?:mcc[\s:-]*)?(\d{4})(?:\s*·.*)?$""", RegexOption.IGNORE_CASE)

private fun mccSuggestion(query: String): MerchantSuggestion? {
  val mcc = MCC_QUERY.find(query.trim())?.groupValues?.get(1) ?: return null
  return MerchantSuggestion(null, MccNames.label(mcc), MccCategories.of(mcc) ?: Category.OTHER, mcc)
}

/** A 4-digit MCC gives that code. Otherwise ranks brands for [query]: exact alias, prefix, word prefix, substring; else the shop word's category. */
fun MerchantClassifier.search(
  query: String,
  merchants: List<MerchantEntry> = emptyList(),
  limit: Int = 6,
): List<MerchantSuggestion> {
  mccSuggestion(query)?.let { return listOf(it) }
  val words = MerchantText.tokens(query)
  if (words.isEmpty()) return emptyList()
  val typed = words.joinToString(" ")
  val compact = words.joinToString("")
  val hits =
    (MerchantSeeds.BUILTIN + merchants)
      .associateBy { it.id }
      .values
      .mapNotNull { entry ->
        val brand = BRANDS[entry.id]
        val label = brand?.label ?: titleCase(entry.names.firstOrNull() ?: entry.id)
        val keys = (listOf(label) + brand?.aliases.orEmpty() + entry.names).map(MerchantText::tokens)
        val score = keys.minOfOrNull { score(it, words, typed, compact) } ?: NO_MATCH
        if (score == NO_MATCH) null else Triple(score, entry.priority, MerchantSuggestion(entry.id, label, entry.category))
      }
      .sortedWith(
        compareBy<Triple<Int, Int, MerchantSuggestion>> { it.first }
          .thenByDescending { it.second }
          .thenBy { it.third.label.length }
          .thenBy { it.third.label }
      )
      .map { it.third }
      .take(limit)
  if (hits.isNotEmpty()) return hits
  val category = ShopWords.of(words) ?: return emptyList()
  return listOf(MerchantSuggestion(null, query.trim(), category))
}

private const val NO_MATCH = 99

private fun score(key: List<String>, words: List<String>, typed: String, compact: String): Int {
  val joined = key.joinToString("")
  return when {
    joined.isEmpty() -> NO_MATCH
    joined == compact -> 0
    joined.startsWith(compact) -> 1
    key.any { it.startsWith(typed) } -> 2
    compact.length >= MIN_SUBSTRING && compact in joined -> 3
    // "swiggy order", "uber ride home": the query holds a whole brand name.
    joined.length >= MIN_SUBSTRING && words.windowed(key.size).any { it == key } -> 4
    else -> NO_MATCH
  }
}

private fun titleCase(name: String) =
  name.split(' ', '_').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
