package io.github.raghavsatyadev.cashbackpicker.ui.home

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.LocalHapticsOn
import io.github.raghavsatyadev.appkit.motion.FlyToTargetHost
import io.github.raghavsatyadev.appkit.motion.rememberFlyToTargetState
import io.github.raghavsatyadev.cashbackpicker.lookup.LookupCardResult
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.ui.components.CoinFlightEvent
import io.github.raghavsatyadev.cashbackpicker.ui.components.CoinFlightLauncher
import io.github.raghavsatyadev.cashbackpicker.ui.components.heldWhile
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.LocalTabBarInset
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import kotlinx.coroutines.delay

/**
 * A spend logged from Home on its way to the card it earned on. [preEarned] stays on screen until
 * the coin lands; [earned] is 0 while the spend is still being written. [cardId] is blank when the
 * coin carries spends on different cards, so it flies to the month's total.
 */
@Immutable
data class HomeCoin(
  val id: Long,
  val cardId: String,
  val preEarned: Double,
  val earned: Double = 0.0,
  val landed: Boolean = false,
)

internal const val HOME_EARNED_TARGET = "home-earned"

internal fun homeCardTarget(cardId: String) = "home-card-$cardId"

/** How long the best card stays after the coin lands, so its bar is seen to fill. */
private const val HOLD_AFTER_LANDING_MS = 1_600L

/**
 * Hosts Home's flying coin over [content], which gets the month's total and the best card to show:
 * both as they were until the coin lands. The coin waits until no sheet covers the screen.
 */
@Composable
internal fun HomeCoinHost(
  state: HomeUiState,
  sheetOpen: Boolean,
  listState: LazyListState,
  bestCardItem: Int,
  onLanded: (Long) -> Unit,
  content: @Composable (earnedThisMonth: Double, topPick: LookupCardResult?) -> Unit,
) {
  val motion = LocalAnimationsEnabled.current
  val fly = rememberFlyToTargetState()
  val coin = state.coin
  var released by rememberSaveable { mutableLongStateOf(0L) }
  LaunchedEffect(coin?.id, coin?.landed) {
    if (coin != null && coin.landed && released != coin.id) {
      delay(HOLD_AFTER_LANDING_MS)
      released = coin.id
    }
  }
  val holding = coin != null && coin.id != released
  val category: Category = state.selectedCategory
  val held = key(category) { heldWhile(holding, state.topPick) }
  // Once the coin lands, the same card takes its live figures, so the bar fills; a new winner
  // waits until the hold ends.
  val shownPick =
    if (coin?.landed == true && state.topPick?.card?.id == held?.card?.id) state.topPick else held
  var hostBounds by remember { mutableStateOf(Rect.Zero) }
  val density = LocalDensity.current
  val safeDrawing = WindowInsets.safeDrawing
  val tabBarInset = LocalTabBarInset.current
  val topInsetPx = with(density) { safeDrawing.getTop(this) + 64.dp.toPx() }
  val bottomInsetPx = with(density) { safeDrawing.getBottom(this) + tabBarInset.toPx() }
  val floorInset = with(density) { (tabBarInset + 96.dp).toPx() }
  FlyToTargetHost(
    modifier =
      Modifier.fillMaxSize().onGloballyPositioned { hostBounds = it.boundsInRoot() },
    state = fly,
    hapticsEnabled = LocalHapticsOn.current,
  ) {
    content(if (coin != null && !coin.landed) coin.preEarned else state.earnedThisMonth, shownPick)
    val onCard = coin != null && shownPick?.card?.id == coin.cardId
    val target = if (onCard) homeCardTarget(coin?.cardId.orEmpty()) else HOME_EARNED_TARGET
    val flight =
      coin
        ?.takeIf { it.earned > 0.0 && !sheetOpen }
        ?.let { CoinFlightEvent(it.id, target, it.cardId, it.earned, via = "", pre = null, it.landed) }
    CoinFlightLauncher(
      flight = flight,
      target = target,
      state = fly,
      source = { Offset(hostBounds.center.x, hostBounds.bottom - floorInset) },
      onLanded = onLanded,
      visibleBounds = {
        if (hostBounds.isEmpty) Rect.Zero
        else
          Rect(
            left = hostBounds.left,
            top = hostBounds.top + topInsetPx,
            right = hostBounds.right,
            bottom = hostBounds.bottom - bottomInsetPx,
          )
      },
      // The month's total sits in the last item of the list.
      reveal = {
        val item =
          if (onCard) bestCardItem else (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
        if (motion) listState.animateScrollToItem(item) else listState.scrollToItem(item)
      },
    )
  }
}
