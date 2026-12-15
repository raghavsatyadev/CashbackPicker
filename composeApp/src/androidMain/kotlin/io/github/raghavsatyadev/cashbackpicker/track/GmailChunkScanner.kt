package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.data.db.AlertEvidenceDao
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanCheckpoint
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanCheckpointDao
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanSource
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanStatus
import io.github.raghavsatyadev.cashbackpicker.data.db.toDomain
import io.github.raghavsatyadev.cashbackpicker.data.db.toEntity
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.cancellation.CancellationException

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
  private val pdfProcessor: GmailPdfAttachmentProcessor? = null,
) {
  suspend fun run(
    fullScan: Boolean,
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

    val resuming =
      fullScan &&
        previous != null &&
        (previous.status == ScanStatus.PAUSED || previous.status == ScanStatus.FAILED)
    if (fullScan && !resuming) {
      pdfProcessor?.clearLockedSummary()
    }
    val sinceMs =
      if (fullScan) null
      else (previous?.lastItemEpochMs ?: settingsStore.settings.value.tracking.gmailSyncedAt ?: (nowMs - CATCHUP_WINDOW_MS))

    var pageToken = if (resuming) previous.nextPageToken else null
    var scannedTotal = if (resuming) previous.scannedCount else 0
    var matchedTotal = if (resuming) previous.matchedCount else 0
    var estimatedTotal = if (resuming) previous.estimatedTotal else 0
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
        matchedCount = matchedTotal,
        estimatedTotal = estimatedTotal,
        updatedAtMs = nowMs,
        lastError = null,
      )
    checkpointDao.upsert(checkpoint.toEntity())
    onProgress(checkpoint)

    try {
      while (true) {
        if (pauseRequested.get()) {
          checkpoint = checkpoint.copy(status = ScanStatus.PAUSED, updatedAtMs = System.currentTimeMillis())
          checkpointDao.upsert(checkpoint.toEntity())
          onProgress(checkpoint)
          return
        }

        val page = mailClient.listPage(sinceMs = sinceMs, pageToken = pageToken, maxResults = CHUNK_SIZE)
        estimatedTotal = maxOf(estimatedTotal, page.resultSizeEstimate, scannedTotal + page.ids.size)
        if (checkpoint.estimatedTotal != estimatedTotal) {
          checkpoint = checkpoint.copy(estimatedTotal = estimatedTotal, updatedAtMs = System.currentTimeMillis())
          checkpointDao.upsert(checkpoint.toEntity())
          onProgress(checkpoint)
        }

        var chunkScanned = 0
        var chunkMatched = 0
        var pausedMidPage = false

        for (msgId in page.ids) {
          if (pauseRequested.get()) {
            pausedMidPage = true
            break
          }
          val sourceItemId = "gmail:$msgId"
          val alreadyMatched = evidenceDao.findBySourceItem(PaymentSource.EMAIL.name, sourceItemId)?.matchedPaymentId != null
          if (!alreadyMatched) {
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
              val res = tracker.ingest(alert, force = true)
              if (res == IngestResult.LOGGED || res == IngestResult.REVIEW) chunkMatched++
              if (mail.attachments.isNotEmpty() && pdfProcessor != null) {
                chunkMatched += pdfProcessor.process(msgId, mail)
              }
            }
          }
          lastItemId = msgId
          chunkScanned++
        }

        if (pausedMidPage || pauseRequested.get()) {
          // Keep current pageToken so resuming does not skip unprocessed IDs on this page.
          val paused =
            checkpoint.copy(
              status = ScanStatus.PAUSED,
              lastItemId = lastItemId,
              lastItemEpochMs = newestEpochMs,
              nextPageToken = pageToken,
              scannedCount = scannedTotal + chunkScanned,
              matchedCount = matchedTotal + chunkMatched,
              estimatedTotal = maxOf(estimatedTotal, scannedTotal + chunkScanned),
              updatedAtMs = System.currentTimeMillis(),
              lastError = null,
            )
          checkpointDao.upsert(paused.toEntity())
          onProgress(paused)
          return
        }

        scannedTotal += chunkScanned
        matchedTotal += chunkMatched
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
            matchedCount = matchedTotal,
            estimatedTotal = maxOf(estimatedTotal, scannedTotal),
            updatedAtMs = ts,
            lastError = null,
          )
        checkpointDao.upsert(checkpoint.toEntity())
        onProgress(checkpoint)

        if (done) {
          settingsStore.setTracking { it.copy(gmailSyncedAt = newestEpochMs ?: ts) }
          return
        }
      }
    } catch (e: CancellationException) {
      val paused = checkpoint.copy(status = ScanStatus.PAUSED, updatedAtMs = System.currentTimeMillis())
      checkpointDao.upsert(paused.toEntity())
      throw e
    } catch (e: Exception) {
      val failed =
        checkpoint.copy(
          status = ScanStatus.FAILED,
          updatedAtMs = System.currentTimeMillis(),
          lastError = e.message?.take(160) ?: "Gmail scan failed",
        )
      checkpointDao.upsert(failed.toEntity())
    }
  }

  private companion object {
    const val CHUNK_SIZE = 50
    const val CATCHUP_WINDOW_MS = 45L * 24 * 60 * 60 * 1000
  }
}
