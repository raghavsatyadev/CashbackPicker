package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import io.github.raghavsatyadev.cashbackpicker.ui.navigation.cardContainerKey
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedContainer
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.filter_installed
import io.github.raghavsatyadev.cashbackpicker.resources.filter_search_wallet
import io.github.raghavsatyadev.cashbackpicker.resources.filter_verified
import io.github.raghavsatyadev.cashbackpicker.resources.ic_chevron_right
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_add_more
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_apps
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_catalog
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_empty_body
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_empty_title
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_title
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_your_cards
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_your_cards_empty
import io.github.raghavsatyadev.cashbackpicker.ui.components.BackArrow
import io.github.raghavsatyadev.cashbackpicker.ui.components.EmptyState
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.filter.label
import io.github.raghavsatyadev.cashbackpicker.ui.components.text
import io.github.raghavsatyadev.cashbackpicker.ui.filter.ChipRow
import io.github.raghavsatyadev.cashbackpicker.ui.filter.NoMatch
import io.github.raghavsatyadev.cashbackpicker.ui.filter.SearchField
import io.github.raghavsatyadev.cashbackpicker.ui.filter.SortChip
import io.github.raghavsatyadev.cashbackpicker.ui.filter.ToggleChip
import io.github.raghavsatyadev.cashbackpicker.ui.filter.WalletQuery
import io.github.raghavsatyadev.cashbackpicker.ui.filter.WalletSort
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.LocalTabBarInset
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.core.module.dsl.viewModel

@Composable
fun WalletScreen(viewModel: WalletViewModel, onBack: () -> Unit, onCard: (String) -> Unit = {}) {
  val bridge = LocalPlatformBridge.current
  val state by viewModel.state.collectAsStateWithLifecycle()
  LaunchedEffect(Unit) { viewModel.onEvent(WalletEvent.InstalledApps(bridge.installedUpiApps())) }
  WalletContent(state, viewModel::onEvent, onBack, onSource = bridge::openUrl, onCard = onCard)
}

/** Your cards first (each opens its own page), then the catalogue to add more, then UPI apps. */
@Composable
fun WalletContent(
  state: WalletUiState,
  onEvent: (WalletEvent) -> Unit,
  onBack: () -> Unit,
  onSource: (String) -> Unit,
  onCard: (String) -> Unit = {},
  /** Null opens "Add more cards" when no card is owned yet; the screenshots pin it. */
  addMoreInitiallyOpen: Boolean? = null,
) {
  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(stringResource(Res.string.wallet_title)) },
        navigationIcon = { BackArrow(onBack) },
      )
    }
  ) { padding ->
    val catalog = state.catalog
    if (catalog == null) {
      Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { LoadingIndicator() }
      return@Scaffold
    }
    val q = state.query
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    editing?.let { id ->
      CustomCardSheet(
        initial = state.wallet.customCards.firstOrNull { it.id == id },
        banks = CustomCardDraft.banks,
        onEvent = onEvent,
        onDismiss = { editing = null },
      )
    }
    var addOpen by rememberSaveable { mutableStateOf(addMoreInitiallyOpen ?: state.wallet.cards.isEmpty()) }
    val onQuery = { next: WalletQuery -> onEvent(WalletEvent.Query(next)) }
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
      if (state.wallet.cards.isEmpty() && state.wallet.apps.isEmpty()) {
        item(key = "empty-wallet") {
          EmptyState(
            lottie = LottieFiles.EMPTY_WALLET,
            title = stringResource(Res.string.wallet_empty_title),
            body = stringResource(Res.string.wallet_empty_body),
          )
        }
      }
      item(key = "your-cards-title") { SectionTitle(Res.string.wallet_your_cards) }
      if (state.ownedCards.isEmpty()) {
        item(key = "your-cards-empty") { WalletHint(stringResource(Res.string.wallet_your_cards_empty)) }
      }
      items(state.ownedCards, key = { "owned-${it.id}" }) { card ->
        val owned = state.wallet.cards.first { it.cardId == card.id }
        Box(Modifier.animateItem().sharedContainer(cardContainerKey(card.id))) {
          OwnedCardRow(
            title = card.name,
            card = card,
            owned = owned,
            spent = state.yearSpend[card.id] ?: 0.0,
            onOpen = { onCard(card.id) },
            onEdit = if (card.custom) ({ editing = card.id }) else null,
          )
        }
      }
      item(key = "add-more") {
        AddMoreHeader(count = state.cards.size, open = addOpen, onToggle = { addOpen = !addOpen }, Modifier.animateItem())
      }
      if (addOpen) {
        item(key = "search") {
          SearchField(q.text, { onQuery(q.copy(text = it)) }, stringResource(Res.string.filter_search_wallet))
        }
        item(key = "chips") {
          ChipRow {
            SortChip(q.sort, WalletSort.entries, { it.label() }) { onQuery(q.copy(sort = it)) }
            ToggleChip(q.installedOnly, stringResource(Res.string.filter_installed)) {
              onQuery(q.copy(installedOnly = !q.installedOnly))
            }
            ToggleChip(q.verifiedOnly, stringResource(Res.string.filter_verified)) {
              onQuery(q.copy(verifiedOnly = !q.verifiedOnly))
            }
          }
        }
        if (state.cards.isEmpty() && q != WalletQuery()) {
          item(key = "no-match") { NoMatch(onReset = { onQuery(WalletQuery()) }) }
        }
        items(state.cards, key = { "card-${it.group ?: it.id}" }) { card ->
          Box(Modifier.animateItem()) {
            GroupedCardRow(
              shown = card,
              catalog = catalog,
              wallet = state.wallet,
              spent = { state.yearSpend[it] ?: 0.0 },
              onEvent = onEvent,
              onSource = onSource,
              onDetails = onCard,
              onEdit = { editing = it },
            )
          }
        }
        item(key = "add-card") { AddCardTile(onAdd = { editing = CustomCardDraft.NEW }, Modifier.animateItem()) }
      }
      if (state.apps.isNotEmpty()) {
        item(key = "apps-title") { SectionTitle(Res.string.wallet_apps) }
      }
      items(state.apps, key = { "app-${it.id}" }) { app ->
        val owned = state.wallet.apps.firstOrNull { it.appId == app.id }
        Box(Modifier.animateItem()) {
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
      item(key = "catalog") {
        Text(
          stringResource(Res.string.wallet_catalog, catalog.updatedOn),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(top = 8.dp, start = 4.dp),
        )
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun WalletLightPreview() {
  PreviewHost(dark = false) {
    WalletContent(state = sampleWalletState(), onEvent = {}, onBack = {}, onSource = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun WalletDarkPreview() {
  PreviewHost(dark = true) {
    WalletContent(state = sampleWalletState(), onEvent = {}, onBack = {}, onSource = {})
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
    yearSpend =
      persistentMapOf(
        PreviewFixtures.kiwiCard.id to 81_500.0,
        PreviewFixtures.tataNeuCard.id to 142_000.0,
      ),
  )

@Composable
private fun SectionTitle(text: StringResource) {
  Text(
    stringResource(text),
    style = MaterialTheme.typography.titleMedium,
    fontWeight = FontWeight.SemiBold,
    modifier = Modifier.padding(top = 12.dp, start = 4.dp),
  )
}

@Composable
private fun WalletHint(text: String) {
  Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
}

/** "Add more cards (n)": collapses the catalogue so the owned cards lead. */
@Composable
private fun AddMoreHeader(count: Int, open: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
  val s = MaterialTheme.colorScheme
  Surface(onClick = onToggle, shape = MaterialTheme.shapes.large, color = s.surfaceContainerHigh, modifier = modifier.fillMaxWidth()) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
      Text(
        stringResource(Res.string.wallet_add_more, count),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.weight(1f),
      )
      Icon(
        painterResource(Res.drawable.ic_chevron_right),
        null,
        Modifier.rotate(if (open) 90f else 0f),
      )
    }
  }
}
