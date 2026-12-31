package io.github.raghavsatyadev.cashbackpicker.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergySheet
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.home_pick_image
import io.github.raghavsatyadev.cashbackpicker.resources.home_setup_action
import io.github.raghavsatyadev.cashbackpicker.resources.home_setup_hint
import io.github.raghavsatyadev.cashbackpicker.resources.scan_explain_body
import io.github.raghavsatyadev.cashbackpicker.resources.scan_explain_ok
import io.github.raghavsatyadev.cashbackpicker.resources.scan_explain_title
import io.github.raghavsatyadev.cashbackpicker.resources.scanner_unavailable_body
import io.github.raghavsatyadev.cashbackpicker.resources.scanner_unavailable_title
import io.github.raghavsatyadev.cashbackpicker.ui.components.EmptyState
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SetupCard(onWallet: () -> Unit) {
  GlassPanel(
    hue = EnergyHue.Gold,
    glow = { 0.7f },
    shape = RoundedCornerShape(32.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      Modifier.padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        stringResource(Res.string.home_setup_hint),
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.weight(1f),
      )
      EnergyButton(
        onClick = onWallet,
        hue = EnergyHue.Gold,
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text(stringResource(Res.string.home_setup_action))
      }
    }
  }
}

@Composable
internal fun ScannerUnavailableSheet(onDismiss: () -> Unit, onPickImage: () -> Unit) {
  EnergySheet(onDismissRequest = onDismiss) {
    EmptyState(
      lottie = LottieFiles.SCANNER_UNAVAILABLE,
      title = stringResource(Res.string.scanner_unavailable_title),
      body = stringResource(Res.string.scanner_unavailable_body),
      action = stringResource(Res.string.home_pick_image),
      onAction = onPickImage,
      modifier = Modifier.padding(bottom = 24.dp),
    )
  }
}

/** Shown once before the first scan, ahead of the system camera prompt. */
@Composable
internal fun ScanExplainSheet(onDismiss: () -> Unit, onOpen: () -> Unit) {
  EnergySheet(onDismissRequest = onDismiss) {
    EmptyState(
      lottie = LottieFiles.ONBOARD_SCAN,
      title = stringResource(Res.string.scan_explain_title),
      body = stringResource(Res.string.scan_explain_body),
      action = stringResource(Res.string.scan_explain_ok),
      onAction = onOpen,
      modifier = Modifier.padding(bottom = 24.dp),
    )
  }
}
