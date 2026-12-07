package io.github.raghavsatyadev.cashbackpicker.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_all_banks
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_apps_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_apps_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_cards_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_cards_search
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_cards_title
import io.github.raghavsatyadev.cashbackpicker.ui.filter.ChipRow
import io.github.raghavsatyadev.cashbackpicker.ui.filter.SearchField
import io.github.raghavsatyadev.cashbackpicker.ui.filter.ToggleChip
import io.github.raghavsatyadev.cashbackpicker.ui.theme.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.AddCardTile
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.AppRow
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.CustomCardDraft
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.CustomCardSheet
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.CardRow
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.GroupedCardRow
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.WalletEvent
import org.jetbrains.compose.resources.stringResource

/** Setup step: tick the cards you own. Reuses Wallet's rows, so the extras match exactly. */
@Composable
internal fun SetupCards(state: OnboardingState, onEvent: (OnboardingEvent) -> Unit, onSource: (String) -> Unit) {
  val haptics = rememberAppHaptics()
  var editing by rememberSaveable { mutableStateOf<String?>(null) }
  val onWallet = { e: WalletEvent ->
    if (e is WalletEvent.ToggleCard) {
      if (state.wallet.ownsCard(e.cardId)) haptics.reject() else haptics.confirm()
    }
    onEvent(OnboardingEvent.Wallet(e))
  }
  LazyColumn(
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    item(key = "head") { StepHeader(stringResource(Res.string.onboard_cards_title), stringResource(Res.string.onboard_cards_body)) }
    item(key = "search") {
      SearchField(state.search, { onEvent(OnboardingEvent.Search(it)) }, stringResource(Res.string.onboard_cards_search))
    }
    item(key = "issuers") {
      ChipRow {
        ToggleChip(state.issuer == null, stringResource(Res.string.onboard_all_banks)) {
          onEvent(OnboardingEvent.Issuer(null))
        }
        state.issuers.forEach { iss ->
          ToggleChip(state.issuer == iss, iss) { onEvent(OnboardingEvent.Issuer(if (state.issuer == iss) null else iss)) }
        }
      }
    }
    val catalog = state.catalog
    val ownedById = remember(state.wallet.cards) { state.wallet.cards.associateBy { it.cardId } }
    items(state.cards, key = { "card-${it.group ?: it.id}" }) { card ->
      Box(Modifier.animateItem()) {
        if (catalog != null) {
          val group = remember(catalog, card.group) { catalog.group(card.group) }
          val variants = remember(catalog, card.id, card.group) { catalog.variantsOf(card) }
          val owned = variants.firstNotNullOfOrNull { ownedById[it.id] }
          GroupedCardRow(
            shown = card,
            group = group,
            variants = variants,
            owned = owned,
            yearSpend = 0.0,
            onEvent = onWallet,
            onSource = onSource,
            onEdit = { editing = it },
          )
        } else {
          CardRow(
            card = card,
            owned = ownedById[card.id],
            spent = 0.0,
            onEvent = onWallet,
            onSource = onSource,
            onEdit = { editing = it },
          )
        }
      }
    }
    item(key = "add-card") { AddCardTile(onAdd = { editing = CustomCardDraft.NEW }, Modifier.animateItem()) }
  }
  editing?.let { id ->
    CustomCardSheet(
      initial = state.wallet.customCards.firstOrNull { it.id == id },
      banks = CustomCardDraft.banks,
      onEvent = onWallet,
      onDismiss = { editing = null },
    )
  }
}

/** Setup step: UPI apps, installed ones preselected and marked. */
@Composable
internal fun SetupApps(state: OnboardingState, onEvent: (OnboardingEvent) -> Unit, onSource: (String) -> Unit) {
  LazyColumn(
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    item(key = "head") { StepHeader(stringResource(Res.string.onboard_apps_title), stringResource(Res.string.onboard_apps_body)) }
    items(state.apps, key = { "app-${it.id}" }) { app ->
      val owned = state.wallet.apps.firstOrNull { it.appId == app.id }
      Box(Modifier.animateItem()) {
        AppRow(
          app = app,
          owned = owned != null,
          installed = app.id in state.installedIds,
          bankRate = owned?.bankRatePercent,
          peopleToo = owned?.peopleToo ?: false,
          onEvent = { onEvent(OnboardingEvent.Wallet(it)) },
          onSource = onSource,
        )
      }
    }
  }
}

@Composable
private fun StepHeader(title: String, body: String) {
  Column(Modifier.padding(top = 8.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(title, style = MaterialTheme.typography.headlineMedium)
    Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}
