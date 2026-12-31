package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.theme.ui.assistChipEdge
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.action_cancel
import io.github.raghavsatyadev.cashbackpicker.resources.action_done
import io.github.raghavsatyadev.cashbackpicker.resources.ic_check_filled
import io.github.raghavsatyadev.cashbackpicker.resources.months
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_all_reached
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_membership_start
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_spent_elsewhere
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_spent_year
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_year_start
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieLine
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.text
import io.github.raghavsatyadev.cashbackpicker.ui.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.filter.ChipRow
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.animateCountUp
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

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
  GlassPanel(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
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
          // A read-only milestone, so a plain pill rather than a chip that looks tappable.
          Surface(
            // The same 48dp row the chip took.
            modifier = Modifier.padding(vertical = 8.dp),
            shape = MaterialTheme.shapes.small,
            color = Color.Transparent,
            border = assistChipEdge(),
          ) {
            Row(
              Modifier.heightIn(min = 32.dp).padding(horizontal = 12.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (step.reached) {
                Icon(
                  painterResource(Res.drawable.ic_check_filled),
                  null,
                  Modifier.size(AssistChipDefaults.IconSize),
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
              Text(
                step.text(),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
              )
            }
          }
        }
      }
      val isMembership =
        remember(card) {
          card.variant != null || card.upiRules.any { it.tiersRetroactive }
        }
      YearStartChip(
        month = owned.yearStartMonth,
        day = owned.yearStartDay,
        isMembership = isMembership,
        onDate = { m, d -> onEvent(WalletEvent.YearStart(card.id, m, d)) },
      )
      val start =
        remember(owned.yearStartMonth, owned.yearStartDay) {
          Milestones.cardYearStart(nowMs(), owned.yearStartMonth, owned.yearStartDay)
        }
      AmountField(
        Res.string.wallet_spent_elsewhere,
        owned.spentElsewhere.takeIf { Milestones.matchesCardYear(owned.spentElsewhereYear, start) },
      ) {
        onEvent(WalletEvent.SpentElsewhere(card.id, it))
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun YearStartChip(
  month: Int?,
  day: Int?,
  isMembership: Boolean,
  onDate: (month: Int, day: Int) -> Unit,
) {
  val names = stringArrayResource(Res.array.months)
  var open by remember { mutableStateOf(false) }
  val startMonth = (month ?: 1).coerceIn(1, 12)
  val startDay = (day ?: 1).coerceIn(1, 31)
  val monthName = names.getOrNull(startMonth - 1).orEmpty()
  val formattedDate = "$startDay $monthName"
  val labelRes = if (isMembership) Res.string.wallet_membership_start else Res.string.wallet_year_start
  Box {
    AssistChip(
      onClick = { open = true },
      label = { Text(stringResource(labelRes, formattedDate)) },
      border = assistChipEdge(),
    )
    if (open) {
      val (initYear, initMonth, initDay) =
        remember(month, day) { Milestones.cardYearStartDate(nowMs(), month, day) }
      val pickerState =
        rememberDatePickerState(
          initialSelectedDateMillis = IndiaTime.utcStartOfDay(initYear, initMonth, initDay),
        )
      DatePickerDialog(
        onDismissRequest = { open = false },
        confirmButton = {
          TextButton(
            onClick = {
              pickerState.selectedDateMillis?.let { utcMs ->
                val (_, pickedMonth, pickedDay) = IndiaTime.utcDate(utcMs)
                onDate(pickedMonth, pickedDay)
              }
              open = false
            },
          ) {
            Text(stringResource(Res.string.action_done))
          }
        },
        dismissButton = {
          TextButton(onClick = { open = false }) {
            Text(stringResource(Res.string.action_cancel))
          }
        },
      ) {
        DatePicker(state = pickerState)
      }
    }
  }
}

@OptIn(kotlin.time.ExperimentalTime::class)
private fun nowMs(): Long = kotlin.time.Clock.System.now().toEpochMilliseconds()
