package io.github.raghavsatyadev.cashbackpicker.ui.insights

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.zIndex
import io.github.raghavsatyadev.cashbackpicker.resources.insights_card_details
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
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

/** How much of each stacked card shows: issuer plus a two-line name. */
private val PEEK = 84.dp

/** How far each strip runs under the next one, so the next card's rounded top sits on it. */
private val TUCK = 20.dp

/**
 * Owned cards as a wallet: the chosen card is shown whole with its progress below it, and the rest
 * sit stacked underneath, each showing its top edge. Tapping a stacked card brings it to the front.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CardCarousel(cards: List<CardInsight>, onCard: (String) -> Unit, modifier: Modifier = Modifier) {
  if (cards.isEmpty()) return
  val haptics = rememberAppHaptics()
  var frontId by rememberSaveable { mutableStateOf(cards.first().cardId) }
  val front = cards.firstOrNull { it.cardId == frontId } ?: cards.first()
  val rest = cards.filter { it.cardId != front.cardId }
  val slide = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
  val fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
  val fadeOutSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
  BoxWithConstraints(modifier.fillMaxWidth()) {
    val artWidth = maxWidth
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      AnimatedContent(
        targetState = front,
        contentKey = { it.cardId },
        transitionSpec = {
          (slideInVertically(slide) { it / 3 } +
            fadeIn(fadeInSpec)) togetherWith
            fadeOut(fadeOutSpec) using SizeTransform(clip = false)
        },
        label = "wallet-front",
      ) { card ->
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          CardArt(card.name, card.issuer, card.network, card.artColor, width = artWidth, sheen = true, last4 = card.last4, cardId = card.cardId)
          CardStats(card)
          FilledTonalButton(
            onClick = {
              haptics.tick()
              onCard(card.cardId)
            },
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.align(Alignment.CenterHorizontally),
          ) {
            Text(stringResource(Res.string.insights_card_details))
          }
        }
      }
      if (rest.isNotEmpty()) {
        Box(Modifier.fillMaxWidth().height(PEEK * rest.size)) {
          rest.forEachIndexed { i, card ->
            key(card.cardId) {
              val y by animateDpAsState(PEEK * i, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "stack-y")
              CardArt(
                card.name,
                card.issuer,
                card.network,
                card.artColor,
                width = artWidth,
                peekHeight = if (i == rest.lastIndex) PEEK else PEEK + TUCK,
                cardId = card.cardId,
                modifier =
                  Modifier.offset(y = y).zIndex(i.toFloat()).clickable(role = Role.Button) {
                    haptics.tick()
                    frontId = card.cardId
                  },
              )
            }
          }
        }
      }
    }
  }
}

/** Cap, next milestone and fee waiver for the card at the front of the wallet. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CardStats(card: CardInsight) {
  val spatial = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
  Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
      )
    }
  }
}
