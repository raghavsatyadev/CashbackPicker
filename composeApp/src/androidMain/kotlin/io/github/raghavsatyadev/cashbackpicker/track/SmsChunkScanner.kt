package io.github.raghavsatyadev.cashbackpicker.track

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanCheckpoint
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanCheckpointDao
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanSource
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanStatus
import io.github.raghavsatyadev.cashbackpicker.data.db.toDomain
import io.github.raghavsatyadev.cashbackpicker.data.db.toEntity
import io.github.raghavsatyadev.cashbackpicker.reminders.TransactionAlertNotifier
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Reads SMS inbox in chunks of 500 ordered by `_id DESC` (newest first), filtering DLT/bank
 * senders before parsing and saving a Room [ScanCheckpoint] after every chunk.
 */
internal class SmsChunkScanner(
  private val context: Context,
  private val tracker: Tracker,
  private val settingsStore: SettingsStore,
  private val checkpointDao: ScanCheckpointDao,
  private val tally: ScanTally,
) {
  suspend fun run(
    fullScanRequested: Boolean,
    pauseRequested: AtomicBoolean,
    onProgress: suspend (ScanCheckpoint) -> Unit,
  ) {
    val nowMs = System.currentTimeMillis()
    val previous = checkpointDao.get(ScanSource.SMS.name)?.toDomain()
    if (context.checkSelfPermission(Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED) {
      val failed =
        (previous ?: ScanCheckpoint(ScanSource.SMS)).copy(
          // A finished scan stays finished, or the next run would resume below its oldest message.
          status = if (previous?.status == ScanStatus.COMPLETED) ScanStatus.COMPLETED else ScanStatus.FAILED,
          updatedAtMs = nowMs,
          lastError = "SMS permission not granted",
        )
      checkpointDao.upsert(failed.toEntity())
      return
    }

    // An unfinished full scan is still owed: a catch-up (e.g. toggling SMS off/on) would mark it completed.
    val fullScan = fullScanRequested || (previous != null && previous.status != ScanStatus.COMPLETED)
    val resuming =
      fullScan &&
        previous != null &&
        previous.status != ScanStatus.COMPLETED &&
        previous.lastItemId != null
    val incremental = !fullScan && previous != null
    val sinceMs = if (fullScan) null else (previous?.lastItemEpochMs ?: (nowMs - CATCHUP_WINDOW_MS))

    var resumeId = if (resuming) previous.lastItemId?.toLongOrNull() else null
    var scannedTotal = if (resuming || incremental) previous.scannedCount else 0
    val matchedBefore = if (resuming) previous.matchedCount else 0
    val savedBefore = if (incremental) previous.savedCount + previous.matchedCount else 0
    tally.start(if (resuming) previous else null)
    var newestEpochMs = previous?.lastItemEpochMs
    var estimatedTotal =
      if (resuming && previous.estimatedTotal > 0) previous.estimatedTotal
      else scannedTotal + estimateCount(context, sinceMs, resumeId)

    var checkpoint =
      ScanCheckpoint(
        source = ScanSource.SMS,
        status = ScanStatus.RUNNING,
        lastItemId = resumeId?.toString(),
        lastItemEpochMs = newestEpochMs,
        scannedCount = scannedTotal,
        matchedCount = matchedBefore,
        savedCount =
          when {
            resuming -> previous.savedCount
            incremental -> savedBefore
            else -> 0
          },
        estimatedTotal = estimatedTotal,
        updatedAtMs = nowMs,
        lastError = null,
      )
    if (fullScan) checkpointDao.upsert(checkpoint.toEntity())
    onProgress(checkpoint)

    val freshPending = mutableListOf<PendingTxn>()
    val freshLogged = mutableListOf<LoggedPayment>()

    // The page a scan stops on is read again, but the payments it already added are not added again.
    fun ScanCheckpoint.counted(): ScanCheckpoint {
      tally.keep()
      return copy(
        matchedCount = matchedBefore + tally.added,
        savedCount = if (incremental) maxOf(savedBefore, tally.saved) else tally.saved,
      )
    }

    try {
      val templates = AlertIngest.templates()
      while (true) {
        if (pauseRequested.get()) {
          checkpoint = checkpoint.copy(status = ScanStatus.PAUSED, updatedAtMs = System.currentTimeMillis())
          if (fullScan) checkpointDao.upsert(checkpoint.toEntity())
          onProgress(checkpoint)
          return
        }

        val (selection, args) = buildSelection(sinceMs, resumeId)
        val cursor =
          context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(
              Telephony.Sms._ID,
              Telephony.Sms.ADDRESS,
              Telephony.Sms.BODY,
              Telephony.Sms.DATE,
              Telephony.Sms.DATE_SENT,
            ),
            selection,
            args,
            "${Telephony.Sms._ID} DESC",
          ) ?: throw IllegalStateException("SMS provider unavailable")

        var rowsInChunk = 0
        var lastIdInChunk = resumeId
        var pausedMidChunk = false

        cursor.use { c ->
          while (rowsInChunk < CHUNK_SIZE && c.moveToNext()) {
            if (pauseRequested.get()) {
              pausedMidChunk = true
              break
            }
            val smsId = c.getLong(0)
            val sender = c.getString(1).orEmpty()
            val body = c.getString(2).orEmpty()
            val dateMs = c.getLong(3)

            lastIdInChunk = smsId
            newestEpochMs = maxOf(newestEpochMs ?: 0L, dateMs)
            rowsInChunk++

            if (AlertIngest.wantsSender(context, sender, templates)) {
              val outcome =
                tracker.ingestDetailed(
                  RawAlert(
                    source = PaymentSource.SMS,
                    sender = sender,
                    text = body,
                    atEpochMs = dateMs,
                    sourceItemId = "sms:$smsId",
                    sentAtEpochMs = c.getLong(4).takeIf { it > 0L },
                  ),
                  force = true,
                  settleLater = true,
                )
              tally.add(outcome)
              if (!fullScan && TransactionAlertNotifier.isFresh(dateMs)) {
                outcome.pending?.let(freshPending::add)
                outcome.logged?.let(freshLogged::add)
              }
            }
          }
        }

        resumeId = lastIdInChunk
        scannedTotal += rowsInChunk
        estimatedTotal = maxOf(estimatedTotal, scannedTotal)
        val chunkDone = !pausedMidChunk && (rowsInChunk < CHUNK_SIZE || lastIdInChunk == null)
        val nextStatus =
          when {
            pausedMidChunk || pauseRequested.get() -> ScanStatus.PAUSED
            chunkDone -> ScanStatus.COMPLETED
            else -> ScanStatus.RUNNING
          }
        val ts = System.currentTimeMillis()
        checkpoint =
          ScanCheckpoint(
            source = ScanSource.SMS,
            status = nextStatus,
            lastItemId = lastIdInChunk?.toString(),
            lastItemEpochMs = newestEpochMs,
            scannedCount = scannedTotal,
            matchedCount = matchedBefore + tally.added,
            savedCount = tally.saved,
            estimatedTotal = estimatedTotal,
            updatedAtMs = ts,
            lastError = null,
          )
        if (nextStatus == ScanStatus.COMPLETED) tally.finish() else tally.keep()
        // Never overwrite a COMPLETED checkpoint with RUNNING/PAUSED during a catch-up, or a kill/pause triggers a full rescan.
        if (fullScan || nextStatus == ScanStatus.COMPLETED) checkpointDao.upsert(checkpoint.toEntity())
        onProgress(checkpoint)

        if (nextStatus == ScanStatus.COMPLETED) {
          tracker.settleCaps()
          settingsStore.setTracking { it.copy(smsBackfilledAt = ts) }
          if (!fullScan && (freshPending.isNotEmpty() || freshLogged.isNotEmpty())) {
            runCatching { TransactionAlertNotifier.onCatchupBatch(context, PaymentSource.SMS, freshPending, freshLogged) }
          }
          return
        }
        if (nextStatus == ScanStatus.PAUSED) return
      }
    } catch (e: CancellationException) {
      if (fullScan) {
        val paused = checkpoint.counted().copy(status = ScanStatus.PAUSED, updatedAtMs = System.currentTimeMillis())
        // The scope is already cancelled here, so a plain suspend call would never save the place.
        withContext(NonCancellable) { checkpointDao.upsert(paused.toEntity()) }
      }
      throw e
    } catch (e: Exception) {
      val errorMsg = e.message?.take(160) ?: "SMS scan failed"
      val failed =
        if (fullScan) {
          checkpoint.counted().copy(
            status = ScanStatus.FAILED,
            updatedAtMs = System.currentTimeMillis(),
            lastError = errorMsg,
          )
        } else {
          // Preserve COMPLETED and its old lastItemEpochMs so the next catch-up does not become a full rescan.
          previous
            ?.takeIf { it.status == ScanStatus.COMPLETED }
            ?.copy(updatedAtMs = System.currentTimeMillis(), lastError = errorMsg)
        }
      if (failed != null) checkpointDao.upsert(failed.toEntity())
    }
  }

  private fun buildSelection(sinceMs: Long?, resumeId: Long?): Pair<String?, Array<String>?> {
    val clauses = mutableListOf<String>()
    val args = mutableListOf<String>()
    if (sinceMs != null) {
      clauses += "${Telephony.Sms.DATE} > ?"
      args += sinceMs.toString()
    }
    if (resumeId != null) {
      clauses += "${Telephony.Sms._ID} < ?"
      args += resumeId.toString()
    }
    return if (clauses.isEmpty()) null to null else clauses.joinToString(" AND ") to args.toTypedArray()
  }

  private fun estimateCount(context: Context, sinceMs: Long?, resumeId: Long?): Int {
    val (selection, args) = buildSelection(sinceMs, resumeId)
    return runCatching {
        context.contentResolver
          .query(Telephony.Sms.Inbox.CONTENT_URI, arrayOf(Telephony.Sms._ID), selection, args, null)
          ?.use { it.count } ?: 0
      }
      .getOrDefault(0)
  }

  private companion object {
    const val CHUNK_SIZE = 500
    const val CATCHUP_WINDOW_MS = 45L * 24 * 60 * 60 * 1000
  }
}
