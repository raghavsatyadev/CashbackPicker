package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.raghavsatyadev.cashbackpicker.platform.LocalUpdateAccess
import io.github.raghavsatyadev.cashbackpicker.platform.UpdatePhase
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.update_check
import io.github.raghavsatyadev.cashbackpicker.resources.update_check_failed
import io.github.raghavsatyadev.cashbackpicker.resources.update_checking
import io.github.raghavsatyadev.cashbackpicker.resources.update_current
import io.github.raghavsatyadev.cashbackpicker.resources.update_section
import io.github.raghavsatyadev.cashbackpicker.resources.update_up_to_date
import org.jetbrains.compose.resources.stringResource

/** "Check for updates", only in builds that update themselves. */
@Composable
fun UpdateSettings(content: @Composable (LazyListScope.() -> Unit) -> Unit) {
  val access = LocalUpdateAccess.current
  val state by access.state.collectAsState()
  val header = stringResource(Res.string.update_section)
  val title = stringResource(Res.string.update_check)
  val body =
    when (state.phase) {
      UpdatePhase.CHECKING -> stringResource(Res.string.update_checking)
      UpdatePhase.UP_TO_DATE -> stringResource(Res.string.update_up_to_date, access.currentVersion)
      UpdatePhase.CHECK_FAILED -> stringResource(Res.string.update_check_failed)
      else -> stringResource(Res.string.update_current, access.currentVersion)
    }
  content {
    if (access.enabled) {
      item(key = "cat-update") {
        SettingsCategoryCard(title = header) {
          LinkRow(title = title, body = body, onClick = access::check)
        }
      }
    }
  }
}
