package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_open_in_new
import io.github.raghavsatyadev.cashbackpicker.resources.ic_star_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_warning_amber_filled
import io.github.raghavsatyadev.cashbackpicker.resources.option_any_app
import io.github.raghavsatyadev.cashbackpicker.resources.option_bank_via
import io.github.raghavsatyadev.cashbackpicker.resources.option_best
import io.github.raghavsatyadev.cashbackpicker.resources.option_card_via
import io.github.raghavsatyadev.cashbackpicker.resources.option_mode_handoff
import io.github.raghavsatyadev.cashbackpicker.resources.option_mode_scan
import io.github.raghavsatyadev.cashbackpicker.resources.option_pay_in
import io.github.raghavsatyadev.cashbackpicker.resources.option_rate
import io.github.raghavsatyadev.cashbackpicker.resources.option_source
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.rules.OptionWarning
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import io.github.raghavsatyadev.cashbackpicker.rules.PayOption
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The app's display name, or "any UPI app" for the system chooser. */
@Composable
fun PayOption.appLabel(): String = appName ?: stringResource(Res.string.option_any_app)

@Composable
private fun PayOption.title(): String =
  when (funding) {
    Funding.RUPAY_CREDIT -> stringResource(Res.string.option_card_via, cardName.orEmpty(), appLabel())
    Funding.BANK_ACCOUNT -> stringResource(Res.string.option_bank_via, appLabel())
  }

@Composable
private fun PayOption.modeLine(): String =
  when (mode) {
    PayMode.HANDOFF -> stringResource(Res.string.option_mode_handoff, appLabel())
    PayMode.SCAN -> stringResource(Res.string.option_mode_scan, appLabel())
  }

/** The reward as the headline figure: rupees when the amount is known, the rate otherwise. */
@Composable
private fun PayOption.headline(): String =
  (if (approx) "≈ " else "") +
    (rewardRupees?.let(::formatRupees) ?: stringResource(Res.string.option_rate, formatRate(ratePercent)))

/**
 * One way to pay. The top pick ([hero]) is a large primary-container card with a full-width pay
 * button; the rest are compact tonal rows.
 */
@Composable
fun OptionCard(
  option: PayOption,
  hero: Boolean,
  onPay: () -> Unit,
  onSource: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val s = MaterialTheme.colorScheme
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = if (hero) MaterialTheme.shapes.extraLarge else MaterialTheme.shapes.large,
    colors =
      CardDefaults.cardColors(
        containerColor = if (hero) s.primaryContainer else s.surfaceContainer,
        contentColor = if (hero) s.onPrimaryContainer else s.onSurface,
      ),
  ) {
    Column(
      modifier = Modifier.padding(if (hero) 20.dp else 16.dp),
      verticalArrangement = Arrangement.spacedBy(if (hero) 10.dp else 6.dp),
    ) {
      if (hero) BestPickLabel()
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (option.cardName != null && option.cardIssuer != null) {
          CardArt(
            option.cardName,
            option.cardIssuer,
            option.cardNetwork ?: "RuPay",
            option.cardArtColor,
            size = if (hero) CardArtSize.M else CardArtSize.S,
            sheen = hero,
            cardId = option.cardId,
          )
          Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
          Text(
            option.title(),
            style = if (hero) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            option.modeLine(),
            style = MaterialTheme.typography.bodyMedium,
            color = if (hero) s.onPrimaryContainer.copy(alpha = 0.8f) else s.onSurfaceVariant,
          )
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
          Text(
            option.headline(),
            Modifier.spokenAs(rememberRupeeSpeech().speakIn(option.headline())),
            style = if (hero) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            // onPrimaryContainer: primary-on-primaryContainer misses AA (4.5:1) in some dynamic schemes.
            color = if (hero) s.onPrimaryContainer else s.onSurface,
          )
          if (option.rewardRupees != null) {
            Text(
              stringResource(Res.string.option_rate, formatRate(option.ratePercent)),
              style = MaterialTheme.typography.labelMedium,
            )
          }
        }
      }
      if (option.warnings.isNotEmpty()) WarningChips(option.warnings)
      option.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
      MilestoneLine(option.next, option.milestoneBonus)
      Row(verticalAlignment = Alignment.CenterVertically) {
        val label = stringResource(Res.string.option_pay_in, option.appLabel())
        if (hero) {
          Button(
            onClick = onPay,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.weight(1f).heightIn(min = ButtonDefaults.MediumContainerHeight),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
          ) {
            Text(label, style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight))
          }
        } else {
          FilledTonalButton(onClick = onPay, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f)) {
            Text(label)
          }
        }
        option.sourceUrl?.let { url ->
          IconButton(onClick = { onSource(url) }) {
            Icon(painterResource(Res.drawable.ic_open_in_new), stringResource(Res.string.option_source))
          }
        }
      }
    }
  }
}


@Preview(showBackground = true)
@Composable
private fun OptionCardLightPreview() {
  PreviewHost {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      val options = PreviewFixtures.sampleRecommendation.options
      OptionCard(options[0], hero = true, onPay = {}, onSource = {})
      OptionCard(options[1], hero = false, onPay = {}, onSource = {})
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun OptionCardDarkPreview() {
  PreviewHost(dark = true) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      val options = PreviewFixtures.sampleRecommendation.options
      OptionCard(options[0], hero = true, onPay = {}, onSource = {})
      OptionCard(options[1], hero = false, onPay = {}, onSource = {})
    }
  }
}

@Composable
private fun BestPickLabel() {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Icon(
      painterResource(Res.drawable.ic_star_filled),
      contentDescription = null,
      tint = MaterialTheme.colorScheme.tertiary,
      modifier = Modifier.size(18.dp),
    )
    Text(
      stringResource(Res.string.option_best),
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.Bold,
    )
  }
}

/** Small pills for what could stop the reward; serious ones use the error colours. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WarningChips(warnings: ImmutableList<OptionWarning>, modifier: Modifier = Modifier) {
  val s = MaterialTheme.colorScheme
  FlowRow(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    for (w in warnings) {
      Surface(
        shape = MaterialTheme.shapes.small,
        color = if (w.isSerious) s.errorContainer else s.secondaryContainer,
        contentColor = if (w.isSerious) s.onErrorContainer else s.onSecondaryContainer,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          if (w.isSerious) {
            Icon(painterResource(Res.drawable.ic_warning_amber_filled), null, Modifier.size(14.dp))
          }
          Text(stringResource(w.label()), style = MaterialTheme.typography.labelMedium)
        }
      }
    }
  }
}
