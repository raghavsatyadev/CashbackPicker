package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.WalletStore

/** The day a card statement was made and, when a bill is due, the last day to pay it. Epoch ms, start of day in India. */
data class StatementDates(val statementAt: Long, val dueAt: Long? = null)

/** Finds the statement date and the payment due date in the text of a card statement PDF. */
object CardStatementDates {
  private const val DAY_MS = 86_400_000L
  /** Banks give 15 to 25 days to pay. Anything further off is some other date near the words "due date". */
  private val daysToPay = 5L..35L
  /** A label in a table has its value on one of the next lines. */
  private const val LINES_BELOW = 2

  private val statementLabel = Regex("""\b(?:statement|bill(?:ing)?)\s+(?:generat(?:ion|ed)\s+)?(?:date|on)\b""", RegexOption.IGNORE_CASE)
  private val periodLabel = Regex("""\b(?:statement|billing)\s+(?:period|cycle)\b""", RegexOption.IGNORE_CASE)
  private val dueLabel = Regex("""\b(?:due\s+date|(?:payment\s+)?due\s+(?:by|on)|pay\s+by)\b""", RegexOption.IGNORE_CASE)

  private const val DAY_FIRST = """(\d{1,2})(?:\s*[/-]\s*|\s+)([A-Za-z]{3,9})(?:\s*[/-]\s*|,?\s+)(\d{4}|\d{2})"""
  private const val NUMERIC = """(\d{1,2})([/-])(\d{1,2})\5(\d{4}|\d{2})"""
  private const val MONTH_FIRST = """([A-Za-z]{3,9})\s+(\d{1,2}),?\s+(\d{4})"""
  private val date = Regex("""(?<![\w.,/-])(?:$DAY_FIRST|$NUMERIC|$MONTH_FIRST)(?![\w/-])""")
  private val rangeSign = Regex("""\s*(?:-|–|to)\s*""", RegexOption.IGNORE_CASE)

  fun find(text: String): StatementDates? {
    val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val made = near(lines, statementLabel).ifEmpty { near(lines, periodLabel) }
    val due = near(lines, dueLabel)
    // A table prints its labels first and its dates after them, so only a pair that fits tells which is which.
    for (m in made) {
      val fits = due.firstOrNull { (it - m) / DAY_MS in daysToPay }
      if (fits != null) return StatementDates(m, fits)
    }
    return made.firstOrNull()?.let { StatementDates(it) }
  }

  /** The dates after each [label] on its own line, else on the first line below that has any. */
  private fun near(lines: List<String>, label: Regex): List<Long> =
    lines.indices.flatMap { i ->
      val match = label.find(lines[i]) ?: return@flatMap emptyList()
      datesIn(lines[i].substring(match.range.last + 1)).ifEmpty {
        (i + 1..minOf(i + LINES_BELOW, lines.lastIndex)).firstNotNullOfOrNull { n -> datesIn(lines[n]).ifEmpty { null } }.orEmpty()
      }
    }

  /** The dates in [line] without the first day of a period: a statement is made on its last. */
  private fun datesIn(line: String): List<Long> {
    val found = date.findAll(line).mapNotNull { m -> epoch(m)?.let { m.range to it } }.toList()
    return found.filterIndexed { i, (range, _) ->
      val next = found.getOrNull(i + 1) ?: return@filterIndexed true
      !rangeSign.matches(line.substring(range.last + 1, next.first.first))
    }.map { it.second }
  }

  private fun epoch(m: MatchResult): Long? {
    val g = m.groupValues
    return when {
      g[1].isNotEmpty() -> StatementTextParser.dateOf(g[1], g[2], g[3])
      g[4].isNotEmpty() -> StatementTextParser.dateOf(g[4], g[6], g[7])
      else -> StatementTextParser.dateOf(g[9], g[8], g[10])
    }
  }
}

/**
 * Fills in the days from a statement the user picked as a file, where no mail sender tells the bank: for the one card
 * whose number it prints, else for [selectedCardId] unless the statement prints another card's number.
 */
fun WalletStore.fillDaysFrom(text: String, selectedCardId: String? = null) {
  if (!CardStatementPdf.isCardStatement(text)) return
  val dates = CardStatementDates.find(text) ?: return
  val endings = CardStatementPdf.cardEndings(text)
  val printed = wallet.value.cards.filter { card -> card.allLast4s.any { it in endings } }
  val selected = wallet.value.cards.firstOrNull { it.cardId == selectedCardId }
  val canBeSelected = endings.isEmpty() || selected in printed || selected?.allLast4s?.isEmpty() == true
  val card = printed.singleOrNull() ?: selected?.takeIf { canBeSelected } ?: return
  fillStatementDays(card.cardId, dates.statementAt, dates.dueAt)
}
