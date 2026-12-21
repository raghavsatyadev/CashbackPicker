package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.insights.CardInsight
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_add
import io.github.raghavsatyadev.cashbackpicker.resources.ic_chevron_right
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_add_cards
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_view_details
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardImages
import io.github.raghavsatyadev.cashbackpicker.ui.components.cardPress
import io.github.raghavsatyadev.cashbackpicker.ui.insights.CardStats
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.cardContainerKey
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedCardArt
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedContainer
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Unified Wallet cards view combining the CRED-style wallet deck with live per-card analytics:
 * - **Focus mode (default):** 1 big hero card (name, last 4 & network/variant on the card face),
 *   its live [CardStats] panel directly below, a tapered stack of remaining cards peeking behind,
 *   and a compact bottom dock (`ALL (N)` + thumbnails + `+`).
 * - **List mode:** every card full-width on top with its [CardStats] panel directly below.
 */
@Composable
fun UnifiedWalletView(
  cards: ImmutableList<WalletDeckCard>,
  insights: ImmutableMap<String, CardInsight>,
  onCard: (String) -> Unit,
  onManage: () -> Unit,
  modifier: Modifier = Modifier,
  bottomInset: Dp = 0.dp,
) {
  if (cards.isEmpty()) return
  val haptics = rememberAppHaptics()
  var focusId by rememberSaveable { mutableStateOf(cards.first().id) }
  var listMode by rememberSaveable { mutableStateOf(false) }
  val focus = cards.indexOfFirst { it.id == focusId }.takeIf { it >= 0 } ?: 0
  val hero = cards[focus]
  val rest = remember(cards, focus) { cards.filterIndexed { i, _ -> i != focus } }
  val effects = AppMotion.effects<Float>()
  val effectsFast = AppMotion.effects<Float>(fast = true)
  val spatial = AppMotion.spatial<androidx.compose.ui.unit.IntOffset>()
  val spatialFast = AppMotion.spatial<androidx.compose.ui.unit.IntOffset>(fast = true)

  Box(modifier.fillMaxSize()) {
    AnimatedContent(
      targetState = listMode,
      transitionSpec = { fadeIn(effects) togetherWith fadeOut(effectsFast) },
      label = "wallet-view-mode",
    ) { isList ->
      if (isList) {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding =
            PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomInset + 72.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          items(cards, key = { it.id }) { card ->
            UnifiedWalletCard(
              card = card,
              insight = insights[card.id],
              onOpen = {
                haptics.tick()
                onCard(card.id)
              },
              modifier = Modifier.animateItem(),
            )
          }
        }
      } else {
        Column(
          Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomInset + 72.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          AnimatedContent(
            targetState = hero,
            transitionSpec = {
              (fadeIn(effects) + slideInVertically(spatial) { it / 12 }) togetherWith
                (fadeOut(effectsFast) + slideOutVertically(spatialFast) { -it / 12 })
            },
            label = "wallet-hero-card",
          ) { focused ->
            UnifiedWalletCard(
              card = focused,
              insight = insights[focused.id],
              onOpen = {
                haptics.tick()
                onCard(focused.id)
              },
            )
          }
          if (rest.isNotEmpty()) {
            PeekingCardStack(
              cards = rest,
              onSelect = { id ->
                haptics.tick()
                focusId = id
              },
            )
          }
        }
      }
    }
    UnifiedWalletDock(
      cards = cards,
      focusedId = hero.id,
      listMode = listMode,
      onToggleList = {
        haptics.tick()
        listMode = !listMode
      },
      onSelect = { id ->
        haptics.tick()
        focusId = id
        if (listMode) listMode = false
      },
      onManage = {
        haptics.tick()
        onManage()
      },
      modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bottomInset + 6.dp),
    )
  }
}

@Composable
private fun UnifiedWalletCard(
  card: WalletDeckCard,
  insight: CardInsight?,
  onOpen: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val s = MaterialTheme.colorScheme
  val press = remember { MutableInteractionSource() }
  val isPortrait = CardImages.effectivePortrait(card.id, card.portrait)
  Surface(
    onClick = onOpen,
    interactionSource = press,
    shape = RoundedCornerShape(24.dp),
    color = s.surfaceContainerLow,
    modifier =
      modifier
        .fillMaxWidth()
        .sharedContainer(cardContainerKey(card.id), corner = 24.dp)
        .cardPress(press),
  ) {
    Column {
      Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
        contentAlignment = Alignment.Center,
      ) {
        CardArt(
          name = card.title,
          issuer = card.issuer,
          network = card.network,
          artColor = card.artColor,
          artAccentColor = card.artAccentColor,
          artMotif = card.artMotif,
          portrait = card.portrait,
          kind = card.kind,
          size = CardArtSize.L,
          sheen = true,
          last4 = card.last4,
          cardId = card.id,
          bordered = false,
          overlayLabels = true,
          decorative = true,
          modifier =
            (if (isPortrait) Modifier.width(CardArtSize.L.portraitWidth).padding(top = 12.dp)
              else Modifier.fillMaxWidth())
              .sharedCardArt(card.id, corner = DeckCardCorner),
        )
      }
      Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (insight != null) {
          CardStats(insight)
        }
        Row(
          Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (insight == null) {
            Text(
              listOfNotNull(card.title, card.last4?.let { "•••• $it" }).joinToString(" · "),
              style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
              color = s.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
          } else {
            Spacer(Modifier.weight(1f))
          }
          Surface(
            shape = CircleShape,
            color = s.surfaceContainerHigh,
            contentColor = s.onSurface,
          ) {
            Row(
              Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                stringResource(Res.string.wallet_view_details),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
              )
              Icon(painterResource(Res.drawable.ic_chevron_right), null, Modifier.size(16.dp))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PeekingCardStack(cards: List<WalletDeckCard>, onSelect: (String) -> Unit) {
  val s = MaterialTheme.colorScheme
  val shown = cards.take(3)
  Column(
    Modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    shown.forEachIndexed { index, card ->
      val widthFraction = 1f - index * 0.04f
      val alpha = when (index) {
        0 -> 1f
        1 -> 0.86f
        else -> 0.68f
      }
      Surface(
        onClick = { onSelect(card.id) },
        shape = RoundedCornerShape(16.dp),
        color = if (index == 0) s.surfaceContainerHigh else s.surfaceContainer,
        modifier =
          Modifier.fillMaxWidth(widthFraction)
            .graphicsLayer { this.alpha = alpha }
            .semantics {
              contentDescription = card.title
              role = Role.Button
            },
      ) {
        Row(
          Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(Modifier.width(CardArtSize.XS.width), contentAlignment = Alignment.Center) {
            CardArt(
              name = card.title,
              issuer = card.issuer,
              network = card.network,
              artColor = card.artColor,
              artAccentColor = card.artAccentColor,
              artMotif = card.artMotif,
              portrait = card.portrait,
              kind = card.kind,
              size = CardArtSize.XS,
              cardId = card.id,
              decorative = true,
            )
          }
          Text(
            card.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Text(
            listOfNotNull(card.network, card.last4?.let { "•••• $it" }).joinToString(" · "),
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = s.onSurfaceVariant,
            maxLines = 1,
          )
        }
      }
    }
  }
}

@Composable
private fun UnifiedWalletDock(
  cards: List<WalletDeckCard>,
  focusedId: String,
  listMode: Boolean,
  onToggleList: () -> Unit,
  onSelect: (String) -> Unit,
  onManage: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val s = MaterialTheme.colorScheme
  val addLabel = stringResource(Res.string.wallet_add_cards)
  Row(
    modifier.fillMaxWidth().padding(horizontal = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Surface(
      onClick = onToggleList,
      shape = CircleShape,
      color = if (listMode) s.primary else s.surfaceContainerHigh,
      contentColor = if (listMode) s.onPrimary else s.onSurface,
      modifier = Modifier.heightIn(min = 36.dp),
    ) {
      Text(
        if (listMode) "DECK" else "ALL (${cards.size})",
        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
      )
    }
    Row(
      Modifier.weight(1f).horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      cards.forEach { c ->
        val selected = !listMode && c.id == focusedId
        Box(
          Modifier.clip(RoundedCornerShape(5.dp))
            .clickable { onSelect(c.id) }
            .graphicsLayer { alpha = if (selected || listMode) 1f else 0.55f }
            .semantics {
              contentDescription = c.title
              role = Role.Button
            }
        ) {
          CardArt(
            name = c.title,
            issuer = c.issuer,
            network = c.network,
            artColor = c.artColor,
            artAccentColor = c.artAccentColor,
            artMotif = c.artMotif,
            portrait = c.portrait,
            kind = c.kind,
            size = CardArtSize.XS,
            cardId = c.id,
            bordered = selected,
            decorative = true,
          )
        }
      }
    }
    Surface(
      onClick = onManage,
      shape = RoundedCornerShape(8.dp),
      color = s.surfaceContainerHigh,
      contentColor = s.onSurface,
      modifier =
        Modifier.size(width = 44.dp, height = 34.dp)
          .testTag(WALLET_MANAGE_TAG)
          .semantics { contentDescription = addLabel },
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(painterResource(Res.drawable.ic_add), null, Modifier.size(18.dp))
      }
    }
  }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun UnifiedWalletDarkPreview() {
  PreviewHost(dark = true) {
    UnifiedWalletView(
      cards = sampleUnifiedDeckCards(),
      insights = PreviewFixtures.sampleCardInsights.associateBy { it.cardId }.let { persistentMapOf(*it.entries.map { e -> e.toPair() }.toTypedArray()) },
      onCard = {},
      onManage = {},
    )
  }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun UnifiedWalletLightPreview() {
  PreviewHost(dark = false) {
    UnifiedWalletView(
      cards = sampleUnifiedDeckCards(),
      insights = PreviewFixtures.sampleCardInsights.associateBy { it.cardId }.let { persistentMapOf(*it.entries.map { e -> e.toPair() }.toTypedArray()) },
      onCard = {},
      onManage = {},
    )
  }
}

private fun sampleUnifiedDeckCards(): ImmutableList<WalletDeckCard> =
  persistentListOf(
    WalletDeckCard(
      id = PreviewFixtures.kiwiCard.id,
      title = PreviewFixtures.kiwiCard.name,
      name = PreviewFixtures.kiwiCard.name,
      issuer = PreviewFixtures.kiwiCard.issuer,
      network = PreviewFixtures.kiwiCard.network,
      artColor = PreviewFixtures.kiwiCard.artColor,
      last4 = "4821",
    ),
    WalletDeckCard(
      id = PreviewFixtures.tataNeuCard.id,
      title = PreviewFixtures.tataNeuCard.name,
      name = PreviewFixtures.tataNeuCard.name,
      issuer = PreviewFixtures.tataNeuCard.issuer,
      network = PreviewFixtures.tataNeuCard.network,
      artColor = PreviewFixtures.tataNeuCard.artColor,
      last4 = "9104",
    ),
  )
