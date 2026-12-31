package io.github.raghavsatyadev.cashbackpicker.ui.whatif

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_actual
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_all_owned
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_assumptions
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_empty_body
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_empty_title
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_header
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_header_no_gain
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_loading
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_neutral
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_row_earned
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_row_fee
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_row_free
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_row_net
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_skipped_no_code
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_skipped_person
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_title
import io.github.raghavsatyadev.cashbackpicker.smart.WhatIfCard
import io.github.raghavsatyadev.cashbackpicker.smart.WhatIfResult
import io.github.raghavsatyadev.cashbackpicker.smart.WhatIfSkips
import io.github.raghavsatyadev.cashbackpicker.ui.components.BackArrow
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.components.EmptyState
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.components.cardPress
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.energy.AuroraShape
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyBlob
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyHue
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyScaffold
import io.github.raghavsatyadev.cashbackpicker.ui.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.aurora
import io.github.raghavsatyadev.cashbackpicker.ui.energy.energyTopBarColors
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.energy.rememberEnergyTime
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.WHAT_IF_CONTAINER_KEY
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.WHAT_IF_CORNER
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.cardContainerKey
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedCardArt
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedContainer
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.staggerIn
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun WhatIfScreen(viewModel: WhatIfViewModel, onBack: () -> Unit, onCard: (String) -> Unit) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  WhatIfContent(state, onBack, onCard)
}

@Composable
fun WhatIfContent(state: WhatIfUiState, onBack: () -> Unit, onCard: (String) -> Unit) {
  EnergyScaffold(
    modifier =
      Modifier.sharedContainer(WHAT_IF_CONTAINER_KEY, fullScreen = true, corner = WHAT_IF_CORNER),
    topBar = {
      TopAppBar(
        colors = energyTopBarColors(),
        title = { Text(stringResource(Res.string.whatif_title)) },
        navigationIcon = { BackArrow(onBack) },
      )
    },
  ) { padding ->
    val result = state.result
    val isLoading = state.loading || result == null
    var showSpinner by remember { mutableStateOf(false) }
    LaunchedEffect(isLoading) {
      if (isLoading) {
        delay(LOADING_INDICATOR_DELAY_MS)
        showSpinner = true
      } else {
        showSpinner = false
      }
    }
    if (isLoading) {
      val loadingLabel = stringResource(Res.string.whatif_loading)
      Box(
        Modifier
          .fillMaxSize()
          .padding(padding)
          .semantics {
            contentDescription = loadingLabel
            liveRegion = LiveRegionMode.Polite
          },
        contentAlignment = Alignment.Center,
      ) {
        if (showSpinner) EnergyBlob()
      }
      return@EnergyScaffold
    }
    LazyColumn(
      contentPadding =
        PaddingValues(
          start = 16.dp,
          end = 16.dp,
          top = padding.calculateTopPadding(),
          bottom = padding.calculateBottomPadding() + 24.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      when {
        state.allOwned ->
          item(key = "all-owned") {
            EmptyState(
              LottieFiles.EMPTY_HISTORY,
              stringResource(Res.string.whatif_all_owned),
              "",
              Modifier.padding(vertical = 16.dp),
            )
          }
        result.paymentsCounted == 0 -> {
          item(key = "empty") {
            EmptyState(
              LottieFiles.EMPTY_HISTORY,
              stringResource(Res.string.whatif_empty_title),
              stringResource(Res.string.whatif_empty_body),
              Modifier.padding(vertical = 16.dp),
            )
          }
          skipNotes(result.skipped)
        }
        else -> {
          item(key = "header") { WhatIfHeader(result, Modifier.animateItem().staggerIn(0)) }
          skipNotes(result.skipped)
          itemsIndexed(result.cards, key = { _, c -> c.cardId }) { i, card ->
            val place = AppMotion.spatial<IntOffset>()
            WhatIfRow(
              card,
              rank = i + 1,
              onClick = { onCard(card.cardId) },
              modifier = Modifier.animateItem(placementSpec = place),
            )
          }
          item(key = "neutral") { Note(stringResource(Res.string.whatif_neutral)) }
          item(key = "assumptions") { Note(stringResource(Res.string.whatif_assumptions)) }
        }
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun WhatIfLightPreview() {
  PreviewHost(dark = false) {
    WhatIfContent(state = sampleWhatIfState(), onBack = {}, onCard = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun WhatIfDarkPreview() {
  PreviewHost(dark = true) {
    WhatIfContent(state = sampleWhatIfState(), onBack = {}, onCard = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun WhatIfEmptyPreview() {
  PreviewHost(dark = false) {
    WhatIfContent(
      state =
        WhatIfUiState(
          loading = false,
          result =
            WhatIfResult(
              90,
              0,
              0.0,
              0.0,
              emptyList(),
              WhatIfSkips(noMerchantCode = 9, markedPerson = 2),
            ),
        ),
      onBack = {},
      onCard = {},
    )
  }
}

fun sampleWhatIfState() =
  WhatIfUiState(loading = false, result = PreviewFixtures.sampleWhatIf, allOwned = false)

/** One line per reason payments were left out, so a short history explains itself. */
private fun LazyListScope.skipNotes(skipped: WhatIfSkips) {
  if (skipped.total == 0) return
  item(key = "skipped") {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      if (skipped.noMerchantCode > 0)
        Note(stringResource(Res.string.whatif_skipped_no_code, skipped.noMerchantCode.toString()))
      if (skipped.markedPerson > 0)
        Note(stringResource(Res.string.whatif_skipped_person, skipped.markedPerson.toString()))
    }
  }
}

@Composable
private fun WhatIfHeader(result: WhatIfResult, modifier: Modifier = Modifier) {
  val bestNet = result.cards.firstOrNull()?.net ?: 0.0
  val headline =
    if (bestNet > 0.0) {
      stringResource(Res.string.whatif_header, formatRupees(bestNet), result.days.toString())
    } else {
      stringResource(Res.string.whatif_header_no_gain, result.days.toString())
    }
  val time = rememberEnergyTime(result)
  GlassPanel(
    hue = EnergyHue.Gold,
    shape = MaterialTheme.shapes.extraLarge,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      Modifier.aurora({ EnergyHue.Gold }, AuroraShape.HORIZON, time, lift = 0.7f, gain = { 0.8f }).padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        headline,
        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        stringResource(
          Res.string.whatif_actual,
          formatRupees(result.actualEarned),
          result.paymentsCounted.toString(),
          formatRupees(result.spent, paise = false),
        ),
        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
      )
    }
  }
}

@Composable
private fun WhatIfRow(
  card: WhatIfCard,
  rank: Int,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = rememberAppHaptics()
  val press = remember { MutableInteractionSource() }
  GlassPanel(
    onClick = {
      haptics.tick()
      onClick()
    },
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    interactionSource = press,
    modifier =
      modifier
        .fillMaxWidth()
        .sharedContainer(cardContainerKey(card.cardId), corner = 24.dp)
        .cardPress(press),
  ) {
    Row(
      Modifier.padding(16.dp),
      horizontalArrangement = Arrangement.spacedBy(16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(Modifier.width(CardArtSize.S.width), contentAlignment = Alignment.Center) {
        CardArt(
          card.name,
          card.issuer,
          card.network,
          card.artColor,
          artAccentColor = card.artAccentColor,
          artMotif = card.artMotif,
          portrait = card.portrait,
          size = CardArtSize.S,
          cardId = card.cardId,
          modifier = Modifier.sharedCardArt(card.cardId, corner = CardArtSize.S.effectiveCorner(card.portrait)),
        )
      }
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          "$rank. ${card.name}",
          style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          pluralStringResource(
            Res.plurals.whatif_row_earned,
            card.paymentsEarning,
            formatRupees(card.wouldEarn),
            card.paymentsEarning.toString(),
          ),
          style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val fee = card.annualFee
        Text(
          if (fee == null || fee <= 0.0) stringResource(Res.string.whatif_row_free)
          else
            stringResource(
              Res.string.whatif_row_fee,
              formatRupees(card.feeForPeriod),
              formatRupees(fee, paise = false),
            ),
          style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          stringResource(Res.string.whatif_row_net, formatRupees(card.net)),
          style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
          fontWeight = FontWeight.SemiBold,
          color =
            if (card.net >= 0.0) MaterialTheme.colorScheme.tertiary
            else MaterialTheme.colorScheme.error,
        )
      }
    }
  }
}

@Composable
private fun Note(text: String) {
  Text(
    text,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(horizontal = 4.dp),
  )
}

private const val LOADING_INDICATOR_DELAY_MS = 150L
