package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.badge_bank_account
import io.github.raghavsatyadev.cashbackpicker.resources.badge_debit_card
import io.github.raghavsatyadev.cashbackpicker.resources.badge_online_only
import io.github.raghavsatyadev.cashbackpicker.resources.badge_physical_card
import io.github.raghavsatyadev.cashbackpicker.resources.detail_fee
import io.github.raghavsatyadev.cashbackpicker.resources.detail_fee_free
import io.github.raghavsatyadev.cashbackpicker.resources.detail_points
import io.github.raghavsatyadev.cashbackpicker.resources.detail_points_cashback
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Fees
import io.github.raghavsatyadev.cashbackpicker.rules.PointValues
import io.github.raghavsatyadev.cashbackpicker.ui.components.ArtColors
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyHue
import io.github.raghavsatyadev.cashbackpicker.ui.energy.StageLight
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.entryFadeColor
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedCardArt
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedCardBadge
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.stringResource

/** Space under the card, where its light falls on the floor. */
private val HeroBottom = 24.dp

/**
 * The full-width card at the top of Card Details, the same 1.586 art every screen shows. It is this
 * screen's lamp: everything below catches the card's own colour. The light goes out as the screen
 * leaves, so the card flies back alone. [topInset] keeps the art clear of the top bar.
 */
@Composable
internal fun CardDetailHeroArt(
  card: CardProduct,
  owned: Boolean,
  modifier: Modifier = Modifier,
  topInset: Dp = 0.dp,
  last4: String? = null,
  network: String = card.network,
) {
  val hue =
    remember(card.artColor, card.issuer) { EnergyHue.from(Color(ArtColors.forCard(card.artColor, card.issuer).toInt())) }
  val shown = entryFadeColor(visible = hue.core, leaving = hue.core.copy(alpha = 0f))
  StageLight({ hue }, gain = { shown().alpha })
  Box(modifier.fillMaxWidth().padding(top = topInset), contentAlignment = Alignment.TopCenter) {
    val isPortrait =
      card.kind != CardKind.BANK_ACCOUNT &&
        io.github.raghavsatyadev.cashbackpicker.ui.components.CardImages.effectivePortrait(card.id, card.portrait)
    CardArt(
      card.name,
      card.issuer,
      network,
      card.artColor,
      artAccentColor = card.artAccentColor,
      artMotif = card.artMotif,
      portrait = card.portrait,
      kind = card.kind,
      size = CardArtSize.L,
      modifier =
        Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = HeroBottom)
          .widthIn(max = if (isPortrait) 204.dp else 480.dp)
          .sharedCardArt(card.id, corner = CardArtSize.L.effectiveCorner(isPortrait)),
      sheen = owned,
      last4 = last4,
      cardId = card.id,
      shadowElevation = 16.dp,
    )
  }
}

/**
 * The top of the details sheet: the card's headline rate (shared with the tile it grew from), its
 * fee, points and last four, and the point-value override for owned cards.
 */
@Composable
internal fun CardDetailSheetHeader(
  base: CardProduct,
  card: CardProduct,
  state: CardDetailUiState,
  onEvent: (WalletEvent) -> Unit,
  modifier: Modifier = Modifier,
  contentFade: Modifier = Modifier,
) {
  val (headline, _) = cardRateParts(card, state.yearSpend, state.owned)
  val owned = state.owned
  Column(
    modifier.fillMaxWidth().padding(horizontal = 16.dp).animateContentSize(AppMotion.effects()),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    if (headline != null) RatePill(headline, Modifier.sharedCardBadge(card.id, fadeWhenAlone = true))
    val formLabel =
      when {
        card.kind == CardKind.BANK_ACCOUNT -> stringResource(Res.string.badge_bank_account)
        card.kind == CardKind.DEBIT && card.virtualOnly ->
          "${stringResource(Res.string.badge_debit_card)} · ${stringResource(Res.string.badge_online_only)}"
        card.kind == CardKind.DEBIT ->
          "${stringResource(Res.string.badge_debit_card)} · ${stringResource(Res.string.badge_physical_card)}"
        card.virtualOnly -> stringResource(Res.string.badge_online_only)
        else -> stringResource(Res.string.badge_physical_card)
      }
    Text(
      listOfNotNull(
          formLabel,
          owned?.displayLast4?.let { "•••• $it" },
          if (card.kind == CardKind.BANK_ACCOUNT && card.feeWithGst == null) null
          else
            card.feeWithGst?.let {
              stringResource(Res.string.detail_fee, formatRupees(it, paise = false))
            } ?: stringResource(Res.string.detail_fee_free),
          if (card.kind == CardKind.BANK_ACCOUNT && card.upiRules.isEmpty()) null
          else
            card.pointProgramme?.let { stringResource(Res.string.detail_points, it) }
              ?: stringResource(Res.string.detail_points_cashback),
        )
        .joinToString(" · "),
      style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = contentFade,
    )
    val catalogValue = base.pointValueRupees
    if (catalogValue != null && owned != null) {
      Box(contentFade) {
        PointValueField(catalogValue, owned.pointValueOverride) {
          onEvent(WalletEvent.PointValue(owned.cardId, it))
        }
      }
    }
  }
}

@Composable
private fun HeroPreviewBody() {
  val state = sampleCardDetailState()
  val base = state.card ?: return
  val card =
    remember(base, state.owned) { Fees.apply(PointValues.apply(base, state.owned), state.owned) }
  Column(Modifier.padding(bottom = 16.dp)) {
    CardDetailHeroArt(card, owned = true)
    CardDetailSheetHeader(base, card, state, onEvent = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun CardDetailHeroLightPreview() {
  PreviewHost(dark = false) { HeroPreviewBody() }
}

@Preview(showBackground = true)
@Composable
private fun CardDetailHeroDarkPreview() {
  PreviewHost(dark = true) { HeroPreviewBody() }
}
