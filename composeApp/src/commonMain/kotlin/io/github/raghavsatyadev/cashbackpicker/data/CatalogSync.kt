package io.github.raghavsatyadev.cashbackpicker.data

import kotlin.coroutines.cancellation.CancellationException

/** What one trip to the catalogue server brought back. */
sealed interface CatalogFetch {
  /** A body whose signature the client already checked. */
  data class Fresh(val json: String) : CatalogFetch

  data object UpToDate : CatalogFetch

  data class Failed(val reason: String) : CatalogFetch
}

/**
 * Talks to the catalogue Worker: proves the app is genuine (Key Attestation), then downloads the
 * signed catalogue. Requests carry the attestation chain and a version number, never user data.
 */
interface CatalogClient {
  suspend fun fetch(sinceVersion: Int): CatalogFetch
}

enum class SyncOutcome { UPDATED, UP_TO_DATE, REJECTED, FAILED }

/**
 * One sync: ask for anything newer than what the app uses now, and hand a verified body to the
 * repository, which keeps it only when it parses, is newer and has cards. Any failure leaves the
 * current (stored or bundled) catalogue in place.
 */
class CatalogSync(
  private val client: CatalogClient,
  private val currentVersion: suspend () -> Int,
  private val accept: suspend (String) -> Boolean,
) {
  constructor(client: CatalogClient, repository: CatalogRepository) :
    this(client, { repository.catalog().version }, repository::accept)

  suspend fun run(): SyncOutcome {
    val since = currentVersion()
    val r =
      try {
        client.fetch(since)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        CatalogFetch.Failed(e.message ?: "error")
      }
    return when (r) {
      is CatalogFetch.Fresh -> if (accept(r.json)) SyncOutcome.UPDATED else SyncOutcome.REJECTED
      CatalogFetch.UpToDate -> SyncOutcome.UP_TO_DATE
      is CatalogFetch.Failed -> SyncOutcome.FAILED
    }
  }
}

/** The platform's attesting client; Android uses AndroidKeyStore attestation. */
expect fun createCatalogClient(config: CatalogConfig, settings: com.russhwolf.settings.Settings): CatalogClient
