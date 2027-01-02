package io.github.raghavsatyadev.cashbackpicker.data

import androidx.compose.runtime.Immutable
import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.cashbackpicker.a2ui.A2UI_SCHEMA_VERSION
import io.github.raghavsatyadev.cashbackpicker.a2ui.A2uiCardDetailTemplate
import io.github.raghavsatyadev.cashbackpicker.a2ui.A2uiCardFaceTemplate
import io.github.raghavsatyadev.cashbackpicker.a2ui.A2uiCatalogBundle
import io.github.raghavsatyadev.cashbackpicker.a2ui.A2uiValidator
import io.github.raghavsatyadev.cashbackpicker.data.db.CatalogDao
import io.github.raghavsatyadev.cashbackpicker.data.db.CatalogDiffEntity
import io.github.raghavsatyadev.cashbackpicker.data.db.assembleCatalogFromDb
import io.github.raghavsatyadev.cashbackpicker.data.db.toDbSnapshot
import io.github.raghavsatyadev.cashbackpicker.data.db.toTemplateEntities
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.CatalogDiff
import io.github.raghavsatyadev.cashbackpicker.rules.RulesDelta
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable

/** Lifecycle state of the Room-backed server catalogue. */
@Immutable
sealed interface CatalogLoadState {
  data object Loading : CatalogLoadState

  data object Empty : CatalogLoadState

  data class Ready(val catalog: Catalog) : CatalogLoadState
}

/** Persisted versions of both the card catalogue and its signed A2UI bundle. */
@Immutable
data class CatalogVersions(val catalogVersion: Int, val a2uiVersion: Int)

/** The signed body of `GET /v1/a2ui`. */
@Serializable
private data class A2uiDownload(val type: String, val version: Int, val a2ui: A2uiCatalogBundle)

/** Picks whether a verified server catalogue may replace the currently stored one. */
object CatalogChoice {
  /**
   * A verified download replaces [current] only when it parses, has at least one card, has a
   * positive version, and advances the catalogue version, or keeps it and advances the A2UI schema
   * or content version (monotonic version guard).
   */
  fun accept(current: Catalog?, downloaded: String): Catalog? {
    val parsed = runCatching { appJson.decodeFromString(Catalog.serializer(), downloaded) }.getOrNull() ?: return null
    if (parsed.version < 1 || parsed.cards.isEmpty()) return null
    val currentVersion = current?.version ?: 0
    val currentA2ui = current?.a2ui?.schemaVersion ?: 0
    val nextA2ui = parsed.a2ui?.schemaVersion ?: 0
    val newerCatalog = parsed.version > currentVersion
    // Without its own `a2uiVersion`, a catalogue's templates are versioned with it (as the server does).
    val revision = if (parsed.a2ui == null) 0 else parsed.a2uiVersion.takeIf { it > 0 } ?: parsed.version
    val newerA2uiSameCatalog =
      parsed.version == currentVersion && (nextA2ui > currentA2ui || revision > (current?.a2uiVersion ?: 0))
    return parsed.copy(a2uiVersion = revision).takeIf { newerCatalog || newerA2uiSameCatalog }
  }
}

/**
 * Server-only card and app catalogue persisted in Room KMP (`catalog_meta`, `cards`, `reward_rules`,
 * `a2ui_templates`). No `rules.json` is bundled in the APK: first launch syncs from the Ed25519-
 * signed catalogue server and subsequent launches work fully offline from Room.
 */
class CatalogRepository(
  private val settings: Settings,
  private val catalogDao: CatalogDao,
  /** The user's own cards are merged in, so every screen sees them like catalogue cards. */
  private val wallet: StateFlow<Wallet> = MutableStateFlow(Wallet()),
) {
  private val mutex = Mutex()
  private val current = MutableStateFlow<Catalog?>(null)
  private val _loadState = MutableStateFlow<CatalogLoadState>(CatalogLoadState.Loading)
  private var loadedFromDb = false
  private val diffSlot = JsonSlot(settings, DIFF_KEY, CatalogDiff.serializer().nullable, null)

  /** Current persistence state: `Loading`, `Empty` (needs initial sync), or `Ready`. */
  val loadState: StateFlow<CatalogLoadState> = _loadState.asStateFlow()

  /** Changes from the last accepted download; null once seen. */
  val pendingDiff: StateFlow<CatalogDiff?> = diffSlot.flow

  /** The catalogue already loaded in memory (with custom cards), or null before first sync/load. */
  fun currentCatalog(): Catalog? = current.value?.withCustom(wallet.value.customCards)

  /** Emits the catalogue once persisted in Room, then again on each newer download or card edit. */
  val catalogs: Flow<Catalog> = flow {
    rawOrNull()
    emitAll(
      combine(current.filterNotNull(), wallet.map { it.customCards }.distinctUntilChanged()) { c, custom ->
        c.withCustom(custom)
      }
    )
  }

  /**
   * Like [catalogs], but emits [EMPTY_CATALOG] (merged with user [Wallet.customCards]) whenever Room
   * has not synced yet, and re-emits live on offline custom-card edits.
   */
  val catalogsOrEmpty: Flow<Catalog> =
    flow {
        rawOrNull()
        emitAll(
          combine(current, wallet.map { it.customCards }.distinctUntilChanged()) { c, custom ->
            (c ?: EMPTY_CATALOG).withCustom(custom)
          }
        )
      }
      .distinctUntilChanged()

  /** The catalogue with the user's own cards, or an empty placeholder if Room has not synced yet. */
  suspend fun catalog(): Catalog = (rawOrNull() ?: EMPTY_CATALOG).withCustom(wallet.value.customCards)

  /** Persisted server catalogue version in Room, or 0 when Room is empty. */
  suspend fun storedVersion(): Int = rawOrNull()?.version ?: 0

  /** Persisted catalogue & A2UI versions in Room (both 0 when Room is empty). */
  suspend fun storedVersions(): CatalogVersions {
    val c = rawOrNull() ?: return CatalogVersions(0, 0)
    return CatalogVersions(c.version, c.a2uiVersion)
  }

  /** Validated A2UI card face template for [cardId] (or default), or null to use native `CardArt`. */
  fun faceTemplateFor(cardId: String?): A2uiCardFaceTemplate? {
    val bundle = current.value?.a2ui ?: return null
    val raw = (cardId?.let { bundle.cardFaces[it] } ?: bundle.cardFaces[DEFAULT_TEMPLATE_KEY])
    return A2uiValidator.validateFace(raw)
  }

  /** Validated A2UI detail template for [cardId] (or default), or null to use native detail layout. */
  fun detailTemplateFor(cardId: String?): A2uiCardDetailTemplate? {
    val bundle = current.value?.a2ui ?: return null
    val raw = (cardId?.let { bundle.cardDetails[it] } ?: bundle.cardDetails[DEFAULT_TEMPLATE_KEY])
    return A2uiValidator.validateDetail(raw)
  }

  private suspend fun rawOrNull(): Catalog? = mutex.withLock { loadedLocked() }

  /** Loads the catalogue from Room once; caller must hold [mutex]. */
  private suspend fun loadedLocked(): Catalog? {
    if (loadedFromDb) return current.value
    val fromDb = readFromDb()
    loadedFromDb = true
    current.value = fromDb
    _loadState.value = if (fromDb != null) CatalogLoadState.Ready(fromDb) else CatalogLoadState.Empty
    return fromDb
  }

  private suspend fun readFromDb(): Catalog? {
    val meta = catalogDao.getMeta() ?: return null
    val cards = catalogDao.getAllCards()
    if (cards.isEmpty()) return null
    val rules = catalogDao.getAllRules()
    val templates = catalogDao.getAllTemplates()
    return assembleCatalogFromDb(meta, cards, rules, templates)
  }

  /**
   * Atomically persists a signature-verified catalogue [json] to Room when it parses, has cards,
   * and has a strictly newer version than what is already stored. Returns true when accepted.
   */
  suspend fun accept(json: String, signatureB64: String? = null): Boolean =
    mutex.withLock {
      val old = loadedLocked()
      val next = CatalogChoice.accept(old, json) ?: return@withLock false
      val snapshot = next.toDbSnapshot(syncedAtMs = now(), signatureB64 = signatureB64)
      catalogDao.replaceCatalog(
        meta = snapshot.meta,
        cards = snapshot.cards,
        rules = snapshot.rules,
        templates = snapshot.templates,
      )
      publishLocked(old, next)
      true
    }

  /** Like [accept] for the rules-only bundle of `/v1/rules`: the stored A2UI templates stay. */
  suspend fun acceptRules(json: String, signatureB64: String): Boolean =
    mutex.withLock {
      val old = loadedLocked()
      val parsed = runCatching { appJson.decodeFromString(Catalog.serializer(), json) }.getOrNull() ?: return@withLock false
      if (parsed.version <= (old?.version ?: 0) || parsed.cards.isEmpty()) return@withLock false
      val next = parsed.copy(a2ui = old?.a2ui, a2uiVersion = old?.a2uiVersion ?: 0)
      val snapshot = next.toDbSnapshot(syncedAtMs = now(), signatureB64 = signatureB64)
      catalogDao.replaceRulesOnly(snapshot.meta, snapshot.cards, snapshot.rules)
      publishLocked(old, next)
      true
    }

  /** Applies a `/v1/rules/diff` body to the stored catalogue; false when it doesn't fit. */
  suspend fun acceptRulesDelta(json: String, signatureB64: String): Boolean =
    mutex.withLock {
      val old = loadedLocked() ?: return@withLock false
      val delta = runCatching { appJson.decodeFromString(RulesDelta.serializer(), json) }.getOrNull() ?: return@withLock false
      val next = runCatching { delta.applyTo(old) }.getOrNull() ?: return@withLock false
      val nowMs = now()
      val snapshot = next.toDbSnapshot(syncedAtMs = nowMs, signatureB64 = signatureB64)
      val upserted = delta.upsertCards.mapTo(HashSet()) { it.id }
      catalogDao.applyRulesDelta(
        meta = snapshot.meta,
        upsertCards = snapshot.cards.filter { it.id in upserted },
        upsertRules = snapshot.rules.filter { it.cardId in upserted },
        removeCardIds = delta.removeCardIds,
        cardOrder = delta.cardOrder,
        diffEntity =
          CatalogDiffEntity(
            key = "${delta.fromVersion}->${delta.toVersion}",
            fromVersion = delta.fromVersion,
            toVersion = delta.toVersion,
            appliedAtMs = nowMs,
            payloadJson = json,
            signatureB64 = signatureB64,
          ),
      )
      publishLocked(old, next)
      true
    }

  /** Replaces the A2UI templates with a newer `/v1/a2ui` bundle; needs a stored catalogue. */
  suspend fun acceptA2ui(json: String, signatureB64: String): Boolean =
    mutex.withLock {
      val old = loadedLocked() ?: return@withLock false
      val download = runCatching { appJson.decodeFromString(A2uiDownload.serializer(), json) }.getOrNull() ?: return@withLock false
      val usable = download.type == "a2ui" && download.a2ui.schemaVersion == A2UI_SCHEMA_VERSION
      if (!usable || download.version <= old.a2uiVersion) return@withLock false
      catalogDao.replaceA2uiOnly(download.version, signatureB64, download.a2ui.toTemplateEntities(now()))
      publishLocked(old, old.copy(a2ui = download.a2ui, a2uiVersion = download.version))
      true
    }

  @OptIn(ExperimentalTime::class)
  private fun now(): Long = Clock.System.now().toEpochMilliseconds()

  /** Records what changed for the banner and publishes [next]; caller must hold [mutex]. */
  private fun publishLocked(old: Catalog?, next: Catalog) {
    if (old != null) {
      val diff = CatalogDiff.between(old, next)
      if (!diff.isEmpty) diffSlot.update { diff }
    }
    current.value = next
    _loadState.value = CatalogLoadState.Ready(next)
  }

  fun dismissDiff() = diffSlot.update { null }

  companion object {
    const val DEFAULT_TEMPLATE_KEY = "default"
    private const val DIFF_KEY = "catalog.diff.v1"
    private val OFFLINE_UPI_APPS =
      listOf(
        io.github.raghavsatyadev.cashbackpicker.rules.PayApp("gpay", "Google Pay", listOf("com.google.android.apps.nbu.paisa.user"), listOf("google pay", "gpay")),
        io.github.raghavsatyadev.cashbackpicker.rules.PayApp("phonepe", "PhonePe", listOf("com.phonepe.app"), listOf("phonepe")),
        io.github.raghavsatyadev.cashbackpicker.rules.PayApp("paytm", "Paytm", listOf("net.one97.paytm"), listOf("paytm")),
        io.github.raghavsatyadev.cashbackpicker.rules.PayApp("bhim", "BHIM", listOf("in.org.npci.upiapp"), listOf("bhim")),
        io.github.raghavsatyadev.cashbackpicker.rules.PayApp("cred", "CRED", listOf("com.dreamplug.androidapp"), listOf("cred")),
        io.github.raghavsatyadev.cashbackpicker.rules.PayApp("amazonpay", "Amazon Pay", listOf("in.amazon.mShop.android.shopping"), listOf("amazon")),
        io.github.raghavsatyadev.cashbackpicker.rules.PayApp("mobikwik", "MobiKwik", listOf("com.mobikwik_new"), listOf("mobikwik")),
        io.github.raghavsatyadev.cashbackpicker.rules.PayApp("tataneu", "Tata Neu", listOf("com.tatadigital.tcp"), listOf("tata neu", "neu")),
        io.github.raghavsatyadev.cashbackpicker.rules.PayApp("kiwi", "Kiwi", listOf("in.gokiwi.kiwitpap"), listOf("kiwi")),
        io.github.raghavsatyadev.cashbackpicker.rules.PayApp("supermoney", "super.money", listOf("money.super.payments"), listOf("super.money", "supermoney")),
        io.github.raghavsatyadev.cashbackpicker.rules.PayApp("pop", "POP UPI", listOf("com.popclub.android"), listOf("pop", "pop upi", "popclub")),
      )
    val EMPTY_CATALOG = Catalog(version = 0, updatedOn = "", cards = emptyList(), apps = OFFLINE_UPI_APPS)
  }
}
