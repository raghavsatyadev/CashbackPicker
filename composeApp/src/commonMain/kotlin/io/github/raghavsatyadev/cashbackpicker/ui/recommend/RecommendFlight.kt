package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyListState
import io.github.raghavsatyadev.cashbackpicker.ui.components.CelebrationOverlay
import io.github.raghavsatyadev.cashbackpicker.ui.components.CoinFlightLauncher
import io.github.raghavsatyadev.cashbackpicker.ui.filter.OptionQuery
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.LocalTabBarInset
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.motion.flyTarget
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardMeterStrip
import io.github.raghavsatyadev.cashbackpicker.ui.components.heldWhile
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.raghavsatyadev.appkit.motion.FlyToTargetState
import io.github.raghavsatyadev.appkit.motion.rememberFlyToTargetState
import io.github.raghavsatyadev.cashbackpicker.rules.PayOption
import io.github.raghavsatyadev.cashbackpicker.rules.Recommendation
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardMeter
import io.github.raghavsatyadev.cashbackpicker.ui.components.CoinFlightEvent
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import kotlinx.coroutines.delay

internal const val PAY_CONFIRM_SOURCE = "pay-confirm"
internal const val PAY_SIMULATE_SOURCE = "pay-simulate"

/** How long the ranking stays put after the coin lands, so the fill and count-up are seen. */
private const val HOLD_AFTER_LANDING_MS = 1_600L

/** The best pick follows the payee and the amount in the list. */
private const val BEST_PICK_ITEM = 2

/** What a flight is aimed at: the card paid with, or the option itself when there is no card. */
internal val PayOption.meterKey: String
  get() = cardId ?: key

internal fun meterTarget(key: String) = "meter-$key"

/** The figures a pick's meter shows: the standing before the payment until its coin lands. */
internal fun RecommendUiState.meterFor(cardId: String?): CardMeter? {
  if (cardId == null) return null
  val flight = coinFlight
  return if (flight != null && !flight.landed && flight.cardId == cardId) {
    flight.pre ?: cardMeters[cardId]
  } else {
    cardMeters[cardId]
  }
}

/** Where the coin takes off from. */
@Stable
internal class PaySource(val state: FlyToTargetState) {
  /** The host's bounds in root coordinates, for flights with no button to start from. */
  var host: Rect = Rect.Zero
  private var tapped: Offset? = null

  /** Reads the tapped button's place before the panel holding it goes away. */
  fun remember(event: RecommendEvent) {
    when (event) {
      RecommendEvent.ConfirmPaid -> tapped = state.sourceBounds(PAY_CONFIRM_SOURCE)?.center
      RecommendEvent.SimulateSuccess -> tapped = state.sourceBounds(PAY_SIMULATE_SOURCE)?.center
      is RecommendEvent.LogCardSwipe,
      RecommendEvent.NotPaid -> tapped = null
      else -> Unit
    }
  }

  fun clear() {
    tapped = null
  }

  fun take(floorInset: Float): Offset {
    val from = tapped ?: Offset(host.center.x, host.bottom - floorInset)
    tapped = null
    return from
  }
}

@Composable
internal fun rememberPaySource(): PaySource {
  val state = rememberFlyToTargetState()
  return remember(state) { PaySource(state) }
}

/**
 * The ranking to show. A logged payment re-ranks the options; holding the old order until the coin
 * has landed keeps its target in place. After landing, a change to [inputsKey] ends the hold at once.
 */
@Composable
internal fun heldRecommendation(
  live: Recommendation?,
  flight: CoinFlightEvent?,
  inputsKey: Any,
): Recommendation? {
  var released by rememberSaveable { mutableLongStateOf(0L) }
  val startKey = remember(flight?.id) { inputsKey }
  val edited = flight?.landed == true && inputsKey != startKey
  LaunchedEffect(flight?.id, flight?.landed, edited) {
    if (flight != null && flight.landed && released != flight.id) {
      if (!edited) delay(HOLD_AFTER_LANDING_MS)
      released = flight.id
    }
  }
  // Before the first ranking there is nothing to hold.
  return heldWhile(flight != null && flight.id != released && !edited, live) ?: live
}

/**
 * The meter a pick shows: its card's figures, or only the landing for an option with no card. Null
 * when there is nothing to show.
 */
internal fun RecommendUiState.pickMeter(cardId: String?, targetKey: String): (@Composable () -> Unit)? {
  val meter = meterFor(cardId)
  val flight = coinFlight?.takeIf { it.targetKey == targetKey }
  if (meter == null && flight == null) return null
  return {
    CardMeterStrip(
      meter,
      landed = flight?.takeIf { it.landed }?.earned,
      modifier = Modifier.flyTarget(meterTarget(targetKey), pulseScale = 0.03f),
    )
  }
}

/** The ranking split the way the list shows it, plus where the flying coin's card is in it. */
internal data class RankedOptions(
  val best: PayOption?,
  val others: List<PayOption>,
  val shown: List<PayOption>,
  val groups: List<CardGroup>,
  /** Index in [groups] of the coin's card, or -1 when it is the best pick or isn't listed. */
  val flightGroup: Int,
) {
  companion object {
    fun of(rec: Recommendation, query: OptionQuery, flight: CoinFlightEvent?): RankedOptions {
      val best = rec.options.firstOrNull()
      val others = rec.options.drop(1)
      val shown = query.apply(others)
      val groups = cardGroups(shown)
      val flightGroup =
        flight?.let { f ->
          groups.indexOfFirst { group ->
            group.key != best?.cardId && group.options.any { it.meterKey == f.targetKey }
          }
        } ?: -1
      return RankedOptions(best, others, shown, groups, flightGroup)
    }
  }
}

/**
 * Flies the coin to the card on this screen. A card that isn't ranked here (a swipe with another
 * card) has nothing to fly to, so it is celebrated on top instead.
 */
@Composable
internal fun RecommendFlightLayer(
  state: RecommendUiState,
  ranked: RankedOptions,
  paySource: PaySource,
  listState: LazyListState,
  floorInset: Float,
  onEvent: (RecommendEvent) -> Unit,
) {
  val motion = LocalAnimationsEnabled.current
  val density = LocalDensity.current
  val safeDrawing = WindowInsets.safeDrawing
  val tabBarInset = LocalTabBarInset.current
  val topInsetPx = with(density) { safeDrawing.getTop(this) + 64.dp.toPx() }
  val bottomInsetPx = with(density) { safeDrawing.getBottom(this) + tabBarInset.toPx() }
  val flight = state.coinFlight ?: return
  val onBest = ranked.best?.meterKey == flight.targetKey
  if (onBest || ranked.flightGroup >= 0) {
    CoinFlightLauncher(
      flight = flight,
      target = meterTarget(flight.targetKey),
      state = paySource.state,
      source = { paySource.take(floorInset) },
      onLanded = { onEvent(RecommendEvent.CoinFlightLanded(it)) },
      visibleBounds = {
        val host = paySource.host
        if (host.isEmpty) Rect.Zero
        else
          Rect(
            left = host.left,
            top = host.top + topInsetPx,
            right = host.right,
            bottom = host.bottom - bottomInsetPx,
          )
      },
      reveal = {
        // The items above the card groups, in the order the list declares them.
        val beforeGroups =
          listOf(
              true, // payee
              true, // amount
              ranked.best != null,
              state.plainPay.needed,
              state.catalogMissing,
              state.ask != null,
              true, // notes and actions
              ranked.others.isNotEmpty(),
              ranked.others.size > 2,
              ranked.others.isNotEmpty() && ranked.shown.isEmpty(),
            )
            .count { it }
        val item = if (onBest) BEST_PICK_ITEM else beforeGroups + ranked.flightGroup
        if (motion) listState.animateScrollToItem(item) else listState.scrollToItem(item)
      },
    )
  } else if (flight.logged && !flight.landed) {
    LaunchedEffect(flight.id) { paySource.clear() }
    CelebrationOverlay(
      flight.earned,
      flight.via,
      onDismiss = { onEvent(RecommendEvent.CoinFlightLanded(flight.id)) },
    )
  }
}
