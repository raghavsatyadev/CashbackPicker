package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.smart_net_bonuses
import io.github.raghavsatyadev.cashbackpicker.resources.smart_net_fee
import io.github.raghavsatyadev.cashbackpicker.resources.smart_net_formula
import io.github.raghavsatyadev.cashbackpicker.resources.smart_net_rewards
import io.github.raghavsatyadev.cashbackpicker.resources.smart_net_title
import io.github.raghavsatyadev.cashbackpicker.resources.smart_net_waived
import io.github.raghavsatyadev.cashbackpicker.resources.smart_net_waiver_left
import io.github.raghavsatyadev.cashbackpicker.smart.FeeValue
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieLine
import io.github.raghavsatyadev.cashbackpicker.ui.components.RupeeText
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.text
import io.github.raghavsatyadev.cashbackpicker.ui.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.stringResource

/** "Net this card year = rewards − fee (+ waiver)" for an owned card. */
@Composable
fun FeeValuePanel(value: FeeValue, modifier: Modifier = Modifier) {
  val s = MaterialTheme.colorScheme
  val negative = value.net < 0.0
  GlassPanel(
    shape = MaterialTheme.shapes.extraLarge,
    color = s.surfaceContainerLow,
    contentColor = s.onSurface,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(stringResource(Res.string.smart_net_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      // Neutral surface: only the figure turns red when the fee is not yet covered.
      RupeeText(value.net, style = MaterialTheme.typography.displaySmall, color = if (negative) s.error else Color.Unspecified)
      Line(stringResource(Res.string.smart_net_rewards, formatRupees(value.rewards)))
      if (value.bonuses > 0.0) Line(stringResource(Res.string.smart_net_bonuses, formatRupees(value.bonuses)))
      if (value.fee > 0.0) {
        Line(stringResource(Res.string.smart_net_fee, formatRupees(value.fee, paise = false)))
        if (value.waived) LottieLine(LottieFiles.FEE_WAIVED, stringResource(Res.string.smart_net_waived, formatRupees(value.fee, paise = false)))
      }
      value.waiverSpendLeft?.let { Line(stringResource(Res.string.smart_net_waiver_left, formatRupees(it, paise = false))) }
      Text(
        stringResource(Res.string.smart_net_formula),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
      )
    }
  }
}

@Composable
private fun Line(text: String) =
  Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"))

@Preview(showBackground = true)
@Composable
private fun FeeValueLightPreview() {
  PreviewHost(dark = false) { FeeValuePanel(FeeValue(rewards = 2_840.0, bonuses = 0.0, fee = 1_499.0, waived = false, waiverSpendLeft = 158_000.0)) }
}

@Preview(showBackground = true)
@Composable
private fun FeeValueDarkWaivedPreview() {
  PreviewHost(dark = true) { FeeValuePanel(FeeValue(rewards = 3_840.0, bonuses = 2_500.0, fee = 1_499.0, waived = true, waiverSpendLeft = null)) }
}
