package io.github.raghavsatyadev.cashbackpicker.track

import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.cashbackpicker.data.JsonSlot
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.builtins.ListSerializer

/**
 * Alerts waiting for "Is this yours?", newest first. Each keeps its alert text only until it is
 * logged or dismissed (see [PendingTxn.text]).
 */
class PendingStore(settings: Settings) {
  private val slot = JsonSlot(settings, "pending.v1", ListSerializer(PendingTxn.serializer()), emptyList())
  val pending: StateFlow<List<PendingTxn>> = slot.flow

  fun add(t: PendingTxn) = slot.update { (listOf(t) + it).sortedByDescending { p -> p.atEpochMs }.take(MAX_KEPT) }

  fun update(id: String, transform: (PendingTxn) -> PendingTxn) = slot.update { list ->
    list.map { if (it.id == id) transform(it) else it }
  }

  fun remove(id: String) = slot.update { list -> list.filterNot { it.id == id } }

  /** Drops every alert matching [predicate] and returns how many there were. */
  fun removeWhere(predicate: (PendingTxn) -> Boolean): Int {
    val ids = pending.value.filter(predicate).map { it.id }.toSet()
    if (ids.isNotEmpty()) slot.update { list -> list.filterNot { it.id in ids } }
    return ids.size
  }

  fun removeFrom(source: PaymentSource) = slot.update { list -> list.filterNot { it.source == source } }

  /** Restore: swaps the whole review queue. */
  fun replaceAll(list: List<PendingTxn>) = slot.update { list.sortedByDescending { it.atEpochMs }.take(MAX_KEPT) }

  private companion object {
    const val MAX_KEPT = 200
  }
}
