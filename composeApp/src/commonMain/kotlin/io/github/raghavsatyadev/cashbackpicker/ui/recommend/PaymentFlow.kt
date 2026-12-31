package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.motion.flySource
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_content_copy
import io.github.raghavsatyadev.cashbackpicker.resources.ic_help_outline
import io.github.raghavsatyadev.cashbackpicker.resources.pay_card_prompt
import io.github.raghavsatyadev.cashbackpicker.resources.pay_choose_bank
import io.github.raghavsatyadev.cashbackpicker.resources.pay_choose_card
import io.github.raghavsatyadev.cashbackpicker.resources.pay_choose_other_app
import io.github.raghavsatyadev.cashbackpicker.resources.pay_copy_amount
import io.github.raghavsatyadev.cashbackpicker.resources.pay_copy_upi_id
import io.github.raghavsatyadev.cashbackpicker.resources.pay_could_not_open
import io.github.raghavsatyadev.cashbackpicker.resources.pay_could_not_open_app
import io.github.raghavsatyadev.cashbackpicker.resources.pay_did_it_go
import io.github.raghavsatyadev.cashbackpicker.resources.pay_dismiss
import io.github.raghavsatyadev.cashbackpicker.resources.pay_failed
import io.github.raghavsatyadev.cashbackpicker.resources.pay_i_paid
import io.github.raghavsatyadev.cashbackpicker.resources.pay_inside_help
import io.github.raghavsatyadev.cashbackpicker.resources.pay_link_not_taken
import io.github.raghavsatyadev.cashbackpicker.resources.pay_no_answer_help
import io.github.raghavsatyadev.cashbackpicker.resources.pay_no_app
import io.github.raghavsatyadev.cashbackpicker.resources.pay_not_paid
import io.github.raghavsatyadev.cashbackpicker.resources.pay_open_again
import io.github.raghavsatyadev.cashbackpicker.resources.pay_open_app
import io.github.raghavsatyadev.cashbackpicker.resources.pay_photo_again
import io.github.raghavsatyadev.cashbackpicker.resources.pay_refused_help
import io.github.raghavsatyadev.cashbackpicker.resources.pay_scan_again
import io.github.raghavsatyadev.cashbackpicker.resources.pay_simulate
import io.github.raghavsatyadev.cashbackpicker.resources.pay_waiting
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import io.github.raghavsatyadev.cashbackpicker.rules.PayOption
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieLine
import io.github.raghavsatyadev.cashbackpicker.ui.components.appLabel
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.rememberRupeeSpeech
import io.github.raghavsatyadev.cashbackpicker.ui.components.spokenAs
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyBlob
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyButton
import io.github.raghavsatyadev.cashbackpicker.ui.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The pinned panel for a payment in progress: what to do in the UPI app, whether it went through, or
 * the next step when it didn't. Logging happens only through [RecommendEvent.ConfirmPaid] or a SUCCESS.
 */
@Composable
fun PaymentPanel(
  pending: PendingPayment,
  isDebug: Boolean,
  onEvent: (RecommendEvent) -> Unit,
  modifier: Modifier = Modifier,
  amount: Double? = null,
  /** The scanned QR had no amount, so the app will ask for it. */
  canCopyAmount: Boolean = false,
  /** True when the photo the QR came from can be picked again in the app. */
  reusePhoto: Boolean = false,
  /** Opens the app picker; null when this phone has no UPI app to pick. */
  onChooseApp: (() -> Unit)? = null,
) {
  val s = MaterialTheme.colorScheme
  val failed = pending.stage == PayStage.FAILED || pending.stage == PayStage.COULD_NOT_OPEN
  GlassPanel(
    modifier = modifier.fillMaxWidth(),
    // 40dp buttons (20dp radius), 24dp in counting their touch-target slack.
    shape = RoundedCornerShape(44.dp),
    color = if (failed) s.errorContainer else s.secondaryContainer,
    contentColor = if (failed) s.onErrorContainer else s.onSecondaryContainer,
  ) {
    // Scrolls when large text makes it taller than the screen.
    Column(
      Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      val option = pending.option
      val app = option.appLabel()
      val scan = option.mode == PayMode.SCAN
      when (pending.stage) {
        PayStage.WAITING -> {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            EnergyBlob(Modifier.size(40.dp))
            Text(stringResource(Res.string.pay_waiting, app), style = MaterialTheme.typography.titleMedium)
          }
          ConfirmButtons(onEvent)
        }
        PayStage.ASK ->
          if (scan) {
            ScanSteps(option, amount, reusePhoto)
            if (canCopyAmount) CopyAmountButton(amount) { onEvent(RecommendEvent.Copy(CopyItem.AMOUNT)) }
            Text(stringResource(Res.string.pay_did_it_go), style = MaterialTheme.typography.titleMedium)
            ConfirmButtons(onEvent)
            if (option.appPackage != null) {
              TextButton(onClick = { onEvent(RecommendEvent.OpenPayApp) }, colors = onPanel()) {
                Text(stringResource(Res.string.pay_open_again, app))
              }
            }
          } else {
            val prompt =
              if (option.mode.isCard) stringResource(Res.string.pay_card_prompt, option.cardName ?: app)
              else stringResource(Res.string.pay_did_it_go)
            IconLine(Res.drawable.ic_help_outline, prompt)
            ConfirmButtons(onEvent)
          }
        PayStage.NO_ANSWER -> {
          IconLine(Res.drawable.ic_help_outline, stringResource(Res.string.pay_did_it_go))
          ConfirmButtons(onEvent)
          Text(stringResource(Res.string.pay_no_answer_help, app), style = MaterialTheme.typography.bodyMedium)
          PayInsideButtons(option, onEvent, primary = false)
        }
        PayStage.FAILED -> {
          Trouble(stringResource(Res.string.pay_failed))
          Text(stringResource(Res.string.pay_refused_help, app), style = MaterialTheme.typography.bodyMedium)
          PayInsideButtons(option, onEvent, primary = true)
          DismissButton(onEvent)
        }
        PayStage.COULD_NOT_OPEN -> {
          Trouble(
            when {
              option.appPackage == null && onChooseApp == null -> stringResource(Res.string.pay_no_app)
              option.appPackage == null -> stringResource(Res.string.pay_could_not_open)
              // Some apps, Kiwi among them, don't accept a link by name; opening the app still works.
              !scan && !option.mode.isCard -> stringResource(Res.string.pay_link_not_taken, app)
              else -> stringResource(Res.string.pay_could_not_open_app, app)
            }
          )
          if (!scan && !option.mode.isCard) {
            Text(stringResource(Res.string.pay_inside_help), style = MaterialTheme.typography.bodyMedium)
            PayInsideButtons(option, onEvent, primary = true)
          } else if (onChooseApp != null) {
            EnergyButton(onChooseApp, modifier = Modifier.fillMaxWidth()) {
              Text(stringResource(Res.string.pay_choose_other_app), textAlign = TextAlign.Center)
            }
          }
          DismissButton(onEvent)
        }
      }
      // Debug builds can fake success even when the app is missing (emulators have no UPI apps).
      if (isDebug && pending.stage != PayStage.FAILED) {
        TextButton(
          onClick = { onEvent(RecommendEvent.SimulateSuccess) },
          modifier = Modifier.flySource(PAY_SIMULATE_SOURCE),
          colors = onPanel(),
        ) {
          Text(stringResource(Res.string.pay_simulate))
        }
      }
    }
  }
}

/** What to do in the UPI app, readable at a glance: scan, how much, which card. */
@Composable
private fun ScanSteps(option: PayOption, amount: Double?, reusePhoto: Boolean) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(
      stringResource(if (reusePhoto) Res.string.pay_photo_again else Res.string.pay_scan_again, option.appLabel()),
      style = MaterialTheme.typography.titleMedium,
    )
    if (amount != null) {
      val text = formatRupees(amount)
      Text(
        text,
        style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.Bold,
        modifier = Modifier.spokenAs(rememberRupeeSpeech().speakIn(text)),
      )
    }
    Text(
      option.cardName?.let { stringResource(Res.string.pay_choose_card, it) }
        ?: stringResource(Res.string.pay_choose_bank),
      style = MaterialTheme.typography.titleLarge,
    )
  }
}

/** For when a UPI app turns the link down: pay inside the app, to the same UPI ID. */
@Composable
private fun PayInsideButtons(option: PayOption, onEvent: (RecommendEvent) -> Unit, primary: Boolean) {
  FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    if (option.appPackage != null) {
      val label = stringResource(Res.string.pay_open_app, option.appLabel())
      if (primary) {
        EnergyButton({ onEvent(RecommendEvent.OpenPayApp) }) {
          Text(label, textAlign = TextAlign.Center)
        }
      } else {
        PanelOutlinedButton({ onEvent(RecommendEvent.OpenPayApp) }) { Text(label, textAlign = TextAlign.Center) }
      }
    }
    PanelOutlinedButton({ onEvent(RecommendEvent.Copy(CopyItem.UPI_ID)) }) {
      Icon(painterResource(Res.drawable.ic_content_copy), contentDescription = null, Modifier.size(18.dp))
      Spacer(Modifier.width(8.dp))
      Text(stringResource(Res.string.pay_copy_upi_id))
    }
  }
}

/** Copies the typed amount, for a QR that has none. */
@Composable
internal fun CopyAmountButton(amount: Double?, onCopy: () -> Unit) {
  if (amount == null) return
  TextButton(
    onClick = onCopy,
    colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current),
  ) {
    Icon(painterResource(Res.drawable.ic_content_copy), contentDescription = null, Modifier.size(18.dp))
    Spacer(Modifier.width(8.dp))
    Text(stringResource(Res.string.pay_copy_amount, formatRupees(amount)))
  }
}

@Composable
private fun Trouble(text: String) =
  LottieLine(LottieFiles.HANDOFF_FAILED, text, size = 56.dp, style = MaterialTheme.typography.titleMedium)

@Composable
private fun DismissButton(onEvent: (RecommendEvent) -> Unit) {
  TextButton(onClick = { onEvent(RecommendEvent.NotPaid) }, colors = onPanel()) {
    Text(stringResource(Res.string.pay_dismiss))
  }
}

@Composable
private fun IconLine(icon: DrawableResource, text: String) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Icon(painterResource(icon), contentDescription = null)
    Text(text, style = MaterialTheme.typography.titleMedium)
  }
}

/** Text buttons take the panel's content colour so they stay readable on the error container. */
@Composable
private fun onPanel() = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current)

@Composable
private fun PanelOutlinedButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable RowScope.() -> Unit,
) {
  OutlinedButton(
    onClick = onClick,
    shapes = ButtonDefaults.shapes(),
    colors = ButtonDefaults.outlinedButtonColors(contentColor = LocalContentColor.current),
    border = BorderStroke(1.dp, LocalContentColor.current),
    modifier = modifier,
    content = content,
  )
}

@Composable
private fun ConfirmButtons(onEvent: (RecommendEvent) -> Unit) {
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    EnergyButton(
      onClick = { onEvent(RecommendEvent.ConfirmPaid) },
      modifier = Modifier.weight(1f).flySource(PAY_CONFIRM_SOURCE),
    ) {
      Text(stringResource(Res.string.pay_i_paid), textAlign = TextAlign.Center)
    }
    PanelOutlinedButton({ onEvent(RecommendEvent.NotPaid) }, Modifier.weight(1f)) {
      Text(stringResource(Res.string.pay_not_paid), textAlign = TextAlign.Center)
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun PaymentPanelScanLightPreview() {
  PreviewHost(dark = false) { PaymentPanelScanSample() }
}

@Preview(showBackground = true)
@Composable
private fun PaymentPanelScanDarkPreview() {
  PreviewHost(dark = true) { PaymentPanelScanSample() }
}

@Preview(showBackground = true)
@Composable
private fun PaymentPanelLinkLightPreview() {
  PreviewHost(dark = false) { PaymentPanelLinkSample() }
}

@Preview(showBackground = true)
@Composable
private fun PaymentPanelLinkDarkPreview() {
  PreviewHost(dark = true) { PaymentPanelLinkSample() }
}

/** A scanned code: scan it again (no amount in the QR), the same photo, and an app that didn't open. */
@Composable
fun PaymentPanelScanSample() {
  val option = PreviewFixtures.sampleRecommendation.options.first().copy(mode = PayMode.SCAN)
  Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    PaymentPanel(PendingPayment(option, PayStage.ASK), false, {}, amount = 250.0, canCopyAmount = true)
    PaymentPanel(PendingPayment(option, PayStage.ASK), false, {}, amount = 1250.0, reusePhoto = true)
    PaymentPanel(PendingPayment(option, PayStage.COULD_NOT_OPEN), false, {}, onChooseApp = {})
  }
}

/** A pasted link: waiting, no answer, refused, and an app that didn't open it. */
@Composable
fun PaymentPanelLinkSample() {
  val option = PreviewFixtures.sampleRecommendation.options.first().copy(mode = PayMode.HANDOFF)
  Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    for (stage in listOf(PayStage.WAITING, PayStage.NO_ANSWER, PayStage.FAILED, PayStage.COULD_NOT_OPEN)) {
      PaymentPanel(PendingPayment(option, stage), isDebug = false, onEvent = {}, amount = 250.0)
    }
  }
}
