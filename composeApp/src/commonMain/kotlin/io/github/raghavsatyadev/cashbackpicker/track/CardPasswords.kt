package io.github.raghavsatyadev.cashbackpicker.track

import androidx.compose.runtime.Immutable

/** What the vault has for one card. */
enum class CardPasswordState {
  NONE,
  /** Its own password, or one saved for its bank when that can only mean this card. */
  SAVED,
  /** Opens with the password of another card. */
  SHARED,
  /** The bank has a saved password, but not yet known for which of its cards. */
  BANK,
}

/** One wallet card with its statement password. */
@Immutable
data class CardPasswordRow(
  val card: StatementCard,
  val state: CardPasswordState = CardPasswordState.NONE,
  /** The card's own entry; only with [CardPasswordState.SAVED]. */
  val entryId: String? = null,
  /** Whose password opens it; only with [CardPasswordState.SHARED]. */
  val sharedFrom: String? = null,
  /** Other cards that open with this card's password. */
  val alsoOpens: List<String> = emptyList(),
  /** Its statements in Gmail still waiting for a password. */
  val locked: Int = 0,
  /** What the bank's mail says about the password, and the holder's name in it. */
  val hint: String? = null,
  val holderName: String? = null,
) {
  /** The digits to show with the hint, when the password has them in it. */
  val cardDigits: String?
    get() = card.last4s.takeIf { it.isNotEmpty() && PasswordHints.usesCard(hint, card.bank) }?.joinToString(" / ")
}

/** A saved or needed password that belongs to no wallet card. */
@Immutable
data class OtherPasswordRow(
  val label: String,
  val entryId: String? = null,
  /** "HDFC Bank ••91" for each card it opened. */
  val opens: List<String> = emptyList(),
  val locked: LockedBank? = null,
)

object CardPasswords {
  fun rows(cards: List<StatementCard>, entries: List<SavedStatementPassword>, locked: List<LockedStatement>): List<CardPasswordRow> =
    cards.map { row(it, cards, entries, locked) }

  /** [card] may be a debit card, which is not among [cards]; then only a password saved for it counts. */
  fun row(
    card: StatementCard,
    cards: List<StatementCard>,
    entries: List<SavedStatementPassword>,
    locked: List<LockedStatement>,
  ): CardPasswordRow {
    val waiting = locked.filter { card in cardsOf(it, cards) }
    val base =
      CardPasswordRow(
        card,
        locked = waiting.size,
        hint = waiting.firstNotNullOfOrNull { it.hint },
        holderName = waiting.firstNotNullOfOrNull { it.cardName },
      )
    val own = entries.firstOrNull { it.cardId == card.cardId } ?: entries.firstOrNull { home(it, cards) == card }
    if (own != null) {
      return base.copy(
        state = CardPasswordState.SAVED,
        entryId = own.id,
        alsoOpens = own.openedCards(cards).filter { it != card }.map { it.title },
      )
    }
    val shared = entries.firstOrNull { card in it.openedCards(cards) }
    if (shared != null) return base.copy(state = CardPasswordState.SHARED, sharedFrom = home(shared, cards)?.title ?: shared.label)
    val forBank = card in cards && entries.any { it.isUnplaced && BankCodes.of(it.label) in card.bankCodes }
    return if (forBank) base.copy(state = CardPasswordState.BANK) else base
  }

  /** The saved passwords and locked statements that [rows] of [cards] leave out. */
  fun others(
    rows: List<CardPasswordRow>,
    cards: List<StatementCard>,
    entries: List<SavedStatementPassword>,
    locked: GmailLockedPdfSummary,
  ): List<OtherPasswordRow> {
    val shown = rows.mapNotNull { it.entryId }.toSet()
    val saved =
      entries.filter { it.id !in shown }.map { e -> OtherPasswordRow(e.label, e.id, e.opens.map { title(e.label, it, cards) }.distinct()) }
    val unknown = GmailLockedPdfSummary(locked.items.filter { cardsOf(it, cards).isEmpty() }).banks
    return saved + unknown.map { bank -> OtherPasswordRow(bank.title, locked = bank) }
  }

  /** The card a password was saved for: a card of the bank it is named after goes first. */
  private fun home(entry: SavedStatementPassword, cards: List<StatementCard>): StatementCard? {
    if (entry.cardId != null) return cards.firstOrNull { it.cardId == entry.cardId }
    val bank = BankCodes.of(entry.label)
    if (entry.isUnplaced) return cards.filter { bank in it.bankCodes }.singleOrNull()
    val opened = entry.openedCards(cards)
    return opened.firstOrNull { bank in it.bankCodes } ?: opened.firstOrNull()
  }

  private val SavedStatementPassword.isUnplaced: Boolean get() = cardId == null && opens.isEmpty()

  private fun SavedStatementPassword.openedCards(cards: List<StatementCard>): List<StatementCard> =
    opens.flatMap { StatementCards.find(cards, it.bank, listOfNotNull(it.ending)) }.distinct()

  /** The cards [item] can be a statement of. */
  fun cardsOf(item: LockedStatement, cards: List<StatementCard>): List<StatementCard> =
    StatementCards.find(cards, BankCodes.of(item.bankKey), listOfNotNull(item.cardEnding))

  private fun title(label: String, opened: OpenedCard, cards: List<StatementCard>): String =
    StatementCards.find(cards, opened.bank, listOfNotNull(opened.ending)).firstOrNull()?.title
      ?: listOfNotNull(opened.bank.uppercase().takeIf { BankCodes.of(label) != opened.bank || opened.ending == null }, opened.ending?.let { "••$it" })
        .joinToString(" ")
}

/** Saves [password] for the card of [row], in place of its old one unless that opens other cards too. */
fun StatementPasswordStore.saveFor(row: CardPasswordRow, password: String): Boolean {
  val saved = save(label = row.card.title, password = password, cardId = row.card.cardId)
  if (saved && row.entryId != null && row.alsoOpens.isEmpty()) remove(row.entryId)
  return saved
}
