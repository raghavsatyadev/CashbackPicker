package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_add
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_all_cards
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_all_cards_label
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_manage_action
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import io.github.raghavsatyadev.appkit.theme.ui.controlBorder

/** Test tag (exposed as a resource id on Android) of every "add or remove cards" entry point. */
const val WALLET_MANAGE_TAG = "wallet_manage_action"

/** Minimum touch target for dock items; the visuals inside stay mini-card sized. */
private val DockTouch = 48.dp

/** Height of the dock row, above any tab-bar inset. */
internal val DockBarHeight = 60.dp

/**
 * The wallet's bottom dock: an `ALL (N)` chip that folds the deck back to its overview, a strip of
 * mini card thumbnails (the active card ringed in primary), and a `+` mini card that opens Manage
 * Wallet. Sits above the tab bar via [bottomInset].
 */
@Composable
internal fun WalletCardDock(
  cards: ImmutableList<WalletDeckCard>,
  /** The ringed card's id; read here so the deck itself does not recompose as it changes. */
  activeId: () -> String,
  overview: Boolean,
  onAll: () -> Unit,
  onThumb: (String) -> Unit,
  onManage: () -> Unit,
  modifier: Modifier = Modifier,
  bottomInset: Dp = 0.dp,
) {
  Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
    Column {
      HorizontalDivider(
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
      )
      Row(
        Modifier.fillMaxWidth().height(DockBarHeight - 1.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AllCardsChip(count = cards.size, selected = overview, onClick = onAll)
        Row(
          Modifier.weight(1f).horizontalScroll(rememberScrollState()),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          val active = activeId()
          cards.forEach { card ->
            key(card.id) {
              DockThumb(card, active = card.id == active, onClick = { onThumb(card.id) })
            }
          }
        }
        AddMiniCard(onManage)
      }
      Spacer(Modifier.height(bottomInset))
    }
  }
}

@Composable
private fun AllCardsChip(count: Int, selected: Boolean, onClick: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  val container by
    animateColorAsState(
      if (selected) colors.secondaryContainer else colors.surfaceContainerHighest,
      AppMotion.effects(fast = true),
    )
  val content by
    animateColorAsState(
      if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
      AppMotion.effects(fast = true),
    )
  val label = pluralStringResource(Res.plurals.wallet_all_cards_label, count, count.toString())
  Surface(
    onClick = onClick,
    modifier =
      Modifier.semantics {
        contentDescription = label
        this.selected = selected
      },
    shape = CircleShape,
    color = container,
    contentColor = content,
    border = controlBorder(),
  ) {
    Text(
      stringResource(Res.string.wallet_all_cards, count),
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.SemiBold,
    )
  }
}

/**
 * A mini card in the dock. The outer node is the >= 48dp touch target that TalkBack reads; the ring
 * hugs the 48dp thumbnail inside it.
 */
@Composable
private fun DockThumb(card: WalletDeckCard, active: Boolean, onClick: () -> Unit) {
  val ring by
    animateColorAsState(
      if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
      AppMotion.effects(fast = true),
    )
  Box(
    Modifier.sizeIn(minWidth = DockTouch, minHeight = DockTouch)
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onClick)
      .semantics {
        contentDescription = card.title
        role = Role.Tab
        selected = active
      },
    contentAlignment = Alignment.Center,
  ) {
    Box(
      Modifier.clip(RoundedCornerShape(7.dp))
        .border(2.dp, ring, RoundedCornerShape(7.dp))
        .padding(3.dp)
    ) {
      CardArt(
        name = card.name,
        issuer = card.issuer,
        network = card.network,
        artColor = card.artColor,
        artAccentColor = card.artAccentColor,
        artMotif = card.artMotif,
        portrait = card.portrait,
        size = CardArtSize.XS,
        cardId = card.id,
        bordered = false,
        decorative = true,
      )
    }
  }
}

/**
 * Outlined `+` mini card in a 48dp touch target; the baseline-profile journey finds it by
 * [WALLET_MANAGE_TAG].
 */
@Composable
private fun AddMiniCard(onClick: () -> Unit) {
  val label = stringResource(Res.string.wallet_manage_action)
  Box(
    Modifier.sizeIn(minWidth = DockTouch, minHeight = DockTouch)
      .testTag(WALLET_MANAGE_TAG)
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onClick)
      .semantics {
        contentDescription = label
        role = Role.Button
      },
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      modifier = Modifier.size(width = CardArtSize.XS.width, height = 30.dp),
      shape = RoundedCornerShape(CardArtSize.XS.corner),
      color = Color.Transparent,
      contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(painterResource(Res.drawable.ic_add), contentDescription = null, Modifier.size(18.dp))
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun WalletCardDockLightPreview() {
  PreviewHost(dark = false) {
    val cards = sampleDeckCards()
    WalletCardDock(
      cards,
      { cards.first().id },
      overview = true,
      onAll = {},
      onThumb = {},
      onManage = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun WalletCardDockDarkPreview() {
  PreviewHost(dark = true) {
    val cards = sampleDeckCards()
    WalletCardDock(
      cards,
      { cards[1].id },
      overview = false,
      onAll = {},
      onThumb = {},
      onManage = {},
    )
  }
}
