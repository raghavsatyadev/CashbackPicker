package io.github.raghavsatyadev.cashbackpicker.data

import androidx.compose.runtime.Immutable
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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
  suspend fun fetch(
    sinceVersion: Int,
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
 * One sync: asks the server for anything newer than Room's stored version, verifies the Ed25519
 * signature, and commits atomically to Room. Any failure or tamper leaves the last known good
 * catalogue untouched.
 */
class CatalogSync(
  private val client: CatalogClient,
  private val currentVersion: suspend () -> Int,
  private val accept: suspend (String, String) -> Boolean,
) {
  constructor(client: CatalogClient, repository: CatalogRepository) :
    this(client, repository::storedVersion, repository::accept)

  private val _status = MutableStateFlow(CatalogSyncStatus())
  val status: StateFlow<CatalogSyncStatus> = _status.asStateFlow()

  suspend fun run(onStage: suspend (CatalogSyncStatus) -> Unit = {}): SyncOutcome {
    suspend fun emit(stage: CatalogSyncStage, detail: String? = null, version: Int? = null) {
      val next = CatalogSyncStatus(stage = stage, detail = detail, catalogVersion = version)
      _status.value = next
      onStage(next)
    }

    val since = currentVersion()
    emit(CatalogSyncStage.FETCHING)
    val result =
      try {
        client.fetch(since) { stage -> emit(stage) }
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
          emit(CatalogSyncStage.DONE, version = currentVersion())
          SyncOutcome.UPDATED
        } else {
          emit(CatalogSyncStage.FAILED, detail = "rejected")
          SyncOutcome.REJECTED
        }
      }
      CatalogFetch.UpToDate -> {
        emit(CatalogSyncStage.DONE, version = since.takeIf { it > 0 })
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
