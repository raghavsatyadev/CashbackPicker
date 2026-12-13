package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.controlBorder

/** An empty or failed screen: a themed Lottie scene, a title, a hint and an optional action. */
@Composable
fun EmptyState(
  lottie: String,
  title: String,
  body: String,
  modifier: Modifier = Modifier,
  action: String? = null,
  onAction: () -> Unit = {},
) {
  Column(
    modifier.fillMaxWidth().padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    ThemedLottie(lottie, Modifier.size(180.dp))
    Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    Text(
      body,
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    if (action != null) {
      FilledTonalButton(
        onClick = onAction,
        border = controlBorder(),
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text(action)
      }
    }
  }
}


@Preview(showBackground = true)
@Composable
private fun EmptyStateLightPreview() {
  PreviewHost {
    EmptyState(
      lottie = LottieFiles.EMPTY_HISTORY,
      title = "No payments yet",
      body = "Scan a QR to see which card earns the most.",
      action = "Scan a QR",
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun EmptyStateDarkPreview() {
  PreviewHost(dark = true) {
    EmptyState(lottie = LottieFiles.EMPTY_WALLET, title = "Your wallet is empty", body = "Add the cards and UPI apps you use.")
  }
}
