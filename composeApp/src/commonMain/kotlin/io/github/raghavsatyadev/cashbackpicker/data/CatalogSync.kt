package io.github.raghavsatyadev.cashbackpicker.data

import androidx.compose.runtime.Immutable
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

/** Lightweight version manifest returned by `GET /v1/manifest` before downloading the full payload. */
@Immutable
@Serializable
data class CatalogManifest(
  val catalogVersion: Int,
  /** A2UI schema version. */
  val a2uiVersion: Int = 0,
  val updatedOn: String = "",
  /** A2UI content version, addressing `/v1/a2ui`; null from a server without split bundles. */
  val a2uiRevision: Int? = null,
  /** Versions a static rules diff to [catalogVersion] exists for. */
  val rulesDiffFrom: List<Int> = emptyList(),
) {
  fun isNewerThan(local: CatalogVersions): Boolean =
    catalogVersion > local.catalogVersion ||
      (catalogVersion == local.catalogVersion && (a2uiRevision ?: a2uiVersion) > local.a2uiVersion)
}

/** Coarse progress stages surfaced in the empty-catalogue UI. */
enum class CatalogSyncStage {
  IDLE,
  FETCHING,
  VERIFYING,
  SAVING,
  DONE,
  FAILED,
}

@Immutable
data class CatalogSyncStatus(
  val stage: CatalogSyncStage = CatalogSyncStage.IDLE,
  val detail: String? = null,
  val catalogVersion: Int? = null,
) {
  val isRunning: Boolean
    get() =
      stage == CatalogSyncStage.FETCHING ||
        stage == CatalogSyncStage.VERIFYING ||
        stage == CatalogSyncStage.SAVING
}

/** What one trip to the catalogue server brought back. */
sealed interface CatalogFetch {
  /** A body whose Ed25519 signature the client already verified. */
  data class Fresh(val json: String, val signatureB64: String) : CatalogFetch

  data object UpToDate : CatalogFetch

  data class Failed(val reason: String) : CatalogFetch
}

/**
 * Talks to the catalogue Worker: proves the app is genuine (Key Attestation), downloads the signed
 * catalogue, and verifies its Ed25519 signature. Requests carry no user data.
 */
interface CatalogClient {
  /** Lightweight version check (`GET /v1/manifest`); returns null on error or unsupported server. */
  suspend fun fetchManifest(): CatalogManifest? = null

  suspend fun fetch(
    sinceVersion: Int,
    a2uiSinceVersion: Int = 0,
    onStage: suspend (CatalogSyncStage) -> Unit = {},
  ): CatalogFetch

  /** Rules-only bundle at [version] (`GET /v1/rules?v=`). */
  suspend fun fetchRules(version: Int, onStage: suspend (CatalogSyncStage) -> Unit = {}): CatalogFetch =
    CatalogFetch.Failed("http-404")

  /** Static rules diff (`GET /v1/rules/diff`). */
  suspend fun fetchRulesDelta(
    fromVersion: Int,
    toVersion: Int,
    onStage: suspend (CatalogSyncStage) -> Unit = {},
  ): CatalogFetch = CatalogFetch.Failed("http-404")

  /** A2UI templates alone at [version] (`GET /v1/a2ui?v=`). */
  suspend fun fetchA2ui(version: Int, onStage: suspend (CatalogSyncStage) -> Unit = {}): CatalogFetch =
    CatalogFetch.Failed("http-404")
}

enum class SyncOutcome {
  UPDATED,
  UP_TO_DATE,
  REJECTED,
  FAILED,
}

/**
 * One sync: reads `/v1/manifest`, then downloads only what moved: a static rules diff (or the
 * rules-only bundle) and, on its own, the A2UI bundle. A server without those routes gets the full
 * `/v1/catalog` download. Every body is Ed25519-verified and committed atomically to Room; any
 * failure or tamper leaves the last known good catalogue untouched.
 */
class CatalogSync(
  private val client: CatalogClient,
  private val currentVersions: suspend () -> CatalogVersions,
  private val accept: suspend (String, String) -> Boolean,
  private val acceptRules: suspend (String, String) -> Boolean = accept,
  private val acceptRulesDelta: suspend (String, String) -> Boolean = { _, _ -> false },
  private val acceptA2ui: suspend (String, String) -> Boolean = { _, _ -> false },
) {
  constructor(client: CatalogClient, repository: CatalogRepository) :
    this(
      client,
      repository::storedVersions,
      repository::accept,
      repository::acceptRules,
      repository::acceptRulesDelta,
      repository::acceptA2ui,
    )

  private val _status = MutableStateFlow(CatalogSyncStatus())
  val status: StateFlow<CatalogSyncStatus> = _status.asStateFlow()

  /**
   * Lightweight check against `GET /v1/manifest`. Returns true only when the server advertises a
   * newer catalogue or A2UI version than Room currently holds (or Room is empty).
   */
  suspend fun hasNewerOnServer(): Boolean {
    val local = currentVersions()
    if (local.catalogVersion <= 0) return true
    return manifestOrNull()?.isNewerThan(local) ?: false
  }

  suspend fun run(onStage: suspend (CatalogSyncStatus) -> Unit = {}): SyncOutcome {
    suspend fun emit(stage: CatalogSyncStage, detail: String? = null, version: Int? = null) {
      val next = CatalogSyncStatus(stage = stage, detail = detail, catalogVersion = version)
      _status.value = next
      onStage(next)
    }

    return try {
      sync { stage, detail, version -> emit(stage, detail, version) }
    } catch (e: CancellationException) {
      emit(CatalogSyncStage.IDLE)
      throw e
    } catch (e: Exception) {
      emit(CatalogSyncStage.FAILED, detail = e.message ?: "error")
      SyncOutcome.FAILED
    }
  }

  private suspend fun sync(emit: Emit): SyncOutcome {
    val local = currentVersions()
    emit(CatalogSyncStage.FETCHING, null, null)
    val manifest = manifestOrNull()
    if (manifest != null && local.catalogVersion > 0 && !manifest.isNewerThan(local)) {
      emit(CatalogSyncStage.DONE, null, local.catalogVersion)
      return SyncOutcome.UP_TO_DATE
    }
    if (manifest?.a2uiRevision != null && manifest.catalogVersion >= local.catalogVersion) {
      splitSync(manifest, manifest.a2uiRevision, local, emit)?.let { return it }
    }
    return fullSync(local, emit)
  }

  private suspend fun manifestOrNull(): CatalogManifest? =
    try {
      client.fetchManifest()
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      null
    }

  /** Downloads rules and A2UI separately; null means "use the full catalogue instead". */
  private suspend fun splitSync(manifest: CatalogManifest, a2uiRevision: Int, local: CatalogVersions, emit: Emit): SyncOutcome? {
    val onStage: suspend (CatalogSyncStage) -> Unit = { emit(it, null, null) }
    var updated = false

    if (manifest.catalogVersion > local.catalogVersion) {
      if (local.catalogVersion > 0 && local.catalogVersion in manifest.rulesDiffFrom) {
        // Any trouble with the diff falls through to the whole rules bundle.
        updated =
          try {
            val diff = client.fetchRulesDelta(local.catalogVersion, manifest.catalogVersion, onStage)
            diff is CatalogFetch.Fresh && save(diff, acceptRulesDelta, emit)
          } catch (e: CancellationException) {
            throw e
          } catch (_: Exception) {
            false
          }
      }
      if (!updated) {
        when (val rules = client.fetchRules(manifest.catalogVersion, onStage)) {
          is CatalogFetch.Fresh -> if (!save(rules, acceptRules, emit)) return rejected(emit)
          is CatalogFetch.Failed -> return if (rules.isHttp) null else failed(rules.reason, emit)
          CatalogFetch.UpToDate -> return null
        }
        updated = true
      }
    }

    if (a2uiRevision > local.a2uiVersion) {
      // New rates already saved count as an update; the templates are retried on the next sync.
      try {
        when (val a2ui = client.fetchA2ui(a2uiRevision, onStage)) {
          is CatalogFetch.Fresh ->
            if (save(a2ui, acceptA2ui, emit)) updated = true else if (!updated) return rejected(emit)
          is CatalogFetch.Failed -> if (!updated) return if (a2ui.isHttp) null else failed(a2ui.reason, emit)
          CatalogFetch.UpToDate -> Unit
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        if (!updated) throw e
      }
    }

    emit(CatalogSyncStage.DONE, null, currentVersions().catalogVersion)
    return if (updated) SyncOutcome.UPDATED else SyncOutcome.UP_TO_DATE
  }

  private suspend fun fullSync(local: CatalogVersions, emit: Emit): SyncOutcome =
    when (val result = client.fetch(local.catalogVersion, local.a2uiVersion) { emit(it, null, null) }) {
      is CatalogFetch.Fresh ->
        if (save(result, accept, emit)) {
          emit(CatalogSyncStage.DONE, null, currentVersions().catalogVersion)
          SyncOutcome.UPDATED
        } else {
          rejected(emit)
        }
      CatalogFetch.UpToDate -> {
        emit(CatalogSyncStage.DONE, null, local.catalogVersion.takeIf { it > 0 })
        SyncOutcome.UP_TO_DATE
      }
      is CatalogFetch.Failed -> failed(result.reason, emit)
    }

  private suspend fun save(fetch: CatalogFetch.Fresh, store: suspend (String, String) -> Boolean, emit: Emit): Boolean {
    emit(CatalogSyncStage.SAVING, null, null)
    return store(fetch.json, fetch.signatureB64)
  }

  private suspend fun rejected(emit: Emit): SyncOutcome {
    emit(CatalogSyncStage.FAILED, "rejected", null)
    return SyncOutcome.REJECTED
  }

  private suspend fun failed(reason: String, emit: Emit): SyncOutcome {
    emit(CatalogSyncStage.FAILED, reason, null)
    return SyncOutcome.FAILED
  }

  /** The server answered, but not with this bundle (no such route, or the catalogue just moved). */
  private val CatalogFetch.Failed.isHttp: Boolean
    get() = reason.startsWith("http-")
}

private typealias Emit = suspend (CatalogSyncStage, String?, Int?) -> Unit

/** Platform trigger to kick off an immediate catalogue sync. */
interface CatalogSyncTrigger {
  fun triggerSyncNow()
}

/** The platform's attesting client; Android uses AndroidKeyStore attestation. */
expect fun createCatalogClient(config: CatalogConfig, settings: com.russhwolf.settings.Settings): CatalogClient

/** Platform sync trigger; Android enqueues `CatalogSyncWorker` through WorkManager. */
expect fun org.koin.core.scope.Scope.createCatalogSyncTrigger(): CatalogSyncTrigger
