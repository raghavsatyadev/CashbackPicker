package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.toRoute
import io.github.raghavsatyadev.appkit.nav.AppNavTransitions

internal fun NavDestination?.isPeerTabRoot(rail: Boolean): Boolean {
  if (this == null) return false
  return hasRoute<HomeRoute>() ||
    hasRoute<WalletRoute>() ||
    hasRoute<HistoryRoute>() ||
    hasRoute<InsightsRoute>() ||
    (rail && hasRoute<SettingsRoute>())
}

internal fun NavDestination?.isCardHost(): Boolean {
  if (this == null) return false
  return hasRoute<HomeRoute>() ||
    hasRoute<RecommendRoute>() ||
    hasRoute<WalletRoute>() ||
    hasRoute<ManageWalletRoute>() ||
    hasRoute<InsightsRoute>() ||
    hasRoute<WhatIfRoute>()
}

private fun NavBackStackEntry.growsFromCard(containerTransforms: Boolean): Boolean =
  containerTransforms &&
    destination.hasRoute<CardDetailRoute>() &&
    runCatching { toRoute<CardDetailRoute>().fromTile }.getOrDefault(true)

private fun NavBackStackEntry.growsFromWhatIf(containerTransforms: Boolean): Boolean =
  containerTransforms && destination.hasRoute<WhatIfRoute>()

private fun NavBackStackEntry.morphsOutOf(
  host: NavBackStackEntry,
  containerTransforms: Boolean,
): Boolean =
  (growsFromCard(containerTransforms) && host.destination.isCardHost()) ||
    (growsFromWhatIf(containerTransforms) && host.destination.hasRoute<InsightsRoute>())

/** Forward `NavHost` enter transition: container morph, peer tab fade-through, or shared-axis X. */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.navEnterTransition(
  enabled: Boolean,
  containerTransforms: Boolean,
  rail: Boolean,
): EnterTransition =
  when {
    !enabled -> EnterTransition.None
    targetState.morphsOutOf(initialState, containerTransforms) ->
      AppNavTransitions.containerEnter(enabled = true)
    initialState.destination.isPeerTabRoot(rail) && targetState.destination.isPeerTabRoot(rail) ->
      AppNavTransitions.tabEnter(enabled = true)
    else -> AppNavTransitions.pushEnter(enabled = true)
  }

/** Forward `NavHost` exit transition: container hold, peer tab fade-through, or shared-axis X. */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.navExitTransition(
  enabled: Boolean,
  containerTransforms: Boolean,
  rail: Boolean,
): ExitTransition =
  when {
    !enabled -> ExitTransition.None
    targetState.morphsOutOf(initialState, containerTransforms) ->
      AppNavTransitions.containerExit(CONTAINER_DURATION_MS, enabled = true)
    initialState.destination.isPeerTabRoot(rail) && targetState.destination.isPeerTabRoot(rail) ->
      AppNavTransitions.tabExit(enabled = true)
    else -> AppNavTransitions.pushExit(enabled = true)
  }

/**
 * Pop & predictive-pop enter transition: `EnterTransition.None` during container shrink-back
 * (true `alpha = 1.0f`, zero `0.99f` offscreen buffer!), or shared-axis X reverse slide matching
 * top-bar Back, hardware Back, and edge-swipe 1:1.
 */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.navPopEnterTransition(
  enabled: Boolean,
  containerTransforms: Boolean,
): EnterTransition =
  when {
    !enabled -> EnterTransition.None
    initialState.morphsOutOf(targetState, containerTransforms) -> AppNavTransitions.containerPopEnter
    else -> AppNavTransitions.popEnter(enabled = true)
  }

/** Pop & predictive-pop exit transition: container fade-at-end or shared-axis X reverse slide. */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.navPopExitTransition(
  enabled: Boolean,
  containerTransforms: Boolean,
): ExitTransition =
  when {
    !enabled -> ExitTransition.None
    initialState.morphsOutOf(targetState, containerTransforms) ->
      AppNavTransitions.containerPopExit(CONTAINER_DURATION_MS, enabled = true)
    else -> AppNavTransitions.popExit(enabled = true)
  }
