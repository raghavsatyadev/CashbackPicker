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
  val a2uiVersion: Int = 0,
  val updatedOn: String = "",
) {
  fun isNewerThan(local: CatalogVersions): Boolean =
    catalogVersion > local.catalogVersion ||
      (catalogVersion == local.catalogVersion && a2uiVersion > local.a2uiVersion)
}

/** Coarse progress stages surfaced in the empty-catalogue UI and API 36+ Live Update notification. */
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
}

enum class SyncOutcome {
  UPDATED,
  UP_TO_DATE,
  REJECTED,
  FAILED,
}

/**
 * One sync: checks the lightweight `/v1/manifest` first, and only when the server has a newer
 * catalogue or A2UI version does it download the full Ed25519-signed payload, verify it, and
 * commit atomically to Room. Any failure or tamper leaves the last known good catalogue untouched.
 */
class CatalogSync(
  private val client: CatalogClient,
  private val currentVersions: suspend () -> CatalogVersions,
  private val accept: suspend (String, String) -> Boolean,
) {
  constructor(client: CatalogClient, repository: CatalogRepository) :
    this(client, repository::storedVersions, repository::accept)

  private val _status = MutableStateFlow(CatalogSyncStatus())
  val status: StateFlow<CatalogSyncStatus> = _status.asStateFlow()

  /**
   * Lightweight check against `GET /v1/manifest`. Returns true only when the server advertises a
   * newer catalogue or A2UI version than Room currently holds (or Room is empty).
   */
  suspend fun hasNewerOnServer(): Boolean {
    val local = currentVersions()
    if (local.catalogVersion <= 0) return true
    val manifest =
      try {
        client.fetchManifest()
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        null
      } ?: return false
    return manifest.isNewerThan(local)
  }

  suspend fun run(onStage: suspend (CatalogSyncStatus) -> Unit = {}): SyncOutcome {
    suspend fun emit(stage: CatalogSyncStage, detail: String? = null, version: Int? = null) {
      val next = CatalogSyncStatus(stage = stage, detail = detail, catalogVersion = version)
      _status.value = next
      onStage(next)
    }

    val local = currentVersions()
    emit(CatalogSyncStage.FETCHING)
    if (local.catalogVersion > 0) {
      val manifest =
        try {
          client.fetchManifest()
        } catch (e: CancellationException) {
          emit(CatalogSyncStage.IDLE)
          throw e
        } catch (_: Exception) {
          null
        }
      if (manifest != null && !manifest.isNewerThan(local)) {
        emit(CatalogSyncStage.DONE, version = local.catalogVersion)
        return SyncOutcome.UP_TO_DATE
      }
    }

    val result =
      try {
        client.fetch(local.catalogVersion, local.a2uiVersion) { stage -> emit(stage) }
      } catch (e: CancellationException) {
        emit(CatalogSyncStage.IDLE)
        throw e
      } catch (e: Exception) {
        CatalogFetch.Failed(e.message ?: "error")
      }

    return when (result) {
      is CatalogFetch.Fresh -> {
        emit(CatalogSyncStage.SAVING)
        val saved =
          try {
            accept(result.json, result.signatureB64)
          } catch (e: CancellationException) {
            emit(CatalogSyncStage.IDLE)
            throw e
          } catch (e: Exception) {
            emit(CatalogSyncStage.FAILED, detail = e.message ?: "save-error")
            return SyncOutcome.FAILED
          }
        if (saved) {
          emit(CatalogSyncStage.DONE, version = currentVersions().catalogVersion)
          SyncOutcome.UPDATED
        } else {
          emit(CatalogSyncStage.FAILED, detail = "rejected")
          SyncOutcome.REJECTED
        }
      }
      CatalogFetch.UpToDate -> {
        emit(CatalogSyncStage.DONE, version = local.catalogVersion.takeIf { it > 0 })
        SyncOutcome.UP_TO_DATE
      }
      is CatalogFetch.Failed -> {
        emit(CatalogSyncStage.FAILED, detail = result.reason)
        SyncOutcome.FAILED
      }
    }
  }
}

/** Platform trigger to kick off an immediate foreground/background catalogue sync. */
interface CatalogSyncTrigger {
  fun triggerSyncNow()
}

/** The platform's attesting client; Android uses AndroidKeyStore attestation. */
expect fun createCatalogClient(config: CatalogConfig, settings: com.russhwolf.settings.Settings): CatalogClient

/** Platform sync trigger; Android launches `CatalogSyncService` (dataSync FGS) or WorkManager fallback. */
expect fun org.koin.core.scope.Scope.createCatalogSyncTrigger(): CatalogSyncTrigger
