package io.github.raghavsatyadev.cashbackpicker.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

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

  private fun exportTree(): JsonObject = buildJsonObject {
    put("\$schema", SCHEMA_URL)
    put("schemaVersion", SCHEMA_VERSION)
    put("app", APP_ID)
    put("settings", json.encodeToJsonElement(AppSettings.serializer(), settings.settings.value))
    put("wallet", json.encodeToJsonElement(Wallet.serializer(), wallet.wallet.value))
  }

  /** Applies [text] and returns the result document as JSON. */
  fun importJson(text: String): String {
    val patch =
      try {
        json.parseToJsonElement(text).jsonObject
      } catch (e: Exception) {
        return result(emptyList(), emptyList(), listOf("Not a valid settings file: ${e.message}"))
      }
    val applied = mutableListOf<String>()
    val ignored = mutableListOf<String>()
    val errors = mutableListOf<String>()
    ignored += patch.keys - setOf("\$schema", "schemaVersion", "app", "settings", "wallet")
    val app = (patch["app"] as? JsonPrimitive)?.content ?: APP_ID
    if (app != APP_ID) return result(emptyList(), ignored, listOf("This file is for \"$app\""))

    val current = exportTree()
    applySection(
      "settings", patch, current, AppSettings.serializer(), setOf("reminders", "tracking"),
      applied, ignored, errors,
    ) { settings.replaceAll(it) }
    applySection(
      "wallet", patch, current, Wallet.serializer(), emptySet(), applied, ignored, errors,
    ) { wallet.replaceAll(it) }
    return result(applied, ignored, errors)
  }

  private fun <T> applySection(
    name: String,
    patch: JsonObject,
    current: JsonObject,
    serializer: KSerializer<T>,
    deepKeys: Set<String>,
    applied: MutableList<String>,
    ignored: MutableList<String>,
    errors: MutableList<String>,
    save: (T) -> Unit,
  ) {
    val part = patch[name] ?: return
    if (part !is JsonObject) {
      errors += "$name: must be an object"
      return
    }
    val base = current.getValue(name).jsonObject
    var acc = base
    // Each field is checked on its own, so one bad value doesn't block the rest.
    fun tryField(key: String, value: JsonElement, at: String) {
      val next = JsonObject(acc + (key to value))
      runCatching { json.decodeFromJsonElement(serializer, next) }
        .onSuccess {
          acc = next
          applied += at
        }
        .onFailure { errors += "$at: ${it.message?.lineSequence()?.firstOrNull()}" }
    }
    for ((key, value) in part) {
      val at = "$name.$key"
      val old = base[key]
      when {
        key !in base -> ignored += at
        key in deepKeys && old is JsonObject && value is JsonObject ->
          for ((sub, v) in value) {
            val inner = acc.getValue(key).jsonObject
            if (sub !in inner) ignored += "$at.$sub"
            else tryField(key, JsonObject(inner + (sub to v)), "$at.$sub")
          }
        else -> tryField(key, value, at)
      }
    }
    if (acc != base) save(json.decodeFromJsonElement(serializer, acc))
  }

  private fun result(applied: List<String>, ignored: List<String>, errors: List<String>): String =
    json.encodeToString(
      JsonObject.serializer(),
      buildJsonObject {
        put("ok", errors.isEmpty())
        put("applied", JsonArray(applied.map(::JsonPrimitive)))
        put("ignored", JsonArray(ignored.map(::JsonPrimitive)))
        put("errors", JsonArray(errors.map(::JsonPrimitive)))
      },
    )

  private companion object {
    const val SCHEMA_VERSION = 1
    const val APP_ID = "cashbackpicker"
    const val SCHEMA_URL =
      "https://raw.githubusercontent.com/raghavsatyadev/CashbackPicker/master/docs/settings.schema.json"

    val json = Json(appJson) {
      encodeDefaults = true
      explicitNulls = true
      prettyPrint = true
    }
  }
}
