package io.github.raghavsatyadev.cashbackpicker.data

import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.CatalogDiff
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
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
  /** The user's own cards are merged in, so every screen sees them like catalogue cards. */
  private val wallet: StateFlow<Wallet> = MutableStateFlow(Wallet()),
  private val bundled: suspend () -> String = { Res.readBytes("files/rules.json").decodeToString() },
) {
  private val mutex = Mutex()
  private val current = MutableStateFlow<Catalog?>(null)
  private val diffSlot = JsonSlot(settings, DIFF_KEY, CatalogDiff.serializer().nullable, null)

  /** Changes from the last accepted download; null once seen. */
  val pendingDiff: StateFlow<CatalogDiff?> = diffSlot.flow

  /** The catalogue already loaded in memory (with custom cards), or null before first load. */
  fun currentCatalog(): Catalog? = current.value?.withCustom(wallet.value.customCards)

  /** The catalogue now (with the user's cards), then again on each newer download or card edit. */
  val catalogs: Flow<Catalog> = flow {
    raw()
    emitAll(
      combine(current.filterNotNull(), wallet.map { it.customCards }.distinctUntilChanged()) { c, custom ->
        c.withCustom(custom)
      }
    )
  }

  /** The catalogue with the user's own cards. */
  suspend fun catalog(): Catalog = raw().withCustom(wallet.value.customCards)

  /** Bundled or downloaded catalogue only; versions and change lists never see custom cards. */
  private suspend fun raw(): Catalog = mutex.withLock { loadedLocked() }

  /** Same as [raw]; the caller must hold [mutex]. */
  private suspend fun loadedLocked(): Catalog =
    current.value
      ?: run {
        val base = appJson.decodeFromString(Catalog.serializer(), bundled())
        val stored =
          settings.getStringOrNull(REMOTE_KEY)?.let {
            runCatching { appJson.decodeFromString(Catalog.serializer(), it) }.getOrNull()
          }
        CatalogChoice.pick(base, stored).also { current.value = it }
      }

  /** Stores [json] when it is a newer catalogue. Returns true when it was taken. */
  suspend fun accept(json: String): Boolean {
    return mutex.withLock {
      // Read the current catalogue inside the lock, so overlapping accepts compare against each other.
      val old = loadedLocked()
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
