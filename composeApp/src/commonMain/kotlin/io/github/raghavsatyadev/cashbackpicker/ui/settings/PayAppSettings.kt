package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.ui.components.EnergyFlowLoader
import io.github.raghavsatyadev.cashbackpicker.ui.components.EnergyFlowVariant
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.debug_upi_test_body
import io.github.raghavsatyadev.cashbackpicker.resources.debug_upi_test_title
import io.github.raghavsatyadev.cashbackpicker.resources.pay_app_any
import io.github.raghavsatyadev.cashbackpicker.resources.pay_app_settings_body
import io.github.raghavsatyadev.cashbackpicker.resources.pay_app_settings_title
import io.github.raghavsatyadev.cashbackpicker.resources.pay_app_title
import io.github.raghavsatyadev.cashbackpicker.resources.settings_debug_title
import io.github.raghavsatyadev.cashbackpicker.resources.warden_promo_body
import io.github.raghavsatyadev.cashbackpicker.resources.warden_promo_title
import io.github.raghavsatyadev.cashbackpicker.resources.warden_setup_body
import io.github.raghavsatyadev.cashbackpicker.resources.warden_setup_title
import io.github.raghavsatyadev.cashbackpicker.resources.warden_toggle_body
import io.github.raghavsatyadev.cashbackpicker.resources.warden_toggle_title
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.PayAppSheet
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.PlainPay
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private const val WARDEN_PLUS_URL = "https://github.com/raghavsatyadev/WardenPlus/releases/latest"

/** The preferred payment app, optional WardenPlus protected launch, and debug scanner tester. */
@Composable
fun PayAppSettings(content: @Composable (LazyListScope.() -> Unit) -> Unit) {
  val store = koinInject<SettingsStore>()
  val catalogRepo = koinInject<CatalogRepository>()
  val bridge = LocalPlatformBridge.current
  val settings by store.settings.collectAsStateWithLifecycle()
  val haptics = rememberAppHaptics()
  var open by rememberSaveable { mutableStateOf(false) }
  var debugTestOpen by rememberSaveable { mutableStateOf(false) }
  var loaderPreviewOpen by rememberSaveable { mutableStateOf(false) }
  val catalog by
    produceState<Catalog?>(null, debugTestOpen) {
      if (debugTestOpen) value = runCatching { catalogRepo.catalog() }.getOrNull()
    }
  // Read again each time a sheet opens, so an app installed meanwhile shows up.
  val apps = remember(open, debugTestOpen) { bridge.installedUpiApps() }
  val wardenInstalled = remember(open, debugTestOpen) { bridge.wardenPlusInstalled }
  val plain = PlainPay.of(emptyList(), apps, settings.payAppPackage)
  val header = stringResource(Res.string.pay_app_settings_title)
  val body = stringResource(Res.string.pay_app_settings_body)
  val row = stringResource(Res.string.pay_app_title)
  val current = plain.app?.label ?: stringResource(Res.string.pay_app_any)
  val wardenToggleTitle = stringResource(Res.string.warden_toggle_title)
  val wardenToggleBody = stringResource(Res.string.warden_toggle_body)
  val wardenSetupTitle = stringResource(Res.string.warden_setup_title)
  val wardenSetupBody = stringResource(Res.string.warden_setup_body)
  val wardenPromoTitle = stringResource(Res.string.warden_promo_title)
  val wardenPromoBody = stringResource(Res.string.warden_promo_body)
  val debugTestTitle = stringResource(Res.string.debug_upi_test_title)
  val debugTestBody = stringResource(Res.string.debug_upi_test_body)

  content {
    item(key = "cat-pay-app") {
      SettingsCategoryCard(title = header, subtitle = body) {
        LinkRow(row, body = current) { open = true }
        if (wardenInstalled) {
          SwitchRow(
            title = wardenToggleTitle,
            body = wardenToggleBody,
            checked = settings.launchViaWardenPlus,
            onChange = { on ->
              haptics.tick()
              store.update { it.copy(launchViaWardenPlus = on) }
            },
          )
          LinkRow(wardenSetupTitle, body = wardenSetupBody) {
            haptics.tick()
            val pkgs = apps.map { it.packageName }.distinct()
            bridge.openWardenPlusSetup(pkgs)
          }
        } else {
          LinkRow(wardenPromoTitle, body = wardenPromoBody) {
            haptics.tick()
            bridge.openUrl(WARDEN_PLUS_URL)
          }
        }
      }
    }
    if (bridge.isDebug) {
      item(key = "cat-debug") {
        SettingsCategoryCard(title = stringResource(Res.string.settings_debug_title)) {
          LinkRow(debugTestTitle, body = debugTestBody) {
            haptics.tick()
            debugTestOpen = true
          }
          LinkRow(
            "Preview Energy Loader (Debug)",
            body = "Open the full-screen energy ribbon loader to inspect its motion.",
          ) {
            haptics.tick()
            loaderPreviewOpen = true
          }
        }
      }
    }
  }
  if (open) {
    fun save(packageName: String?) {
      haptics.tick()
      store.update { it.copy(payAppPackage = packageName) }
      open = false
    }
    PayAppSheet(plain, onPick = { save(it) }, onDismiss = { open = false }, onClear = { save(null) })
  }
  if (debugTestOpen && bridge.isDebug) {
    DebugUpiLauncherSheet(
      apps = catalog?.apps.orEmpty(),
      installed = apps,
      wardenPlusInstalled = wardenInstalled,
      launchViaWardenPlus = settings.launchViaWardenPlus,
      onAutoLaunch = { pkg, deepLinks, activities, viaWarden ->
        bridge.openApp(pkg, deepLinks, activities, viaWardenPlus = viaWarden)
      },
      onWardenLaunch = { pkg, deepLinks, activities ->
        bridge.testLaunchViaWardenPlus(pkg, deepLinks, activities)
      },
      resolveDeepLinks = { pkg, server -> bridge.resolveScannerDeepLinks(pkg, server) },
      onDeepLink = { pkg, uri -> bridge.testLaunchDeepLink(pkg, uri) },
      onLauncher = { pkg -> bridge.testLaunchLauncher(pkg) },
      onSaveReport = { text -> bridge.writeDebugReport("upi-scanner-test-report.json", text) },
      onCopyReport = { text -> bridge.copyText("UPI scanner test report", text) },
      onDismiss = { debugTestOpen = false },
    )
  }
  if (loaderPreviewOpen && bridge.isDebug) {
    var previewVariant by remember { mutableStateOf(EnergyFlowVariant.WALLET) }
    Dialog(
      onDismissRequest = { loaderPreviewOpen = false },
      properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
      Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
      ) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
          Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            EnergyFlowVariant.entries.forEach { v ->
              EnergyChip(
                selected = previewVariant == v,
                onClick = { previewVariant = v },
                label = { Text(v.name.lowercase().replaceFirstChar { it.uppercase() }) },
              )
            }
            Box(Modifier.weight(1f))
            EnergySecondaryButton(onClick = { loaderPreviewOpen = false }) {
              Text("Close")
            }
          }
          EnergyFlowLoader(Modifier.weight(1f), variant = previewVariant)
        }
      }
    }
  }
}
