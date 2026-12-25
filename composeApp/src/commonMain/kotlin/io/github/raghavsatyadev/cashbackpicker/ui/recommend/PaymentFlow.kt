package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import io.github.raghavsatyadev.appkit.motion.flySource
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieLine
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_help_outline
import io.github.raghavsatyadev.cashbackpicker.resources.pay_card_prompt
import io.github.raghavsatyadev.cashbackpicker.resources.pay_could_not_open
import io.github.raghavsatyadev.cashbackpicker.resources.pay_did_it_go
import io.github.raghavsatyadev.cashbackpicker.resources.pay_dismiss
import io.github.raghavsatyadev.cashbackpicker.resources.pay_failed
import io.github.raghavsatyadev.cashbackpicker.resources.pay_i_paid
import io.github.raghavsatyadev.cashbackpicker.resources.pay_not_paid
import io.github.raghavsatyadev.cashbackpicker.resources.pay_scan_prompt
import io.github.raghavsatyadev.cashbackpicker.resources.pay_simulate
import io.github.raghavsatyadev.cashbackpicker.resources.pay_waiting
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import io.github.raghavsatyadev.cashbackpicker.ui.components.appLabel
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost

/**
 * The pinned panel for a payment in progress: waiting for the app, asking "did it go through?",
 * or saying it failed. Logging happens only through [RecommendEvent.ConfirmPaid] or a SUCCESS.
 */
@Composable
fun PaymentPanel(
  pending: PendingPayment,
  isDebug: Boolean,
  onEvent: (RecommendEvent) -> Unit,
  modifier: Modifier = Modifier,
) {
  val s = MaterialTheme.colorScheme
  val failed = pending.stage == PayStage.FAILED || pending.stage == PayStage.COULD_NOT_OPEN
  Surface(
    modifier = modifier.fillMaxWidth(),
    // 40dp buttons (20dp radius), 24dp in counting their touch-target slack.
    shape = RoundedCornerShape(44.dp),
    color = if (failed) s.errorContainer else s.secondaryContainer,
    contentColor = if (failed) s.onErrorContainer else s.onSecondaryContainer,
    tonalElevation = 2.dp,
  ) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      val app = pending.option.appLabel()
      when (pending.stage) {
        PayStage.WAITING -> {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LoadingIndicator(Modifier.size(40.dp))
            Text(stringResource(Res.string.pay_waiting, app), style = MaterialTheme.typography.titleMedium)
          }
          ConfirmButtons(onEvent)
        }
        PayStage.ASK -> {
          val prompt =
            when {
              pending.option.mode.isCard ->
                stringResource(Res.string.pay_card_prompt, pending.option.cardName ?: app)
              pending.option.mode == PayMode.SCAN -> stringResource(Res.string.pay_scan_prompt, app)
              else -> stringResource(Res.string.pay_did_it_go)
            }
          IconLine(Res.drawable.ic_help_outline, prompt)
          ConfirmButtons(onEvent)
        }
        PayStage.FAILED,
        PayStage.COULD_NOT_OPEN -> {
          val text =
            if (pending.stage == PayStage.FAILED) stringResource(Res.string.pay_failed)
            else stringResource(Res.string.pay_could_not_open)
          LottieLine(LottieFiles.HANDOFF_FAILED, text, size = 56.dp, style = MaterialTheme.typography.titleMedium)
          TextButton(onClick = { onEvent(RecommendEvent.NotPaid) }, colors = onPanel()) {
            Text(stringResource(Res.string.pay_dismiss))
          }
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

@Composable
private fun IconLine(icon: org.jetbrains.compose.resources.DrawableResource, text: String) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Icon(painterResource(icon), contentDescription = null)
    Text(text, style = MaterialTheme.typography.titleMedium)
  }
}

/** Text buttons take the panel's content colour so they stay readable on the error container. */
@Composable
private fun onPanel() = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current)

@Composable
private fun ConfirmButtons(onEvent: (RecommendEvent) -> Unit) {
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Button(
      onClick = { onEvent(RecommendEvent.ConfirmPaid) },
      shapes = ButtonDefaults.shapes(),
      modifier = Modifier.weight(1f).flySource(PAY_CONFIRM_SOURCE),
    ) {
      Text(stringResource(Res.string.pay_i_paid))
    }
    OutlinedButton(
      onClick = { onEvent(RecommendEvent.NotPaid) },
      shapes = ButtonDefaults.shapes(),
      colors = ButtonDefaults.outlinedButtonColors(contentColor = LocalContentColor.current),
      border = BorderStroke(1.dp, LocalContentColor.current),
      modifier = Modifier.weight(1f),
    ) {
      Text(stringResource(Res.string.pay_not_paid))
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun PaymentPanelWaitingLightPreview() {
  PreviewHost(dark = false) {
    PaymentPanel(
      pending = PendingPayment(PreviewFixtures.sampleRecommendation.options.first(), PayStage.WAITING),
      isDebug = false,
      onEvent = {},
      modifier = Modifier.padding(16.dp),
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun PaymentPanelWaitingDarkPreview() {
  PreviewHost(dark = true) {
    PaymentPanel(
      pending = PendingPayment(PreviewFixtures.sampleRecommendation.options.first(), PayStage.WAITING),
      isDebug = false,
      onEvent = {},
      modifier = Modifier.padding(16.dp),
    )
  }
}
