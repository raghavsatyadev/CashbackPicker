package io.github.raghavsatyadev.cashbackpicker.data

import io.github.raghavsatyadev.appkit.crypto.SecretStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.koin.core.scope.Scope

/** What is printed on a card, digits only. [expiry] is MMYY; it and [cvv] may be blank. */
@Serializable
data class CardSecrets(val number: String = "", val expiry: String = "", val cvv: String = "") {
  /** Never the values: this must not reach a log or a crash report. */
  override fun toString() = "CardSecrets"

  val numberOk: Boolean
    get() = number.length in NUMBER_DIGITS && luhn(number)

  val expiryOk: Boolean
    get() = expiry.isEmpty() || (expiry.length == 4 && expiry.take(2).toInt() in 1..12)

  val cvvOk: Boolean
    get() = cvv.isEmpty() || cvv.length in 3..4

  companion object {
    val NUMBER_DIGITS = 12..19

    /** The check digit every card number ends with; catches a mistyped digit. */
    private fun luhn(digits: String): Boolean =
      digits.reversed().withIndex().sumOf { (i, c) ->
        val d = c.digitToInt()
        if (i % 2 == 0) d else if (d > 4) d * 2 - 9 else d * 2
      } % 10 == 0
  }
}

/** The platform's encrypted store for [CardVault], apart from every other store. */
expect fun Scope.createCardSecretStore(): SecretStore

/**
 * Full card details, one encrypted entry per card. Kept out of [Wallet] on purpose: the wallet is
 * written to backups and the settings file, and these must never be.
 *
 * A card is looked up by every id it has had, as choosing another version of it changes its id.
 */
class CardVault(private val store: SecretStore, wallet: StateFlow<Wallet>) {
  init {
    var before = wallet.value.allIds()
    // Only a card seen in the wallet and then gone is wiped, so a wallet that fails to load wipes nothing.
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      wallet.collect { w ->
        val now = w.allIds()
        (before - now).forEach { runCatching { store.remove(entry(it)) } }
        before = now
      }
    }
  }

  fun read(ids: List<String>): CardSecrets? =
    ids.firstNotNullOfOrNull { id ->
      store.get(entry(id))?.let { runCatching { appJson.decodeFromString(CardSecrets.serializer(), it) }.getOrNull() }
    }

  /** Saves under the first of [ids], the card's current one. False when the phone couldn't. */
  fun write(ids: List<String>, secrets: CardSecrets): Boolean =
    runCatching {
        store.put(entry(ids.first()), appJson.encodeToString(CardSecrets.serializer(), secrets))
        ids.drop(1).forEach { store.remove(entry(it)) }
      }
      .isSuccess

  fun forget(ids: List<String>) = ids.forEach { store.remove(entry(it)) }

  private fun Wallet.allIds(): Set<String> = cards.flatMapTo(HashSet()) { it.allIds }

  /** The store takes only lowercase letters, digits and dashes. */
  private fun entry(cardId: String) = "card-" + cardId.encodeToByteArray().toHexString()
}

/** The card's id now, then the ones it had before. */
val OwnedCard.allIds: List<String>
  get() = (listOf(cardId) + formerIds).distinct()
