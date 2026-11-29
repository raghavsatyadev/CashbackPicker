package io.github.raghavsatyadev.cashbackpicker.surfaces

import android.content.Context
import android.content.Intent

/**
 * Intents for the tile, widget and static shortcuts (res/xml/shortcuts.xml uses the same action
 * strings). They name MainActivity explicitly; MainActivity maps the action to a closed
 * [EntryAction] and reads nothing else from the intent.
 */
object EntryIntents {
  const val ACTION_SCAN = "io.github.raghavsatyadev.cashbackpicker.action.SCAN"
  const val ACTION_PASTE = "io.github.raghavsatyadev.cashbackpicker.action.PASTE"
  const val ACTION_PHOTO = "io.github.raghavsatyadev.cashbackpicker.action.PHOTO"
  private const val MAIN_ACTIVITY = "io.github.raghavsatyadev.cashbackpicker.MainActivity"

  fun action(entry: EntryAction): String =
    when (entry) {
      EntryAction.SCAN -> ACTION_SCAN
      EntryAction.PASTE -> ACTION_PASTE
      EntryAction.PHOTO -> ACTION_PHOTO
    }

  fun intent(context: Context, entry: EntryAction): Intent =
    Intent(action(entry))
      .setClassName(context.packageName, MAIN_ACTIVITY)
      // Reuse the running screen (onNewIntent) instead of stacking a second one.
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

  /** The entry an intent asks for, or null for every other intent. */
  fun parse(intent: Intent?): EntryAction? =
    when (intent?.action) {
      ACTION_SCAN -> EntryAction.SCAN
      ACTION_PASTE -> EntryAction.PASTE
      ACTION_PHOTO -> EntryAction.PHOTO
      else -> null
    }
}
