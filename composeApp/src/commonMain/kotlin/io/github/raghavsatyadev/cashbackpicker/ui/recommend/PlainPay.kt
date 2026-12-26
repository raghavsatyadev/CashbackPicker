package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.platform.InstalledApp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.pay_app_any
import io.github.raghavsatyadev.cashbackpicker.resources.pay_app_body
import io.github.raghavsatyadev.cashbackpicker.resources.pay_app_change
import io.github.raghavsatyadev.cashbackpicker.resources.pay_app_none
import io.github.raghavsatyadev.cashbackpicker.resources.pay_app_title
import io.github.raghavsatyadev.cashbackpicker.resources.pay_choose_app
import io.github.raghavsatyadev.cashbackpicker.resources.pay_plain_amount
import io.github.raghavsatyadev.cashbackpicker.resources.pay_plain_body
import io.github.raghavsatyadev.cashbackpicker.resources.pay_plain_button
import io.github.raghavsatyadev.cashbackpicker.resources.pay_plain_title
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_open_wallet
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.rules.OptionWarning
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import io.github.raghavsatyadev.cashbackpicker.rules.PayOption
import io.github.raghavsatyadev.cashbackpicker.ui.components.payLabel
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.upi.QrOrigin
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/** The option key of a plain payment. */
internal const val PLAIN_KEY = "plain"

/** The user's usual UPI app, for payments no reward option covers. */
@Immutable
data class PlainPay(
  /** True when no ranked option can open a UPI app, so the screen needs its own pay button. */
  val needed: Boolean = false,
  /** UPI apps on this phone. */
  val apps: ImmutableList<InstalledApp> = persistentListOf(),
  /** The preferred app; null until it is picked, or once it is uninstalled. */
  val app: InstalledApp? = null,
) {
  companion object {
    fun of(options: List<PayOption>, apps: List<InstalledApp>, preferred: String?) =
      PlainPay(
        needed = options.none { !it.mode.isCard && OptionWarning.NOT_INSTALLED !in it.warnings },
        apps = apps.sortedBy { it.label.lowercase() }.toImmutableList(),
        app = apps.firstOrNull { it.packageName == preferred },
      )

    /** A reward that works in any UPI app opens in the preferred one, unless that app refuses the card. */
    fun routeAnyApp(options: List<PayOption>, app: InstalledApp?, catalog: Catalog): List<PayOption> {
      if (app == null) return options
      val refusesCredit = catalog.apps.any { app.packageName in it.packages && !it.acceptsRupayCredit }
      return options.map {
        if (it.appId != null || it.mode.isCard || (it.cardKind == CardKind.CREDIT && refusesCredit)) it
        else it.copy(appName = app.label, appPackage = app.packageName)
      }
    }

    /** [option] through the app the user just picked, when it works in any app; else a plain payment there. */
    fun inApp(option: PayOption?, app: InstalledApp?, catalog: Catalog?, mode: PayMode): PayOption =
      option
        ?.takeIf { it.appId == null && it.key != PLAIN_KEY && catalog != null }
        ?.let { routeAnyApp(listOf(it), app, catalog!!).single() }
        ?.takeIf { it.appPackage != null } ?: option(app, catalog, mode)

    /** A bank-account UPI payment in [app] that earns nothing. With no app, a link opens the system chooser. */
    fun option(app: InstalledApp?, catalog: Catalog?, mode: PayMode) =
      PayOption(
        key = PLAIN_KEY,
        funding = Funding.BANK_ACCOUNT,
        cardId = null,
        cardName = null,
        cardKind = CardKind.BANK_ACCOUNT,
        appId = catalog?.apps?.firstOrNull { app?.packageName in it.packages }?.id,
        appName = app?.label,
        appPackage = app?.packageName,
        mode = mode,
        ratePercent = 0.0,
        rewardRupees = 0.0,
        warnings = persistentListOf(),
        note = null,
        sourceUrl = null,
        capKey = null,
      )
  }
}

/** The pay button for when no reward option can open a UPI app: opens the preferred app. */
@Composable
fun PlainPayCard(
  plain: PlainPay,
  hasAmount: Boolean,
  onPay: () -> Unit,
  onChange: () -> Unit,
  modifier: Modifier = Modifier,
  /** Why nothing earns here; replaces the general line. */
  reason: String? = null,
  /** True when a best pick sits above: this card then steps down so the pick stays the focus. */
  secondary: Boolean = false,
  origin: QrOrigin = QrOrigin.CAMERA,
  /** True when the photo the QR came from can be picked again in the app. */
  reusePhoto: Boolean = false,
) {
  val s = MaterialTheme.colorScheme
  val content = if (secondary) s.onSurface else s.onPrimaryContainer
  Surface(
    modifier = modifier.fillMaxWidth(),
    // Concentric with the 56dp button set 20dp in, like the best-pick card.
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 48.dp, bottomEnd = 48.dp),
    color = if (secondary) s.surfaceContainer else s.primaryContainer,
    contentColor = content,
  ) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(stringResource(Res.string.pay_plain_title), style = MaterialTheme.typography.titleMedium)
      Text(reason ?: stringResource(Res.string.pay_plain_body), style = MaterialTheme.typography.bodyMedium)
      Button(
        onClick = onPay,
        enabled = hasAmount,
        shapes = ButtonDefaults.shapes(),
        colors = if (secondary) ButtonDefaults.filledTonalButtonColors() else ButtonDefaults.buttonColors(),
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = ButtonDefaults.MediumContainerHeight),
        contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
      ) {
        Text(
          when {
            !hasAmount -> stringResource(Res.string.pay_plain_amount)
            plain.app != null -> payLabel(plain.app.label, origin.payMode, reusePhoto)
            origin != QrOrigin.LINK -> stringResource(Res.string.pay_choose_app)
            else -> stringResource(Res.string.pay_plain_button)
          },
          style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight),
          textAlign = TextAlign.Center,
        )
      }
      if (plain.app != null) {
        TextButton(
          onClick = onChange,
          colors = ButtonDefaults.textButtonColors(contentColor = content),
          modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
          Text(stringResource(Res.string.pay_app_change))
        }
      }
    }
  }
}

/** Shown only with no card in the wallet: adding one is what makes this screen useful. */
@Composable
internal fun OpenWalletButton(onWallet: () -> Unit, modifier: Modifier = Modifier) {
  TextButton(onClick = onWallet, shapes = ButtonDefaults.shapes(), modifier = modifier) {
    Text(stringResource(Res.string.recommend_open_wallet))
  }
}

/** Picks the preferred payment app. [onClear], when given, adds an "ask me each time" row. */
@Composable
fun PayAppSheet(
  plain: PlainPay,
  onPick: (String) -> Unit,
  onDismiss: () -> Unit,
  onClear: (() -> Unit)? = null,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    PayAppSheetContent(plain, onPick, onClear)
  }
}

@Composable
internal fun PayAppSheetContent(plain: PlainPay, onPick: (String) -> Unit, onClear: (() -> Unit)? = null) {
  Column(
    Modifier.fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .navigationBarsPadding()
      .padding(bottom = 16.dp)
  ) {
    Text(
      stringResource(Res.string.pay_app_title),
      style = MaterialTheme.typography.headlineSmall,
      modifier = Modifier.padding(horizontal = 24.dp),
    )
    Text(
      stringResource(if (plain.apps.isEmpty()) Res.string.pay_app_none else Res.string.pay_app_body),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )
    plain.apps.forEach { app ->
      PayAppRow(app.label, selected = app == plain.app) { onPick(app.packageName) }
    }
    if (onClear != null && plain.apps.isNotEmpty()) {
      PayAppRow(stringResource(Res.string.pay_app_any), selected = plain.app == null, onClick = onClear)
    }
  }
}

@Composable
private fun PayAppRow(label: String, selected: Boolean, onClick: () -> Unit) {
  ListItem(
    headlineContent = { Text(label) },
    leadingContent = { RadioButton(selected = selected, onClick = null) },
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    modifier =
      Modifier.padding(horizontal = 8.dp).selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
  )
}

fun samplePlainPay(): PlainPay {
  val apps = persistentListOf(InstalledApp("a", "BHIM"), InstalledApp("b", "Google Pay"), InstalledApp("c", "PhonePe"))
  return PlainPay(needed = true, apps = apps, app = apps[1])
}

@Preview(showBackground = true)
@Composable
private fun PlainPayLightPreview() {
  PreviewHost(dark = false) { PlainPaySample() }
}

@Preview(showBackground = true)
@Composable
private fun PlainPayDarkPreview() {
  PreviewHost(dark = true) { PlainPaySample() }
}

/** The card with and without an app and an amount, and the app picker. */
@Composable
fun PlainPaySample() {
  val plain = samplePlainPay()
  Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    PlainPayCard(plain, hasAmount = true, onPay = {}, onChange = {})
    PlainPayCard(plain.copy(app = null), hasAmount = false, onPay = {}, onChange = {})
    PlainPayCard(plain, hasAmount = true, onPay = {}, onChange = {}, secondary = true, origin = QrOrigin.LINK)
    PayAppSheetContent(plain, onPick = {}, onClear = {})
  }
}
