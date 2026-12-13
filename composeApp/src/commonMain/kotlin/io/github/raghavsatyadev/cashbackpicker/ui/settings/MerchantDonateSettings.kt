package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.cashbackpicker.data.CatalogConfig
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantDonation
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.donate_action
import io.github.raghavsatyadev.cashbackpicker.resources.donate_body
import io.github.raghavsatyadev.cashbackpicker.resources.donate_header
import io.github.raghavsatyadev.cashbackpicker.resources.donate_row_body
import io.github.raghavsatyadev.cashbackpicker.resources.donate_title
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.MerchantDonationLink
import io.github.raghavsatyadev.cashbackpicker.ui.theme.rememberAppHaptics
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Clipboard label for the copied list. */
private const val CLIP_LABEL = "Merchant names"

/** "Donate merchant names": the user reviews shop names and submits them as a GitHub issue. */
@Composable
fun MerchantDonateSettings(content: @Composable (LazyListScope.() -> Unit) -> Unit) {
  var open by rememberSaveable { mutableStateOf(false) }
  val haptics = rememberAppHaptics()

  val header = stringResource(Res.string.donate_header)
  val subtitle = stringResource(Res.string.donate_body)
  val title = stringResource(Res.string.donate_title)
  val body = stringResource(Res.string.donate_row_body)
  val action = stringResource(Res.string.donate_action)

  content {
    item(key = "cat-donate") {
      SettingsCategoryCard(title = header, subtitle = subtitle) {
        LinkRow(title, body, actionLabel = action) {
          haptics.tick()
          open = true
        }
      }
    }
  }

  if (open) MerchantDonateFlow(onClose = { open = false })
}

/** Reads the history only while the dialog is open. */
@Composable
private fun MerchantDonateFlow(onClose: () -> Unit) {
  val paymentLog = koinInject<PaymentLog>()
  val store = koinInject<WalletStore>()
  val catalogs = koinInject<CatalogRepository>()
  val config = koinInject<CatalogConfig>()
  val bridge = LocalPlatformBridge.current
  val haptics = rememberAppHaptics()

  val payments by paymentLog.payments.collectAsStateWithLifecycle()
  val wallet by store.wallet.collectAsStateWithLifecycle()
  val loaded by catalogs.catalogs.collectAsStateWithLifecycle(initialValue = null)
  val catalog = loaded ?: remember { Catalog(0, "", emptyList(), emptyList()) }

  val rows =
    remember(payments, wallet, catalog) {
      MerchantDonation.collect(payments, wallet, catalog).toImmutableList()
    }
  var checked by
    rememberSaveable(
      rows,
      stateSaver = listSaver<Set<String>, String>(save = { it.toList() }, restore = { it.toSet() }),
    ) {
      mutableStateOf(rows.filter { it.strong }.map { it.key }.toSet())
    }
  var copied by remember(checked) { mutableStateOf(false) }

  val link =
    remember(rows, checked, catalog) {
      MerchantDonationLink.build(
        rows.filter { it.key in checked }.map { it.merchant },
        catalog.version,
        config.appVersion,
      )
    }

  MerchantDonateDialog(
    rows = rows,
    checked = checked,
    fits = link.fits,
    copied = copied,
    onToggle = { key ->
      haptics.tick()
      checked = if (key in checked) checked - key else checked + key
    },
    onToggleAll = { all ->
      haptics.tick()
      checked = if (all) rows.map { it.key }.toSet() else emptySet()
    },
    onOpen = {
      if (!link.fits) bridge.copyText(CLIP_LABEL, link.body)
      bridge.openUrl(link.url)
      haptics.confirm()
      onClose()
    },
    onCopy = {
      haptics.tick()
      bridge.copyText(CLIP_LABEL, link.body)
      copied = true
    },
    onDismiss = onClose,
  )
}
