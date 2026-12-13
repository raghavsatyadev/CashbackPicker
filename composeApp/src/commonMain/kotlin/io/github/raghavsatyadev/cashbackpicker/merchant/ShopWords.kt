package io.github.raghavsatyadev.cashbackpicker.merchant

/** Everyday words on Indian shop boards. A hint to ask about, never enough to rank cards by. */
internal object ShopWords {
  private val WORDS: Map<String, Category> = buildMap {
    fun add(category: Category, words: String) = words.split(',').forEach { put(it, category) }
    add(Category.GROCERY, "kirana,mart,supermarket,grocery,groceries,provision,provisions,dairy,vegetables,fruits,general store")
    add(Category.DINING, "restaurant,cafe,dhaba,hotel,bakery,sweets,foods,biryani,tiffin,chai,tea")
    add(Category.HEALTH, "medical,medicals,medicos,pharma,pharmacy,chemist,chemists,clinic,hospital,diagnostics")
    add(Category.FUEL, "petroleum,fuels,petrol,filling station,petrol pump,service station,fuel station")
    add(Category.ELECTRONICS, "electronics,mobiles")
    add(Category.JEWELLERY, "jewellers,jewellery,jewelers,gold")
    add(Category.SERVICES, "salon,saloon,laundry")
  }

  private val phrases = WORDS.filterKeys { ' ' in it }.map { it.key.split(' ') to it.value }

  /** A multi-word entry wins over single words; otherwise the first known word does. */
  fun of(words: List<String>): Category? =
    phrases.firstOrNull { (phrase, _) -> words.windowed(phrase.size).any { it == phrase } }?.second
      ?: words.firstNotNullOfOrNull { WORDS[it] }

  fun suffixOf(words: List<String>, minLength: Int): Category? =
    words.firstNotNullOfOrNull { word ->
      WORDS.entries.firstOrNull { it.key.length >= minLength && word.endsWith(it.key) }?.value
    }
}
