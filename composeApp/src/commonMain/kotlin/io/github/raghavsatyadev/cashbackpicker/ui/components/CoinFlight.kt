package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.runtime.remember
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.motion.FlyToTargetState
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * A logged reward on its way to the card it was earned on. Until [landed] that card's meter keeps
 * showing [pre], its standing before the payment.
 */
@Immutable
data class CoinFlightEvent(
  val id: Long,
  val targetKey: String,
  val cardId: String?,
  val earned: Double,
  val via: String,
  val pre: CardMeter?,
  val landed: Boolean = false,
  /** False while the payment is still being written: nothing flies before it is logged. */
  val logged: Boolean = true,
)

private class Held<T>(var value: T)

/** [live], frozen at its last value while [holding]: what a coin is flying to stays where it was. */
@Composable
fun <T> heldWhile(holding: Boolean, live: T): T {
  val held = remember { Held(live) }
  if (!holding) held.value = live
  return held.value
}

/**
 * Sends a gold coin from [source] to [target] once per flight. [reveal] brings the target on screen
 * first when it isn't. [onLanded] always runs, at once when nothing can fly.
 */
@Composable
fun CoinFlightLauncher(
  flight: CoinFlightEvent?,
  target: String,
  state: FlyToTargetState,
  source: () -> Offset,
  onLanded: (Long) -> Unit,
  visibleBounds: () -> Rect = { Rect.Zero },
  reveal: suspend () -> Unit = {},
) {
  val currentOnLanded by rememberUpdatedState(onLanded)
  val currentTarget by rememberUpdatedState(target)
  val currentVisibleBounds by rememberUpdatedState(visibleBounds)
  val currentReveal by rememberUpdatedState(reveal)
  LaunchedEffect(flight?.id, flight?.logged) {
    val pending = flight?.takeIf { it.logged && !it.landed } ?: return@LaunchedEffect
    // The target may be composed by this very change: give it a frame to report its bounds.
    withFrameNanos {}
    val bounds = state.targetBounds(currentTarget)
    val visible = currentVisibleBounds()
    if (bounds == null || (!visible.isEmpty && bounds.center !in visible)) {
      try {
        currentReveal()
      } catch (e: CancellationException) {
        // A finger on the list cancels the scroll, not the flight: go on unless the effect ended.
        currentCoroutineContext().ensureActive()
      }
      withFrameNanos {}
    }
    state.launchFrom(source(), currentTarget, onLand = { currentOnLanded(pending.id) }) {
      GoldCoinToken(pending.earned)
    }
  }
}

/** The flying reward. Built from plain boxes, so it never takes a tap. */
@Composable
fun GoldCoinToken(earned: Double, modifier: Modifier = Modifier) {
  val s = MaterialTheme.colorScheme
  Column(
    modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Box(
      Modifier.size(44.dp).background(s.tertiary, CircleShape).border(3.dp, s.tertiaryContainer, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        "₹",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = s.onTertiary,
      )
    }
    Box(Modifier.background(s.tertiaryContainer, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp)) {
      Text(
        "+${formatRupees(earned)}",
        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.Bold,
        color = s.onTertiaryContainer,
      )
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun GoldCoinTokenLightPreview() {
  PreviewHost(dark = false) { GoldCoinToken(37.5, Modifier.padding(16.dp)) }
}

@Preview(showBackground = true)
@Composable
private fun GoldCoinTokenDarkPreview() {
  PreviewHost(dark = true) { GoldCoinToken(37.5, Modifier.padding(16.dp)) }
}
