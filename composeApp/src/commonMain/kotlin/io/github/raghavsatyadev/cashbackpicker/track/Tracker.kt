package io.github.raghavsatyadev.cashbackpicker.track

import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.JsonSlot
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.data.TrackingPrefs
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import kotlin.random.Random
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer

/**
 * Alerts waiting for "Is this yours?", newest first. Each keeps its alert text only until it is
 * logged or dismissed (see [PendingTxn.text]).
 */
class PendingStore(settings: Settings) {
  private val slot = JsonSlot(settings, "pending.v1", ListSerializer(PendingTxn.serializer()), emptyList())
  val pending: StateFlow<List<PendingTxn>> = slot.flow

  fun add(t: PendingTxn) = slot.update { (listOf(t) + it).sortedByDescending { p -> p.atEpochMs }.take(MAX_KEPT) }

  fun remove(id: String) = slot.update { list -> list.filterNot { it.id == id } }

  fun removeFrom(source: PaymentSource) = slot.update { list -> list.filterNot { it.source == source } }

  /** Restore: swaps the whole review queue. */
  fun replaceAll(list: List<PendingTxn>) = slot.update { list.sortedByDescending { it.atEpochMs }.take(MAX_KEPT) }

  private companion object {
    const val MAX_KEPT = 200
  }
}

/** What one ingest did, for logs and tests. */
enum class IngestResult {
  LOGGED,
  REVIEW,
  DUPLICATE,
  IGNORED,
  SOURCE_OFF,
  NOT_A_PAYMENT,
}

/**
 * Takes alerts from SMS, notifications and mail, parses them on the device, and logs or queues
 * them. Nothing here touches the network.
 */
class Tracker(
  private val settings: SettingsStore,
  private val walletStore: WalletStore,
  private val paymentLog: PaymentLog,
  private val pendingStore: PendingStore,
  private val catalogs: CatalogRepository,
  private val templates: AlertTemplates = AlertTemplates.Default,
) {
  private val mutex = Mutex()

  /** [force] skips the source switch; the debug and backfill paths use it after their own checks. */
  suspend fun ingest(alert: RawAlert, force: Boolean = false): IngestResult =
    mutex.withLock {
      if (!force && !settings.settings.value.tracking.allows(alert.source)) return@withLock IngestResult.SOURCE_OFF
      val catalog = catalogs.catalog()
      // A catalogue update can ship new sender IDs; the built-in list is the fallback.
      val templates = catalog.alertTemplates ?: templates
      val parsed = TxnParser.parse(alert, templates) ?: return@withLock IngestResult.NOT_A_PAYMENT
      val decided =
        Tracking.decide(
          parsed,
          walletStore.wallet.value,
          catalog,
          paymentLog.payments.value,
          pendingStore.pending.value,
          templates,
        )
      // A mail auto-logs only when its sender authenticates AND its From domain is a known bank mail
      // domain; anything else may still name a card, but a person confirms it instead.
      val trusted =
        alert.senderVerified && (alert.source != PaymentSource.EMAIL || templates.mailRuleFor(alert.sender) != null)
      val decision = if (!trusted && decided is Decision.Log) Decision.Review(decided.cardId) else decided
      when (decision) {
        is Decision.Log -> {
          log(Tracking.toPayment(parsed, decision.cardId, newId(parsed.atEpochMs)))
          IngestResult.LOGGED
        }
        is Decision.Review -> {
          pendingStore.add(Tracking.toPending(parsed, decision.suggestedCardId, newId(parsed.atEpochMs), alert.sender, alert.text))
          IngestResult.REVIEW
        }
        Decision.Duplicate -> IngestResult.DUPLICATE
        Decision.Ignore -> IngestResult.IGNORED
      }
    }

  /**
   * Logs a pending alert on [cardId] and remembers its bank + last four, then logs every other
   * waiting alert with the same bank + last four on that card too. Returns how many were logged.
   */
  suspend fun confirm(id: String, cardId: String): Int =
    mutex.withLock {
      val t = pendingStore.pending.value.firstOrNull { it.id == id } ?: return@withLock 0
      log(Tracking.confirm(t, cardId))
      t.last4?.let { walletStore.setLast4(cardId, it, t.bank) }
      pendingStore.remove(id)
      1 + approveLearned()
    }

  /**
   * Logs waiting alerts whose bank + last four the user matched before (an older alert, a backup
   * restore or a backfill can leave some behind). Returns how many were logged.
   */
  suspend fun autoApproveKnown(): Int = mutex.withLock { approveLearned() }

  private suspend fun approveLearned(): Int {
    val catalog = catalogs.catalog()
    val templates = catalog.alertTemplates ?: templates
    val wallet = walletStore.wallet.value
    var n = 0
    for (t in pendingStore.pending.value) {
      // Mail only from a known bank mail domain; its sender check isn't kept on the pending row.
      if (t.source == PaymentSource.EMAIL && (t.sender?.let(templates::mailRuleFor) == null)) continue
      val card = Tracking.learnedCard(t.last4, t.bank, wallet) ?: continue
      log(Tracking.confirm(t, card.cardId))
      pendingStore.remove(t.id)
      n++
    }
    return n
  }

  /** A "Paid elsewhere" entry from the quick-add sheet. */
  suspend fun addManual(cardId: String, amount: Double, note: String?, atEpochMs: Long) =
    mutex.withLock {
      log(
        LoggedPayment(
          id = newId(atEpochMs),
          atEpochMs = atEpochMs,
          month = IndiaTime.monthKey(atEpochMs),
          payeeName = note?.trim()?.takeIf { it.isNotEmpty() },
          amount = amount,
          cardId = cardId,
          source = PaymentSource.MANUAL,
        )
      )
    }

  /** Adds [p] with its estimated reward, so it counts against caps like an in-app payment. */
  private suspend fun log(p: LoggedPayment) {
    paymentLog.addAll(listOf(Estimate.onCard(p, walletStore.wallet.value, catalogs.catalog(), paymentLog.payments.value)))
  }

  fun dismiss(id: String) = pendingStore.remove(id)

  /** Drops every queued alert from [source] (used when its source is switched off). */
  suspend fun forgetPending(source: PaymentSource) = mutex.withLock { pendingStore.removeFrom(source) }

  private fun newId(at: Long) = "$at-${Random.nextInt(1_000_000)}"
}

fun TrackingPrefs.allows(source: PaymentSource): Boolean =
  when (source) {
    PaymentSource.SMS -> sms
    PaymentSource.NOTIFICATION -> notifications
    PaymentSource.EMAIL -> gmail
    PaymentSource.IN_APP,
    PaymentSource.MANUAL -> true
  }
