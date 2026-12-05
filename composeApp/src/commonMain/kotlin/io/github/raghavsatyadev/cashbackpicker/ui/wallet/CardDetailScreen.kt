package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import io.github.raghavsatyadev.cashbackpicker.ui.components.BackArrow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.detail_disclaimer
import io.github.raghavsatyadev.cashbackpicker.resources.detail_excluded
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
import io.github.raghavsatyadev.cashbackpicker.rules.MilestoneKind
import io.github.raghavsatyadev.cashbackpicker.rules.PointValues
import io.github.raghavsatyadev.cashbackpicker.ui.components.ArtColors
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.stringResource

@Composable
fun CardDetailScreen(viewModel: CardDetailViewModel, onBack: () -> Unit) {
  val bridge = LocalPlatformBridge.current
  val state by viewModel.state.collectAsStateWithLifecycle()
  CardDetailContent(
    state = state,
    onBack = onBack,
    onSource = bridge::openUrl,
    onReport = { bridge.openUrl(viewModel.reportUrl(it)) },
    onPointValue = viewModel::setPointValue,
  )
}

/** Everything the catalogue knows about one card, with where each rate came from. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardDetailContent(
  state: CardDetailUiState,
  onBack: () -> Unit,
  onSource: (String) -> Unit,
  onReport: (Int) -> Unit,
  onPointValue: (Double?) -> Unit,
) {
  val base = state.card
  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(base?.name ?: stringResource(Res.string.detail_open)) },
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
    // Rates on screen use the user's point value when one is set.
    val card = remember(base, state.owned) { state.owned?.let { PointValues.apply(base, it) } ?: base }
    LazyColumn(
      contentPadding =
        PaddingValues(16.dp, padding.calculateTopPadding(), 16.dp, padding.calculateBottomPadding() + 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item(key = "hero") { Hero(base, state, onPointValue) }
      state.feeValue?.let { fv -> item(key = "fee-value") { FeeValuePanel(fv, Modifier.animateItem()) } }
      if (card.upiRules.isEmpty()) {
        item(key = "no-rules") { Body(stringResource(Res.string.detail_no_rules)) }
      }
      itemsIndexed(card.upiRules, key = { i, _ -> "rule-$i" }) { i, rule ->
        Box(Modifier.animateItem()) { RuleSection(i, rule, card, state.appNames, onSource, onReport) }
      }
      val excludedAll = (card.excluded + card.excludedWhenMccUnknown).distinct()
      if (excludedAll.isNotEmpty()) {
        item(key = "excluded") {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Title(stringResource(Res.string.detail_excluded))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              // Plain pills: these are facts, not actions, so TalkBack shouldn't announce a button.
              excludedAll.forEach { ExcludedPill(stringResource(it.label())) }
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

@Preview(showBackground = true)
@Composable
private fun CardDetailLightPreview() {
  PreviewHost(dark = false) {
    CardDetailContent(
      state = sampleCardDetailState(),
      onBack = {},
      onSource = {},
      onReport = {},
      onPointValue = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun CardDetailDarkPreview() {
  PreviewHost(dark = true) {
    CardDetailContent(
      state = sampleCardDetailState(),
      onBack = {},
      onSource = {},
      onReport = {},
      onPointValue = {},
    )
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
  )

@Composable
private fun Hero(card: CardProduct, state: CardDetailUiState, onPointValue: (Double?) -> Unit) {
  val s = MaterialTheme.colorScheme
  // Tinted with the card's own colour, like a sleeve the card sits in.
  val base = remember(card.artColor, card.issuer) { Color(ArtColors.forCard(card.artColor, card.issuer).toInt()) }
  val tint = lerp(s.surfaceContainerLow, base, 0.14f)
  Surface(shape = MaterialTheme.shapes.extraLarge, color = tint, modifier = Modifier.fillMaxWidth()) {
    Column(
      Modifier.padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      CardArt(
        card.name,
        card.issuer,
        card.network,
        card.artColor,
        size = CardArtSize.L,
        modifier = Modifier.widthIn(max = 240.dp),
        sheen = state.owned != null,
        last4 = state.owned?.last4,
        cardId = card.id,
      )
      Text(card.issuer, style = MaterialTheme.typography.titleMedium)
      Text(
        listOf(
            card.feeWithGst?.let { stringResource(Res.string.detail_fee, formatRupees(it, paise = false)) }
              ?: stringResource(Res.string.detail_fee_free),
            card.pointProgramme?.let { stringResource(Res.string.detail_points, it) }
              ?: stringResource(Res.string.detail_points_cashback),
          )
          .joinToString(" · "),
        style = MaterialTheme.typography.bodyMedium,
        color = s.onSurfaceVariant,
      )
      val catalogValue = card.pointValueRupees
      if (catalogValue != null && state.owned != null) {
        PointValueField(catalogValue, state.owned.pointValueOverride, onPointValue)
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
