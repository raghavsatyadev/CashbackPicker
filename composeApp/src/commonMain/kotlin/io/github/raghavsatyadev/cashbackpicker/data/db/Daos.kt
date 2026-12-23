package io.github.raghavsatyadev.cashbackpicker.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PaymentDao {
  @Query("SELECT * FROM payments ORDER BY atEpochMs DESC")
  fun observeAll(): Flow<List<PaymentEntity>>

  @Query("SELECT * FROM payments ORDER BY atEpochMs DESC")
  suspend fun getAll(): List<PaymentEntity>

  @Query("SELECT COUNT(*) FROM payments")
  suspend fun count(): Int

  @Query("SELECT * FROM payments WHERE id = :id LIMIT 1")
  suspend fun getById(id: String): PaymentEntity?

  @Query("SELECT * FROM payments WHERE id IN (:ids)")
  suspend fun getByIds(ids: List<String>): List<PaymentEntity>

  @Query("SELECT * FROM payments WHERE dedupeKey = :dedupeKey LIMIT 1")
  suspend fun findByDedupeKey(dedupeKey: String): PaymentEntity?

  @Query(
    "SELECT * FROM payments WHERE amountPaise = :amountPaise AND atEpochMs BETWEEN :minEpochMs AND :maxEpochMs ORDER BY atEpochMs DESC"
  )
  suspend fun findNearAmount(amountPaise: Long, minEpochMs: Long, maxEpochMs: Long): List<PaymentEntity>

  @Query(
    "SELECT * FROM payments WHERE cardId IN (:cardIds) AND atEpochMs BETWEEN :minEpochMs AND :maxEpochMs ORDER BY atEpochMs DESC"
  )
  suspend fun findForCardsBetween(cardIds: List<String>, minEpochMs: Long, maxEpochMs: Long): List<PaymentEntity>

  @Query("SELECT DISTINCT payeeName FROM payments WHERE payeeName IS NOT NULL")
  suspend fun distinctPayeeNames(): List<String>

  /** Names read from mail or its statements, never ones scanned or typed in the app. */
  @Query(
    "SELECT DISTINCT payeeName FROM payments WHERE payeeName IS NOT NULL AND source = 'EMAIL' AND payeeName NOT IN (SELECT payeeName FROM payments WHERE payeeName IS NOT NULL AND source != 'EMAIL')"
  )
  suspend fun mailPayeeNames(): List<String>

  @Query("UPDATE payments SET payeeName = :newName WHERE payeeName = :oldName")
  suspend fun renamePayee(oldName: String, newName: String?)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertIgnore(entity: PaymentEntity): Long

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertAllIgnore(entities: List<PaymentEntity>): List<Long>

  @Upsert
  suspend fun upsert(entity: PaymentEntity)

  @Upsert
  suspend fun upsertAll(entities: List<PaymentEntity>)

  @Query("DELETE FROM payments WHERE id = :id")
  suspend fun deleteById(id: String)

  /** Payments an older version read out of any PDF. A row the user edited or an alert confirmed stays. */
  @Query(
    "DELETE FROM payments WHERE id LIKE '%-gpdf-%' AND cardId IS NULL AND category IS NULL AND id NOT IN (SELECT matchedPaymentId FROM alert_evidence WHERE matchedPaymentId IS NOT NULL)"
  )
  suspend fun deleteOldPdfRows(): Int

  /** Leaves the Gmail scan as paused at the very start, so the next one reads the whole mailbox again. */
  @Query(
    "UPDATE scan_checkpoints SET status = 'PAUSED', lastItemId = NULL, lastItemEpochMs = NULL, nextPageToken = NULL, scannedCount = 0, matchedCount = 0, savedCount = 0, estimatedTotal = 0, lastError = NULL WHERE source = 'GMAIL'"
  )
  suspend fun restartGmailScan()

  /** One transaction, so rows are never gone without the rescan that brings the real ones back. */
  @Transaction
  suspend fun replaceOldPdfRows() {
    if (deleteOldPdfRows() > 0) restartGmailScan()
  }

  @Query("DELETE FROM payments")
  suspend fun deleteAll()

  @Upsert
  suspend fun upsertEvidenceAll(entities: List<AlertEvidenceEntity>)

  @Query("DELETE FROM alert_evidence")
  suspend fun deleteAllEvidence()

  @Upsert
  suspend fun upsertCheckpointsAll(entities: List<ScanCheckpointEntity>)

  @Query("DELETE FROM scan_checkpoints")
  suspend fun deleteAllCheckpoints()

  @Transaction
  suspend fun replaceBackupData(
    payments: List<PaymentEntity>,
    evidence: List<AlertEvidenceEntity>,
    checkpoints: List<ScanCheckpointEntity>,
    batchSize: Int = 500,
  ) {
    deleteAll()
    payments.chunked(batchSize).forEach { upsertAll(it) }
    deleteAllEvidence()
    evidence.chunked(batchSize).forEach { upsertEvidenceAll(it) }
    deleteAllCheckpoints()
    checkpoints.chunked(batchSize).forEach { upsertCheckpointsAll(it) }
  }
}

@Dao
interface AlertEvidenceDao {
  @Query("SELECT * FROM alert_evidence ORDER BY atEpochMs DESC")
  suspend fun getAll(): List<AlertEvidenceEntity>

  @Query("SELECT * FROM alert_evidence WHERE source = :source AND sourceItemId = :sourceItemId LIMIT 1")
  suspend fun findBySourceItem(source: String, sourceItemId: String): AlertEvidenceEntity?

  @Query(
    "SELECT * FROM alert_evidence WHERE amountPaise = :amountPaise AND atEpochMs BETWEEN :minEpochMs AND :maxEpochMs ORDER BY atEpochMs DESC"
  )
  suspend fun findNearAmount(amountPaise: Long, minEpochMs: Long, maxEpochMs: Long): List<AlertEvidenceEntity>

  @Query("SELECT * FROM alert_evidence WHERE matchedPaymentId = :paymentId")
  suspend fun findByMatchedPaymentId(paymentId: String): List<AlertEvidenceEntity>

  @Query("SELECT * FROM alert_evidence WHERE kind = :kind")
  suspend fun getByKind(kind: String): List<AlertEvidenceEntity>

  @Query("UPDATE alert_evidence SET matchedPaymentId = :paymentId WHERE id = :id")
  suspend fun linkPayment(id: String, paymentId: String)

  @Upsert
  suspend fun upsert(entity: AlertEvidenceEntity)

  @Upsert
  suspend fun upsertAll(entities: List<AlertEvidenceEntity>)

  @Query("DELETE FROM alert_evidence")
  suspend fun deleteAll()
}

@Dao
interface ScanCheckpointDao {
  @Query("SELECT * FROM scan_checkpoints")
  fun observeAll(): Flow<List<ScanCheckpointEntity>>

  @Query("SELECT * FROM scan_checkpoints WHERE source = :source LIMIT 1")
  fun observe(source: String): Flow<ScanCheckpointEntity?>

  @Query("SELECT * FROM scan_checkpoints WHERE source = :source LIMIT 1")
  suspend fun get(source: String): ScanCheckpointEntity?

  @Query("SELECT * FROM scan_checkpoints")
  suspend fun getAll(): List<ScanCheckpointEntity>

  @Upsert
  suspend fun upsert(entity: ScanCheckpointEntity)

  @Upsert
  suspend fun upsertAll(entities: List<ScanCheckpointEntity>)

  @Query("UPDATE scan_checkpoints SET status = :toStatus WHERE status = :fromStatus")
  suspend fun transitionAllStatus(fromStatus: String, toStatus: String)

  @Query("DELETE FROM scan_checkpoints")
  suspend fun deleteAll()
}
