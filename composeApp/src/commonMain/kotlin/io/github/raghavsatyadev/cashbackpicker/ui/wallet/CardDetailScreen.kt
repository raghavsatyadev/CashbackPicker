package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.runtime.getValue
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.detail_add_to_wallet
import io.github.raghavsatyadev.cashbackpicker.resources.detail_disclaimer
import io.github.raghavsatyadev.cashbackpicker.resources.detail_excluded
import io.github.raghavsatyadev.cashbackpicker.resources.detail_excluded_mcc
import io.github.raghavsatyadev.cashbackpicker.resources.detail_fee
import io.github.raghavsatyadev.cashbackpicker.resources.detail_fee_free
import io.github.raghavsatyadev.cashbackpicker.resources.detail_milestone_bonus
import io.github.raghavsatyadev.cashbackpicker.resources.detail_milestone_fee
import io.github.raghavsatyadev.cashbackpicker.resources.detail_milestones
import io.github.raghavsatyadev.cashbackpicker.resources.detail_no_rules
import io.github.raghavsatyadev.cashbackpicker.resources.detail_open
import io.github.raghavsatyadev.cashbackpicker.resources.detail_points
import io.github.raghavsatyadev.cashbackpicker.resources.detail_points_cashback
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Fees
import io.github.raghavsatyadev.cashbackpicker.rules.MilestoneKind
import io.github.raghavsatyadev.cashbackpicker.rules.PointValues
import io.github.raghavsatyadev.cashbackpicker.rules.VariantKind
import io.github.raghavsatyadev.cashbackpicker.smart.FeeValue
import io.github.raghavsatyadev.cashbackpicker.ui.components.ArtColors
import io.github.raghavsatyadev.cashbackpicker.ui.components.BackArrow
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.cardContainerKey
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedCardArt
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedCardBadge
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedCardTitle
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedContainer
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewWalletFixtures
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

@Composable
fun CardDetailScreen(
  viewModel: CardDetailViewModel,
  onBack: () -> Unit,
  fallbackCardId: String? = null,
) {
  val bridge = LocalPlatformBridge.current
  val state by viewModel.state.collectAsStateWithLifecycle()
  CardDetailContent(
    state = state,
    onBack = onBack,
    onSource = bridge::openUrl,
    onReport = { bridge.openUrl(viewModel.reportUrl(it)) },
    onEvent = viewModel::onEvent,
    fallbackCardId = fallbackCardId,
  )
}

/** Everything the catalogue knows about one card, the user's settings for it, and where each rate came from. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardDetailContent(
  state: CardDetailUiState,
  onBack: () -> Unit,
  onSource: (String) -> Unit,
  onReport: (Int) -> Unit,
  onEvent: (WalletEvent) -> Unit,
  fallbackCardId: String? = null,
) {
  val base = state.card
  val sharedId = base?.id ?: fallbackCardId
  val itemFade = AppMotion.effects<Float>()
  val itemPlace = AppMotion.spatial<IntOffset>()
  val containerMod =
    if (sharedId != null) Modifier.fillMaxSize().sharedContainer(cardContainerKey(sharedId), fullScreen = true)
    else Modifier.fillMaxSize()
  Box(containerMod) {
    Scaffold(
      topBar = {
        TopAppBar(
          title = {
            Text(
              state.owned?.nickname ?: base?.name ?: stringResource(Res.string.detail_open),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = if (sharedId != null) Modifier.sharedCardTitle(sharedId) else Modifier,
            )
          },
          navigationIcon = { BackArrow(onBack) },
        )
      }
    ) { padding ->
      if (base == null) {
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
          if (state.loading) LoadingIndicator()
        }
        return@Scaffold
      }
      // Rates and fees on screen use the user's point value and lifetime-free setting.
      val card = remember(base, state.owned) { Fees.apply(PointValues.apply(base, state.owned), state.owned) }
      val titles = ruleTitles(card, state.appNames)
      val owned = state.owned
      LazyColumn(
        contentPadding =
          PaddingValues(16.dp, padding.calculateTopPadding(), 16.dp, padding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item(key = "hero") { Hero(base, card, state, onEvent) }
        if (owned != null) {
          item(key = "owned") {
            OwnedCardSettings(
              card = base,
              owned = owned,
              spent = state.yearSpend,
              variants = state.variants,
              variantKind = state.variantKind,
              onEvent = onEvent,
            )
          }
          state.feeValue?.let { fv ->
            item(key = "fee-value") {
              FeeValuePanel(
                fv,
                Modifier.animateItem(fadeInSpec = itemFade, placementSpec = itemPlace, fadeOutSpec = itemFade),
              )
            }
          }
        } else {
          item(key = "add") {
            Button(
              onClick = { onEvent(WalletEvent.ToggleCard(base.id)) },
              shapes = ButtonDefaults.shapes(),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
              Text(stringResource(Res.string.detail_add_to_wallet))
            }
          }
        }
        if (card.upiRules.isEmpty()) {
          item(key = "no-rules") { Body(stringResource(Res.string.detail_no_rules)) }
        }
        itemsIndexed(card.upiRules, key = { i, _ -> "rule-$i" }) { i, rule ->
          Box(Modifier.animateItem(fadeInSpec = itemFade, placementSpec = itemPlace, fadeOutSpec = itemFade)) {
            RuleSection(i, rule, titles[i], card, owned, state.appNames, onSource, onReport)
          }
        }
        val excludedAll = (card.excluded + card.excludedWhenMccUnknown).distinct()
        if (excludedAll.isNotEmpty() || card.excludedMccs.isNotEmpty()) {
          item(key = "excluded") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Title(stringResource(Res.string.detail_excluded))
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // Plain pills: these are facts, not actions, so TalkBack shouldn't announce a button.
                excludedAll.forEach { ExcludedPill(stringResource(it.label())) }
                if (card.excludedMccs.isNotEmpty()) {
                  ExcludedPill(stringResource(Res.string.detail_excluded_mcc, card.excludedMccs.size))
                }
              }
            }
          }
        }
        if (card.milestones.isNotEmpty()) {
          item(key = "milestones") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Title(stringResource(Res.string.detail_milestones))
              card.milestones.forEach { m ->
                val spend = formatRupees(m.spend, paise = false)
                Body(
                  when (m.kind) {
                    MilestoneKind.FEE_WAIVER -> stringResource(Res.string.detail_milestone_fee, spend)
                    MilestoneKind.BONUS ->
                      stringResource(Res.string.detail_milestone_bonus, spend, formatRupees(m.valueRupees ?: 0.0, paise = false))
                  } + (m.note?.let { " · $it" } ?: "")
                )
              }
            }
          }
        }
        item(key = "disclaimer") {
          Text(
            stringResource(Res.string.detail_disclaimer),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp),
          )
        }
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun CardDetailLightPreview() {
  PreviewHost(dark = false) {
    CardDetailContent(state = sampleCardDetailState(), onBack = {}, onSource = {}, onReport = {}, onEvent = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun CardDetailDarkPreview() {
  PreviewHost(dark = true) {
    CardDetailContent(state = sampleCardDetailState(), onBack = {}, onSource = {}, onReport = {}, onEvent = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun CardDetailLifetimeFreeLightPreview() {
  PreviewHost(dark = false) {
    CardDetailContent(state = sampleMultiRuleDetailState(), onBack = {}, onSource = {}, onReport = {}, onEvent = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun CardDetailFeeLimitDarkPreview() {
  PreviewHost(dark = true) {
    CardDetailContent(
      state = sampleMultiRuleDetailState(PreviewWalletFixtures.multiRuleOwnedFee),
      onBack = {},
      onSource = {},
      onReport = {},
      onEvent = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun CardDetailNotOwnedLightPreview() {
  PreviewHost(dark = false) {
    CardDetailContent(state = sampleUnownedDetailState(), onBack = {}, onSource = {}, onReport = {}, onEvent = {})
  }
}

fun sampleCardDetailState() =
  CardDetailUiState(
    loading = false,
    card = PreviewFixtures.tataNeuCard,
    owned = PreviewFixtures.wallet.cards[1],
    appNames = PreviewFixtures.sampleNames,
    catalogVersion = PreviewFixtures.catalog.version,
    feeValue = PreviewFixtures.sampleFeeValue,
    yearSpend = 142_000.0,
  )

/** The multi-rule card, owned lifetime free (the default) or at the full fee with no limit yet. */
fun sampleMultiRuleDetailState(owned: OwnedCard = PreviewWalletFixtures.multiRuleOwnedLifetimeFree) =
  CardDetailUiState(
    loading = false,
    card = PreviewWalletFixtures.multiRuleCard,
    owned = owned,
    appNames = PreviewFixtures.sampleNames,
    catalogVersion = PreviewFixtures.catalog.version,
    feeValue =
      FeeValue(
        rewards = 3_840.0,
        bonuses = 0.0,
        fee = if (owned.lifetimeFree) 0.0 else 1_770.0,
        waived = false,
        waiverSpendLeft = if (owned.lifetimeFree) null else 58_000.0,
      ),
    yearSpend = 142_000.0,
  )

fun sampleUnownedDetailState() =
  CardDetailUiState(
    loading = false,
    card = PreviewFixtures.pixelCard,
    appNames = PreviewFixtures.sampleNames,
    catalogVersion = PreviewFixtures.catalog.version,
    variants = persistentListOf(),
    variantKind = VariantKind.ONE_OF,
  )

@Composable
private fun Hero(base: CardProduct, card: CardProduct, state: CardDetailUiState, onEvent: (WalletEvent) -> Unit) {
  val s = MaterialTheme.colorScheme
  // Tinted with the card's own colour, like a sleeve the card sits in.
  val tint = remember(card.artColor, card.issuer) { Color(ArtColors.forCard(card.artColor, card.issuer).toInt()) }
  val wash = remember(s.surfaceContainerLow, tint) { lerp(s.surfaceContainerLow, tint, 0.14f) }
  val (headline, _) = cardRateParts(card, state.yearSpend)
  Surface(shape = MaterialTheme.shapes.extraLarge, color = wash, modifier = Modifier.fillMaxWidth()) {
    Column(
      Modifier.padding(20.dp).animateContentSize(AppMotion.effects()),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      CardArt(
        card.name,
        card.issuer,
        card.network,
        card.artColor,
        size = CardArtSize.L,
        modifier = Modifier.widthIn(max = 240.dp).sharedCardArt(card.id),
        sheen = state.owned != null,
        last4 = state.owned?.last4,
        cardId = card.id,
      )
      if (headline != null) {
        RatePill(headline, Modifier.sharedCardBadge(card.id))
      }
      Text(
        listOf(
            card.feeWithGst?.let { stringResource(Res.string.detail_fee, formatRupees(it, paise = false)) }
              ?: stringResource(Res.string.detail_fee_free),
            card.pointProgramme?.let { stringResource(Res.string.detail_points, it) }
              ?: stringResource(Res.string.detail_points_cashback),
          )
          .joinToString(" · "),
        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
        color = s.onSurfaceVariant,
      )
      val catalogValue = base.pointValueRupees
      val owned = state.owned
      if (catalogValue != null && owned != null) {
        PointValueField(catalogValue, owned.pointValueOverride) { onEvent(WalletEvent.PointValue(owned.cardId, it)) }
      }
    }
  }
}

@Composable
private fun Title(text: String) =
  Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp))

@Composable
private fun Body(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 4.dp))

@Composable
private fun ExcludedPill(text: String) =
  Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
    Text(
      text,
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
    )
  }
