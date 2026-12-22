package io.github.raghavsatyadev.cashbackpicker.track

import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.cashbackpicker.data.JsonSlot
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanCheckpoint
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanSource
import kotlinx.serialization.Serializable

@Serializable
internal data class TallyIds(val new: Set<String> = emptySet(), val saved: Set<String> = emptySet())

/**
 * Counts what one scan found. Each payment counts once, however many alerts and statements name it, and
 * one this scan added never also counts as already saved. The ids are kept while a scan is paused: a
 * resumed scan reads its last page again and would take its own payments for old ones.
 */
class ScanTally(
  settings: Settings,
  source: ScanSource,
  private val paymentLog: PaymentLog,
  private val pendingStore: PendingStore,
) {
  private val slot = JsonSlot(settings, "scan.tally.${source.name.lowercase()}.v1", TallyIds.serializer(), TallyIds())
  private val newIds = HashSet<String>()
  private val savedIds = HashSet<String>()

  /** Payments added since [start], logged or to review. */
  var added = 0
    private set

  /** Payments from before this scan that it came across again. */
  val saved: Int get() = savedIds.count { it !in newIds }

  /** [resumed] is the checkpoint a paused scan goes on from, null for a new scan. */
  fun start(resumed: ScanCheckpoint?) {
    // All zero: the scan was reset to its very start, so ids left from before are not its own.
    if (resumed != null && (resumed.scannedCount > 0 || resumed.matchedCount > 0 || resumed.savedCount > 0)) {
      newIds += slot.flow.value.new
      savedIds += slot.flow.value.saved
    } else {
      finish()
    }
  }

  /** Call with every checkpoint written, so both tell the same story after a pause. */
  fun keep() = slot.update { TallyIds(newIds.toSet(), savedIds.toSet()) }

  fun finish() = slot.update { TallyIds() }

  suspend fun add(outcome: IngestOutcome) {
    outcome.existingId?.let { seen(it) }
    val id = outcome.logged?.id ?: outcome.pending?.id ?: return
    newIds += id
    added++
  }

  suspend fun add(outcome: PdfOutcome) {
    newIds += outcome.addedIds
    added += outcome.addedIds.size
    outcome.matchedIds.forEach { seen(it) }
  }

  /** Mail stays linked to a payment the user deleted, so [id] only counts while it is still there. */
  suspend fun seen(id: String) {
    if (id in newIds || id in savedIds) return
    if (pendingStore.pending.value.any { it.id == id } || paymentLog.getById(id) != null) savedIds += id
  }
}
