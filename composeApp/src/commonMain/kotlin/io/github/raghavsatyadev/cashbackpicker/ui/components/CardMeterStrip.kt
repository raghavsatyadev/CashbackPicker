package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyBar
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.OnEnergy
import io.github.raghavsatyadev.appkit.energy.fill
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.insights.CardInsights
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.insights_cap
import io.github.raghavsatyadev.cashbackpicker.resources.insights_earned
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.COUNT_UP_STIFFNESS
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toImmutableMap
import org.jetbrains.compose.resources.stringResource

/** What one card has earned this month and how much of its cap is used. */
@Immutable
data class CardMeter(val earnedThisMonth: Double, val capUsed: Double?, val capTotal: Double?)

/** A [CardMeter] for every card in the wallet, keyed by card id. */
fun cardMetersOf(
  cards: List<OwnedCard>,
  catalog: Catalog,
  payments: List<LoggedPayment>,
  nowMs: Long,
): ImmutableMap<String, CardMeter> {
  val insights = CardInsights.of(cards, catalog, payments, nowMs).associateBy { it.cardId }
  val month = IndiaTime.monthKey(nowMs)
  val earned =
    payments
      .filter { it.month == month && it.cardId != null }
      .groupBy { it.cardId.orEmpty() }
      .mapValues { (_, list) -> list.sumOf { it.earned } }
  return cards
    .associate { owned ->
      val insight = insights[owned.cardId]
      owned.cardId to CardMeter(earned[owned.cardId] ?: 0.0, insight?.capUsed, insight?.capTotal)
    }
    .toImmutableMap()
}

/**
 * "Earned this month" and the cap bar, inside a pick. The figure rolls and the bar fills whenever
 * [meter] changes. [landed] is the reward a coin just delivered. With no card ([meter] null) only
 * that landing shows.
 */
@Composable
fun CardMeterStrip(meter: CardMeter?, landed: Double?, modifier: Modifier = Modifier) {
  val s = MaterialTheme.colorScheme
  GlassPanel(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = s.surfaceContainerLow,
    contentColor = s.onSurface,
  ) {
    Column(
      Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          Text(
            stringResource(Res.string.insights_earned),
            style = MaterialTheme.typography.labelMedium,
            color = s.onSurfaceVariant,
          )
          if (meter != null) {
            val earned by animateMeter(meter.earnedThisMonth.toFloat(), 0.5f)
            Text(
              formatRupees(earned.toDouble()),
              style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
              fontWeight = FontWeight.Bold,
              color = if (isDarkEnergy) EnergyHue.Gold.core else EnergyHue.Gold.ink,
            )
          }
        }
        // Always laid out, so the strip doesn't grow when the coin lands.
        androidx.compose.foundation.layout.Box(
          modifier =
            (if (landed != null) Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            else Modifier.alpha(0f).clearAndSetSemantics {})
              .clip(CircleShape)
              .background(Brush.linearGradient(EnergyHue.Gold.fill())),
        ) {
          Text(
            "+${formatRupees(landed ?: 0.0)}",
            Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = OnEnergy,
          )
        }
      }
      val total = meter?.capTotal?.takeIf { it > 0.0 }
      if (meter != null && total != null) {
        val used by animateMeter((meter.capUsed ?: 0.0).toFloat(), 0.5f)
        Text(
          stringResource(
            Res.string.insights_cap,
            formatRupees(used.toDouble()),
            formatRupees(total, paise = false),
          ),
          style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
          color = s.onSurfaceVariant,
        )
        val fraction by
          animateFloatAsState(
            ((meter.capUsed ?: 0.0) / total).toFloat().coerceIn(0f, 1f),
            AppMotion.effects(),
          )
        EnergyBar(
          progress = { fraction.coerceIn(0f, 1f) },
          hue = if (fraction >= 0.9f) EnergyHue.Coral else EnergyHue.Gold,
          modifier = Modifier.fillMaxWidth(),
          thickness = 8.dp,
        )
      }
    }
  }
}

/** Rolls a figure to [target] without overshoot; unlike a count-up it starts at the first value. */
@Composable
private fun animateMeter(target: Float, threshold: Float) =
  animateFloatAsState(
    target,
    if (LocalAnimationsEnabled.current) {
      spring(Spring.DampingRatioNoBouncy, COUNT_UP_STIFFNESS, threshold)
    } else {
      snap()
    },
  )

@Composable
private fun CardMeterStripSamples() {
  Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    CardMeterStrip(CardMeter(245.0, 180.0, 500.0), landed = null)
    CardMeterStrip(CardMeter(282.5, 217.5, 500.0), landed = 37.5)
  }
}

@Preview(showBackground = true)
@Composable
private fun CardMeterStripLightPreview() {
  PreviewHost(dark = false) { CardMeterStripSamples() }
}

@Preview(showBackground = true)
@Composable
private fun CardMeterStripDarkPreview() {
  PreviewHost(dark = true) { CardMeterStripSamples() }
}
