package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import io.github.raghavsatyadev.appkit.updater.ui.UpdateSettingsRow
import io.github.raghavsatyadev.appkit.updater.ui.UpdateStrings
import io.github.raghavsatyadev.cashbackpicker.platform.LocalAppUpdates
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.update_available_body
import io.github.raghavsatyadev.cashbackpicker.resources.update_cancel
import io.github.raghavsatyadev.cashbackpicker.resources.update_check
import io.github.raghavsatyadev.cashbackpicker.resources.update_checking
import io.github.raghavsatyadev.cashbackpicker.resources.update_close
import io.github.raghavsatyadev.cashbackpicker.resources.update_current
import io.github.raghavsatyadev.cashbackpicker.resources.update_downloading
import io.github.raghavsatyadev.cashbackpicker.resources.update_failed_body
import io.github.raghavsatyadev.cashbackpicker.resources.update_failed_title
import io.github.raghavsatyadev.cashbackpicker.resources.update_install
import io.github.raghavsatyadev.cashbackpicker.resources.update_later
import io.github.raghavsatyadev.cashbackpicker.resources.update_permission_body
import io.github.raghavsatyadev.cashbackpicker.resources.update_permission_title
import io.github.raghavsatyadev.cashbackpicker.resources.update_release_notes
import io.github.raghavsatyadev.cashbackpicker.resources.update_retry
import io.github.raghavsatyadev.cashbackpicker.resources.update_section
import io.github.raghavsatyadev.cashbackpicker.resources.update_up_to_date
import io.github.raghavsatyadev.cashbackpicker.resources.update_up_to_date_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Placeholder swapped for the real version inside [UpdateStrings]' version lambdas. */
private const val VERSION = "\u0000version\u0000"

@Composable
private fun versioned(res: StringResource): (String) -> String {
  val template = stringResource(res, VERSION)
  return { template.replace(VERSION, it) }
}

/** AppKit's update dialog and settings row, in the app's own (translated) words. */
@Composable
fun rememberUpdateStrings(): UpdateStrings =
  UpdateStrings(
    checkingTitle = stringResource(Res.string.update_checking),
    upToDateTitle = stringResource(Res.string.update_up_to_date_title),
    upToDateBody = versioned(Res.string.update_up_to_date),
    availableTitle = versioned(Res.string.update_available_body),
    releaseNotesLabel = stringResource(Res.string.update_release_notes),
    downloadingTitle = versioned(Res.string.update_downloading),
    permissionTitle = stringResource(Res.string.update_permission_title),
    permissionBody = stringResource(Res.string.update_permission_body),
    failedTitle = stringResource(Res.string.update_failed_title),
    failedBody = stringResource(Res.string.update_failed_body),
    install = stringResource(Res.string.update_install),
    retry = stringResource(Res.string.update_retry),
    later = stringResource(Res.string.update_later),
    close = stringResource(Res.string.update_close),
    cancel = stringResource(Res.string.update_cancel),
    settingsTitle = stringResource(Res.string.update_check),
    settingsSubtitle = versioned(Res.string.update_current),
    settingsChecking = stringResource(Res.string.update_checking),
  )

/** "Check for updates", only in builds that update themselves. */
@Composable
fun UpdateSettings(content: @Composable (LazyListScope.() -> Unit) -> Unit) {
  val updates = LocalAppUpdates.current
  val header = stringResource(Res.string.update_section)
  val strings = rememberUpdateStrings()
  content {
    if (updates.isEnabled) {
      item(key = "cat-update") {
        SettingsCategoryCard(title = header) { UpdateSettingsRow(updates, strings = strings) }
      }
    }
  }
}
