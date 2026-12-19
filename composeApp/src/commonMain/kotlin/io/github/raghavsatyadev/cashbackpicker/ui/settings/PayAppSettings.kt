package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.pay_app_any
import io.github.raghavsatyadev.cashbackpicker.resources.pay_app_settings_body
import io.github.raghavsatyadev.cashbackpicker.resources.pay_app_settings_title
import io.github.raghavsatyadev.cashbackpicker.resources.pay_app_title
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.PayAppSheet
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.PlainPay
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** The preferred payment app: which UPI app the pay button opens when no reward needs a certain app. */
@Composable
fun PayAppSettings(content: @Composable (LazyListScope.() -> Unit) -> Unit) {
  val store = koinInject<SettingsStore>()
  val bridge = LocalPlatformBridge.current
  val settings by store.settings.collectAsStateWithLifecycle()
  val haptics = rememberAppHaptics()
  var open by rememberSaveable { mutableStateOf(false) }
  // Read again each time the sheet opens, so an app installed meanwhile shows up.
  val apps = remember(open) { bridge.installedUpiApps() }
  val plain = PlainPay.of(emptyList(), apps, settings.payAppPackage)
  val header = stringResource(Res.string.pay_app_settings_title)
  val body = stringResource(Res.string.pay_app_settings_body)
  val row = stringResource(Res.string.pay_app_title)
  val current = plain.app?.label ?: stringResource(Res.string.pay_app_any)
  content {
    item(key = "cat-pay-app") {
      SettingsCategoryCard(title = header, subtitle = body) { LinkRow(row, body = current) { open = true } }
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
}
