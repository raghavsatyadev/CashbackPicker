package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_trending_up
import io.github.raghavsatyadev.cashbackpicker.resources.milestone_next_bonus
import io.github.raghavsatyadev.cashbackpicker.resources.milestone_next_fee
import io.github.raghavsatyadev.cashbackpicker.resources.milestone_next_rate
import io.github.raghavsatyadev.cashbackpicker.resources.option_milestone_bonus
import io.github.raghavsatyadev.cashbackpicker.resources.step_bonus
import io.github.raghavsatyadev.cashbackpicker.resources.step_fee
import io.github.raghavsatyadev.cashbackpicker.resources.step_rate
import io.github.raghavsatyadev.cashbackpicker.rules.CardProgress
import io.github.raghavsatyadev.cashbackpicker.rules.MilestoneKind
import io.github.raghavsatyadev.cashbackpicker.rules.NextMilestone
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** "Spend ₹X more for 4% back", "... to waive the annual fee" or "... for a ₹Y bonus". */
@Composable
fun NextMilestone.text(): String {
  val left = formatRupees(spendLeft, paise = false)
  return when {
    ratePercent != null -> stringResource(Res.string.milestone_next_rate, left, formatRate(ratePercent))
    kind == MilestoneKind.FEE_WAIVER -> stringResource(Res.string.milestone_next_fee, left)
    else -> stringResource(Res.string.milestone_next_bonus, left, formatRupees(valueRupees ?: 0.0, paise = false))
  }
}

/** "₹50,000 · 3%", "₹1,50,000 · fee waived" or "₹5,00,000 · ₹5,000 bonus". */
@Composable
fun CardProgress.Step.text(): String {
  val at = formatRupees(spend, paise = false)
  return when {
    ratePercent != null -> stringResource(Res.string.step_rate, at, formatRate(ratePercent))
    milestone?.kind == MilestoneKind.FEE_WAIVER -> stringResource(Res.string.step_fee, at)
    else -> stringResource(Res.string.step_bonus, at, formatRupees(milestone?.valueRupees ?: 0.0, paise = false))
  }
}

/** The top-up this payment earns and what the card unlocks next, under an option. */
@Composable
fun MilestoneLine(next: NextMilestone?, bonus: Double?, modifier: Modifier = Modifier) {
  if (next == null && bonus == null) return
  Row(modifier, verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Icon(
      painterResource(Res.drawable.ic_trending_up),
      contentDescription = null,
      tint = MaterialTheme.colorScheme.tertiary,
      modifier = Modifier.size(18.dp),
    )
    Column {
      bonus?.let {
        Text(
          stringResource(Res.string.option_milestone_bonus, formatRupees(it)),
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.SemiBold,
        )
      }
      next?.let {
        Text(it.text(), style = MaterialTheme.typography.bodySmall, color = LocalContentColor.current.copy(alpha = 0.85f))
      }
    }
  }
}


@Preview(showBackground = true)
@Composable
private fun MilestoneLineLightPreview() {
  PreviewHost {
    MilestoneLine(NextMilestone(spendLeft = 18_500.0, ratePercent = 4.0), bonus = 250.0, Modifier.padding(16.dp))
  }
}

@Preview(showBackground = true)
@Composable
private fun MilestoneLineDarkPreview() {
  PreviewHost(dark = true) {
    MilestoneLine(
      NextMilestone(spendLeft = 42_000.0, kind = MilestoneKind.FEE_WAIVER, valueRupees = 1499.0),
      bonus = null,
      Modifier.padding(16.dp),
    )
  }
}
