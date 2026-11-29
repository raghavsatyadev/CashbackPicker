package io.github.raghavsatyadev.cashbackpicker.surfaces

import io.github.raghavsatyadev.cashbackpicker.data.AppSettings

/**
 * What a shortcut, the Quick Settings tile or the widget asked for. Outside callers can only pick
 * one of these; nothing they send is passed on to another app.
 */
enum class EntryAction(val id: String) {
  SCAN("scan"),
  PASTE("paste"),
  PHOTO("photo");

  companion object {
    /** Null for anything we don't know, so a stray intent does nothing. */
    fun parse(id: String?): EntryAction? = id?.let { raw -> entries.firstOrNull { it.id == raw.trim().lowercase() } }
  }
}

/** Clipboard text worth opening as a UPI link. */
object PasteCheck {
  fun upiText(clip: String?): String? = clip?.trim()?.takeIf { it.isNotEmpty() && it.contains("pay", ignoreCase = true) }
}

/** Ask once about the Quick Settings tile, after the third successful scan. */
object TilePrompt {
  const val AFTER_SCANS = 3

  fun shouldAsk(settings: AppSettings, canRequest: Boolean): Boolean =
    canRequest && !settings.tilePrompted && settings.scanCount >= AFTER_SCANS
}
