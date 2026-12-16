@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package io.github.raghavsatyadev.cashbackpicker.ui.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStatus
import io.github.raghavsatyadev.cashbackpicker.lookup.LookupMode
import io.github.raghavsatyadev.cashbackpicker.lookup.MerchantLookupEngine
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantSuggestion
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_all_banks
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_cards_search
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_demo_empty_hint
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_demo_try_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_wallet_apps_heading
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_wallet_browse_all
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_wallet_count
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.components.CatalogSyncEmptyContent
import io.github.raghavsatyadev.cashbackpicker.ui.components.RateBadge
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.cashbackpicker.ui.filter.ChipRow
import io.github.raghavsatyadev.cashbackpicker.ui.filter.SearchField
import io.github.raghavsatyadev.cashbackpicker.ui.filter.ToggleChip
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.WalletEvent
import org.jetbrains.compose.resources.stringResource

/**
 * Bounded, non-LazyColumn interactive card & UPI app picker embedded directly inside onboarding
 * so users never land on an empty wallet (and never hit nested scroll constraints).
 */
@Composable
internal fun OnboardingInlineWalletPicker(
  state: OnboardingState,
  onEvent: (OnboardingEvent) -> Unit,
  onOpenFullPicker: () -> Unit,
  syncStatus: CatalogSyncStatus = CatalogSyncStatus(),
  onRetrySync: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  if (!state.loaded) {
    CatalogSyncEmptyContent(status = syncStatus, onRetry = onRetrySync, modifier = modifier)
    return
  }
  val haptics = rememberAppHaptics()
  val colors = MaterialTheme.colorScheme

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    // Live selection counter pill
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = colors.primaryContainer,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text =
          stringResource(
            Res.string.onboard_wallet_count,
            state.wallet.cards.size.toString(),
            state.wallet.apps.size.toString(),
          ),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = colors.onPrimaryContainer,
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      )
    }

    SearchField(
      text = state.search,
      onChange = { onEvent(OnboardingEvent.Search(it)) },
      placeholder = stringResource(Res.string.onboard_cards_search),
    )

    if (state.issuers.isNotEmpty()) {
      ChipRow {
        ToggleChip(state.issuer == null, stringResource(Res.string.onboard_all_banks)) {
          onEvent(OnboardingEvent.Issuer(null))
        }
        state.issuers.take(8).forEach { iss ->
          ToggleChip(state.issuer == iss, iss) {
            onEvent(OnboardingEvent.Issuer(if (state.issuer == iss) null else iss))
          }
        }
      }
    }

    val previewCards = remember(state.cards) { state.cards.take(5) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      previewCards.forEach { card ->
        val owned = state.wallet.ownsCard(card.id)
        Surface(
          onClick = {
            if (owned) haptics.reject() else haptics.confirm()
            onEvent(OnboardingEvent.Wallet(WalletEvent.ToggleCard(card.id)))
          },
          shape = RoundedCornerShape(16.dp),
          color = if (owned) colors.secondaryContainer else colors.surfaceContainerLow,
          border =
            if (owned) BorderStroke(1.5.dp, colors.primary)
            else BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            CardArt(
              name = card.name,
              issuer = card.issuer,
              network = card.network,
              artColor = card.artColor,
              artAccentColor = card.artAccentColor,
              artMotif = card.artMotif,
              portrait = card.portrait,
              kind = card.kind,
              size = CardArtSize.S,
              cardId = card.id,
              decorative = true,
            )
            Column(Modifier.weight(1f)) {
              Text(
                text = card.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = listOfNotNull(card.issuer, card.network).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Checkbox(checked = owned, onCheckedChange = null)
          }
        }
      }
    }

    if (state.cards.size > previewCards.size) {
      FilledTonalButton(
        onClick = onOpenFullPicker,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(stringResource(Res.string.onboard_wallet_browse_all, state.cards.size.toString()))
      }
    }

    if (state.apps.isNotEmpty()) {
      Text(
        text = stringResource(Res.string.onboard_wallet_apps_heading),
        style = MaterialTheme.typography.labelLarge,
        color = colors.onSurfaceVariant,
      )
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        state.apps.take(8).forEach { app ->
          val owned = state.wallet.apps.any { it.appId == app.id }
          FilterChip(
            selected = owned,
            onClick = {
              haptics.tick()
              onEvent(OnboardingEvent.Wallet(WalletEvent.ToggleApp(app.id)))
            },
            label = { Text(app.name) },
          )
        }
      }
    }
  }
}

private val DEMO_CATEGORIES = listOf(Category.DINING, Category.GROCERY, Category.SHOPPING, Category.FUEL)

/**
 * Interactive mini-demo inside onboarding: tap a category chip and immediately see the #1 best
 * card from the user's newly configured wallet.
 */
@Composable
internal fun OnboardingLivePickDemo(state: OnboardingState, modifier: Modifier = Modifier) {
  val colors = MaterialTheme.colorScheme
  var selectedCategory by rememberSaveable { mutableStateOf(Category.DINING) }
  val topResult =
    remember(state.catalog, state.wallet, selectedCategory) {
      val catalog = state.catalog ?: return@remember null
      if (state.wallet.cards.isEmpty()) return@remember null
      MerchantLookupEngine.rank(
          query = "",
          resolvedMerchant = MerchantSuggestion(null, "", selectedCategory),
          category = selectedCategory,
          amount = 1_000.0,
          mode = LookupMode.UPI_QR,
          wallet = state.wallet,
          catalog = catalog,
          payments = emptyList(),
          installed = emptyMap(),
          nowMs = 1_796_303_400_000L,
        )
        .results
        .firstOrNull()
    }

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text(
      text = stringResource(Res.string.onboard_demo_try_title),
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.SemiBold,
      color = colors.onSurface,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      DEMO_CATEGORIES.forEach { category ->
        FilterChip(
          selected = category == selectedCategory,
          onClick = { selectedCategory = category },
          label = { Text(stringResource(category.label()).replaceFirstChar { it.uppercase() }) },
        )
      }
    }
    if (topResult != null) {
      val card = topResult.card
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          CardArt(
            name = card.name,
            issuer = card.issuer,
            network = topResult.option.cardNetwork ?: card.network,
            artColor = card.artColor,
            artAccentColor = card.artAccentColor,
            artMotif = card.artMotif,
            portrait = card.portrait,
            kind = card.kind,
            size = CardArtSize.S,
            cardId = card.id,
            decorative = true,
          )
          Column(Modifier.weight(1f)) {
            Text(
              text = topResult.owned.nickname ?: card.name,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = colors.onPrimaryContainer,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = listOfNotNull(topResult.option.cardNetwork, topResult.option.appName).joinToString(" · "),
              style = MaterialTheme.typography.bodySmall,
              color = colors.onPrimaryContainer.copy(alpha = 0.8f),
              maxLines = 1,
            )
          }
          RateBadge(topResult.ratePercent)
        }
      }
    } else {
      Text(
        text = stringResource(Res.string.onboard_demo_empty_hint),
        style = MaterialTheme.typography.bodySmall,
        color = colors.onSurfaceVariant,
      )
    }
  }
}

@Preview(name = "Inline wallet picker light", showBackground = true)
@Composable
private fun OnboardingInlineWalletPickerLightPreview() {
  PreviewHost(dark = false) {
    OnboardingInlineWalletPicker(
      state = sampleOnboardingState(),
      onEvent = {},
      onOpenFullPicker = {},
      modifier = Modifier.padding(16.dp),
    )
  }
}

@Preview(name = "Live pick demo dark", showBackground = true)
@Composable
private fun OnboardingLivePickDemoDarkPreview() {
  PreviewHost(dark = true) {
    OnboardingLivePickDemo(state = sampleOnboardingState(), modifier = Modifier.padding(16.dp))
  }
}
