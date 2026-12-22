package io.github.raghavsatyadev.cashbackpicker.track

/** Finds what a bank's mail says about its statement password, and the passwords that follow from one the user typed. */
object PasswordHints {
  private const val MAX_QUOTE = 260
  /** How far before a sentence the word "password" may stand, as in a heading above it. */
  private const val CONTEXT_CHARS = 60

  private val context = Regex("""pass\s?(word|code)|(open|access|view)\s+(your|the)\s+(e-?)?statement""", RegexOption.IGNORE_CASE)
  private val warning = Regex("""\b(never|do not share|don't share|cvv|otp)\b""", RegexOption.IGNORE_CASE)
  private val sentenceEnd = Regex("""(?<=[.!?])\s+|\n+""")

  private val name = Regex("""first\s+(4|four)\s+(letters|characters|alphabets)""", RegexOption.IGNORE_CASE)
  private val date = Regex("""\bDD[\s/.-]?MM(M)?([\s/.-]?YY(YY)?)?\b""", RegexOption.IGNORE_CASE)
  private val birth = Regex("""date of birth|birth\s?date|\bDOB\b""", RegexOption.IGNORE_CASE)
  private val cardEnd = Regex("""last\s+(4|four)\s+digits""", RegexOption.IGNORE_CASE)
  private val pan = Regex("""\bPAN\b""")
  private val customerId = Regex("""customer\s+id|\bCRN\b""", RegexOption.IGNORE_CASE)
  private val mobile = Regex("""mobile\s+number""", RegexOption.IGNORE_CASE)
  private val upper = Regex("""upper\s?-?case|\bcapitals?\b|block letters""", RegexOption.IGNORE_CASE)
  private val lower = Regex("""lower\s?-?case|small letters""", RegexOption.IGNORE_CASE)

  /** The sentence of the mail that describes the password best, or null when it doesn't say. */
  fun fromMail(text: String): String? {
    var best: String? = null
    var bestParts = 0
    var start = 0
    val ends = sentenceEnd.findAll(text).map { it.range.first to it.range.last + 1 } + (text.length to text.length)
    for ((end, next) in ends) {
      val sentence = text.substring(start, end).trim()
      val near = text.substring((start - CONTEXT_CHARS).coerceAtLeast(0), end)
      start = next
      val parts = parts(sentence).size
      if (parts > bestParts && context.containsMatchIn(near) && !warning.containsMatchIn(sentence)) {
        best = sentence
        bestParts = parts
      }
    }
    return best?.let { if (it.length > MAX_QUOTE) it.take(MAX_QUOTE).trimEnd() + "…" else it }
  }

  /** The same for hints that ask for the same password in other words; empty without a [hint]. */
  fun format(hint: String?): String = hint?.let { parts(it).joinToString("+") }.orEmpty()

  private fun parts(text: String): List<String> = buildList {
    if (name.containsMatchIn(text)) add("name")
    val dateFormat = date.find(text)?.value?.uppercase()?.filter(Char::isLetter)
    if (dateFormat != null) add(dateFormat) else if (birth.containsMatchIn(text)) add("birth")
    if (cardEnd.containsMatchIn(text)) add("card")
    if (pan.containsMatchIn(text)) add("pan")
    if (customerId.containsMatchIn(text)) add("customer")
    if (mobile.containsMatchIn(text)) add("mobile")
    if (upper.containsMatchIn(text)) add("upper")
    if (lower.containsMatchIn(text)) add("lower")
  }

  /** Banks that usually put the card number in the password; asked only when the mail doesn't say. */
  private val cardNumberBanks = setOf("hdfc", "sbi")

  /** True when the password differs for each card, as it has the last digits of the card number in it. */
  fun usesCard(hint: String?, bank: String): Boolean =
    if (hint == null) BankCodes.of(bank) in cardNumberBanks else "card" in parts(hint)

  /** False when the bank says how the password is built and the name is no part of it. */
  fun usesName(hint: String?): Boolean = hint == null || name.containsMatchIn(hint)

  private val title = Regex("""^(MR|MRS|MS|MISS|DR)\b\.?\s*""", RegexOption.IGNORE_CASE)
  // Names are in capitals, which leaves out "Dear Customer". Without a greeting "DR" is a debit, not a doctor.
  private val greeting = Regex("""(?:\b(?:Dear|Hey|Hi|Hello)\b,?\s+|\b(?=(?i:MR|MRS|MS|MISS)\b))((?:(?i:MR|MRS|MS|MISS|DR)\b\.? ?)?[A-Z]{2,}(?: [A-Z]+){1,4})\b""")
  private val notName = Regex("""\b(?:customer|member|card|cardmember|cardholder|sir|madam|bank|statement)\b""", RegexOption.IGNORE_CASE)
  private val fullName = Regex("""[A-Za-z]{2,}(?: [A-Za-z]+){1,4}""")

  /** The card holder as the bank writes it. The order of the names differs by card, and with it the first 4 letters. */
  fun cardName(mail: MailItem): String? {
    val addressed = mail.to.substringBefore('<', "").trim().trim('"').trim()
    return sequenceOf(addressed, greeting.find(mail.statementText ?: mail.body)?.groupValues?.get(1).orEmpty())
      .map { it.replace(title, "").trim() }
      .firstOrNull { fullName.matches(it) && !notName.containsMatchIn(it) }
  }

  /** "asha rani patel" -> "asha", without the space of a short first name. */
  fun nameStart(cardName: String): String = cardName.filter(Char::isLetter).take(4).lowercase()

  /**
   * [passwords], then the forms other banks ask for: the name in the other letter case, and the DDMM inside a
   * name + DDMM or a DDMMYYYY password, alone and after the first letters of [cardName]. A password that ends in the
   * number of one of [allCards] is also tried with those of [theseCards] in its place.
   */
  fun withVariants(
    passwords: List<String>,
    cardName: String? = null,
    allCards: Collection<String> = emptyList(),
    theseCards: Collection<String> = emptyList(),
  ): List<String> {
    val derived =
      passwords.flatMap { p ->
        buildList {
          if (p.any(Char::isLetter)) {
            add(p.uppercase())
            add(p.lowercase())
          }
          if (p.length == 8 && p.drop(4).all(Char::isDigit) && p.take(4).all(Char::isLetter)) ddmm(p.drop(4))?.let(::add)
          if (p.length == 8 && p.all(Char::isDigit)) ddmm(p.take(4))?.let(::add)
        }
      }
    val start = cardName?.let(::nameStart)?.takeIf { it.length == 4 }
    val named =
      if (start == null) emptyList()
      else (passwords + derived).filter { it.length == 4 && it.all(Char::isDigit) && ddmm(it) != null }.flatMap { listOf(start + it, start.uppercase() + it) }
    val otherCard = passwords.filter { it.length >= 8 && it.takeLast(4) in allCards }.flatMap { p -> theseCards.map { p.dropLast(4) + it } }
    return (passwords + derived + named + otherCard).distinct()
  }

  private fun ddmm(text: String): String? = text.takeIf { it.take(2).toInt() in 1..31 && it.drop(2).toInt() in 1..12 }

  private val hidden = Regex("""<(style|script|head)\b.*?</\1\s*>|<!--.*?-->""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
  private val block = Regex("""</?(p|div|tr|td|th|table|li|ul|ol|h[1-6])\b[^>]*>""", RegexOption.IGNORE_CASE)
  private val lineBreak = Regex("""<br\b[^>]*>""", RegexOption.IGNORE_CASE)
  private val tag = Regex("""<[^>]+>""")
  private val entity = Regex("""&(#\d+|#x[0-9a-f]+|[a-z]+);""", RegexOption.IGNORE_CASE)

  /** The readable text of an HTML mail, one line per block. */
  fun htmlToText(html: String): String =
    html
      .replace(hidden, " ")
      .replace(Regex("""\s+"""), " ")
      .replace(block, "\n")
      .replace(lineBreak, " ")
      .replace(tag, "")
      .replace(entity) { decode(it.groupValues[1].lowercase()) }
      .lines()
      .map { it.replace(Regex("""[\s\u00A0]+"""), " ").trim() }
      .filter { it.isNotEmpty() }
      .joinToString("\n")

  private fun decode(entity: String): String =
    when (entity) {
      "amp" -> "&"
      "lt" -> "<"
      "gt" -> ">"
      "quot" -> "\""
      "apos", "rsquo", "lsquo" -> "'"
      else -> {
        val code = if (entity.startsWith("#x")) entity.drop(2).toIntOrNull(16) else entity.drop(1).toIntOrNull()
        code?.takeIf { entity.startsWith("#") && it in 32..0xD7FF }?.toChar()?.toString() ?: " "
      }
    }
}
