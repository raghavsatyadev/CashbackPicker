package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.entryContentFade
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedCardArt
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedCardBadge
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.stringResource

/** How far the card's bottom edge tucks over the details sheet. */
private val SheetTuck = 12.dp

/** The details sheet's top corner radius. */
private val SheetCorner = 28.dp

/**
 * Space under the card inside the hero band; the sheet's rounded cap starts [SheetTuck] above it.
 */
private val HeroBottom = 24.dp

/** Room above the sheet strip for its shadow. */
private val SheetShadowRoom = 24.dp

/** The band behind the hero card, washed with the card's own colour. */
@Composable
internal fun detailHeroColor(card: CardProduct): Color {
  val s = MaterialTheme.colorScheme
  val tint =
    remember(card.artColor, card.issuer) {
      Color(ArtColors.forCard(card.artColor, card.issuer).toInt())
    }
  return remember(s.surfaceContainer, tint) { lerp(s.surfaceContainer, tint, 0.14f) }
}

/** The details sheet colour every item below the hero sits on. */
@Composable internal fun detailSheetColor(): Color = MaterialTheme.colorScheme.surface

/**
 * The full-width card at the top of Card Details, the same 1.586 art every screen shows. Its bottom
 * [SheetTuck] overlaps the rounded cap of the details sheet that rises below it. [topInset] keeps
 * the art clear of the top bar. [band] (read while drawing) is the tint behind the card, the card's
 * own wash when null; Card Details passes one that fades to the sheet colour while the screen
 * leaves, so no tinted band lingers around the card.
 */
@Composable
internal fun CardDetailHeroArt(
  card: CardProduct,
  owned: Boolean,
  modifier: Modifier = Modifier,
  topInset: Dp = 0.dp,
  band: (() -> Color)? = null,
  last4: String? = null,
  network: String = card.network,
) {
  val sheet = detailSheetColor()
  val wash = detailHeroColor(card)
  val tint = band ?: { wash }
  Box(
    modifier.fillMaxWidth().drawBehind { drawRect(tint()) }.padding(top = topInset),
    contentAlignment = Alignment.TopCenter,
  ) {
    Box(
      Modifier.align(Alignment.BottomCenter)
        .fillMaxWidth()
        .height(HeroBottom + SheetTuck)
        // Same colour as the leaving band, so fading it only removes the shadow line.
        .entryContentFade()
        // The sheet goes on below this strip, so no shadow may fall under it.
        .drawWithContent {
          clipRect(top = -SheetShadowRoom.toPx()) { this@drawWithContent.drawContent() }
        }
        .shadow(
          6.dp,
          RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner),
          clip = false,
        )
        .background(sheet, RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner))
    )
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
  Column(Modifier.background(detailSheetColor()).padding(bottom = 16.dp)) {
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
