package io.github.raghavsatyadev.cashbackpicker.data

import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import io.github.raghavsatyadev.cashbackpicker.track.TxnParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

internal val appJson = Json {
  ignoreUnknownKeys = true
  encodeDefaults = false
  explicitNulls = false
}

/** A JSON value kept in [Settings] and mirrored in a StateFlow. */
internal class JsonSlot<T>(
  private val settings: Settings,
  private val key: String,
  private val serializer: KSerializer<T>,
  default: T,
) {
  private val state =
    MutableStateFlow(
      settings.getStringOrNull(key)?.let { runCatching { appJson.decodeFromString(serializer, it) }.getOrNull() }
        ?: default
    )
  val flow: StateFlow<T> = state.asStateFlow()

  fun update(transform: (T) -> T) {
    state.update { old ->
      transform(old).also { settings.putString(key, appJson.encodeToString(serializer, it)) }
    }
  }
}

class WalletStore(settings: Settings) {
  private val slot = JsonSlot(settings, "wallet.v1", Wallet.serializer(), Wallet())
  val wallet: StateFlow<Wallet> = slot.flow

  /** Restore: swaps the whole wallet. */
  fun replaceAll(wallet: Wallet) = slot.update { wallet }

  fun toggleCard(cardId: String) = slot.update { w ->
    if (w.ownsCard(cardId)) w.copy(cards = w.cards.filterNot { it.cardId == cardId })
    else w.copy(cards = w.cards + OwnedCard(cardId))
  }

  /**
   * Swaps an owned card for another version of it (Plus to Infinity, Neon on or off). It is the
   * same physical card, so dates, last four digits and this year's spend carry over.
   */
  fun selectVariant(fromId: String, toId: String) = slot.update { w ->
    if (fromId == toId || !w.ownsCard(fromId)) return@update w
    w.copy(
      cards =
        w.cards
          .filterNot { it.cardId == toId }
          .map { if (it.cardId == fromId) it.copy(cardId = toId, formerIds = (it.formerIds + fromId - toId).distinct()) else it }
    )
  }

  /**
   * Wallets from before groups may hold two versions of one card. Keeps the later version in
   * catalogue order (the higher tier, or the add-on) and folds the others into its history.
   */
  fun keepOneVariant(catalog: Catalog) = slot.update { w ->
    val drop = mutableSetOf<String>()
    val former = mutableMapOf<String, List<String>>()
    catalog.groups.forEach { g ->
      val owned = catalog.cards.filter { it.group == g.id && w.ownsCard(it.id) }.map { it.id }
      if (owned.size > 1) {
        drop += owned.dropLast(1)
        former[owned.last()] = owned.dropLast(1)
      }
    }
    if (drop.isEmpty()) w
    else
      w.copy(
        cards =
          w.cards
            .filterNot { it.cardId in drop }
            .map { c -> former[c.cardId]?.let { c.copy(formerIds = (c.formerIds + it).distinct()) } ?: c }
      )
  }

  /** Adds or replaces a user-built card; a new one is also ticked as owned. */
  fun saveCustomCard(card: CardProduct) = slot.update { w ->
    val custom = card.copy(custom = true)
    val list =
      if (w.customCards.any { it.id == custom.id }) w.customCards.map { if (it.id == custom.id) custom else it }
      else w.customCards + custom
    w.copy(customCards = list, cards = if (w.ownsCard(custom.id)) w.cards else w.cards + OwnedCard(custom.id))
  }

  /** Removes a user-built card and its wallet entry. Logged payments keep their history. */
  fun deleteCustomCard(cardId: String) = slot.update { w ->
    w.copy(customCards = w.customCards.filterNot { it.id == cardId }, cards = w.cards.filterNot { it.cardId == cardId })
  }

  fun setCardRate(cardId: String, rate: Double?) = slot.update { w ->
    w.copy(cards = w.cards.map { if (it.cardId == cardId) it.copy(userRatePercent = rate) else it })
  }

  /** Moves the card year; a spent-elsewhere figure follows it into the new year. */
  fun setCardYearStart(cardId: String, month: Int?, nowMs: Long) = slot.update { w ->
    w.copy(
      cards =
        w.cards.map {
          if (it.cardId != cardId) it
          else
            it.copy(
              yearStartMonth = month,
              spentElsewhereYear = it.spentElsewhere?.let { Milestones.cardYearStart(nowMs, month) },
            )
        }
    )
  }

  /** What the user spent on the card this card year outside the app. */
  fun setSpentElsewhere(cardId: String, amount: Double?, nowMs: Long) = slot.update { w ->
    w.copy(
      cards =
        w.cards.map {
          if (it.cardId != cardId) it
          else
            it.copy(
              spentElsewhere = amount,
              spentElsewhereYear = amount?.let { _ -> Milestones.cardYearStart(nowMs, it.yearStartMonth) },
            )
        }
    )
  }

  fun setStatementDay(cardId: String, day: Int?) = slot.update { w ->
    w.copy(cards = w.cards.map { if (it.cardId == cardId) it.copy(statementDay = day?.coerceIn(1, 28)) else it })
  }

  fun setDueDay(cardId: String, day: Int?) = slot.update { w ->
    w.copy(cards = w.cards.map { if (it.cardId == cardId) it.copy(dueDay = day?.coerceIn(1, 28)) else it })
  }

  /** The card's credit limit in rupees; null or zero clears it, so limit-based caps stop applying. */
  fun setCreditLimit(cardId: String, limit: Double?) = slot.update { w ->
    w.copy(cards = w.cards.map { if (it.cardId == cardId) it.copy(creditLimit = limit?.takeIf { l -> l > 0.0 }) else it })
  }

  /** Marks the card lifetime free (no annual fee) or not. */
  fun setLifetimeFree(cardId: String, free: Boolean) = slot.update { w ->
    w.copy(cards = w.cards.map { if (it.cardId == cardId) it.copy(lifetimeFree = free) else it })
  }

  /** The user's own rupee value per reward point; null goes back to the catalogue's. */
  fun setPointValue(cardId: String, value: Double?) = slot.update { w ->
    w.copy(cards = w.cards.map { if (it.cardId == cardId) it.copy(pointValueOverride = value?.takeIf { v -> v > 0.0 }) else it })
  }

  /**
   * The card's last four digits and the alert's bank, learnt from a confirmed alert. Another card
   * holding the same four digits loses them unless it was learnt from a different bank.
   */
  fun setLast4(cardId: String, last4: String?, bank: String? = null) = slot.update { w ->
    w.copy(
      cards =
        w.cards.map {
          when {
            it.cardId == cardId -> it.copy(last4 = last4, alertBank = bank ?: it.alertBank.takeIf { _ -> it.last4 == last4 })
            last4 != null && it.last4 == last4 && (bank == null || it.alertBank == null || it.alertBank == bank) ->
              it.copy(last4 = null, alertBank = null)
            else -> it
          }
        }
    )
  }

  /** Adds apps not owned yet, keeping order; used to preselect installed apps at setup. */
  fun addApps(appIds: Collection<String>) = slot.update { w ->
    val new = appIds.filterNot { w.ownsApp(it) }.map { OwnedApp(it) }
    if (new.isEmpty()) w else w.copy(apps = w.apps + new)
  }

  fun toggleApp(appId: String) = slot.update { w ->
    if (w.ownsApp(appId)) w.copy(apps = w.apps.filterNot { it.appId == appId })
    else w.copy(apps = w.apps + OwnedApp(appId))
  }

  fun setAppBankRate(appId: String, rate: Double?, peopleToo: Boolean) = slot.update { w ->
    w.copy(
      apps = w.apps.map { if (it.appId == appId) it.copy(bankRatePercent = rate, peopleToo = peopleToo) else it }
    )
  }

  fun setPayeeOverride(vpa: String, kind: PayeeKind?) = slot.update { w ->
    val key = vpa.lowercase()
    w.copy(payeeOverrides = if (kind == null) w.payeeOverrides - key else w.payeeOverrides + (key to kind))
  }

  /** Remembers (or with null forgets) the category of a payee; blank VPAs are ignored. */
  fun setCategoryOverride(vpa: String, category: Category?) = slot.update { w ->
    val key = vpa.trim().lowercase()
    if (key.isEmpty()) return@update w
    w.copy(categoryOverrides = if (category == null) w.categoryOverrides - key else w.categoryOverrides + (key to category))
  }
}

class PaymentLog(settings: Settings) {
  private val slot =
    JsonSlot(settings, "payments.v1", ListSerializer(LoggedPayment.serializer()), emptyList())
  val payments: StateFlow<List<LoggedPayment>> = slot.flow

  init {
    scrubInvalidPayees()
  }

  /** Clears helpline/phone-number payees persisted by older parser versions. */
  private fun scrubInvalidPayees() {
    val current = slot.flow.value
    if (current.none { it.payeeName != null && !TxnParser.isValidMerchant(it.payeeName) }) return
    slot.update { list ->
      list.map { p ->
        if (p.payeeName != null && !TxnParser.isValidMerchant(p.payeeName)) p.copy(payeeName = null) else p
      }
    }
  }

  fun add(payment: LoggedPayment) = slot.update { (listOf(payment) + it).take(MAX_KEPT) }

  /** Adds payments read from alerts, skipping any whose dedupe key is already logged. */
  fun addAll(new: List<LoggedPayment>): Int {
    var added = 0
    slot.update { old ->
      val keys = old.mapNotNullTo(HashSet()) { it.dedupeKey }
      val fresh = new.filter { p -> p.dedupeKey == null || keys.add(p.dedupeKey) }
      added = fresh.size
      (fresh + old).sortedByDescending { it.atEpochMs }.take(MAX_KEPT)
    }
    return added
  }

  fun update(id: String, transform: (LoggedPayment) -> LoggedPayment) = slot.update { list ->
    list.map { if (it.id == id) transform(it) else it }
  }

  /** Replaces the entry with matching [LoggedPayment.id], preserving sort order. */
  fun update(payment: LoggedPayment) = slot.update { list ->
    list.map { if (it.id == payment.id) payment else it }
  }

  /** Applies [updates] keyed by payment id in one atomic write. Returns how many rows changed. */
  fun updateAll(updates: Map<String, (LoggedPayment) -> LoggedPayment>): Int {
    if (updates.isEmpty()) return 0
    var changed = 0
    slot.update { list ->
      list.map { p ->
        val fn = updates[p.id] ?: return@map p
        val next = fn(p)
        if (next != p) changed++
        next
      }
    }
    return changed
  }

  fun remove(id: String) = slot.update { list -> list.filterNot { it.id == id } }

  /** Puts back a payment the user just deleted, in date order. */
  fun restore(payment: LoggedPayment) = slot.update { list ->
    if (list.any { it.id == payment.id }) list else (list + payment).sortedByDescending { it.atEpochMs }.take(MAX_KEPT)
  }

  // Newest first, like add(): a hand-made or reordered file must not show old payments as recent.
  fun replaceAll(list: List<LoggedPayment>) = slot.update { list.sortedByDescending { it.atEpochMs }.take(MAX_KEPT) }

  private companion object {
    /** About two years of daily payments; an SMS backfill can add a cycle at once. */
    const val MAX_KEPT = 3000
  }
}

object IndiaTime {
  private const val IST_OFFSET_MS = (5 * 60 + 30) * 60 * 1000L

  /** `yyyy-MM` for the given instant in India time (UTC+5:30, no daylight saving). */
  fun monthKey(epochMs: Long): String {
    val days = (epochMs + IST_OFFSET_MS).floorDiv(86_400_000L)
    val (y, m) = civilFromDays(days)
    return "$y-${m.toString().padStart(2, '0')}"
  }

  /** `yyyy-MM-dd` for the given instant in India time. */
  fun dayKey(epochMs: Long): String {
    val days = (epochMs + IST_OFFSET_MS).floorDiv(86_400_000L)
    val (y, m, day) = civilFromDays(days)
    return "$y-${m.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}"
  }

  /** `dd-MM-yyyy` for the given instant in India time: the day shown on every payment. */
  fun dayLabel(epochMs: Long): String {
    val (y, m, d) = date(epochMs)
    return "${d.toString().padStart(2, '0')}-${m.toString().padStart(2, '0')}-$y"
  }

  /** `Dec 2026` for a `yyyy-MM` key. Falls back to the key itself if it is malformed. */
  fun monthLabel(key: String): String {
    val parts = key.split('-')
    val month = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..12 } ?: return key
    return "${MONTH_NAMES[month - 1]} ${parts[0]}"
  }

  private val MONTH_NAMES = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

  /** Year, month (1-12) and day for the given instant in India time. */
  fun date(epochMs: Long): Triple<Int, Int, Int> {
    val (y, m, d) = civilFromDays((epochMs + IST_OFFSET_MS).floorDiv(86_400_000L))
    return Triple(y.toInt(), m, d)
  }

  /** Epoch ms of 00:00 India time on the given day. Day and month overflow roll forward (31 Feb is 3 Mar). */
  fun startOfDay(year: Int, month: Int, day: Int): Long {
    val y0 = year + (month - 1).floorDiv(12)
    val m0 = (month - 1).mod(12) + 1
    return (daysFromCivil(y0, m0, 1) + day - 1) * 86_400_000L - IST_OFFSET_MS
  }

  /** Howard Hinnant's civil-to-days algorithm. */
  private fun daysFromCivil(year: Int, month: Int, day: Int): Long {
    val y = (if (month <= 2) year - 1 else year).toLong()
    val era = y.floorDiv(400L)
    val yoe = y - era * 400
    val mp = (month + 9) % 12
    val doy = (153 * mp + 2) / 5 + day - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era * 146_097 + doe - 719_468
  }

  /** Howard Hinnant's days-to-civil algorithm. */
  private fun civilFromDays(daysSinceEpoch: Long): Triple<Long, Int, Int> {
    val z = daysSinceEpoch + 719_468
    val era = z.floorDiv(146_097L)
    val doe = z - era * 146_097
    val yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val m = (if (mp < 10) mp + 3 else mp - 9).toInt()
    val y = yoe + era * 400 + if (m <= 2) 1 else 0
    val d = (doy - (153 * mp + 2) / 5 + 1).toInt()
    return Triple(y, m, d)
  }
}
