package io.github.raghavsatyadev.cashbackpicker.track

import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.cashbackpicker.data.JsonSlot
import kotlinx.serialization.Serializable

@Serializable
data class StatementSampleList(val items: List<LockedStatement> = emptyList())

/**
 * Where in Gmail the newest password-protected statement of each card is, to test a new password on once none is locked.
 * Holds the mail's id and file name, never its text.
 */
class StatementSamples(settings: Settings) {
  private val slot = JsonSlot(settings, "gmail.statement_samples.v1", StatementSampleList.serializer(), StatementSampleList())

  val items: List<LockedStatement> get() = slot.flow.value.items

  /** Keeps [item] unless a newer statement of the same card is known. */
  fun remember(item: LockedStatement) {
    val known = items.firstOrNull { it.isSameCard(item) }
    if (known != null && (known == item || known.atEpochMs > item.atEpochMs)) return
    slot.update { cur -> StatementSampleList((cur.items.filterNot { it.isSameCard(item) } + item).sortedByDescending { it.atEpochMs }) }
  }

  fun forget(item: LockedStatement) = slot.update { cur -> StatementSampleList(cur.items - item) }

  fun clear() = slot.update { StatementSampleList() }

  private fun LockedStatement.isSameCard(other: LockedStatement) = bankKey == other.bankKey && cardEnding == other.cardEnding
}
