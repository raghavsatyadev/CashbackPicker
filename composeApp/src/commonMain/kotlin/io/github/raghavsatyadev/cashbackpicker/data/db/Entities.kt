package io.github.raghavsatyadev.cashbackpicker.data.db

import androidx.compose.runtime.Immutable
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import kotlin.math.roundToLong
import kotlinx.serialization.Serializable

fun amountToPaise(amount: Double): Long = (amount * 100.0).roundToLong()

@Entity(
  tableName = "payments",
  indices = [
    Index(value = ["atEpochMs"], orders = [Index.Order.DESC]),
    Index(value = ["dedupeKey"], unique = true),
    Index(value = ["amountPaise", "atEpochMs"]),
    Index(value = ["cardId"]),
  ],
)
data class PaymentEntity(
  @PrimaryKey val id: String,
  val atEpochMs: Long,
  val month: String,
  val payeeVpa: String,
  val payeeName: String?,
  val amount: Double,
  val amountPaise: Long,
  val earned: Double,
  val funding: String,
  val cardId: String?,
  val appId: String?,
  val mode: String,
  val capKey: String?,
  val txnId: String?,
  val source: String,
  val category: String?,
  val mcc: String?,
  val bestOptionReward: Double?,
  val tookBest: Boolean?,
  val dedupeKey: String?,
  val spendContextId: String? = null,
  val refunded: Double = 0.0,
  val missingAppId: String? = null,
  val missingAppReward: Double? = null,
)

fun PaymentEntity.toDomain(): LoggedPayment =
  LoggedPayment(
    id = id,
    atEpochMs = atEpochMs,
    month = month,
    payeeVpa = payeeVpa,
    payeeName = payeeName,
    amount = amount,
    earned = earned,
    funding = Funding.entries.firstOrNull { it.name == funding } ?: Funding.RUPAY_CREDIT,
    cardId = cardId,
    appId = appId,
    mode = PayMode.entries.firstOrNull { it.name == mode } ?: PayMode.HANDOFF,
    capKey = capKey,
    txnId = txnId,
    source = PaymentSource.entries.firstOrNull { it.name == source } ?: PaymentSource.IN_APP,
    category = category?.let { name -> Category.entries.firstOrNull { it.name == name } },
    mcc = mcc,
    bestOptionReward = bestOptionReward,
    tookBest = tookBest,
    dedupeKey = dedupeKey,
    spendContextId = spendContextId,
    refunded = refunded,
    missingAppId = missingAppId,
    missingAppReward = missingAppReward,
  )

fun LoggedPayment.toEntity(): PaymentEntity =
  PaymentEntity(
    id = id,
    atEpochMs = atEpochMs,
    month = month,
    payeeVpa = payeeVpa,
    payeeName = payeeName,
    amount = amount,
    amountPaise = amountToPaise(amount),
    earned = earned,
    funding = funding.name,
    cardId = cardId,
    appId = appId,
    mode = mode.name,
    capKey = capKey,
    txnId = txnId,
    source = source.name,
    category = category?.name,
    mcc = mcc,
    bestOptionReward = bestOptionReward,
    tookBest = tookBest,
    dedupeKey = dedupeKey,
    spendContextId = spendContextId,
    refunded = refunded,
    missingAppId = missingAppId,
    missingAppReward = missingAppReward,
  )

/**
 * Parsed-only alert metadata kept in Room for deferred cross-source reconciliation. Never stores raw
 * SMS or email body text.
 */
@Entity(
  tableName = "alert_evidence",
  indices = [
    Index(value = ["source", "sourceItemId"], unique = true),
    Index(value = ["amountPaise", "atEpochMs"]),
    Index(value = ["matchedPaymentId"]),
  ],
)
data class AlertEvidenceEntity(
  @PrimaryKey val id: String,
  val source: String,
  val sourceItemId: String,
  val amountPaise: Long,
  val kind: String,
  val bank: String?,
  val last4: String?,
  val merchant: String?,
  val vpa: String?,
  val atEpochMs: Long,
  val matchedPaymentId: String?,
  val createdAtMs: Long,
)

@Serializable
data class AlertEvidence(
  val id: String,
  val source: String,
  val sourceItemId: String,
  val amountPaise: Long,
  val kind: String,
  val bank: String? = null,
  val last4: String? = null,
  val merchant: String? = null,
  val vpa: String? = null,
  val atEpochMs: Long,
  val matchedPaymentId: String? = null,
  val createdAtMs: Long,
)

fun AlertEvidenceEntity.toBackup(): AlertEvidence =
  AlertEvidence(
    id = id,
    source = source,
    sourceItemId = sourceItemId,
    amountPaise = amountPaise,
    kind = kind,
    bank = bank,
    last4 = last4,
    merchant = merchant,
    vpa = vpa,
    atEpochMs = atEpochMs,
    matchedPaymentId = matchedPaymentId,
    createdAtMs = createdAtMs,
  )

fun AlertEvidence.toEntity(): AlertEvidenceEntity =
  AlertEvidenceEntity(
    id = id,
    source = source,
    sourceItemId = sourceItemId,
    amountPaise = amountPaise,
    kind = kind,
    bank = bank,
    last4 = last4,
    merchant = merchant,
    vpa = vpa,
    atEpochMs = atEpochMs,
    matchedPaymentId = matchedPaymentId,
    createdAtMs = createdAtMs,
  )

enum class ScanSource {
  SMS,
  GMAIL,
}

enum class ScanStatus {
  IDLE,
  RUNNING,
  PAUSED,
  COMPLETED,
  FAILED,
}

@Entity(tableName = "scan_checkpoints")
data class ScanCheckpointEntity(
  @PrimaryKey val source: String,
  val status: String,
  val lastItemId: String?,
  val lastItemEpochMs: Long?,
  val nextPageToken: String?,
  val scannedCount: Int,
  /** Payments this scan added. */
  val matchedCount: Int,
  /** Payments it came across that were saved before. */
  val savedCount: Int,
  val estimatedTotal: Int,
  val updatedAtMs: Long,
  val lastError: String?,
)

@Immutable
@Serializable
data class ScanCheckpoint(
  val source: ScanSource,
  val status: ScanStatus = ScanStatus.IDLE,
  val lastItemId: String? = null,
  val lastItemEpochMs: Long? = null,
  val nextPageToken: String? = null,
  val scannedCount: Int = 0,
  val matchedCount: Int = 0,
  val savedCount: Int = 0,
  val estimatedTotal: Int = 0,
  val updatedAtMs: Long = 0L,
  val lastError: String? = null,
)

fun ScanCheckpointEntity.toDomain(): ScanCheckpoint? {
  val scanSource = ScanSource.entries.firstOrNull { it.name == source } ?: return null
  val scanStatus = ScanStatus.entries.firstOrNull { it.name == status } ?: ScanStatus.IDLE
  return ScanCheckpoint(
    source = scanSource,
    status = scanStatus,
    lastItemId = lastItemId,
    lastItemEpochMs = lastItemEpochMs,
    nextPageToken = nextPageToken,
    scannedCount = scannedCount,
    matchedCount = matchedCount,
    savedCount = savedCount,
    estimatedTotal = estimatedTotal,
    updatedAtMs = updatedAtMs,
    lastError = lastError,
  )
}

fun ScanCheckpoint.toEntity(): ScanCheckpointEntity =
  ScanCheckpointEntity(
    source = source.name,
    status = status.name,
    lastItemId = lastItemId,
    lastItemEpochMs = lastItemEpochMs,
    nextPageToken = nextPageToken,
    scannedCount = scannedCount,
    matchedCount = matchedCount,
    savedCount = savedCount,
    estimatedTotal = estimatedTotal,
    updatedAtMs = updatedAtMs,
    lastError = lastError,
  )
