package io.github.raghavsatyadev.cashbackpicker.track

import android.content.Context
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.data.db.AlertEvidenceDao
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanCheckpoint
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanCheckpointDao
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanSource
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanStatus
import io.github.raghavsatyadev.cashbackpicker.data.db.toDomain
import io.github.raghavsatyadev.cashbackpicker.data.db.toEntity
import io.github.raghavsatyadev.cashbackpicker.reminders.GmailSignInNotifier
import io.github.raghavsatyadev.cashbackpicker.reminders.StatementPasswordNotifier
import io.github.raghavsatyadev.cashbackpicker.reminders.TransactionAlertNotifier
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Pages through Gmail via [MailClient.listPage] in chunks of 50 messages, persisting
 * [ScanCheckpoint] (`nextPageToken`, `lastItemId`, `lastItemEpochMs`, counts) after every chunk.
 */
internal class GmailChunkScanner(
  private val mailConfig: MailConfig,
  private val mailClient: MailClient,
  private val tracker: Tracker,
  private val settingsStore: SettingsStore,
  private val checkpointDao: ScanCheckpointDao,
  private val evidenceDao: AlertEvidenceDao,
  private val tally: ScanTally,
  private val pdfProcessor: GmailPdfAttachmentProcessor? = null,
  private val context: Context? = null,
) {
  suspend fun run(
    fullScanRequested: Boolean,
    pauseRequested: AtomicBoolean,
    onProgress: suspend (ScanCheckpoint) -> Unit,
  ) {
    val nowMs = System.currentTimeMillis()
    val previous = checkpointDao.get(ScanSource.GMAIL.name)?.toDomain()
    if (!mailConfig.enabled || !settingsStore.settings.value.tracking.gmail) {
      val failed =
        (previous ?: ScanCheckpoint(ScanSource.GMAIL)).copy(
          status = ScanStatus.FAILED,
          updatedAtMs = nowMs,
          lastError = "Gmail is not connected",
        )
      checkpointDao.upsert(failed.toEntity())
      return
    }

    // An unfinished full scan is still owed: a catch-up (e.g. on reconnect) would mark it completed.
    val fullScan = fullScanRequested || (previous != null && previous.status != ScanStatus.COMPLETED)
    val resuming =
      fullScan &&
        previous != null &&
        (previous.status == ScanStatus.PAUSED ||
          previous.status == ScanStatus.FAILED ||
          // The process died mid-scan; the last saved chunk is still good.
          (previous.status == ScanStatus.RUNNING && previous.nextPageToken != null))
    if (fullScan && !resuming) {
      pdfProcessor?.lockedStatements?.clearItems()
    }
    val incremental = !fullScan && previous != null
    val sinceMs =
      if (fullScan) null
      else (previous?.lastItemEpochMs ?: settingsStore.settings.value.tracking.gmailSyncedAt ?: (nowMs - CATCHUP_WINDOW_MS))

    var pageToken = if (resuming) previous.nextPageToken else null
    var scannedTotal = if (resuming || incremental) previous.scannedCount else 0
    val matchedBefore = if (resuming) previous.matchedCount else 0
    val savedBefore = if (incremental) previous.savedCount + previous.matchedCount else 0
    tally.start(if (resuming) previous else null)
    var estimatedTotal = if (resuming) previous.estimatedTotal else scannedTotal
    var newestEpochMs = previous?.lastItemEpochMs
    var lastItemId = if (resuming) previous.lastItemId else null

    var checkpoint =
      ScanCheckpoint(
        source = ScanSource.GMAIL,
        status = ScanStatus.RUNNING,
        lastItemId = lastItemId,
        lastItemEpochMs = newestEpochMs,
        nextPageToken = pageToken,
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
    checkpointDao.upsert(checkpoint.toEntity())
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
      while (true) {
        if (pauseRequested.get()) {
          checkpoint = checkpoint.copy(status = ScanStatus.PAUSED, updatedAtMs = System.currentTimeMillis())
          checkpointDao.upsert(checkpoint.toEntity())
          onProgress(checkpoint)
          return
        }

        val page = mailClient.listPage(sinceMs = sinceMs, pageToken = pageToken, maxResults = CHUNK_SIZE)
        context?.let(GmailSignInNotifier::cancel)
        estimatedTotal = maxOf(estimatedTotal, page.resultSizeEstimate, scannedTotal + page.ids.size)
        if (checkpoint.estimatedTotal != estimatedTotal) {
          checkpoint = checkpoint.copy(estimatedTotal = estimatedTotal, updatedAtMs = System.currentTimeMillis())
          checkpointDao.upsert(checkpoint.toEntity())
          onProgress(checkpoint)
        }

        var chunkScanned = 0
        var pausedMidPage = false

        for (msgId in page.ids) {
          if (pauseRequested.get()) {
            pausedMidPage = true
            break
          }
          val sourceItemId = "gmail:$msgId"
          val known = evidenceDao.findBySourceItem(PaymentSource.EMAIL.name, sourceItemId)
          val alreadyMatched = known?.matchedPaymentId != null && !tracker.isMergedRepeat(known)
          if (alreadyMatched) {
            known.matchedPaymentId?.let { tally.seen(it) }
          } else {
            val mail = mailClient.get(msgId)
            if (mail != null) {
              newestEpochMs = maxOf(newestEpochMs ?: 0L, mail.atEpochMs)
              val alert =
                RawAlert(
                  source = PaymentSource.EMAIL,
                  sender = mail.from,
                  text = GmailSync.alertText(mail.subject, mail.body),
                  atEpochMs = mail.atEpochMs,
                  senderVerified = MailAuth.verifies(mail.authResults, mail.from),
                  sourceItemId = sourceItemId,
                )
              val outcome = tracker.ingestDetailed(alert, force = true, settleLater = true)
              tally.add(outcome)
              if (!fullScan && TransactionAlertNotifier.isFresh(mail.atEpochMs)) {
                outcome.pending?.let(freshPending::add)
                outcome.logged?.let(freshLogged::add)
              }
              if (mail.attachments.isNotEmpty() && pdfProcessor != null) {
                tally.add(pdfProcessor.process(msgId, mail))
              }
            }
          }
          lastItemId = msgId
          chunkScanned++
        }

        if (pausedMidPage || pauseRequested.get()) {
          // Keep current pageToken so resuming does not skip unprocessed IDs on this page.
          val paused =
            checkpoint.counted().copy(
              status = ScanStatus.PAUSED,
              lastItemId = lastItemId,
              lastItemEpochMs = newestEpochMs,
              nextPageToken = pageToken,
              scannedCount = scannedTotal + chunkScanned,
              estimatedTotal = maxOf(estimatedTotal, scannedTotal + chunkScanned),
              updatedAtMs = System.currentTimeMillis(),
              lastError = null,
            )
          checkpointDao.upsert(paused.toEntity())
          onProgress(paused)
          return
        }

        scannedTotal += chunkScanned
        pageToken = page.nextPageToken
        val done = pageToken == null
        val ts = System.currentTimeMillis()
        checkpoint =
          ScanCheckpoint(
            source = ScanSource.GMAIL,
            status = if (done) ScanStatus.COMPLETED else ScanStatus.RUNNING,
            lastItemId = lastItemId,
            lastItemEpochMs = newestEpochMs,
            nextPageToken = pageToken,
            scannedCount = scannedTotal,
            matchedCount = matchedBefore + tally.added,
            savedCount = tally.saved,
            estimatedTotal = maxOf(estimatedTotal, scannedTotal),
            updatedAtMs = ts,
            lastError = null,
          )
        if (done) tally.finish() else tally.keep()
        checkpointDao.upsert(checkpoint.toEntity())
        onProgress(checkpoint)

        if (done) {
          tracker.settleCaps()
          settingsStore.setTracking { it.copy(gmailSyncedAt = newestEpochMs ?: ts) }
          val appCtx = context
          if (!fullScan && appCtx != null && (freshPending.isNotEmpty() || freshLogged.isNotEmpty())) {
            runCatching { TransactionAlertNotifier.onCatchupBatch(appCtx, PaymentSource.EMAIL, freshPending, freshLogged) }
          }
          val locked = pdfProcessor?.lockedStatements
          if (appCtx != null && locked != null) {
            runCatching { StatementPasswordNotifier.postIfNew(appCtx, locked) }
          }
          return
        }
      }
    } catch (e: CancellationException) {
      val paused = checkpoint.counted().copy(status = ScanStatus.PAUSED, updatedAtMs = System.currentTimeMillis())
      // The scope is already cancelled here, so a plain suspend call would never save the place.
      withContext(NonCancellable) { checkpointDao.upsert(paused.toEntity()) }
      throw e
    } catch (e: Exception) {
      val failed =
        checkpoint.counted().copy(
          status = ScanStatus.FAILED,
          updatedAtMs = System.currentTimeMillis(),
          lastError = e.message?.take(160) ?: "Gmail scan failed",
        )
      checkpointDao.upsert(failed.toEntity())
      // Once per lost sign-in, not on every retry.
      if (e.message == MailClient.NOT_SIGNED_IN && previous?.lastError != MailClient.NOT_SIGNED_IN) {
        context?.let { runCatching { GmailSignInNotifier.post(it) } }
      }
    }
  }

  private companion object {
    const val CHUNK_SIZE = 50
    const val CATCHUP_WINDOW_MS = 45L * 24 * 60 * 60 * 1000
  }
}
