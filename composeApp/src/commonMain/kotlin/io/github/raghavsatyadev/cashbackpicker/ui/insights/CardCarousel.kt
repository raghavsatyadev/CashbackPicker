package io.github.raghavsatyadev.cashbackpicker.ui.insights

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.insights.CardInsight
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.insights_all_reached
import io.github.raghavsatyadev.cashbackpicker.resources.insights_cap
import io.github.raghavsatyadev.cashbackpicker.resources.insights_days_left
import io.github.raghavsatyadev.cashbackpicker.resources.insights_no_cap
import io.github.raghavsatyadev.cashbackpicker.resources.insights_no_waiver
import io.github.raghavsatyadev.cashbackpicker.resources.insights_waiver
import io.github.raghavsatyadev.cashbackpicker.resources.insights_waiver_done
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.text
import io.github.raghavsatyadev.cashbackpicker.ui.theme.rememberAppHaptics
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val ITEM_WIDTH = 248.dp

/**
 * The carousel needs one fixed item height. The card art is fixed; the text below it grows with the
 * font scale, plus room for taller Devanagari lines, so Hindi or 1.5x text doesn't clip.
 */
@Composable
private fun panelHeight(): Dp = ART_HEIGHT + TEXT_HEIGHT * LocalDensity.current.fontScale.coerceAtLeast(1f)

private val ART_HEIGHT = 150.dp
private val TEXT_HEIGHT = 170.dp
private val ART_WIDTH = 216.dp

/**
 * At least [ITEM_WIDTH] wide and pinned to the start edge: a squeezed item masks its end, so text
 * always reads from its first letter, and a wide item (large windows) fills its slot.
 */
private fun Modifier.startAlignedPanel() = layout { measurable, constraints ->
  val slot = if (constraints.hasBoundedWidth) constraints.maxWidth else ITEM_WIDTH.roundToPx()
  val width = maxOf(slot, ITEM_WIDTH.roundToPx())
  val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
  layout(slot, placeable.height) { placeable.placeRelative(0, 0) }
}

/**
 * Owned cards as a multi-browse carousel. Each item is drawn at full width and masked, so a card
 * squeezed to the side shows a slice of its art rather than reflowing.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CardCarousel(cards: List<CardInsight>, onCard: (String) -> Unit, modifier: Modifier = Modifier) {
  val haptics = rememberAppHaptics()
  val panelHeight = panelHeight()
  val state = rememberCarouselState { cards.size }
  HorizontalMultiBrowseCarousel(
    state = state,
    preferredItemWidth = ITEM_WIDTH,
    itemSpacing = 8.dp,
    modifier = modifier.fillMaxWidth().height(panelHeight),
  ) { i ->
    val card = cards[i]
    Box(
      Modifier.maskClip(MaterialTheme.shapes.extraLarge).clickable(role = Role.Button) {
        haptics.tick()
        onCard(card.cardId)
      }
    ) {
      CardPanel(card)
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CardPanel(card: CardInsight) {
  val spatial = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
  Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.startAlignedPanel().height(panelHeight())) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      CardArt(card.name, card.issuer, card.network, card.artColor, width = ART_WIDTH, last4 = card.last4)
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val capFraction =
          if (card.capTotal == null || card.capTotal <= 0.0) 0f
          else ((card.capUsed ?: 0.0) / card.capTotal).toFloat().coerceIn(0f, 1f)
        val cap by animateFloatAsState(capFraction, spatial, label = "cap-ring")
        if (card.capTotal != null) {
          Box(contentAlignment = Alignment.Center) {
            CircularWavyProgressIndicator(progress = { cap }, modifier = Modifier.size(44.dp))
            Text("${(capFraction * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
          }
        }
        Text(
          if (card.capTotal == null) stringResource(Res.string.insights_no_cap)
          else stringResource(Res.string.insights_cap, formatRupees(card.capUsed ?: 0.0), formatRupees(card.capTotal, paise = false)),
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.Medium,
        )
      }
      if (card.hasMilestones) {
        val next by animateFloatAsState(card.nextFraction, spatial, label = "next-milestone")
        LinearWavyProgressIndicator(progress = { next }, modifier = Modifier.fillMaxWidth())
        Text(
          card.next?.text() ?: stringResource(Res.string.insights_all_reached),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
        )
      }
      val w = card.feeWaiver
      Text(
        when {
          w == null -> stringResource(Res.string.insights_no_waiver)
          w.reached -> stringResource(Res.string.insights_waiver_done)
          else ->
            stringResource(Res.string.insights_waiver, formatRupees(w.spent, paise = false), formatRupees(w.target, paise = false)) +
              " · " + pluralStringResource(Res.plurals.insights_days_left, w.daysLeft, w.daysLeft.toString())
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
      )
    }
  }
}
