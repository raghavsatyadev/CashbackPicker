package io.github.raghavsatyadev.cashbackpicker.track

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.PointValues
import kotlinx.serialization.Serializable

/** A credit card in the wallet, as its statements name it. */
@Immutable
data class StatementCard(
  val cardId: String,
  val name: String,
  val bank: String,
  /** [BankCodes] of the issuer and of the app that runs the card, as either may send the statement. */
  val bankCodes: Set<String>,
  val last4s: List<String> = emptyList(),
  val formerIds: List<String> = emptyList(),
  val statementDay: Int? = null,
  val pointValueRupees: Double? = null,
) {
  /** "HDFC Bank ••5914" */
  val title: String get() = if (last4s.isEmpty()) bank else "$bank ••${last4s.joinToString(" / ")}"
}

/** A card whose statement a saved password opened. [ending] is shorter than four digits when that is all the bank shows. */
@Immutable
@Serializable
data class OpenedCard(val bank: String, val ending: String? = null)

/** The wallet's credit cards, to tell which one a statement belongs to. */
class StatementCards(private val wallet: WalletStore, private val catalogs: CatalogRepository) {
  fun current(): List<StatementCard> = catalogs.currentCatalog()?.let { of(wallet.wallet.value, it) }.orEmpty()

  /** The same, but reads the catalogue first: a background scan can start before anything else has. */
  suspend fun loaded(): List<StatementCard> = of(wallet.wallet.value, catalogs.catalog())

  /** Fills in the statement and due day of the card that this statement [text] of [bankCode] is for. */
  suspend fun fillDays(bankCode: String, endings: Collection<String>, text: String) {
    val dates = CardStatementDates.find(text) ?: return
    val card = find(loaded(), bankCode, endings).singleOrNull() ?: return
    wallet.fillStatementDays(card.cardId, dates.statementAt, dates.dueAt)
  }

  companion object {
    fun of(wallet: Wallet, catalog: Catalog): List<StatementCard> =
      wallet.cards.mapNotNull { owned ->
        catalog.card(owned.cardId)?.takeIf { it.kind == CardKind.CREDIT }?.let { of(owned, it) }
      }

    fun of(owned: OwnedCard, card: CardProduct) =
      StatementCard(
        cardId = owned.cardId,
        name = owned.nickname?.takeIf { it.isNotBlank() } ?: card.name,
        bank = card.issuer.trim(),
        bankCodes = BankCodes.all(card.issuer) + card.provider?.let(BankCodes::all).orEmpty(),
        last4s = owned.allLast4s,
        formerIds = owned.formerIds,
        statementDay = owned.statementDay,
        pointValueRupees = PointValues.effective(card, owned),
      )

    /** The cards of [bankCode] with one of [endings]. Without a match, the bank's only card that could still be it. */
    fun find(cards: List<StatementCard>, bankCode: String, endings: Collection<String>): List<StatementCard> {
      val same = cards.filter { bankCode in it.bankCodes }
      if (endings.isEmpty()) return listOfNotNull(same.singleOrNull())
      return same.filter { c -> endings.any { e -> c.last4s.any { it.endsWith(e) } } }
        .ifEmpty { listOfNotNull(same.filter { it.last4s.isEmpty() }.singleOrNull()) }
    }
  }
}

/** One short code per bank, whether it is written as in the catalogue, as a mail sender or as a mail domain. */
object BankCodes {
  private val known =
    listOf(
      "hdfc" to "hdfc", "icici" to "icici", "axis" to "axis", "idfc" to "idfc", "kotak" to "kotak",
      "yes" to "^yes|yesbank", "indusind" to "indusind", "sbi" to "sbi|statebankofindia",
      "bob" to "^bob|baroda", "hsbc" to "hsbc", "amex" to "amex|aexp|americanexpress", "rbl" to "rbl",
      "federal" to "federal", "au" to "^au$|^aubank|^ausmall", "sc" to "standardchartered|^sc$", "csb" to "csb",
    )
      .map { (code, pattern) -> code to Regex(pattern) }

  private val notLetters = Regex("[^a-z0-9]")
  private val fillers = Regex("bank|cards?")

  /** Every bank in [name]; some cards are issued by either of two. */
  fun all(name: String): Set<String> {
    val letters = name.lowercase().replace(notLetters, "")
    return known.filter { it.second.containsMatchIn(letters) }.map { it.first }.toSet()
      .ifEmpty { setOf(letters.replace(fillers, "").ifEmpty { letters }) }
  }

  fun of(name: String): String = all(name).first()
}
