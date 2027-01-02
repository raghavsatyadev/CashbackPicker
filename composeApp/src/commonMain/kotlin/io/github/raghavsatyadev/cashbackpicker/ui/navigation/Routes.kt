package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import io.github.raghavsatyadev.appkit.nav.serializableNavType
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.upi.QrOrigin
import kotlin.reflect.typeOf
import kotlinx.serialization.Serializable

/** Type-safe route hierarchy for pure Android `androidx.navigation.compose.NavHost`. */
sealed interface AppRoute

@Serializable data object HomeRoute : AppRoute

/** [raw] is the scanned or pasted QR text; the screen parses it. */
@Serializable data class RecommendRoute(val raw: String, val origin: QrOrigin) : AppRoute

@Serializable data object WalletRoute : AppRoute

/** Add or remove cards, custom cards and UPI apps; the Wallet tab itself shows only the cards. */
@Serializable data object ManageWalletRoute : AppRoute

@Serializable
data class CardDetailRoute(
  val cardId: String,
  /** False when a notification or lookup row opened it: there is no tile to grow from or shrink into. */
  val fromTile: Boolean = true,
) : AppRoute

@Serializable data object HistoryRoute : AppRoute

@Serializable data object InsightsRoute : AppRoute

@Serializable data object WhatIfRoute : AppRoute

@Serializable data object SettingsRoute : AppRoute

/** Dedicated per-bank PDF statement password manager. */
@Serializable data object StatementPasswordsRoute : AppRoute

@Serializable data object OnboardingRoute : AppRoute

/** Search a shop or brand and rank the wallet for it. */
@Serializable data class LookupRoute(val category: Category? = null) : AppRoute

val recommendTypeMap = mapOf(typeOf<QrOrigin>() to serializableNavType<QrOrigin>())

val lookupTypeMap = mapOf(typeOf<Category?>() to serializableNavType<Category?>())
