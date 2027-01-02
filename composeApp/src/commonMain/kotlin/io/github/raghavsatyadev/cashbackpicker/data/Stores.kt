package io.github.raghavsatyadev.cashbackpicker.data

import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.appkit.crypto.SecretStore
import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsManager
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import org.koin.core.scope.Scope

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
      settings.getStringOrNull(key)?.let { raw ->
        runCatching { appJson.decodeFromString(serializer, raw) }.getOrElse {
          val corruptKey = "$key.corrupt"
          if (settings.getStringOrNull(corruptKey) == null) {
            settings.putString(corruptKey, raw)
          }
          null
        }
      } ?: default
    )
  val flow: StateFlow<T> = state.asStateFlow()

  fun update(transform: (T) -> T) {
    state.update { old ->
      transform(old).also { settings.putString(key, appJson.encodeToString(serializer, it)) }
    }
  }
}

/** Encrypted platform store for [WalletStore] (card list, last-4 digits, limits, dates). */
expect fun Scope.createWalletSecretStore(): SecretStore

/**
 * A JSON value encrypted at rest in [SecretStore], migrating any legacy plaintext value from
 * [Settings] on first read and erasing the plaintext key once migrated. Falls back to [Settings]
 * when [secretStore] is null (unit tests).
 */
internal class EncryptedJsonSlot<T>(
  private val settings: Settings,
  private val secretStore: SecretStore?,
  private val legacyKey: String,
  private val secretKey: String,
  private val serializer: KSerializer<T>,
  default: T,
) {
  private var decryptFailed = false
  private val state = MutableStateFlow(loadInitial(default))
  val flow: StateFlow<T> = state.asStateFlow()

  private fun loadInitial(default: T): T {
    val store = secretStore
    if (store == null) {
      return settings.getStringOrNull(legacyKey)?.let { raw ->
        runCatching { appJson.decodeFromString(serializer, raw) }.getOrNull()
      } ?: default
    }
    val encryptedResult = runCatching { store.get(secretKey) }
    if (encryptedResult.isFailure) {
      decryptFailed = true
      DiagnosticsManager.recordNonFatal(
        "EncryptedJsonSlot",
        "Keystore read failed for $secretKey; blocking automatic overwrites",
        encryptedResult.exceptionOrNull(),
      )
      return default
    }
    val encrypted = encryptedResult.getOrNull()
    if (encrypted != null) {
      return runCatching { appJson.decodeFromString(serializer, encrypted) }
        .getOrElse { e ->
          val corruptKey = "$secretKey.corrupt"
          runCatching {
            if (store.get(corruptKey) == null) store.put(corruptKey, encrypted)
          }
          DiagnosticsManager.recordNonFatal(
            "EncryptedJsonSlot",
            "Corrupt JSON in $secretKey; backed up to $corruptKey",
            e,
          )
          default
        }
    }
    val legacy = settings.getStringOrNull(legacyKey) ?: return default
    val decoded = runCatching { appJson.decodeFromString(serializer, legacy) }.getOrNull() ?: return default
    if (runCatching { store.put(secretKey, appJson.encodeToString(serializer, decoded)) }.isSuccess) {
      settings.remove(legacyKey)
      settings.remove("$legacyKey.corrupt")
    }
    return decoded
  }

  fun update(forceOverwrite: Boolean = false, transform: (T) -> T) {
    state.update { old ->
      val next = transform(old)
      if (next == old && !forceOverwrite) return@update old
      val encoded = appJson.encodeToString(serializer, next)
      val store = secretStore
      if (store != null) {
        if (!decryptFailed || forceOverwrite) {
          runCatching { store.put(secretKey, encoded) }
            .onSuccess { if (forceOverwrite) decryptFailed = false }
            .onFailure { e ->
              DiagnosticsManager.recordNonFatal(
                "EncryptedJsonSlot",
                "Keystore write failed for $secretKey",
                e,
              )
            }
        }
      } else {
        settings.putString(legacyKey, encoded)
      }
      next
    }
  }
}

class WalletStore(settings: Settings, secretStore: SecretStore? = null) {
  private val slot =
    EncryptedJsonSlot(
      settings = settings,
      secretStore = secretStore,
      legacyKey = "wallet.v1",
      secretKey = "wallet-v1",
      serializer = Wallet.serializer(),
      default = Wallet(),
    )
  val wallet: StateFlow<Wallet> = slot.flow

  /** Restore: swaps the whole wallet. */
  fun replaceAll(wallet: Wallet) = slot.update(forceOverwrite = true) { wallet }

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

  /** Moves the card/membership year start date; a spent-elsewhere figure follows it into the new year. */
  fun setCardYearStart(cardId: String, month: Int?, day: Int? = null, nowMs: Long) = slot.update { w ->
    val cleanMonth = month?.coerceIn(1, 12)
    val cleanDay = day?.coerceIn(1, 31)
    w.copy(
      cards =
        w.cards.map {
          if (it.cardId != cardId) it
          else
            it.copy(
              yearStartMonth = cleanMonth,
              yearStartDay = cleanDay,
              spentElsewhereYear = it.spentElsewhere?.let { Milestones.cardYearStart(nowMs, cleanMonth, cleanDay) },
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
              spentElsewhereYear = amount?.let { _ -> Milestones.cardYearStart(nowMs, it.yearStartMonth, it.yearStartDay) },
            )
        }
    )
  }

  fun setStatementDay(cardId: String, day: Int?) = slot.update { w ->
    w.copy(cards = w.cards.map { if (it.cardId == cardId) it.copy(statementDay = day?.coerceIn(1, 28), statementDayFrom = null) else it })
  }

  fun setDueDay(cardId: String, day: Int?) = slot.update { w ->
    w.copy(cards = w.cards.map { if (it.cardId == cardId) it.copy(dueDay = day?.coerceIn(1, 28), dueDayFrom = null) else it })
  }

  /**
   * Fills in the days of the month from a statement made at [statementAt]. Days the user typed stay; those of an older
   * statement are replaced, as a due date moves with the length of the month.
   */
  fun fillStatementDays(cardId: String, statementAt: Long, dueAt: Long?) {
    fun day(at: Long) = IndiaTime.date(at).third.coerceIn(1, 28)
    fun isOpen(value: Int?, from: Long?) = value == null || (from != null && statementAt > from)
    fun filled(c: OwnedCard): OwnedCard {
      val made = if (isOpen(c.statementDay, c.statementDayFrom)) c.copy(statementDay = day(statementAt), statementDayFrom = statementAt) else c
      return if (dueAt != null && isOpen(c.dueDay, c.dueDayFrom)) made.copy(dueDay = day(dueAt), dueDayFrom = statementAt) else made
    }
    if (wallet.value.cards.none { it.cardId == cardId && filled(it) != it }) return
    slot.update { w -> w.copy(cards = w.cards.map { if (it.cardId == cardId) filled(it) else it }) }
  }

  /** The networks the user holds on a card that offers a choice. */
  fun setNetworks(cardId: String, networks: List<String>) = slot.update { w ->
    w.copy(cards = w.cards.map { if (it.cardId == cardId) it.copy(selectedNetworks = networks) else it })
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
   * The card's last four digits and the alert's bank, learnt from a confirmed alert. Multi-variant
   * cards ([maxCount] > 1, such as ICICI Sapphiro Mastercard + Amex) keep up to [maxCount] distinct
   * last-four sets. Another card holding the same four digits loses them unless it was learnt from
   * a different bank.
   */
  fun setLast4(cardId: String, last4: String?, bank: String? = null, maxCount: Int = 1) = slot.update { w ->
    val cap = maxCount.coerceAtLeast(1)
    w.copy(
      cards =
        w.cards.map {
          when {
            it.cardId == cardId -> {
              if (last4 == null) {
                it.copy(last4 = null, extraLast4s = emptyList(), alertBank = null)
              } else {
                val updated =
                  when {
                    it.hasLast4(last4) -> it.allLast4s
                    cap > 1 -> (it.allLast4s + last4).takeLast(cap)
                    else -> listOf(last4)
                  }
                val keepBank = bank ?: it.alertBank.takeIf { _ -> it.hasLast4(last4) || updated.size > 1 }
                it.copy(
                  last4 = updated.firstOrNull(),
                  extraLast4s = updated.drop(1),
                  alertBank = keepBank,
                )
              }
            }
            last4 != null && it.hasLast4(last4) && (bank == null || it.alertBank == null || it.alertBank == bank) ->
              it.withoutLast4(last4)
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

  /** Remembers (or with null forgets) who a payee is. [noCredit]: a shop that refuses credit cards on UPI. */
  fun setPayeeOverride(vpa: String, kind: PayeeKind?, noCredit: Boolean = false) = slot.update { w ->
    val key = vpa.lowercase()
    w.copy(
      payeeOverrides = if (kind == null) w.payeeOverrides - key else w.payeeOverrides + (key to kind),
      noCreditPayees = if (noCredit) w.noCreditPayees + key else w.noCreditPayees - key,
    )
  }

  /** Remembers (or with null forgets) the category of a payee; blank VPAs are ignored. */
  fun setCategoryOverride(vpa: String, category: Category?) = slot.update { w ->
    val key = vpa.trim().lowercase()
    if (key.isEmpty()) return@update w
    w.copy(categoryOverrides = if (category == null) w.categoryOverrides - key else w.categoryOverrides + (key to category))
  }

  /** Remembers (or with null forgets) the spend context id of a multi-MCC payee; blank VPAs are ignored. */
  fun setContextOverride(vpa: String, contextId: String?) = slot.update { w ->
    val key = vpa.trim().lowercase()
    if (key.isEmpty()) return@update w
    w.copy(contextOverrides = if (contextId == null) w.contextOverrides - key else w.contextOverrides + (key to contextId))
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

  /** Number of calendar days in [month] (1-12) of [year]. */
  fun daysInMonth(year: Int, month: Int): Int =
    when (month) {
      1, 3, 5, 7, 8, 10, 12 -> 31
      4, 6, 9, 11 -> 30
      2 -> if ((year % 4 == 0 && year % 100 != 0) || year % 400 == 0) 29 else 28
      else -> 30
    }

  /** Calendar date `(year, month, day)` from UTC midnight epoch ms (as used by Material DatePicker). */
  fun utcDate(utcMs: Long): Triple<Int, Int, Int> {
    val (y, m, d) = civilFromDays(utcMs.floorDiv(86_400_000L))
    return Triple(y.toInt(), m, d)
  }

  /** UTC midnight epoch ms for `(year, month, day)` (as expected by Material DatePicker). */
  fun utcStartOfDay(year: Int, month: Int, day: Int): Long =
    daysFromCivil(year, month, day) * 86_400_000L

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
