package io.github.raghavsatyadev.cashbackpicker

import android.content.Context
import io.github.raghavsatyadev.cashbackpicker.data.CatalogClient
import io.github.raghavsatyadev.cashbackpicker.data.CatalogFetch
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Card list packed inside the "Cashback Lab" APK. The live catalogue server only serves the real
 * app's package, so the side-by-side build reads its own copy (a snapshot, no live updates).
 */
class LabCatalogClient(private val context: Context) : CatalogClient {
  override suspend fun fetch(
    sinceVersion: Int,
    a2uiSinceVersion: Int,
    onStage: suspend (CatalogSyncStage) -> Unit,
  ): CatalogFetch =
    withContext(Dispatchers.IO) {
      val json = context.assets.open(ASSET).bufferedReader().use { it.readText() }
      if (sinceVersion >= JSONObject(json).getInt("version")) CatalogFetch.UpToDate
      else CatalogFetch.Fresh(json, signatureB64 = "")
    }

  companion object {
    private const val ASSET = "lab-catalog.json"

    /** Only the Lab build (src/GitRelease/assets) carries the file. */
    fun isPacked(context: Context): Boolean = context.assets.list("").orEmpty().contains(ASSET)
  }
}
