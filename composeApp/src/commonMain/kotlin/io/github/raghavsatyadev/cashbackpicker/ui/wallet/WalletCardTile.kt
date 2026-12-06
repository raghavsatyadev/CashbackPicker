package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_add
import io.github.raghavsatyadev.cashbackpicker.resources.ic_check_filled
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_add
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_added
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_unverified
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_use_item
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_verified
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Source
import io.github.raghavsatyadev.cashbackpicker.ui.components.ArtColors
import io.github.raghavsatyadev.cashbackpicker.ui.components.CARD_ASPECT
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardImages
import io.github.raghavsatyadev.cashbackpicker.ui.components.shiftHueLuminance
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.rememberAppHaptics
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Showcase card tile for the Wallet catalogue: an ambient tinted card stage on top (handles both
 * portrait and landscape card art cleanly alongside the headline reward rate and verification
 * badge) and full-width card title + expressive Add/Added pill button below. Tapping the tile opens
 * card details.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WalletCardTile(
  card: CardProduct,
  title: String,
  rateHeadline: String?,
  stageSubtitle: String,
  owned: Boolean,
  source: Source?,
  onToggle: () -> Unit,
  onDetails: () -> Unit,
  hasExtra: Boolean = false,
  extra: @Composable () -> Unit = {},
) {
  val s = MaterialTheme.colorScheme
  val haptics = rememberAppHaptics()
  val corner by animateDpAsState(if (owned) 28.dp else 22.dp, AppMotion.spatial(), label = "card-tile-corner")
  val container by
    animateColorAsState(
      if (owned) s.secondaryContainer else s.surfaceContainerLow,
      AppMotion.effects(),
      label = "card-tile-bg",
    )
  val cardTint = remember(card.artColor, card.issuer) { Color(ArtColors.forCard(card.artColor, card.issuer).toInt()) }
  val stageBase = lerp(if (owned) s.secondaryContainer else s.surfaceContainerHigh, cardTint, if (owned) 0.22f else 0.14f)
  val glowColor = remember(cardTint) { cardTint.shiftHueLuminance(hueDeltaDegrees = 16f, lightnessDelta = 0.12f) }

  Surface(
    onClick = {
      haptics.tick()
      onDetails()
    },
    shape = RoundedCornerShape(corner),
    color = container,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(Modifier.animateContentSize(AppMotion.spatial())) {
      // Top ambient showcase stage (uniform min height for portrait & landscape cards)
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = 98.dp)
            .drawBehind {
              drawRect(stageBase)
              drawRect(
                brush =
                  Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = 0.30f), Color.Transparent),
                    center = Offset(size.width * 0.22f, size.height * 0.52f),
                    radius = size.maxDimension * 0.52f,
                  )
              )
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        StageCardArt(card, owned)
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            if (rateHeadline != null) {
              Surface(
                shape = RoundedCornerShape(50),
                color = s.tertiaryContainer,
                contentColor = s.onTertiaryContainer,
              ) {
                Text(
                  rateHeadline,
                  style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                )
              }
            }
            if (source != null) {
              VerifiedPill(verified = source.verified)
            }
          }
          if (stageSubtitle.isNotEmpty()) {
            Text(
              stageSubtitle,
              style = MaterialTheme.typography.bodySmall,
              color = if (owned) s.onSecondaryContainer.copy(alpha = 0.80f) else s.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      // Bottom details bar: full-width title + press-animated Add / Added pill button
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          color = if (owned) s.onSecondaryContainer else s.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        AddToggleButton(
          added = owned,
          itemTitle = title,
          onToggle = {
            haptics.tick()
            onToggle()
          },
        )
      }

      if (hasExtra) {
        Column(
          Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          extra()
        }
      }
    }
  }
}

@Composable
private fun StageCardArt(card: CardProduct, owned: Boolean) {
  val image = CardImages.forId(card.id)
  val cardShape = RoundedCornerShape(8.dp)
  if (image != null) {
    val painter = painterResource(image)
    val intrinsic = painter.intrinsicSize
    val aspect = if (intrinsic.height > 0f) intrinsic.width / intrinsic.height else CARD_ASPECT
    val portrait = aspect < 1f
    Box(
      modifier = Modifier.width(if (portrait) 62.dp else 112.dp),
      contentAlignment = Alignment.Center,
    ) {
      Image(
        painter = painter,
        contentDescription = card.name,
        contentScale = ContentScale.FillBounds,
        modifier =
          (if (portrait) Modifier.height(76.dp) else Modifier.width(110.dp))
            .aspectRatio(aspect)
            .graphicsLayer {
              rotationZ = if (portrait) -3f else 0f
              shadowElevation = 10.dp.toPx()
              shape = cardShape
              clip = true
              ambientShadowColor = Color.Black
              spotShadowColor = Color.Black
            },
      )
    }
    return
  }
  Box(
    modifier =
      Modifier.graphicsLayer {
        shadowElevation = 8.dp.toPx()
        shape = cardShape
        clip = false
        ambientShadowColor = Color.Black
        spotShadowColor = Color.Black
      }
  ) {
    CardArt(
      card.name,
      card.issuer,
      card.network,
      card.artColor,
      size = CardArtSize.M,
      sheen = owned,
      cardId = card.id,
    )
  }
}

@Composable
private fun VerifiedPill(verified: Boolean) {
  val s = MaterialTheme.colorScheme
  Surface(
    shape = RoundedCornerShape(50),
    color = if (verified) s.primaryContainer.copy(alpha = 0.85f) else s.surfaceContainerHighest,
    contentColor = if (verified) s.onPrimaryContainer else s.onSurfaceVariant,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      if (verified) {
        Icon(painterResource(Res.drawable.ic_check_filled), contentDescription = null, modifier = Modifier.size(12.dp))
      }
      Text(
        stringResource(if (verified) Res.string.wallet_verified else Res.string.wallet_unverified),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
      )
    }
  }
}

/**
 * Compact pill button switching between `+ Add` and `✓ Added` with Material 3 Expressive press
 * shape morphing ([ButtonDefaults.shapes]) and a spring press scale. Keeps the `"Use <title>"`
 * accessibility description used by TalkBack and Maestro.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AddToggleButton(added: Boolean, itemTitle: String, onToggle: () -> Unit) {
  val enabled = LocalAnimationsEnabled.current
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val pressScale by
    animateFloatAsState(
      targetValue = if (pressed && enabled) 0.92f else 1f,
      animationSpec = AppMotion.spatial(fast = true),
      label = "add-btn-scale",
    )
  val a11yLabel = stringResource(Res.string.wallet_use_item, itemTitle)
  val mod =
    Modifier.height(38.dp)
      .graphicsLayer {
        scaleX = pressScale
        scaleY = pressScale
      }
      .semantics { contentDescription = a11yLabel }
  val padding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)
  val fastEffects = AppMotion.effects<Float>(fast = true)
  val fastSpatial = AppMotion.spatial<Float>(fast = true)
  val content: @Composable () -> Unit = {
    AnimatedContent(
      targetState = added,
      transitionSpec = {
        (fadeIn(fastEffects) +
          scaleIn(initialScale = 0.88f, animationSpec = fastSpatial)) togetherWith
          fadeOut(fastEffects)
      },
      label = "add-btn-content",
    ) { isAdded ->
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          painterResource(if (isAdded) Res.drawable.ic_check_filled else Res.drawable.ic_add),
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
          stringResource(if (isAdded) Res.string.wallet_added else Res.string.wallet_add),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
        )
      }
    }
  }
  if (added) {
    Button(
      onClick = onToggle,
      shapes = ButtonDefaults.shapes(),
      interactionSource = interaction,
      contentPadding = padding,
      modifier = mod,
    ) {
      content()
    }
  } else {
    FilledTonalButton(
      onClick = onToggle,
      shapes = ButtonDefaults.shapes(),
      interactionSource = interaction,
      contentPadding = padding,
      modifier = mod,
    ) {
      content()
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun WalletCardTileLightPreview() {
  PreviewHost(dark = false) { WalletCardTilePreviewBody() }
}

@Preview(showBackground = true)
@Composable
private fun WalletCardTileDarkPreview() {
  PreviewHost(dark = true) { WalletCardTilePreviewBody() }
}

@Composable
private fun WalletCardTilePreviewBody() {
  val cards = PreviewFixtures.cards
  Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    WalletCardTile(
      card = cards.first(),
      title = cards.first().name,
      rateHeadline = "2% on UPI",
      stageSubtitle = cards.first().issuer,
      owned = false,
      source = cards.first().source,
      onToggle = {},
      onDetails = {},
    )
    val second = cards.getOrElse(1) { cards.first() }
    WalletCardTile(
      card = second,
      title = second.name,
      rateHeadline = "Up to 5%",
      stageSubtitle = "${second.issuer} · 1.5% base",
      owned = true,
      source = second.source,
      onToggle = {},
      onDetails = {},
    )
  }
}
