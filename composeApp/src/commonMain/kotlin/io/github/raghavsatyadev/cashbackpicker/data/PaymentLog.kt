package io.github.raghavsatyadev.cashbackpicker.data

import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsManager
import io.github.raghavsatyadev.cashbackpicker.data.db.AlertEvidenceEntity
import io.github.raghavsatyadev.cashbackpicker.data.db.PaymentDao
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanCheckpointEntity
import io.github.raghavsatyadev.cashbackpicker.data.db.toDomain
import io.github.raghavsatyadev.cashbackpicker.data.db.toEntity
import io.github.raghavsatyadev.cashbackpicker.track.CardStatementRows
import io.github.raghavsatyadev.cashbackpicker.track.StatementReconciler
import io.github.raghavsatyadev.cashbackpicker.track.TxnParser
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer

/**
 * Room-backed payment history, observed into [payments] so UI and engines react automatically.
 * Migrates any legacy `payments.v1` JSON from [Settings] on first startup with no 3,000-row cap.
 */
class PaymentLog(
  private val dao: PaymentDao,
  private val settings: Settings,
) {
  private val errorHandler = CoroutineExceptionHandler { _, t ->
    DiagnosticsManager.recordNonFatal(
      "PaymentLog",
      "Unhandled coroutine error (${t::class.simpleName})",
      t,
    )
  }
  private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + errorHandler)
  private val writeMutex = Mutex()
  private val ready = CompletableDeferred<Unit>()

  val payments: StateFlow<List<LoggedPayment>> =
    dao
      .observeAll()
      .map { rows -> rows.map { it.toDomain() } }
      .stateIn(ioScope, SharingStarted.Eagerly, emptyList())

  init {
    ioScope.launch {
      try {
        writeMutex.withLock {
          runStartupStep { migrateLegacySettings() }
          runStartupStep { dao.replaceOldPdfRows() }
          runStartupStep { scrubInvalidPayeesInDb() }
        }
      } finally {
        ready.complete(Unit)
      }
    }
  }

  private suspend fun runStartupStep(block: suspend () -> Unit) {
    try {
      block()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Throwable) {
      DiagnosticsManager.recordNonFatal(
        "PaymentLog",
        "Startup step failed (${e::class.simpleName})",
        e,
      )
    }
  }

  suspend fun awaitReady() = ready.await()

  /** Waits until [payments] holds what the database has. */
  suspend fun awaitLoaded() {
    if (getAllFromDb().isNotEmpty()) payments.first { it.isNotEmpty() }
  }

  suspend fun getAllFromDb(): List<LoggedPayment> {
    ready.await()
    return dao.getAll().map { it.toDomain() }
  }

  suspend fun getById(id: String): LoggedPayment? {
    ready.await()
    return dao.getById(id)?.toDomain()
  }

  suspend fun findNearAmount(amountPaise: Long, minEpochMs: Long, maxEpochMs: Long): List<LoggedPayment> {
    ready.await()
    return dao.findNearAmount(amountPaise, minEpochMs, maxEpochMs).map { it.toDomain() }
  }

  suspend fun findForCardsBetween(cardIds: List<String>, minEpochMs: Long, maxEpochMs: Long): List<LoggedPayment> {
    if (cardIds.isEmpty()) return emptyList()
    ready.await()
    return dao.findForCardsBetween(cardIds, minEpochMs, maxEpochMs).map { it.toDomain() }
  }

  fun add(payment: LoggedPayment) {
    ioScope.launch { addAllSuspend(listOf(payment)) }
  }

  /**
   * [add] that can be awaited: true once [payment] is written. The write runs in this log's scope, so
   * a screen that goes away meanwhile can't cancel it.
   */
  fun addAsync(payment: LoggedPayment): Deferred<Boolean> =
    ioScope.async { addAllSuspend(listOf(payment)) > 0 }

  /** Adds payments read from alerts or imports, skipping any whose id or dedupeKey is already logged. */
  suspend fun addAllSuspend(new: List<LoggedPayment>): Int {
    if (new.isEmpty()) return 0
    ready.await()
    return writeMutex.withLock {
      val seenKeys = HashSet<String>()
      val fresh =
        new.filter { p ->
          val key = p.dedupeKey
          if (key == null) true
          else seenKeys.add(key) && dao.findByDedupeKey(key) == null
        }
      if (fresh.isEmpty()) return@withLock 0
      var inserted = 0
      fresh.chunked(BATCH_SIZE).forEach { chunk ->
        val ids = dao.insertAllIgnore(chunk.map { it.toEntity() })
        inserted += ids.count { it != -1L }
      }
      inserted
    }
  }

  fun update(id: String, transform: (LoggedPayment) -> LoggedPayment) {
    ioScope.launch {
      ready.await()
      writeMutex.withLock {
        val current = dao.getById(id)?.toDomain() ?: return@withLock
        val next = transform(current)
        if (next != current) dao.upsert(next.toEntity())
      }
    }
  }

  /** Replaces the entry with matching [LoggedPayment.id]. */
  fun update(payment: LoggedPayment) {
    ioScope.launch { updateSuspend(payment) }
  }

  suspend fun updateSuspend(payment: LoggedPayment) {
    ready.await()
    writeMutex.withLock { dao.upsert(payment.toEntity()) }
  }

  /** Applies [updates] keyed by payment id in batches. Returns how many rows changed. */
  suspend fun updateAllSuspend(updates: Map<String, (LoggedPayment) -> LoggedPayment>): Int {
    if (updates.isEmpty()) return 0
    ready.await()
    return writeMutex.withLock {
      val changed = mutableListOf<LoggedPayment>()
      updates.keys.chunked(BATCH_SIZE).forEach { ids ->
        dao.getByIds(ids).forEach { entity ->
          val domain = entity.toDomain()
          val fn = updates[domain.id] ?: return@forEach
          val next = fn(domain)
          if (next != domain) changed += next
        }
      }
      changed.chunked(BATCH_SIZE).forEach { chunk -> dao.upsertAll(chunk.map { it.toEntity() }) }
      changed.size
    }
  }

  fun remove(id: String) {
    ioScope.launch { removeSuspend(id) }
  }

  suspend fun removeSuspend(id: String) {
    ready.await()
    writeMutex.withLock { dao.deleteById(id) }
  }

  /** Puts back a payment the user just deleted. */
  fun restore(payment: LoggedPayment) {
    ioScope.launch { restoreSuspend(payment) }
  }

  suspend fun restoreSuspend(payment: LoggedPayment) {
    ready.await()
    writeMutex.withLock { dao.insertIgnore(payment.toEntity()) }
  }

  fun replaceAll(list: List<LoggedPayment>) {
    ioScope.launch { replaceAllSuspend(list) }
  }

  suspend fun replaceAllSuspend(list: List<LoggedPayment>) {
    ready.await()
    writeMutex.withLock {
      dao.deleteAll()
      if (list.isEmpty()) return@withLock
      val sanitized = sanitizeForReplace(list)
      sanitized.chunked(BATCH_SIZE).forEach { chunk -> dao.upsertAll(chunk.map { it.toEntity() }) }
    }
  }

  internal suspend fun replaceBackupDataSuspend(
    payments: List<LoggedPayment>,
    evidence: List<AlertEvidenceEntity>,
    checkpoints: List<ScanCheckpointEntity>,
  ) {
    ready.await()
    writeMutex.withLock {
      val sanitized = sanitizeForReplace(payments).map { it.toEntity() }
      dao.replaceBackupData(
        payments = sanitized,
        evidence = evidence,
        checkpoints = checkpoints,
        batchSize = BATCH_SIZE,
      )
    }
  }

  private fun sanitizeForReplace(list: List<LoggedPayment>): List<LoggedPayment> {
    val seenKeys = HashSet<String>()
    return list.sortedByDescending { it.atEpochMs }.map { p ->
      val key = p.dedupeKey
      if (key != null && !seenKeys.add(key)) p.copy(dedupeKey = null) else p
    }
  }

  private suspend fun migrateLegacySettings() {
    if (settings.getBoolean(MIGRATED_KEY, false)) return
    val legacy = settings.getStringOrNull(LEGACY_KEY)
    if (!legacy.isNullOrBlank()) {
      val decoded = runCatching { appJson.decodeFromString(ListSerializer(LoggedPayment.serializer()), legacy) }
      if (decoded.isFailure) {
        val corruptKey = "$LEGACY_KEY.corrupt"
        if (settings.getStringOrNull(corruptKey) == null) {
          settings.putString(corruptKey, legacy)
        }
        settings.remove(LEGACY_KEY)
        settings.putBoolean(MIGRATED_KEY, true)
        return
      }
      val parsed = decoded.getOrThrow()
      if (parsed.isNotEmpty()) {
        val scrubbed = scrubList(parsed)
        val seenKeys = HashSet<String>()
        val deduped =
          scrubbed.map { p ->
            val key = p.dedupeKey
            if (key != null && !seenKeys.add(key)) p.copy(dedupeKey = null) else p
          }
        deduped.chunked(BATCH_SIZE).forEach { chunk -> dao.insertAllIgnore(chunk.map { it.toEntity() }) }
      }
      settings.remove(LEGACY_KEY)
    }
    settings.putBoolean(MIGRATED_KEY, true)
  }

  /** Clears helpline numbers and statement text that older versions stored as payees, and trims rows to the shop name. */
  private suspend fun scrubInvalidPayeesInDb() {
    val fromMail = dao.mailPayeeNames().toSet()
    dao.distinctPayeeNames().forEach { name ->
      val repaired = repairedPayee(name, fromMail = name in fromMail)
      if (repaired != name) dao.renamePayee(name, repaired)
    }
  }

  private fun scrubList(list: List<LoggedPayment>): List<LoggedPayment> =
    list.map { p -> if (p.payeeName == null) p else p.copy(payeeName = repairedPayee(p.payeeName, p.source == PaymentSource.EMAIL)) }

  /** Statement text also reached SMS payments, as the name they lacked. Only policy clauses are sure not to be a real name there. */
  private fun repairedPayee(name: String, fromMail: Boolean): String? =
    (if (fromMail) CardStatementRows.repairedPayee(name) else name.takeUnless(StatementReconciler::isPolicyText))
      ?.takeIf(TxnParser::isValidMerchant)

  private companion object {
    const val LEGACY_KEY = "payments.v1"
    const val MIGRATED_KEY = "payments.migrated.v1"
    const val BATCH_SIZE = 500
  }
}
