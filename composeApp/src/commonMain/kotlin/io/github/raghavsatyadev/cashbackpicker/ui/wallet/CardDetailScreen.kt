package io.github.raghavsatyadev.cashbackpicker.ui.wallet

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.cashbackpicker.a2ui.A2uiCardDetailContent
import io.github.raghavsatyadev.cashbackpicker.a2ui.A2uiCardDetailTemplate
import io.github.raghavsatyadev.cashbackpicker.a2ui.A2uiValidator
import io.github.raghavsatyadev.cashbackpicker.a2ui.LocalA2uiBundle
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.data.allIds
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.detail_add_to_wallet
import io.github.raghavsatyadev.cashbackpicker.resources.detail_bank_account_no_rules
import io.github.raghavsatyadev.cashbackpicker.resources.detail_disclaimer
import io.github.raghavsatyadev.cashbackpicker.resources.detail_excluded
import io.github.raghavsatyadev.cashbackpicker.resources.detail_excluded_mcc
import io.github.raghavsatyadev.cashbackpicker.resources.detail_milestone_bonus
import io.github.raghavsatyadev.cashbackpicker.resources.detail_milestone_fee
import io.github.raghavsatyadev.cashbackpicker.resources.detail_milestones
import io.github.raghavsatyadev.cashbackpicker.resources.detail_no_rules
import io.github.raghavsatyadev.cashbackpicker.resources.detail_open
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.Fees
import io.github.raghavsatyadev.cashbackpicker.rules.MilestoneKind
import io.github.raghavsatyadev.cashbackpicker.rules.PointValues
import io.github.raghavsatyadev.cashbackpicker.rules.VariantKind
import io.github.raghavsatyadev.cashbackpicker.smart.FeeValue
import io.github.raghavsatyadev.cashbackpicker.ui.components.BackArrow
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyBlob
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyButton
import io.github.raghavsatyadev.cashbackpicker.ui.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyHue
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyScaffold
import io.github.raghavsatyadev.cashbackpicker.ui.energy.energyTopBarColors
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.history.HistoryViewModel
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.cardContainerKey
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.entryContentFade
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedContainer
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewWalletFixtures
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun CardDetailScreen(
  viewModel: CardDetailViewModel,
  onBack: () -> Unit,
  fallbackCardId: String? = null,
) {
  val bridge = LocalPlatformBridge.current
  val state by viewModel.state.collectAsStateWithLifecycle()
  val importViewModel: HistoryViewModel = koinViewModel()
  val vaultViewModel: CardVaultViewModel = koinViewModel(key = "vault-$fallbackCardId")
  val snackbar = remember { SnackbarHostState() }
  var showImport by rememberSaveable { mutableStateOf(false) }
  var showPasswordDialog by rememberSaveable { mutableStateOf(false) }
  val activeCardId = state.owned?.cardId ?: state.card?.id ?: fallbackCardId
  CardDetailContent(
    state = state,
    onBack = onBack,
    onSource = bridge::openUrl,
    onReport = { bridge.openUrl(viewModel.reportUrl(it)) },
    onEvent = viewModel::onEvent,
    fallbackCardId = fallbackCardId,
    snackbar = snackbar,
    onImportStatements = activeCardId?.let { { showImport = true } },
    onManagePdfPassword = state.statementPassword?.let { { showPasswordDialog = true } },
    vault =
      state.owned?.takeIf { state.card?.kind != CardKind.BANK_ACCOUNT }?.let { owned -> { mod -> CardVaultHost(owned.allIds, vaultViewModel, mod) } },
  )
  if (activeCardId != null) {
    CardStatementOverlayHost(
      cardId = activeCardId,
      password = state.statementPassword,
      showImport = showImport,
      showPasswordDialog = showPasswordDialog,
      importViewModel = importViewModel,
      snackbar = snackbar,
      onSavePassword = viewModel::saveStatementPassword,
      onClearPassword = viewModel::clearStatementPassword,
      onDismissImport = { showImport = false },
      onDismissPassword = { showPasswordDialog = false },
    )
  }
}

/**
 * Everything the catalogue knows about one card, the user's settings for it, and where each rate
 * came from.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardDetailContent(
  state: CardDetailUiState,
  onBack: () -> Unit,
  onSource: (String) -> Unit,
  onReport: (Int) -> Unit,
  onEvent: (WalletEvent) -> Unit,
  fallbackCardId: String? = null,
  a2uiDetail: A2uiCardDetailTemplate? = null,
  snackbar: SnackbarHostState = remember { SnackbarHostState() },
  onImportStatements: (() -> Unit)? = null,
  onManagePdfPassword: (() -> Unit)? = null,
  vault: (@Composable (Modifier) -> Unit)? = null,
) {
  val base = state.card
  val sharedId = base?.id ?: fallbackCardId
  val itemFade = AppMotion.effects<Float>()
  val itemPlace = AppMotion.spatial<IntOffset>()
  val containerMod =
    if (sharedId != null)
      Modifier.fillMaxSize().sharedContainer(cardContainerKey(sharedId), fullScreen = true)
    else Modifier.fillMaxSize()
  // Everything but the hero art and badge fades fast on pop, so the shared elements fly alone.
  val contentFade = Modifier.entryContentFade()
  Box(containerMod) {
    EnergyScaffold(
      snackbarHost = { SnackbarHost(snackbar) },
      topBar = {
        TopAppBar(
          title = {
            // Fades rather than flying as a shared title, so it never overlaps the tile's title
            // for a frame during a predictive back.
            Text(
              state.owned?.nickname ?: base?.name ?: stringResource(Res.string.detail_open),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = contentFade,
            )
          },
          navigationIcon = { Box(contentFade) { BackArrow(onBack) } },
          colors = energyTopBarColors(),
        )
      },
    ) { padding ->
      if (base == null) {
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
          if (state.loading) EnergyBlob()
        }
        return@EnergyScaffold
      }
      // Rates and fees on screen use the user's point value and lifetime-free setting.
      val card =
        remember(base, state.owned) {
          Fees.apply(PointValues.apply(base, state.owned), state.owned)
        }
      val titles = ruleTitles(card, state.appNames, state.merchantNames)
      val owned = state.owned
      val a2uiBundle = LocalA2uiBundle.current
      val validatedDetail =
        remember(a2uiDetail, a2uiBundle, base.id) {
          val raw =
            a2uiDetail
              ?: a2uiBundle?.let { bundle ->
                bundle.cardDetails[base.id] ?: bundle.cardDetails[CatalogRepository.DEFAULT_TEMPLATE_KEY]
              }
          A2uiValidator.validateDetail(raw)
        }
      // Every item below the hero sits on the sheet (the stage floor) with the same gutter.
      val sheetItem = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)
      LazyColumn(
        contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 24.dp)
      ) {
        item(key = "hero") {
          CardDetailHeroArt(
            card,
            owned = owned != null,
            topInset = padding.calculateTopPadding(),
            last4 = owned?.displayLast4,
            network = owned?.let { card.displayNetwork(it) } ?: card.network,
          )
        }
        item(key = "sheet-header") {
          CardDetailSheetHeader(base, card, state, onEvent, contentFade = contentFade)
        }
        if (owned != null) {
          item(key = "earned") {
            GlassPanel(sheetItem.then(contentFade), hue = EnergyHue.Gold, glow = { if (state.earnedThisMonth > 0.0) 0.7f else 0f }) {
              CardEarned(state.earnedThisMonth, state.insight, Modifier.padding(18.dp))
            }
          }
          if (vault != null) item(key = "vault") { vault(sheetItem.then(contentFade)) }
          item(key = "owned") {
            Box(sheetItem.then(contentFade)) {
              OwnedCardSettings(
                card = base,
                owned = owned,
                spent = state.yearSpend,
                variants = state.variants,
                variantKind = state.variantKind,
                onEvent = onEvent,
                hasStatementPassword = state.hasStatementPassword,
                onImportStatements = onImportStatements,
                onManagePdfPassword = onManagePdfPassword,
              )
            }
          }
          state.feeValue?.let { fv ->
            item(key = "fee-value") {
              FeeValuePanel(
                fv,
                Modifier.animateItem(
                    fadeInSpec = itemFade,
                    placementSpec = itemPlace,
                    fadeOutSpec = itemFade,
                  )
                  .then(sheetItem)
                  .then(contentFade),
              )
            }
          }
        } else {
          item(key = "add") {
            EnergyButton(
              onClick = { onEvent(WalletEvent.ToggleCard(base.id)) },
              modifier = sheetItem.heightIn(min = 48.dp).then(contentFade),
            ) {
              Text(stringResource(Res.string.detail_add_to_wallet))
            }
          }
        }
        if (validatedDetail != null) {
          item(key = "a2ui-detail") {
            Box(sheetItem.then(contentFade)) { A2uiCardDetailContent(validatedDetail) }
          }
        } else {
          if (card.upiRules.isEmpty()) {
            item(key = "no-rules") {
              val emptyRes =
                if (card.kind == CardKind.BANK_ACCOUNT) Res.string.detail_bank_account_no_rules
                else Res.string.detail_no_rules
              Box(sheetItem.then(contentFade)) { Body(stringResource(emptyRes)) }
            }
          }
          itemsIndexed(card.upiRules, key = { i, _ -> "rule-$i" }) { i, rule ->
            Box(
              Modifier.animateItem(
                  fadeInSpec = itemFade,
                  placementSpec = itemPlace,
                  fadeOutSpec = itemFade,
                )
                .then(sheetItem)
                .then(contentFade)
            ) {
              RuleSection(i, rule, titles[i], card, owned, state.appNames, onSource, onReport)
            }
          }
          val excludedAll = (card.excluded + card.excludedWhenMccUnknown).distinct()
          if (excludedAll.isNotEmpty() || card.excludedMccs.isNotEmpty()) {
            item(key = "excluded") {
              Column(sheetItem.then(contentFade), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Title(stringResource(Res.string.detail_excluded))
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  // Plain pills: these are facts, not actions, so TalkBack shouldn't announce a
                  // button.
                  excludedAll.forEach { ExcludedPill(stringResource(it.label())) }
                  if (card.excludedMccs.isNotEmpty()) {
                    ExcludedPill(
                      stringResource(Res.string.detail_excluded_mcc, card.excludedMccs.size)
                    )
                  }
                }
              }
            }
          }
        }
        if (card.milestones.isNotEmpty()) {
          item(key = "milestones") {
            Column(sheetItem.then(contentFade), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Title(stringResource(Res.string.detail_milestones))
              card.milestones.forEach { m ->
                val spend = formatRupees(m.spend, paise = false)
                Body(
                  when (m.kind) {
                    MilestoneKind.FEE_WAIVER ->
                      stringResource(Res.string.detail_milestone_fee, spend)
                    MilestoneKind.BONUS ->
                      stringResource(
                        Res.string.detail_milestone_bonus,
                        spend,
                        formatRupees(m.valueRupees ?: 0.0, paise = false),
                      )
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
            modifier = sheetItem.padding(top = 8.dp, start = 4.dp, end = 4.dp).then(contentFade),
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
    CardDetailContent(
      state = sampleCardDetailState(),
      onBack = {},
      onSource = {},
      onReport = {},
      onEvent = {},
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
      onEvent = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun CardDetailLifetimeFreeLightPreview() {
  PreviewHost(dark = false) {
    CardDetailContent(
      state = sampleMultiRuleDetailState(),
      onBack = {},
      onSource = {},
      onReport = {},
      onEvent = {},
    )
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
    CardDetailContent(
      state = sampleUnownedDetailState(),
      onBack = {},
      onSource = {},
      onReport = {},
      onEvent = {},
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
    yearSpend = 142_000.0,
    earnedThisMonth = 612.5,
    insight = PreviewFixtures.sampleCardInsights.firstOrNull { it.capTotal != null },
  )

/** The multi-rule card, owned lifetime free (the default) or at the full fee with no limit yet. */
fun sampleMultiRuleDetailState(
  owned: OwnedCard = PreviewWalletFixtures.multiRuleOwnedLifetimeFree
) =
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

fun sampleUnownedDetailState(card: io.github.raghavsatyadev.cashbackpicker.rules.CardProduct = PreviewFixtures.pixelCard) =
  CardDetailUiState(
    loading = false,
    card = card,
    appNames = PreviewFixtures.sampleNames,
    catalogVersion = PreviewFixtures.catalog.version,
    variants = persistentListOf(),
    variantKind = VariantKind.ONE_OF,
  )

@Composable
private fun Title(text: String) =
  Text(
    text,
    style = MaterialTheme.typography.titleMedium,
    fontWeight = FontWeight.SemiBold,
    modifier = Modifier.padding(start = 4.dp),
  )

@Composable
private fun Body(text: String) =
  Text(
    text,
    style = MaterialTheme.typography.bodyMedium,
    modifier = Modifier.padding(horizontal = 4.dp),
  )

@Composable
private fun ExcludedPill(text: String) =
  Surface(
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
  ) {
    Text(
      text,
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
    )
  }
