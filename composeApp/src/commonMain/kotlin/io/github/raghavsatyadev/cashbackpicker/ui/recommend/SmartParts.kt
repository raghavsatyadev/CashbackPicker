package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_check_filled
import io.github.raghavsatyadev.cashbackpicker.resources.smart_ask_body
import io.github.raghavsatyadev.cashbackpicker.resources.smart_ask_dismiss
import io.github.raghavsatyadev.cashbackpicker.resources.smart_ask_title
import io.github.raghavsatyadev.cashbackpicker.resources.smart_ask_title_unknown
import io.github.raghavsatyadev.cashbackpicker.resources.smart_ask_yes
import io.github.raghavsatyadev.cashbackpicker.resources.smart_bank_account
import io.github.raghavsatyadev.cashbackpicker.resources.smart_last_time
import io.github.raghavsatyadev.cashbackpicker.resources.smart_last_time_one
import io.github.raghavsatyadev.cashbackpicker.resources.smart_presets
import io.github.raghavsatyadev.cashbackpicker.smart.AmountPresets
import io.github.raghavsatyadev.cashbackpicker.smart.LastTime
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** "Last time: Axis via super.money, ₹12 back", sitting on top of the hero option. */
@Composable
fun LastTimeLine(last: LastTime, modifier: Modifier = Modifier) {
  val payWith = last.cardName ?: stringResource(Res.string.smart_bank_account)
  val back = formatRupees(last.earned)
  val text =
    last.appName?.let { stringResource(Res.string.smart_last_time, payWith, it, back) }
      ?: stringResource(Res.string.smart_last_time_one, payWith, back)
  GlassPanel(
    color = MaterialTheme.colorScheme.tertiaryContainer,
    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    shape = MaterialTheme.shapes.large,
    modifier = modifier.fillMaxWidth(),
  ) {
    Text(
      text,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.Medium,
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
    )
  }
}

/** ₹100 / ₹500 / ₹2,000 for a QR with no amount; picking one re-sorts the options by rupees. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AmountPresetRow(amount: Double?, onPick: (Double) -> Unit, modifier: Modifier = Modifier) {
  val haptics = rememberAppHaptics()
  val selected = AmountPresets.selected(amount)
  val label = stringResource(Res.string.smart_presets)
  Row(
    modifier.fillMaxWidth().padding(top = 8.dp).semantics { contentDescription = label },
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    AmountPresets.values.forEach { value ->
      val on = value == selected
      EnergyChip(
        onClick = {
          haptics.tick()
          onPick(value)
        },
        selected = on,
        modifier = Modifier.weight(1f),
        leadingIcon =
          if (on) {
            { Icon(painterResource(Res.drawable.ic_check_filled), null, Modifier.size(16.dp)) }
          } else null,
      ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
          Text(
            formatRupees(value, paise = false),
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
          )
        }
      }
    }
  }
}

/** "Was this for groceries?" with a Yes chip for the guess and the other likely categories. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryAskCard(ask: CategoryAsk, onPick: (Category) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
  val haptics = rememberAppHaptics()
  GlassPanel(
    color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    shape = MaterialTheme.shapes.extraLarge,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      val guess = ask.guess
      Text(
        if (guess != null) stringResource(Res.string.smart_ask_title, stringResource(guess.label()))
        else stringResource(Res.string.smart_ask_title_unknown),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
      )
      Text(stringResource(Res.string.smart_ask_body), style = MaterialTheme.typography.bodySmall)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ask.choices.forEach { c ->
          val isGuess = c == guess
          EnergyChip(
            onClick = {
              haptics.confirm()
              onPick(c)
            },
            selected = isGuess,
            leadingIcon =
              if (isGuess) {
                { Icon(painterResource(Res.drawable.ic_check_filled), null, Modifier.size(18.dp)) }
              } else null,
          ) {
            Text(
              if (isGuess) stringResource(Res.string.smart_ask_yes)
              else stringResource(c.label()).replaceFirstChar { it.uppercase() }
            )
          }
        }
      }
      EnergyGhostButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
        Text(stringResource(Res.string.smart_ask_dismiss))
      }
    }
  }
}
