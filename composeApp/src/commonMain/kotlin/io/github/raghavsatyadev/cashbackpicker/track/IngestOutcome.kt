package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment

/** What one ingest did, for logs and tests. */
enum class IngestResult {
  LOGGED,
  REVIEW,
  DUPLICATE,
  IGNORED,
  SOURCE_OFF,
  NOT_A_PAYMENT,
}

/** Rich outcome from [Tracker.ingestDetailed] so alert notifiers know what was added. */
data class IngestOutcome(
  val result: IngestResult,
  val pending: PendingTxn? = null,
  val logged: LoggedPayment? = null,
  /** The saved payment, or the alert already waiting for review, that this alert belongs to. */
  val existingId: String? = null,
)
