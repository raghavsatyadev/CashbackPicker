package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

@Serializable data object HomeRoute : NavKey

/** [raw] is the scanned or pasted QR text; the screen parses it. */
@Serializable data class RecommendRoute(val raw: String) : NavKey

@Serializable data object WalletRoute : NavKey

@Serializable data class CardDetailRoute(val cardId: String) : NavKey

@Serializable data object HistoryRoute : NavKey

@Serializable data object InsightsRoute : NavKey

@Serializable data object WhatIfRoute : NavKey

@Serializable data object SettingsRoute : NavKey

@Serializable data object OnboardingRoute : NavKey

val navConfig = SavedStateConfiguration {
  serializersModule = SerializersModule {
    polymorphic(NavKey::class) {
      subclass(HomeRoute::class)
      subclass(RecommendRoute::class)
      subclass(WalletRoute::class)
      subclass(CardDetailRoute::class)
      subclass(HistoryRoute::class)
      subclass(InsightsRoute::class)
      subclass(WhatIfRoute::class)
      subclass(SettingsRoute::class)
      subclass(OnboardingRoute::class)
    }
  }
}
