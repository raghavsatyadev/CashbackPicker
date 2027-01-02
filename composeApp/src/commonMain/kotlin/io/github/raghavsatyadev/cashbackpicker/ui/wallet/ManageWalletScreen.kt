package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSync
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStatus
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncTrigger
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.filter_search_wallet
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_add_more
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_apps
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_catalog
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_manage_title
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_your_cards
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_your_cards_empty
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_your_credit_cards
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_your_debit_cards
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.ui.components.BackArrow
import io.github.raghavsatyadev.cashbackpicker.ui.components.CatalogSyncCard
import io.github.raghavsatyadev.appkit.energy.EnergyScaffold
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.energyTopBarColors
import io.github.raghavsatyadev.appkit.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.filter.NoMatch
import io.github.raghavsatyadev.cashbackpicker.ui.filter.SearchField
import io.github.raghavsatyadev.cashbackpicker.ui.filter.WalletQuery
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.LocalTabBarInset
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Stateful shell: wires the view model and the installed UPI apps into [ManageWalletContent]. */
@Composable
fun ManageWalletScreen(
  viewModel: WalletViewModel,
  onBack: () -> Unit,
  onCard: (String) -> Unit = {},
) {
  val bridge = LocalPlatformBridge.current
  val catalogSync = koinInject<CatalogSync>()
  val syncTrigger = koinInject<CatalogSyncTrigger>()
  val syncStatus by catalogSync.status.collectAsStateWithLifecycle()
  val state by viewModel.state.collectAsStateWithLifecycle()
  LaunchedEffect(Unit) { viewModel.onEvent(WalletEvent.InstalledApps(bridge.installedUpiApps())) }
  ManageWalletContent(
    state,
    viewModel::onEvent,
    onBack,
    onSource = bridge::openUrl,
    onCard = onCard,
    syncStatus = syncStatus,
    onRetrySync = syncTrigger::triggerSyncNow,
  )
}

/**
 * Everything that changes what is in the wallet: owned cards (custom ones editable), the catalogue
 * with search and filters to add more, a custom card, and UPI apps. The Wallet tab itself shows
 * only the cards.
 */
@Composable
fun ManageWalletContent(
  state: WalletUiState,
  onEvent: (WalletEvent) -> Unit,
  onBack: () -> Unit,
  onSource: (String) -> Unit,
  onCard: (String) -> Unit = {},
  syncStatus: CatalogSyncStatus = CatalogSyncStatus(),
  onRetrySync: () -> Unit = {},
) {
  EnergyScaffold(
    topBar = {
      TopAppBar(
        colors = energyTopBarColors(),
        title = { Text(stringResource(Res.string.wallet_manage_title)) },
        navigationIcon = { BackArrow(onBack) },
      )
    }
  ) { padding ->
    val catalog = state.catalog
    val remoteCatalogSynced = catalog != null && catalog.version > 0
    val q = state.query
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var filterSheetTab by rememberSaveable { mutableStateOf<FilterTab?>(null) }
    editing?.let { id ->
      CustomCardSheet(
        initial = state.wallet.customCards.firstOrNull { it.id == id },
        banks = CustomCardDraft.banks,
        onEvent = onEvent,
        onDismiss = { editing = null },
      )
    }
    val onQuery = remember(onEvent) { { next: WalletQuery -> onEvent(WalletEvent.Query(next)) } }
    filterSheetTab?.let { openTab ->
      WalletFilterSheet(
        initialTab = openTab,
        query = q,
        facets = state.facets,
        onQuery = onQuery,
        onDismiss = { filterSheetTab = null },
      )
    }
    val onEdit = remember { { id: String -> editing = id } }
    val ownedById = remember(state.wallet.cards) { state.wallet.cards.associateBy { it.cardId } }
    val appsById = remember(state.wallet.apps) { state.wallet.apps.associateBy { it.appId } }
    val itemFade = AppMotion.effects<Float>()
    val itemPlace = AppMotion.spatial<IntOffset>()
    val ownedCredit = remember(state.ownedCards) { state.ownedCards.filter { it.kind == CardKind.CREDIT } }
    val ownedDebit = remember(state.ownedCards) { state.ownedCards.filter { it.kind == CardKind.DEBIT } }
    LazyColumn(
      contentPadding =
        PaddingValues(
          start = 16.dp,
          end = 16.dp,
          top = padding.calculateTopPadding(),
          bottom = padding.calculateBottomPadding() + 24.dp + LocalTabBarInset.current,
        ),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (state.ownedCards.isEmpty()) {
        item(key = "your-cards-title") { SectionTitle(stringResource(Res.string.wallet_your_cards)) }
        item(key = "your-cards-empty") { WalletCardsEmptyNote() }
      } else {
        val sections =
          listOf(
            Triple("credit", Res.string.wallet_your_credit_cards, ownedCredit),
            Triple("debit", Res.string.wallet_your_debit_cards, ownedDebit),
          )
        for ((keyPrefix, titleRes, groupCards) in sections) {
          if (groupCards.isEmpty()) continue
          item(key = "your-$keyPrefix-title") {
            SectionTitle(stringResource(titleRes, groupCards.size))
          }
          items(groupCards, key = { "owned-${it.id}" }) { card ->
            val owned = ownedById[card.id] ?: return@items
            val onOpenCard = remember(onCard, card.id) { { onCard(card.id) } }
            val onEditOwned =
              remember(card.custom, card.id) { if (card.custom) ({ editing = card.id }) else null }
            Box(
              Modifier.animateItem(
                fadeInSpec = itemFade,
                placementSpec = itemPlace,
                fadeOutSpec = itemFade,
              )
            ) {
              OwnedCardRow(
                title = card.name,
                card = card,
                owned = owned,
                spent = state.yearSpend[card.id] ?: 0.0,
                onOpen = onOpenCard,
                onEdit = onEditOwned,
              )
            }
          }
        }
      }
      if (remoteCatalogSynced && catalog != null) {
        item(key = "add-more") {
          SectionTitle(stringResource(Res.string.wallet_add_more, state.cards.size))
        }
        item(key = "search") {
          SearchField(
            q.text,
            { onQuery(q.copy(text = it)) },
            stringResource(Res.string.filter_search_wallet),
          )
        }
        item(key = "filter-bar") {
          WalletFilterTriggerBar(
            query = q,
            facets = state.facets,
            onQuery = onQuery,
            onOpenSheet = { filterSheetTab = it },
          )
        }
        if (state.cards.isEmpty() && q != WalletQuery()) {
          item(key = "no-match") { NoMatch(onReset = { onQuery(WalletQuery()) }) }
        }
        items(state.cards, key = { "card-${it.group ?: it.id}" }) { card ->
          val group = remember(catalog, card.group) { catalog.group(card.group) }
          val variants = remember(catalog, card.id, card.group) { catalog.variantsOf(card) }
          Box(
            Modifier.animateItem(
              fadeInSpec = itemFade,
              placementSpec = itemPlace,
              fadeOutSpec = itemFade,
            )
          ) {
            GroupedCardRow(
              shown = card,
              group = group,
              variants = variants,
              owned = null,
              yearSpend = 0.0,
              onEvent = onEvent,
              onSource = onSource,
              onDetails = onCard,
              onEdit = onEdit,
            )
          }
        }
      } else {
        item(key = "catalog-sync") {
          CatalogSyncCard(
            status = syncStatus,
            onRetry = onRetrySync,
            modifier = Modifier.animateItem(fadeInSpec = itemFade, placementSpec = itemPlace, fadeOutSpec = itemFade),
          )
        }
      }
      item(key = "add-card") {
        AddCardTile(
          onAdd = { editing = CustomCardDraft.NEW },
          modifier =
            Modifier.animateItem(
              fadeInSpec = itemFade,
              placementSpec = itemPlace,
              fadeOutSpec = itemFade,
            ),
        )
      }
      if (state.apps.isNotEmpty()) {
        item(key = "apps-title") { SectionTitle(stringResource(Res.string.wallet_apps)) }
      }
      items(state.apps, key = { "app-${it.id}" }) { app ->
        val owned = appsById[app.id]
        Box(
          Modifier.animateItem(
            fadeInSpec = itemFade,
            placementSpec = itemPlace,
            fadeOutSpec = itemFade,
          )
        ) {
          AppRow(
            app = app,
            owned = owned != null,
            installed = app.id in state.installedIds,
            bankRate = owned?.bankRatePercent,
            peopleToo = owned?.peopleToo ?: false,
            onEvent = onEvent,
            onSource = onSource,
          )
        }
      }
      if (remoteCatalogSynced && catalog != null && catalog.updatedOn.isNotEmpty()) {
        item(key = "catalog") {
          Text(
            stringResource(Res.string.wallet_catalog, catalog.updatedOn),
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp),
          )
        }
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun ManageWalletLightPreview() {
  PreviewHost(dark = false) {
    ManageWalletContent(state = sampleWalletState(), onEvent = {}, onBack = {}, onSource = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun ManageWalletDarkPreview() {
  PreviewHost(dark = true) {
    ManageWalletContent(state = sampleWalletState(), onEvent = {}, onBack = {}, onSource = {})
  }
}

@Composable
private fun SectionTitle(text: String) {
  Text(
    text,
    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
    fontWeight = FontWeight.SemiBold,
    modifier = Modifier.padding(top = 12.dp, start = 4.dp),
  )
}

/** No cards owned yet: points at the catalogue right below. */
@Composable
private fun WalletCardsEmptyNote() {
  val s = MaterialTheme.colorScheme
  GlassPanel(
    shape = MaterialTheme.shapes.extraLarge,
    color = s.surfaceContainerLow,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(16.dp)) {
      Text(
        stringResource(Res.string.wallet_your_cards_empty),
        style = MaterialTheme.typography.bodyMedium,
        color = s.onSurfaceVariant,
      )
    }
  }
}
