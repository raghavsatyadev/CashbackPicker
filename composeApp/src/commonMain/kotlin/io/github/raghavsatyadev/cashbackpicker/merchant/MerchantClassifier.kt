package io.github.raghavsatyadev.cashbackpicker.merchant

import androidx.compose.runtime.Immutable
import kotlin.concurrent.Volatile

/** What a payee looks like it sells, and how much to trust that. */
@Immutable
data class MerchantMatch(
  val category: Category,
  val confidence: Confidence,
  val entryId: String? = null,
  val mcc: String? = null,
) {
  /** A handle or brand hit; shop words alone are only good enough to ask about. */
  val isBrand: Boolean
    get() = confidence != Confidence.GUESS
}

/**
 * On-device payee classifier for payments without a merchant code. A real MCC or the user's own pick
 * always outranks it; callers apply that order. Pure and offline.
 */
object MerchantClassifier {
  /** Shorter phrases match only as whole words, never inside a longer run of letters. */
  private const val MIN_COMPACT = 6
  /** Handles are often personal names, so very short brands ("ola", "lic") are not read from them. */
  private const val MIN_VPA_BRAND = 4
  /** Shop words this long may also end a run-together handle ("sharmamedical"). */
  private const val MIN_VPA_SUFFIX = 5
  /** Brands that are also given names: matched only when they are the whole payee name, never a handle. */
  private val GIVEN_NAMES = setOf("tanishq", "ratnadeep")

  private class Phrase(val tokens: List<String>, val entry: MerchantEntry) {
    val compact = tokens.joinToString("")

    val isGivenName = compact in GIVEN_NAMES

    fun matches(words: List<String>, joined: String): Boolean =
      if (isGivenName) words == tokens
      else words.windowed(tokens.size).any { it == tokens } || (compact.length >= MIN_COMPACT && compact in joined)
  }

  private class Dictionary(entries: List<MerchantEntry>) {
    private val handles = entries.flatMap { e -> e.vpas.map { MerchantText.vpa(it) to e } }.filter { it.first.isNotEmpty() }
    val exact: Map<String, MerchantEntry> = handles.sortedBy { it.second.priority }.toMap()
    /** Entries without a bank part ("x@", "x") also match as prefixes. */
    val prefixes =
      handles
        .filter { it.first.substringAfter('@', "").isEmpty() }
        .sortedWith(compareByDescending<Pair<String, MerchantEntry>> { it.first.length }.thenByDescending { it.second.priority })
    val phrases =
      entries
        .flatMap { e -> e.names.map { Phrase(MerchantText.tokens(it), e) } }
        .filter { it.tokens.isNotEmpty() }
        .sortedWith(
          compareByDescending<Phrase> { it.tokens.size }
            .thenByDescending { it.compact.length }
            .thenByDescending { it.entry.priority }
        )
  }

  private val builtin by lazy { Dictionary(MerchantSeeds.BUILTIN) }

  @Volatile private var cache: Pair<List<MerchantEntry>, Dictionary>? = null

  private fun dictionary(merchants: List<MerchantEntry>): Dictionary {
    if (merchants.isEmpty()) return builtin
    cache?.let { if (it.first == merchants) return it.second }
    val merged = (MerchantSeeds.BUILTIN + merchants).associateBy { it.id }.values.toList()
    return Dictionary(merged).also { cache = merchants to it }
  }

  /** [merchants] are the catalogue's entries, laid over the built-in seeds. Null means unknown. */
  fun classify(name: String?, vpa: String?, merchants: List<MerchantEntry> = emptyList()): MerchantMatch? {
    val dict = dictionary(merchants)
    val handle = MerchantText.vpa(vpa)
    if (handle.isNotEmpty()) {
      dict.exact[handle]?.let { return it.match(Confidence.SURE) }
      dict.prefixes.firstOrNull { handle.startsWith(it.first) }?.let { return it.second.match(Confidence.SURE) }
    }

    val words = MerchantText.tokens(name)
    val joined = words.joinToString("")
    dict.phrases.firstOrNull { it.matches(words, joined) }?.let { return it.entry.match(Confidence.LIKELY) }

    val local = MerchantText.vpaLocalTokens(vpa)
    val localJoined = local.joinToString("")
    dict.phrases
      .firstOrNull { it.compact.length >= MIN_VPA_BRAND && !it.isGivenName && it.matches(local, localJoined) }
      ?.let { return it.entry.match(Confidence.LIKELY) }

    val category = ShopWords.of(words) ?: ShopWords.of(local) ?: ShopWords.suffixOf(local, MIN_VPA_SUFFIX)
    return category?.let { MerchantMatch(it, Confidence.GUESS) }
  }

  /** Returns the merged [MerchantEntry] for [id] (catalogue overrides built-in seed), or null. */
  fun entryById(id: String?, merchants: List<MerchantEntry> = emptyList()): MerchantEntry? {
    if (id.isNullOrBlank()) return null
    return merchants.firstOrNull { it.id == id } ?: MerchantSeeds.BUILTIN.firstOrNull { it.id == id }
  }

  private fun MerchantEntry.match(confidence: Confidence) =
    MerchantMatch(effectiveCategory(), confidence, id, effectiveMcc())
}
