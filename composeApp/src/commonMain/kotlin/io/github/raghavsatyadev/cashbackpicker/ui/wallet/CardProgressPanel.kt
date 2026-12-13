package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_check_filled
import io.github.raghavsatyadev.cashbackpicker.resources.months
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_all_reached
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_spent_elsewhere
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_spent_year
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_year_start
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieLine
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.text
import io.github.raghavsatyadev.cashbackpicker.ui.filter.ChipRow
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.animateCountUp
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import io.github.raghavsatyadev.cashbackpicker.ui.theme.assistChipEdge

/**
 * This card year's spend against the card's rate tiers and milestones. The app only sees payments
 * made through it, so the user can add what they spent elsewhere this year.
 */
@Composable
internal fun CardProgressPanel(
  card: CardProduct,
  owned: OwnedCard,
  spent: Double,
  onEvent: (WalletEvent) -> Unit,
) {
  val progress = remember(card, spent) { Milestones.progress(card, spent) }
  val goal = progress.steps.lastOrNull()?.spend ?: return
  val fraction by
    animateFloatAsState(
      (spent / goal).toFloat().coerceIn(0f, 1f),
      AppMotion.spatial(),
      label = "card-progress",
    )
  val animatedSpent by animateCountUp(spent)
  val rule = remember(card) { card.upiRules.firstOrNull { it.tiers.isNotEmpty() } }
  val next = remember(card, rule, spent) { Milestones.next(card, rule, spent) }
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerHighest,
    shape = MaterialTheme.shapes.large,
  ) {
    Column(
      Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        stringResource(
          Res.string.wallet_spent_year,
          formatRupees(animatedSpent.toDouble(), paise = false),
        ),
        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.SemiBold,
      )
      LinearWavyProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
      if (next == null) {
        LottieLine(LottieFiles.MILESTONE_UNLOCKED, stringResource(Res.string.wallet_all_reached))
      } else {
        Text(
          next.text(),
          style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      ChipRow {
        progress.steps.forEach { step ->
          AssistChip(
            onClick = {},
            border = assistChipEdge(),
            label = {
              Text(
                step.text(),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
              )
            },
            leadingIcon =
              if (!step.reached) null
              else {
                {
                  Icon(
                    painterResource(Res.drawable.ic_check_filled),
                    null,
                    Modifier.size(AssistChipDefaults.IconSize),
                  )
                }
              },
          )
        }
      }
      YearStartChip(owned.yearStartMonth) { onEvent(WalletEvent.YearStart(card.id, it)) }
      val start =
        remember(owned.yearStartMonth) { Milestones.cardYearStart(nowMs(), owned.yearStartMonth) }
      AmountField(
        Res.string.wallet_spent_elsewhere,
        owned.spentElsewhere.takeIf { owned.spentElsewhereYear == start },
      ) {
        onEvent(WalletEvent.SpentElsewhere(card.id, it))
      }
    }
  }
}

@Composable
private fun YearStartChip(month: Int?, onMonth: (Int) -> Unit) {
  val names = stringArrayResource(Res.array.months)
  var open by remember { mutableStateOf(false) }
  val current = names.getOrNull((month ?: 1) - 1).orEmpty()
  Box {
    AssistChip(
      onClick = { open = true },
      label = { Text(stringResource(Res.string.wallet_year_start, current)) },
      border = assistChipEdge(),
    )
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
      names.forEachIndexed { i, name ->
        DropdownMenuItem(
          text = { Text(name) },
          onClick = {
            onMonth(i + 1)
            open = false
          },
        )
      }
    }
  }
}

@OptIn(kotlin.time.ExperimentalTime::class)
private fun nowMs(): Long = kotlin.time.Clock.System.now().toEpochMilliseconds()
