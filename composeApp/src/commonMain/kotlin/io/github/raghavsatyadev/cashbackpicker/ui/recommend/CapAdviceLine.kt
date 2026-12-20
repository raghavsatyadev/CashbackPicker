package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.cap_advice_better
import io.github.raghavsatyadev.cashbackpicker.resources.cap_advice_line
import io.github.raghavsatyadev.cashbackpicker.resources.cap_advice_none
import io.github.raghavsatyadev.cashbackpicker.resources.cap_used_up
import io.github.raghavsatyadev.cashbackpicker.resources.cap_used_up_none
import io.github.raghavsatyadev.cashbackpicker.resources.cap_used_up_rate
import io.github.raghavsatyadev.cashbackpicker.rules.CapAdvice
import io.github.raghavsatyadev.cashbackpicker.rules.CapAdvisor
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.components.ThemedLottie
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRate
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import org.jetbrains.compose.resources.stringResource

/**
 * "₹40 cap left on Axis. That covers ₹800 of this payment. The rest earns nothing on it. For a payment
 * above ₹4,000, Kiwi earns more." The cap animation plays once beside it.
 */
@Composable
fun CapAdviceLine(advice: CapAdvice, modifier: Modifier = Modifier) {
  val covers = formatRupees(advice.coversSpend, paise = false)
  val better = advice.better
  val above = advice.betterAbove
  CapNotice(
    line = stringResource(Res.string.cap_advice_line, formatRupees(advice.capLeft), advice.cardName, covers),
    detail =
      if (better != null && above != null) {
        stringResource(Res.string.cap_advice_better, formatRupees(above, paise = false), CapAdvisor.name(better))
      } else stringResource(Res.string.cap_advice_none),
    modifier = modifier,
  )
}

/** "Axis has used up its cap. This payment earns 1% on it." */
@Composable
fun CapUsedUpLine(cardName: String, ratePercent: Double, modifier: Modifier = Modifier) {
  CapNotice(
    line = stringResource(Res.string.cap_used_up, cardName),
    detail =
      if (ratePercent > 0.0) stringResource(Res.string.cap_used_up_rate, formatRate(ratePercent))
      else stringResource(Res.string.cap_used_up_none),
    modifier = modifier,
  )
}

@Composable
private fun CapNotice(line: String, detail: String, modifier: Modifier) {
  Surface(
    color = MaterialTheme.colorScheme.tertiaryContainer,
    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    shape = MaterialTheme.shapes.large,
    modifier = modifier.fillMaxWidth().animateContentSize(AppMotion.spatial()),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      ThemedLottie(LottieFiles.CAP_REACHED, modifier = Modifier.size(48.dp), loop = false)
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(line, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"))
        Text(detail, style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"))
      }
    }
  }
}
