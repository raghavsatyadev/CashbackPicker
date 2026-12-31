package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.custom_edit
import io.github.raghavsatyadev.cashbackpicker.resources.ic_chevron_right
import io.github.raghavsatyadev.cashbackpicker.resources.ic_edit
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_account_linked_upi
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_lifetime_free
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_spent_year
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.components.cardPress
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.cardContainerKey
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedCardArt
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedCardBadge
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedContainer
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewWalletFixtures
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * A card the user owns, as a row in "Your cards": its art, nickname or name, headline rate pill,
 * last four digits and this year's spend. Tapping opens its detail via shared container + art +
 * badge transitions. [onEdit] is set only for a custom card, which is edited in its sheet.
 */
@Composable
internal fun OwnedCardRow(
  title: String,
  card: CardProduct,
  owned: OwnedCard,
  spent: Double,
  onOpen: () -> Unit,
  onEdit: (() -> Unit)? = null,
) {
  val s = MaterialTheme.colorScheme
  val (headline, _) = cardRateParts(card, spent, owned)
  val press = remember { MutableInteractionSource() }
  GlassPanel(
    onClick = onOpen,
    shape = MaterialTheme.shapes.extraLarge,
    color = s.surfaceContainerLow,
    interactionSource = press,
    modifier =
      Modifier.fillMaxWidth()
        .sharedContainer(cardContainerKey(card.id), corner = 32.dp)
        .cardPress(press),
  ) {
    Row(
      Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(Modifier.width(CardArtSize.S.width), contentAlignment = Alignment.Center) {
        CardArt(
          card.name,
          card.issuer,
          card.displayNetwork(owned),
          card.artColor,
          artAccentColor = card.artAccentColor,
          artMotif = card.artMotif,
          portrait = card.portrait,
          kind = card.kind,
          size = CardArtSize.S,
          sheen = true,
          last4 = owned.displayLast4,
          cardId = card.id,
          modifier = Modifier.sharedCardArt(card.id, corner = CardArtSize.S.effectiveCorner(card.portrait && card.kind != CardKind.BANK_ACCOUNT)),
        )
      }
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          owned.nickname ?: title,
          style = MaterialTheme.typography.titleMedium,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        val kindBadge = cardKindOrFormLabel(card)
        Text(
          listOfNotNull(
              card.issuer,
              kindBadge,
              owned.displayLast4?.let { "•••• $it" },
              if (owned.lifetimeFree && card.kind != CardKind.BANK_ACCOUNT)
                stringResource(Res.string.wallet_lifetime_free)
              else null,
            )
            .joinToString(" · "),
          style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
          color = s.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        FlowRow(
          itemVerticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          if (headline != null) {
            RatePill(headline, Modifier.sharedCardBadge(card.id))
          }
          Text(
            if (card.kind == CardKind.BANK_ACCOUNT)
              stringResource(Res.string.wallet_account_linked_upi)
            else
              stringResource(Res.string.wallet_spent_year, formatRupees(spent, paise = false)),
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = s.onSurfaceVariant,
          )
        }
      }
      if (onEdit != null) {
        val editLabel = stringResource(Res.string.custom_edit)
        IconTooltip(editLabel) {
          IconButton(onClick = onEdit) {
            Icon(painterResource(Res.drawable.ic_edit), editLabel)
          }
        }
      }
      Icon(painterResource(Res.drawable.ic_chevron_right), null)
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun OwnedCardRowLightPreview() {
  PreviewHost(dark = false) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      OwnedCardRow(
        "Sample Multi Rule Card",
        PreviewWalletFixtures.multiRuleCard,
        PreviewWalletFixtures.multiRuleOwnedLifetimeFree,
        142_000.0,
        onOpen = {},
      )
      OwnedCardRow(
        "Sample Multi Rule Card",
        PreviewWalletFixtures.multiRuleCard,
        PreviewWalletFixtures.multiRuleOwnedFee,
        42_000.0,
        onOpen = {},
        onEdit = {},
      )
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun OwnedCardRowDarkPreview() {
  PreviewHost(dark = true) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      OwnedCardRow(
        "Travel card",
        PreviewWalletFixtures.multiRuleCard,
        PreviewWalletFixtures.multiRuleOwnedFee,
        42_000.0,
        onOpen = {},
      )
    }
  }
}
