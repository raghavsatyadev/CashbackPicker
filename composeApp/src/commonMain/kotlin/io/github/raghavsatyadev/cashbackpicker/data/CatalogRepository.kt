package io.github.raghavsatyadev.cashbackpicker.data

import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.CatalogDiff
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.nullable

/** Picks which catalogue to use and whether a downloaded one may replace it. Pure, host-tested. */
object CatalogChoice {
  /** The stored download wins only while it is at least as new as the bundled file. */
  fun pick(bundled: Catalog, stored: Catalog?): Catalog =
    if (stored != null && stored.version >= bundled.version && stored.cards.isNotEmpty()) stored else bundled

  /** A download replaces [current] only when it parses, has cards and is strictly newer. */
  fun accept(current: Catalog, downloaded: String): Catalog? =
    runCatching { appJson.decodeFromString(Catalog.serializer(), downloaded) }
      .getOrNull()
      ?.takeIf { it.version > current.version && it.cards.isNotEmpty() }
}

/**
 * The card and app catalogue: the bundled `files/rules.json`, replaced by a newer signed download
 * from the catalogue server once one has been accepted. Keeps the last change list until the user
 * dismisses it.
 */
class CatalogRepository(
  private val settings: Settings,
  private val bundled: suspend () -> String = { Res.readBytes("files/rules.json").decodeToString() },
) {
  private val mutex = Mutex()
  private val current = MutableStateFlow<Catalog?>(null)
  private val diffSlot = JsonSlot(settings, DIFF_KEY, CatalogDiff.serializer().nullable, null)

  /** Changes from the last accepted download; null once seen. */
  val pendingDiff: StateFlow<CatalogDiff?> = diffSlot.flow

  /** The catalogue now, then each newer one as it is accepted. */
  val catalogs: Flow<Catalog> = flow {
    catalog()
    emitAll(current.filterNotNull())
  }

  suspend fun catalog(): Catalog =
    mutex.withLock {
      current.value
        ?: run {
          val base = appJson.decodeFromString(Catalog.serializer(), bundled())
          val stored =
            settings.getStringOrNull(REMOTE_KEY)?.let {
              runCatching { appJson.decodeFromString(Catalog.serializer(), it) }.getOrNull()
            }
          CatalogChoice.pick(base, stored).also { current.value = it }
        }
    }

  /** Stores [json] when it is a newer catalogue. Returns true when it was taken. */
  suspend fun accept(json: String): Boolean {
    val old = catalog()
    return mutex.withLock {
      val next = CatalogChoice.accept(old, json) ?: return@withLock false
      settings.putString(REMOTE_KEY, json)
      val diff = CatalogDiff.between(old, next)
      if (!diff.isEmpty) diffSlot.update { diff }
      current.value = next
      true
    }
  }

  fun dismissDiff() = diffSlot.update { null }

  private companion object {
    const val REMOTE_KEY = "catalog.remote.v1"
    const val DIFF_KEY = "catalog.diff.v1"
  }
}
