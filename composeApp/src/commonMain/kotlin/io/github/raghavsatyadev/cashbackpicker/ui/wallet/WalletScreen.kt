package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.appkit.theme.ui.controlBorder
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSync
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStatus
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncTrigger
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_add
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_add_cards
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_empty_body
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_empty_title
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_manage_action
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_tab_credit_count
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_tab_debit_count
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_title
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.ui.components.BackArrow
import io.github.raghavsatyadev.cashbackpicker.ui.components.CatalogSyncEmptyContent
import io.github.raghavsatyadev.cashbackpicker.ui.components.EmptyState
import io.github.raghavsatyadev.cashbackpicker.ui.components.EnergyFlowLoader
import io.github.raghavsatyadev.cashbackpicker.ui.components.EnergyFlowVariant
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyScaffold
import io.github.raghavsatyadev.cashbackpicker.ui.energy.energyTopBarColors
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.filter.WalletFacets
import io.github.raghavsatyadev.cashbackpicker.ui.filter.WalletQuery
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.LocalTabBarInset
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
fun WalletScreen(
  viewModel: WalletViewModel,
  onBack: () -> Unit,
  onManage: () -> Unit,
  onCard: (String) -> Unit = {},
) {
  val catalogSync = koinInject<CatalogSync>()
  val syncTrigger = koinInject<CatalogSyncTrigger>()
  val syncStatus by catalogSync.status.collectAsStateWithLifecycle()
  val state by viewModel.state.collectAsStateWithLifecycle()
  WalletContent(
    state,
    onBack = onBack,
    onManage = onManage,
    onCard = onCard,
    onEvent = viewModel::onEvent,
    syncStatus = syncStatus,
    onRetrySync = syncTrigger::triggerSyncNow,
  )
}

/**
 * The Wallet tab: only the cards the user holds, standing on a shelf with the centred card's limit,
 * rewards and recent payments below it. Adding, removing and the UPI apps live on Manage Wallet
 * ([onManage]), opened from the top bar or the empty state. A custom card's "Edit card" action opens
 * [CustomCardSheet] right here.
 */
@Composable
fun WalletContent(
  state: WalletUiState,
  onBack: () -> Unit,
  onManage: () -> Unit,
  onCard: (String) -> Unit = {},
  onEvent: (WalletEvent) -> Unit = {},
  syncStatus: CatalogSyncStatus = CatalogSyncStatus(),
  onRetrySync: () -> Unit = {},
) {
  val creditCards = remember(state.ownedCards, state.wallet.cards) { state.deckCards(CardKind.CREDIT) }
  val debitCards = remember(state.ownedCards, state.wallet.cards) { state.deckCards(CardKind.DEBIT) }
  val availableKinds =
    remember(creditCards.size, debitCards.size) {
      buildList {
        if (creditCards.isNotEmpty()) add(CardKind.CREDIT to creditCards.size)
        if (debitCards.isNotEmpty()) add(CardKind.DEBIT to debitCards.size)
      }
    }
  var selectedKindName by rememberSaveable { mutableStateOf(CardKind.CREDIT.name) }
  val activeKind =
    availableKinds.firstOrNull { it.first.name == selectedKindName }?.first
      ?: availableKinds.firstOrNull()?.first
      ?: CardKind.CREDIT

  val tabInset = LocalTabBarInset.current
  var editingCustomId by rememberSaveable { mutableStateOf<String?>(null) }
  editingCustomId?.let { id ->
    CustomCardSheet(
      initial = state.wallet.customCards.firstOrNull { it.id == id },
      banks = CustomCardDraft.banks,
      onEvent = onEvent,
      onDismiss = { editingCustomId = null },
    )
  }
  EnergyScaffold(
    topBar = {
      TopAppBar(
        colors = energyTopBarColors(),
        title = { Text(stringResource(Res.string.wallet_title)) },
        navigationIcon = { BackArrow(onBack) },
        actions = {
          if (state.catalog != null) {
            val label = stringResource(Res.string.wallet_manage_action)
            IconTooltip(label) {
              IconButton(onClick = onManage, modifier = Modifier.testTag(WALLET_MANAGE_TAG)) {
                Icon(painterResource(Res.drawable.ic_add), label)
              }
            }
          }
        },
      )
    }
  ) { padding ->
    Crossfade(
      targetState = state.loaded,
      animationSpec = AppMotion.effects(),
      label = "wallet-load",
    ) { loaded ->
      when {
        !loaded -> EnergyFlowLoader(Modifier.padding(padding), EnergyFlowVariant.WALLET)
        state.catalog == null ->
          CatalogSyncEmptyContent(
            status = syncStatus,
            onRetry = onRetrySync,
            modifier = Modifier.padding(padding),
          )
        availableKinds.isEmpty() ->
          Column(
            Modifier.fillMaxSize()
              .verticalScroll(rememberScrollState())
              .padding(padding)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp + tabInset)
        ) {
          EmptyState(
            lottie = LottieFiles.EMPTY_WALLET,
            title = stringResource(Res.string.wallet_empty_title),
            body = stringResource(Res.string.wallet_empty_body),
            action = stringResource(Res.string.wallet_add_cards),
            onAction = onManage,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      else ->
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
          WalletKindSwitcher(
            availableKinds = availableKinds,
            selected = activeKind,
            onSelect = { selectedKindName = it.name },
          )
          Box(Modifier.weight(1f).fillMaxWidth()) {
            val activeDeck = if (activeKind == CardKind.DEBIT) debitCards else creditCards
            key("deck-${activeKind.name}") {
              WalletCardShelf(
                state = state,
                cards = activeDeck,
                onCard = onCard,
                onManage = onManage,
                onEditCard = { editingCustomId = it },
                bottomInset = padding.calculateBottomPadding() + tabInset,
                modifier = Modifier.fillMaxSize(),
              )
            }
          }
        }
      }
    }
  }
}

/**
 * Connected Material 3 Expressive segmented selector separating owned Credit cards and Debit cards
 * on the Wallet tab whenever the user holds both.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun WalletKindSwitcher(
  availableKinds: List<Pair<CardKind, Int>>,
  selected: CardKind,
  onSelect: (CardKind) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (availableKinds.size <= 1) return
  val haptics = rememberAppHaptics()
  Row(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
  ) {
    availableKinds.forEachIndexed { index, (kind, count) ->
      val label =
        when (kind) {
          CardKind.DEBIT -> stringResource(Res.string.wallet_tab_debit_count, count)
          else -> stringResource(Res.string.wallet_tab_credit_count, count)
        }
      ToggleButton(
        checked = kind == selected,
        border = if (kind == selected) null else controlBorder(),
        onCheckedChange = {
          if (kind != selected) {
            haptics.tick()
            onSelect(kind)
          }
        },
        shapes =
          when (index) {
            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
            availableKinds.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
          },
        modifier = Modifier.weight(1f).heightIn(min = 42.dp).semantics { role = Role.Tab },
      ) {
        Text(
          label,
          style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun WalletLightPreview() {
  PreviewHost(dark = false) {
    WalletContent(state = sampleWalletState(), onBack = {}, onManage = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun WalletDarkPreview() {
  PreviewHost(dark = true) {
    WalletContent(state = sampleWalletState(), onBack = {}, onManage = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun WalletEmptyPreview() {
  PreviewHost(dark = false) {
    WalletContent(
      state = sampleWalletState().copy(ownedCards = persistentListOf()),
      onBack = {},
      onManage = {},
    )
  }
}

fun sampleWalletState() =
  WalletUiState(
    catalog = PreviewFixtures.catalog,
    wallet = PreviewFixtures.wallet,
    installedIds = PreviewFixtures.installedIds,
    ownedCards = persistentListOf(PreviewFixtures.kiwiCard, PreviewFixtures.tataNeuCard),
    cards = persistentListOf(PreviewFixtures.pixelCard),
    apps = PreviewFixtures.apps,
    facets =
      WalletFacets.compute(
        PreviewFixtures.catalog,
        PreviewFixtures.wallet,
        PreviewFixtures.installedIds,
        WalletQuery(),
      ),
    yearSpend =
      persistentMapOf(
        PreviewFixtures.kiwiCard.id to 81_500.0,
        PreviewFixtures.tataNeuCard.id to 142_000.0,
      ),
    cardInsights = PreviewFixtures.sampleCardInsights.associateBy { it.cardId }.toImmutableMap(),
    earnedThisMonthByCard =
      persistentMapOf(PreviewFixtures.kiwiCard.id to 245.0, PreviewFixtures.tataNeuCard.id to 367.5),
    recentByCard =
      PreviewFixtures.samplePayments
        .filter { it.cardId != null }
        .groupBy { it.cardId.orEmpty() }
        .mapValues { (_, list) -> list.take(4).toImmutableList() }
        .toImmutableMap(),
    appNames = PreviewFixtures.sampleNames.toImmutableMap(),
  )
