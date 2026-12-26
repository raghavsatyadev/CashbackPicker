package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.upi.QrOrigin
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

@Serializable data object HomeRoute : NavKey

/** [raw] is the scanned or pasted QR text; the screen parses it. */
@Serializable data class RecommendRoute(val raw: String, val origin: QrOrigin) : NavKey

@Serializable data object WalletRoute : NavKey

/** Add or remove cards, custom cards and UPI apps; the Wallet tab itself shows only the cards. */
@Serializable data object ManageWalletRoute : NavKey

@Serializable data class CardDetailRoute(
  val cardId: String,
  /** False when a notification opened it: there is no tile to grow from or shrink into. */
  val fromTile: Boolean = true,
) : NavKey

@Serializable data object HistoryRoute : NavKey

@Serializable data object InsightsRoute : NavKey

@Serializable data object WhatIfRoute : NavKey

@Serializable data object SettingsRoute : NavKey

/** Dedicated per-bank PDF statement password manager. */
@Serializable data object StatementPasswordsRoute : NavKey

@Serializable data object OnboardingRoute : NavKey

/** Search a shop or brand and rank the wallet for it. */
@Serializable data class LookupRoute(val category: Category? = null) : NavKey

val navConfig = SavedStateConfiguration {
  serializersModule = SerializersModule {
    polymorphic(NavKey::class) {
      subclass(HomeRoute::class)
      subclass(RecommendRoute::class)
      subclass(WalletRoute::class)
      subclass(ManageWalletRoute::class)
      subclass(CardDetailRoute::class)
      subclass(HistoryRoute::class)
      subclass(InsightsRoute::class)
      subclass(WhatIfRoute::class)
      subclass(SettingsRoute::class)
      subclass(StatementPasswordsRoute::class)
      subclass(OnboardingRoute::class)
      subclass(LookupRoute::class)
    }
  }
}
