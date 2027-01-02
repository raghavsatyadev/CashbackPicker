package io.github.raghavsatyadev.cashbackpicker.ui.lookup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSync
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStage
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStatus
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncTrigger
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.lookup.LookupCapNotice
import io.github.raghavsatyadev.cashbackpicker.lookup.LookupMode
import io.github.raghavsatyadev.cashbackpicker.lookup.MerchantLookupEngine
import io.github.raghavsatyadev.cashbackpicker.lookup.capNotice
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantClassifier
import io.github.raghavsatyadev.cashbackpicker.merchant.search
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_add_card
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_browse
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_heading
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_loading_body
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_loading_title
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_no_cards_body
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_no_cards_title
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_no_match
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_no_reward
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_none_body
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_none_title
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_title
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.CatalogTips
import io.github.raghavsatyadev.cashbackpicker.rules.Milestone
import io.github.raghavsatyadev.cashbackpicker.rules.MilestoneKind
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import io.github.raghavsatyadev.cashbackpicker.rules.PerkTip
import io.github.raghavsatyadev.cashbackpicker.rules.RewardRule
import io.github.raghavsatyadev.cashbackpicker.ui.components.BackArrow
import io.github.raghavsatyadev.cashbackpicker.ui.components.CatalogSyncEmptyContent
import io.github.raghavsatyadev.cashbackpicker.ui.components.EmptyState
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.components.SpendContextRow
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyScaffold
import io.github.raghavsatyadev.appkit.energy.energyTopBarColors
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.CapAdviceLine
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.CapUsedUpLine
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.staggerIn
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Ranks the wallet for a shop or brand typed by name, before there is any QR to scan. */
@Composable
fun LookupScreen(
  onBack: () -> Unit,
  onCard: (String) -> Unit,
  onWallet: () -> Unit,
  category: Category? = null,
  viewModel: LookupViewModel =
    koinViewModel { if (category == null) parametersOf() else parametersOf(category) },
) {
  val bridge = LocalPlatformBridge.current
  val syncTrigger = koinInject<CatalogSyncTrigger>()
  val syncStatus by koinInject<CatalogSync>().status.collectAsStateWithLifecycle()
  val state by viewModel.state.collectAsStateWithLifecycle()
  LaunchedEffect(Unit) { viewModel.onEvent(LookupEvent.InstalledApps(bridge.installedUpiApps())) }
  val focus = remember { FocusRequester() }
  var focused by rememberSaveable { mutableStateOf(false) }
  LookupContent(
    state,
    viewModel::onEvent,
    onBack,
    onCard,
    onWallet,
    focus,
    syncStatus,
    syncTrigger::triggerSyncNow,
  )
  // Once per visit: coming back from a card must not pop the keyboard again. A kind of spend that
  // was already chosen shows its cards straight away, so nothing needs typing.
  LaunchedEffect(Unit) {
    if (!focused && category == null) {
      focused = true
      focus.requestFocus()
    }
  }
}

@Composable
fun LookupContent(
  state: LookupUiState,
  onEvent: (LookupEvent) -> Unit,
  onBack: () -> Unit = {},
  onCard: (String) -> Unit = {},
  onWallet: () -> Unit = {},
  focus: FocusRequester = remember { FocusRequester() },
  syncStatus: CatalogSyncStatus = CatalogSyncStatus(),
  onRetrySync: () -> Unit = {},
) {
  EnergyScaffold(
    topBar = {
      TopAppBar(
        colors = energyTopBarColors(),
        title = { Text(stringResource(Res.string.lookup_title), fontWeight = FontWeight.SemiBold) },
        navigationIcon = { BackArrow(onBack) },
      )
    },
  ) { padding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().imePadding(),
      contentPadding =
        PaddingValues(
          start = 20.dp,
          end = 20.dp,
          top = padding.calculateTopPadding(),
          bottom = padding.calculateBottomPadding() + 24.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item(key = "search") {
        // A tapped category leaves the field blank, so clearing must still be offered.
        val clearable = state.query.isNotEmpty() || state.merchant != null
        LookupSearchField(state.query, clearable, { onEvent(LookupEvent.Query(it)) }, focus)
      }
      val showSuggestions =
        state.suggestions.isNotEmpty() &&
          !(state.suggestions.size == 1 && state.suggestions.first() == state.merchant)
      if (showSuggestions) {
        item(key = "suggestions") {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            state.suggestions.forEach { suggestion ->
              EnergyChip(
                onClick = { onEvent(LookupEvent.Pick(suggestion)) },
                selected = suggestion == state.merchant,
              ) {
                Text(suggestion.label)
              }
            }
          }
        }
      }
      val merchant = state.merchant
      if (merchant == null) {
        item(key = "browse") {
          Text(
            stringResource(if (state.query.isBlank()) Res.string.lookup_browse else Res.string.lookup_no_match),
            style = MaterialTheme.typography.titleMedium,
          )
        }
        item(key = "categories") {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            BROWSE.forEach { category ->
              EnergyChip(
                onClick = { onEvent(LookupEvent.PickCategory(category)) },
                selected = false,
              ) {
                Text(stringResource(category.label()).replaceFirstChar { it.uppercase() })
              }
            }
          }
        }
        return@LazyColumn
      }
      if (state.availableContexts.size > 1) {
        item(key = "spend-context") {
          SpendContextRow(
            contexts = state.availableContexts,
            selectedId = state.selectedContextId,
            onSelect = { onEvent(LookupEvent.PickContext(it)) },
          )
        }
      }
      item(key = "amount") { LookupAmount(state.amountText) { onEvent(LookupEvent.Amount(it)) } }
      state.ranking.capNotice(state.amount)?.let { notice ->
        item(key = "cap-notice") {
          when (notice) {
            is LookupCapNotice.Over -> CapAdviceLine(notice.advice)
            is LookupCapNotice.UsedUp -> CapUsedUpLine(notice.cardName, notice.ratePercent)
          }
        }
      }
      item(key = "mode") { LookupModeToggle(state.mode) { onEvent(LookupEvent.Mode(it)) } }
      when {
        !state.ready ->
          item(key = "loading") {
            // A failed download gets the same reason and Retry button as Wallet.
            if (syncStatus.stage == CatalogSyncStage.FAILED) {
              CatalogSyncEmptyContent(syncStatus, onRetrySync)
            } else {
              EmptyState(
                LottieFiles.THINKING,
                stringResource(Res.string.lookup_loading_title),
                stringResource(Res.string.lookup_loading_body),
              )
            }
          }
        !state.hasCards ->
          item(key = "no-cards") {
            EmptyState(
              LottieFiles.EMPTY_WALLET,
              stringResource(Res.string.lookup_no_cards_title),
              stringResource(Res.string.lookup_no_cards_body),
              action = stringResource(Res.string.lookup_add_card),
              onAction = onWallet,
            )
          }
        state.ranking.results.isEmpty() ->
          item(key = "none") {
            EmptyState(
              LottieFiles.EMPTY_HISTORY,
              stringResource(Res.string.lookup_none_title),
              stringResource(Res.string.lookup_none_body),
            )
          }
        else -> {
          item(key = "heading") {
            val name = merchant.label.ifBlank { stringResource(merchant.category.label()) }
            Text(stringResource(Res.string.lookup_heading, name), style = MaterialTheme.typography.titleMedium)
          }
          itemsIndexed(state.ranking.results, key = { _, r -> r.card.id }) { i, result ->
            LookupResultCard(result, onClick = { onCard(result.card.id) }, Modifier.staggerIn(i))
          }
        }
      }
      if (state.ready && state.ranking.noReward.isNotEmpty()) {
        item(key = "no-reward") {
          Text(
            stringResource(Res.string.lookup_no_reward, state.ranking.noReward.joinToString()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

private val BROWSE =
  listOf(
    Category.DINING,
    Category.GROCERY,
    Category.SHOPPING,
    Category.TRAVEL,
    Category.FUEL,
    Category.ENTERTAINMENT,
    Category.UTILITIES,
    Category.TELECOM,
    Category.ELECTRONICS,
    Category.HEALTH,
    Category.JEWELLERY,
    Category.INSURANCE,
    Category.OTHER,
  )

@Preview(showBackground = true, heightDp = 1200)
@Composable
private fun LookupLightPreview() {
  PreviewHost(dark = false) { LookupContent(sampleLookupState(), onEvent = {}) }
}

@Preview(showBackground = true, heightDp = 1200)
@Composable
private fun LookupDarkPreview() {
  PreviewHost(dark = true) { LookupContent(sampleLookupState(), onEvent = {}) }
}

@Preview(showBackground = true)
@Composable
private fun LookupEmptyQueryPreview() {
  PreviewHost(dark = false) { LookupContent(LookupUiState(), onEvent = {}) }
}

@Preview(showBackground = true, heightDp = 1200)
@Composable
private fun LookupOverCapLightPreview() {
  PreviewHost(dark = false) { LookupContent(sampleLookupState(query = "5732", amount = 30_000), onEvent = {}) }
}

@Preview(showBackground = true, heightDp = 1200)
@Composable
private fun LookupOverCapDarkPreview() {
  PreviewHost(dark = true) { LookupContent(sampleLookupState(query = "5732", amount = 30_000), onEvent = {}) }
}

@Preview(showBackground = true, heightDp = 1200)
@Composable
private fun LookupCapUsedUpPreview() {
  PreviewHost(dark = false) { LookupContent(sampleLookupState(capUsed = 1_000.0), onEvent = {}) }
}

/** [query] online for a points card with a movie perk and a cashback card capped at ₹1,000. */
fun sampleLookupState(query: String = "BMS", amount: Int = 2_000, capUsed: Double = 0.0): LookupUiState {
  val nowMs = 1_796_303_400_000L
  val movieCard =
    CardProduct(
      id = "icici_sapphiro",
      name = "Sample Sapphire",
      issuer = "Sample Bank",
      upiRules = listOf(RewardRule(ratePercent = 0.5, modes = listOf(PayMode.CARD))),
      milestones = listOf(Milestone(400_000.0, MilestoneKind.BONUS, valueRupees = 1_000.0)),
      pointValueRupees = 0.25,
      pointProgramme = "Sample Points",
      network = "Mastercard",
      kind = CardKind.CREDIT,
      artColor = "#3A2F6B",
    )
  val cashCard =
    CardProduct(
      id = "sample_cashback",
      name = "Sample Cashback",
      issuer = "Sample Bank",
      upiRules = listOf(RewardRule(ratePercent = 5.0, modes = listOf(PayMode.CARD_ONLINE), monthlyCap = 1_000.0)),
      network = "Visa",
      artColor = "#5B3A29",
    )
  val merchant = MerchantClassifier.search(query).first()
  val moviePerk =
    PerkTip(
      cardId = movieCard.id,
      merchantIds = listOf("bookmyshow"),
      title = "Buy 1 get 1 movies",
      detail = "Free ticket up to ₹500, twice a month (once on dual cards). Check ICICI's terms.",
      verified = false,
    )
  val catalog =
    Catalog(
      version = 1,
      updatedOn = "2026-12-14",
      cards = listOf(movieCard, cashCard),
      apps = emptyList(),
      tips = CatalogTips(perks = listOf(moviePerk)),
    )
  return LookupUiState(
    query = query,
    amountText = amount.toString(),
    suggestions = persistentListOf(merchant),
    merchant = merchant,
    mode = LookupMode.ONLINE,
    ranking =
      MerchantLookupEngine.rank(
        query = query,
        resolvedMerchant = merchant,
        category = merchant.category,
        amount = amount.toDouble(),
        mode = LookupMode.ONLINE,
        wallet = Wallet(cards = listOf(OwnedCard(movieCard.id), OwnedCard(cashCard.id))),
        catalog = catalog,
        payments =
          if (capUsed <= 0.0) emptyList()
          else
            listOf(
              LoggedPayment(
                id = "sample",
                atEpochMs = nowMs,
                month = IndiaTime.monthKey(nowMs),
                amount = capUsed * 20,
                earned = capUsed,
                cardId = cashCard.id,
                mode = PayMode.CARD_ONLINE,
                capKey = "${cashCard.id}#0",
              )
            ),
        installed = emptyMap(),
        nowMs = nowMs,
      ),
  )
}
