package io.github.raghavsatyadev.cashbackpicker.data

import io.github.raghavsatyadev.appkit.settings.SettingsImportResult
import io.github.raghavsatyadev.appkit.settings.SettingsTransferEnvelope
import io.github.raghavsatyadev.appkit.settings.applySection
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * The user's settings and wallet as one JSON document, so an AI agent can read or set all of them
 * at once. The format is published as `docs/settings.schema.json`; see `docs/agent-settings.md`.
 *
 * Import is a patch: only the fields present change. `settings` (with its `reminders` and
 * `tracking` objects) merges field by field; each `wallet` field present replaces that whole list
 * or map. A field whose value does not fit is reported and skipped; the rest still apply.
 */
class SettingsTransfer(private val settings: SettingsStore, private val wallet: WalletStore) {

  fun exportJson(): String = json.encodeToString(JsonObject.serializer(), exportTree())

  private fun exportTree(): JsonObject =
    envelope.wrap(
      mapOf(
        "settings" to json.encodeToJsonElement(AppSettings.serializer(), settings.settings.value),
        "wallet" to json.encodeToJsonElement(Wallet.serializer(), wallet.wallet.value),
      )
    )

  /** Applies [text] and returns the result document as JSON. */
  fun importJson(text: String): String {
    val patch =
      try {
        json.parseToJsonElement(text).jsonObject
      } catch (e: Exception) {
        return SettingsImportResult.failure("Not a valid settings file: ${e.message}").toJson()
      }
    val result = SettingsImportResult.Builder()
    envelope.body(patch).keys.filter { it !in SECTIONS }.forEach { result.ignored(it) }
    envelope.checkApp(patch)?.let { return SettingsImportResult.failure(it).toJson() }

    val current = exportTree()
    applySection(
      "settings", patch, current, AppSettings.serializer(), result, json,
      deepKeys = setOf("reminders", "tracking"),
    ) { settings.replaceAll(it) }
    applySection("wallet", patch, current, Wallet.serializer(), result, json) {
      wallet.replaceAll(it)
    }
    return result.build().toJson()
  }

  private companion object {
    val SECTIONS = setOf("settings", "wallet")

    val envelope =
      SettingsTransferEnvelope(
        appId = "cashbackpicker",
        schemaUrl =
          "https://raw.githubusercontent.com/raghavsatyadev/CashbackPicker/master/docs/settings.schema.json",
      )

    val json = Json(appJson) {
      encodeDefaults = true
      explicitNulls = true
      prettyPrint = true
    }
  }
}
