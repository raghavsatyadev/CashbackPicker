package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.diagnostics.ui.DiagnosticsSettingsSection

/** Opt-in crash logs and bug reports, shown as one more section of [SettingsScreen]. */
fun LazyListScope.diagnosticsSettings() {
  item(key = "cat-diagnostics") {
    DiagnosticsSettingsSection(Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
  }
}
