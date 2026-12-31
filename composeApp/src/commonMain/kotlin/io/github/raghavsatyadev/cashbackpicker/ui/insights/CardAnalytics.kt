package io.github.raghavsatyadev.cashbackpicker.ui.insights

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.insights.CardInsight
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_chevron_right
import io.github.raghavsatyadev.cashbackpicker.resources.insights_all_reached
import io.github.raghavsatyadev.cashbackpicker.resources.insights_cap
import io.github.raghavsatyadev.cashbackpicker.resources.insights_days_left
import io.github.raghavsatyadev.cashbackpicker.resources.insights_no_cap
import io.github.raghavsatyadev.cashbackpicker.resources.insights_no_waiver
import io.github.raghavsatyadev.cashbackpicker.resources.insights_waiver
import io.github.raghavsatyadev.cashbackpicker.resources.insights_waiver_done
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.components.cardPress
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.shortIssuer
import io.github.raghavsatyadev.cashbackpicker.ui.components.text
import io.github.raghavsatyadev.cashbackpicker.ui.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.cardContainerKey
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedCardArt
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedContainer
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.animateCountUp
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * One owned card's month in Insights: its art and name, then the cap ring, next milestone and fee
 * waiver. Tapping the row opens Card Details, which grows out of it (shared container and art).
 */
@Composable
fun CardAnalyticsRow(card: CardInsight, onCard: (String) -> Unit, modifier: Modifier = Modifier) {
  val s = MaterialTheme.colorScheme
  val press = remember { MutableInteractionSource() }
  GlassPanel(
    onClick = { onCard(card.cardId) },
    interactionSource = press,
    shape = MaterialTheme.shapes.extraLarge,
    color = s.surfaceContainerLow,
    modifier =
      modifier
        .fillMaxWidth()
        .sharedContainer(cardContainerKey(card.cardId), corner = 32.dp)
        .cardPress(press),
  ) {
    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Box(Modifier.width(CardArtSize.S.width), contentAlignment = Alignment.Center) {
          CardArt(
            name = card.name,
            issuer = card.issuer,
            network = card.network,
            artColor = card.artColor,
            artAccentColor = card.artAccentColor,
            artMotif = card.artMotif,
            portrait = card.portrait,
            size = CardArtSize.S,
            sheen = true,
            cardId = card.cardId,
            modifier = Modifier.sharedCardArt(card.cardId, corner = CardArtSize.S.effectiveCorner(card.portrait)),
          )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            card.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            listOfNotNull(shortIssuer(card.issuer), card.last4?.let { "•••• $it" }).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = s.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Icon(painterResource(Res.drawable.ic_chevron_right), null, tint = s.onSurfaceVariant)
      }
      HorizontalDivider(color = s.outlineVariant.copy(alpha = 0.5f))
      CardStats(card)
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun CardAnalyticsLightPreview() {
  PreviewHost(dark = false) { CardAnalyticsPreviewBody() }
}

@Preview(showBackground = true)
@Composable
private fun CardAnalyticsDarkPreview() {
  PreviewHost(dark = true) { CardAnalyticsPreviewBody() }
}

@Composable
private fun CardAnalyticsPreviewBody() {
  Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    PreviewFixtures.sampleCardInsights.forEach { CardAnalyticsRow(it, onCard = {}) }
  }
}

/** Cap ring, next milestone and fee waiver for one card this month. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CardStats(card: CardInsight, modifier: Modifier = Modifier) {
  val spatial = AppMotion.spatial<Float>()
  val s = MaterialTheme.colorScheme
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      val capFraction =
        if (card.capTotal == null || card.capTotal <= 0.0) 0f
        else ((card.capUsed ?: 0.0) / card.capTotal).toFloat().coerceIn(0f, 1f)
      val cap by animateFloatAsState(capFraction, spatial, label = "cap-ring")
      val capUsed by animateCountUp(card.capUsed ?: 0.0)
      if (card.capTotal != null) {
        Box(contentAlignment = Alignment.Center) {
          CircularWavyProgressIndicator(progress = { cap }, modifier = Modifier.size(44.dp))
          Text(
            "${(cap * 100f).roundToInt().coerceIn(0, 100)}%",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            textAlign = TextAlign.Center,
          )
        }
      }
      Text(
        if (card.capTotal == null) stringResource(Res.string.insights_no_cap)
        else
          stringResource(
            Res.string.insights_cap,
            formatRupees(capUsed.toDouble()),
            formatRupees(card.capTotal, paise = false),
          ),
        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.Medium,
      )
    }
    if (card.hasMilestones) {
      val next by animateFloatAsState(card.nextFraction, spatial, label = "next-milestone")
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          card.next?.text() ?: stringResource(Res.string.insights_all_reached),
          style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
          color = s.onSurfaceVariant,
        )
        LinearWavyProgressIndicator(progress = { next }, modifier = Modifier.fillMaxWidth())
      }
    }
    val w = card.feeWaiver
    Text(
      when {
        w == null -> stringResource(Res.string.insights_no_waiver)
        w.reached -> stringResource(Res.string.insights_waiver_done)
        else ->
          stringResource(
            Res.string.insights_waiver,
            formatRupees(w.spent, paise = false),
            formatRupees(w.target, paise = false),
          ) +
            " · " +
            pluralStringResource(Res.plurals.insights_days_left, w.daysLeft, w.daysLeft.toString())
      },
      style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
      color = s.onSurfaceVariant,
    )
  }
}
