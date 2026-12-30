package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.platform.InstalledApp
import io.github.raghavsatyadev.cashbackpicker.rules.PayApp

/**
 * Debug-only interactive tester for UPI app scanner deep links, 3-step launch, WardenPlus handoff,
 * and plain launcher open.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DebugUpiLauncherSheet(
  apps: List<PayApp>,
  installed: List<InstalledApp>,
  wardenPlusInstalled: Boolean,
  launchViaWardenPlus: Boolean,
  onAutoLaunch: (pkg: String, deepLinks: List<String>, activities: List<String>, viaWarden: Boolean) -> Boolean,
  onDeepLink: (pkg: String, uri: String) -> Boolean,
  onLauncher: (pkg: String) -> Boolean,
  onDismiss: () -> Unit,
) {
  val installedSet = remember(installed) { installed.mapTo(HashSet()) { it.packageName } }
  val displayApps =
    remember(apps, installed) {
      if (apps.isNotEmpty()) apps
      else installed.map { PayApp(id = it.packageName, name = it.label, packages = listOf(it.packageName)) }
    }
  var lastStatus by remember { mutableStateOf<String?>(null) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    Column(
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        "UPI Scanner Launcher Tester",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        "WardenPlus: ${if (wardenPlusInstalled) "installed" else "not installed"} · toggle: ${if (launchViaWardenPlus) "ON" else "OFF"}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      lastStatus?.let { status ->
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            status,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      }
      HorizontalDivider()
      if (apps.isEmpty()) {
        Text(
          "Card list not synced yet — showing installed UPI apps with built-in deep links.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      displayApps.forEach { app ->
        val pkg = app.packages.firstOrNull { it in installedSet } ?: app.packages.firstOrNull()
        val isInstalled = pkg != null && pkg in installedSet
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(app.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
              if (isInstalled) "Installed" else "Not installed",
              style = MaterialTheme.typography.labelSmall,
              color =
                if (isInstalled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (pkg != null) {
            Text(
              pkg,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (isInstalled && pkg != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              AssistChip(
                onClick = {
                  val ok = onAutoLaunch(pkg, app.scannerDeepLinks, app.scannerActivities, launchViaWardenPlus)
                  lastStatus = "${app.name} Auto${if (launchViaWardenPlus) " (+Warden)" else ""}: ${if (ok) "Opened" else "Failed"}"
                },
                label = { Text("Auto") },
              )
              if (wardenPlusInstalled) {
                AssistChip(
                  onClick = {
                    val ok = onAutoLaunch(pkg, app.scannerDeepLinks, app.scannerActivities, true)
                    lastStatus = "${app.name} via WardenPlus: ${if (ok) "Opened" else "Failed"}"
                  },
                  label = { Text("WardenPlus") },
                )
              }
              app.scannerDeepLinks.forEach { uri ->
                AssistChip(
                  onClick = {
                    val ok = onDeepLink(pkg, uri)
                    lastStatus = "${app.name} ($uri): ${if (ok) "Opened" else "No match"}"
                  },
                  label = { Text(uri) },
                )
              }
              AssistChip(
                onClick = {
                  val ok = onLauncher(pkg)
                  lastStatus = "${app.name} Launcher: ${if (ok) "Opened" else "Failed"}"
                },
                label = { Text("Launcher") },
              )
            }
          }
        }
        HorizontalDivider()
      }
    }
  }
}
