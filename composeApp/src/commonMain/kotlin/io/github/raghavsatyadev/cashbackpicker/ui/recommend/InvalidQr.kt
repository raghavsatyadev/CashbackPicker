package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.home_paste
import io.github.raghavsatyadev.cashbackpicker.resources.home_pick_image
import io.github.raghavsatyadev.cashbackpicker.resources.home_scan
import io.github.raghavsatyadev.cashbackpicker.resources.ic_link_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_qr_code_scanner_filled
import io.github.raghavsatyadev.cashbackpicker.resources.recover_body
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_missing_payee
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_not_upi
import io.github.raghavsatyadev.cashbackpicker.resources.rounded_image_24
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.components.ThemedLottie
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import io.github.raghavsatyadev.appkit.theme.ui.controlBorder

/** How the user can get a readable QR back on the Recommend screen. */
enum class QrRecovery {
  SCAN,
  PHOTO,
  PASTE,
}

/**
 * The scanned or shared text was not a payable UPI QR. The themed scanner animation (a still frame
 * with reduced motion) sits above the reason and the three ways to try again.
 */
@Composable
fun InvalidQrContent(
  problem: ParseProblem,
  onRecover: (QrRecovery) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    ThemedLottie(LottieFiles.SCANNER_UNAVAILABLE, Modifier.size(144.dp), loop = false)
    Text(
      stringResource(
        when (problem) {
          ParseProblem.NOT_UPI -> Res.string.recommend_not_upi
          ParseProblem.MISSING_PAYEE -> Res.string.recommend_missing_payee
        }
      ),
      style = MaterialTheme.typography.titleMedium,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(top = 8.dp),
    )
    Text(
      stringResource(Res.string.recover_body),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(top = 6.dp),
    )
    Spacer(Modifier.height(20.dp))
    Column(Modifier.widthIn(max = 320.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Button(
        onClick = { onRecover(QrRecovery.SCAN) },
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.fillMaxWidth().heightIn(min = ButtonDefaults.MediumContainerHeight),
        contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
      ) {
        Icon(
          painterResource(Res.drawable.ic_qr_code_scanner_filled),
          contentDescription = null,
          modifier = Modifier.size(ButtonDefaults.iconSizeFor(ButtonDefaults.MediumContainerHeight)),
        )
        Text(stringResource(Res.string.home_scan), Modifier.padding(start = 8.dp))
      }
      FilledTonalButton(
        onClick = { onRecover(QrRecovery.PHOTO) },
        border = controlBorder(),
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(painterResource(Res.drawable.rounded_image_24), contentDescription = null)
        Text(stringResource(Res.string.home_pick_image), Modifier.padding(start = 8.dp))
      }
      OutlinedButton(
        onClick = { onRecover(QrRecovery.PASTE) },
        shapes = ButtonDefaults.shapes(),
        border = controlBorder(),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(painterResource(Res.drawable.ic_link_filled), contentDescription = null)
        Text(stringResource(Res.string.home_paste), Modifier.padding(start = 8.dp))
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun InvalidQrLightPreview() {
  PreviewHost(dark = false) {
    InvalidQrContent(ParseProblem.NOT_UPI, onRecover = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun InvalidQrDarkPreview() {
  PreviewHost(dark = true) {
    InvalidQrContent(ParseProblem.MISSING_PAYEE, onRecover = {})
  }
}
