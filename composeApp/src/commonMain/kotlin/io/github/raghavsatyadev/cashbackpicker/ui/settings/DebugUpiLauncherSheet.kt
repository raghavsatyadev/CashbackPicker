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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyDivider
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergySheet
import io.github.raghavsatyadev.cashbackpicker.platform.InstalledApp
import io.github.raghavsatyadev.cashbackpicker.rules.PayApp
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.koin.compose.koinInject

private const val MARKS_PREF_KEY = "debug.upi.scanner.marks.v1"

private enum class TestMark(val badge: String, val code: String) {
  UNTESTED("?", "untested"),
  SCANNER("✅ Scanner", "scanner"),
  HOME("🏠 Home", "home"),
  FAILED("❌ Failed", "failed"),
  NEEDS_LOGIN("🔒 Login", "needs_login");

  fun next(): TestMark = entries[(ordinal + 1) % entries.size]
}

@Serializable
private data class MethodReport(
  val method: String,
  val target: String,
  val result: String,
)

@Serializable
private data class AppReport(
  val id: String,
  val name: String,
  val packageName: String,
  val installed: Boolean,
  val methods: List<MethodReport>,
)

@Serializable
private data class ScannerTestReport(
  val wardenPlusInstalled: Boolean,
  val launchViaWardenPlus: Boolean,
  val apps: List<AppReport>,
)

private val reportJson = Json { prettyPrint = true; ignoreUnknownKeys = true }

/**
 * Debug-only interactive tester for UPI app scanner deep links, 3-step launch, WardenPlus handoff,
 * and plain launcher open — with per-method marks persisted and auto-saved to JSON for agent pickup.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DebugUpiLauncherSheet(
  apps: List<PayApp>,
  installed: List<InstalledApp>,
  wardenPlusInstalled: Boolean,
  launchViaWardenPlus: Boolean,
  onAutoLaunch: (pkg: String, deepLinks: List<String>, activities: List<String>, viaWarden: Boolean) -> Boolean,
  onWardenLaunch: (pkg: String, deepLinks: List<String>, activities: List<String>) -> Boolean,
  resolveDeepLinks: (pkg: String, serverLinks: List<String>) -> List<String>,
  onDeepLink: (pkg: String, uri: String) -> Boolean,
  onLauncher: (pkg: String) -> Boolean,
  onSaveReport: (String) -> String?,
  onCopyReport: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val prefs = koinInject<Settings>()
  val installedSet = remember(installed) { installed.mapTo(HashSet()) { it.packageName } }
  val displayApps =
    remember(apps, installed) {
      if (apps.isNotEmpty()) apps
      else installed.map { PayApp(id = it.packageName, name = it.label, packages = listOf(it.packageName)) }
    }
  val marks = remember {
    mutableStateMapOf<String, TestMark>().apply {
      val saved = prefs.getStringOrNull(MARKS_PREF_KEY)
      if (!saved.isNullOrBlank()) {
        runCatching { reportJson.decodeFromString<Map<String, String>>(saved) }
          .getOrNull()
          ?.forEach { (k, v) ->
            TestMark.entries.firstOrNull { it.code == v }?.let { put(k, it) }
          }
      }
    }
  }
  var lastStatus by remember { mutableStateOf<String?>(null) }

  fun buildReport(): String {
    val appReports =
      displayApps.map { app ->
        val pkg = app.packages.firstOrNull { it in installedSet } ?: app.packages.firstOrNull().orEmpty()
        val isInstalled = pkg.isNotEmpty() && pkg in installedSet
        val methods = buildList {
          add(MethodReport("auto", pkg, (marks["$pkg|auto"] ?: TestMark.UNTESTED).code))
          if (wardenPlusInstalled) {
            add(MethodReport("wardenplus", pkg, (marks["$pkg|wardenplus"] ?: TestMark.UNTESTED).code))
          }
          resolveDeepLinks(pkg, app.scannerDeepLinks).forEach { uri ->
            add(MethodReport("deeplink", uri, (marks["$pkg|deeplink|$uri"] ?: TestMark.UNTESTED).code))
          }
          add(MethodReport("launcher", pkg, (marks["$pkg|launcher"] ?: TestMark.UNTESTED).code))
        }
        AppReport(app.id, app.name, pkg, isInstalled, methods)
      }
    return reportJson.encodeToString(
      ScannerTestReport(wardenPlusInstalled, launchViaWardenPlus, appReports)
    )
  }

  fun persistMarks() {
    val serialized = reportJson.encodeToString(marks.mapValues { it.value.code })
    prefs.putString(MARKS_PREF_KEY, serialized)
    onSaveReport(buildReport())
  }

  fun cycleMark(key: String, label: String) {
    val next = (marks[key] ?: TestMark.UNTESTED).next()
    marks[key] = next
    persistMarks()
    lastStatus = "$label -> ${next.badge} (saved)"
  }

  LaunchedEffect(displayApps.size) { onSaveReport(buildReport()) }

  EnergySheet(
    onDismissRequest = onDismiss,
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
        "Tap a launch chip to test, then tap its result badge to cycle: ? -> ✅ Scanner -> 🏠 Home -> ❌ Failed -> 🔒 Login. Auto-saved for agent.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EnergySecondaryButton(
          onClick = {
            val report = buildReport()
            val path = onSaveReport(report)
            onCopyReport(report)
            lastStatus = if (path != null) "Report copied & saved." else "Report copied."
          },
          modifier = Modifier.weight(1f),
        ) {
          Text("Copy & save report")
        }
        EnergySecondaryButton(
          onClick = {
            marks.clear()
            persistMarks()
            lastStatus = "Cleared all marks."
          },
          hue = EnergyHue.Coral,
        ) {
          Text("Clear")
        }
      }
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
      EnergyDivider()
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
          if (isInstalled && pkg != null) {
            MethodRow(
              label = "Auto",
              mark = marks["$pkg|auto"] ?: TestMark.UNTESTED,
              onLaunch = {
                val ok = onAutoLaunch(pkg, app.scannerDeepLinks, app.scannerActivities, launchViaWardenPlus)
                if (!ok) {
                  marks["$pkg|auto"] = TestMark.FAILED
                  persistMarks()
                }
                lastStatus = "${app.name} Auto: ${if (ok) "Opened" else "Failed"}"
              },
              onCycleMark = { cycleMark("$pkg|auto", "${app.name} Auto") },
            )
            if (wardenPlusInstalled) {
              MethodRow(
                label = "WardenPlus",
                mark = marks["$pkg|wardenplus"] ?: TestMark.UNTESTED,
                onLaunch = {
                  val ok = onWardenLaunch(pkg, app.scannerDeepLinks, app.scannerActivities)
                  if (!ok) {
                    marks["$pkg|wardenplus"] = TestMark.FAILED
                    persistMarks()
                  }
                  lastStatus = "${app.name} WardenPlus: ${if (ok) "Handed off" else "Failed (no handoff)"}"
                },
                onCycleMark = { cycleMark("$pkg|wardenplus", "${app.name} WardenPlus") },
              )
            }
            resolveDeepLinks(pkg, app.scannerDeepLinks).forEach { uri ->
              val key = "$pkg|deeplink|$uri"
              val chipLabel = formatLinkChipLabel(uri)
              MethodRow(
                label = chipLabel,
                mark = marks[key] ?: TestMark.UNTESTED,
                onLaunch = {
                  val ok = onDeepLink(pkg, uri)
                  if (!ok) {
                    marks[key] = TestMark.FAILED
                    persistMarks()
                  }
                  lastStatus = "${app.name} ($chipLabel): ${if (ok) "Opened" else "No match"}"
                },
                onCycleMark = { cycleMark(key, "${app.name} ($chipLabel)") },
              )
            }
            MethodRow(
              label = "Launcher",
              mark = marks["$pkg|launcher"] ?: TestMark.UNTESTED,
              onLaunch = {
                val ok = onLauncher(pkg)
                if (!ok) {
                  marks["$pkg|launcher"] = TestMark.FAILED
                  persistMarks()
                }
                lastStatus = "${app.name} Launcher: ${if (ok) "Opened" else "Failed"}"
              },
              onCycleMark = { cycleMark("$pkg|launcher", "${app.name} Launcher") },
            )
          }
        }
        EnergyDivider()
      }
    }
  }
}

private fun formatLinkChipLabel(uri: String): String {
  if (uri.startsWith("intent:", ignoreCase = true)) {
    val extra =
      uri.split(";").firstOrNull { it.startsWith("S.") }?.substringAfter("=")
    return if (!extra.isNullOrBlank()) "Shortcut ($extra)" else "Shortcut intent"
  }
  return if (uri.length > 44) uri.take(41) + "..." else uri
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MethodRow(
  label: String,
  mark: TestMark,
  onLaunch: () -> Unit,
  onCycleMark: () -> Unit,
) {
  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    EnergyChip(onClick = onLaunch, label = { Text(label) })
    EnergyChip(
      selected = mark != TestMark.UNTESTED,
      onClick = onCycleMark,
      label = { Text(mark.badge) },
    )
  }
}
