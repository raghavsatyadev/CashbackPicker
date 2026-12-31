@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_add
import io.github.raghavsatyadev.cashbackpicker.resources.ic_delete
import io.github.raghavsatyadev.cashbackpicker.resources.ic_edit
import io.github.raghavsatyadev.cashbackpicker.resources.ic_info_outline
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_add_bank
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_delete_cd
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_gmail_locked
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_not_set
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_other_banks
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_sheet_body
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_title
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_wallet_banks
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_for_bank
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_locked
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_opens
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_saved
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_shared
import io.github.raghavsatyadev.cashbackpicker.track.CardPasswordRow
import io.github.raghavsatyadev.cashbackpicker.track.CardPasswordState
import io.github.raghavsatyadev.cashbackpicker.track.CardPasswords
import io.github.raghavsatyadev.cashbackpicker.track.LockedStatements
import io.github.raghavsatyadev.cashbackpicker.track.OtherPasswordRow
import io.github.raghavsatyadev.cashbackpicker.track.PasswordCheck
import io.github.raghavsatyadev.cashbackpicker.track.PasswordResult
import io.github.raghavsatyadev.cashbackpicker.track.StatementCard
import io.github.raghavsatyadev.cashbackpicker.track.StatementCards
import io.github.raghavsatyadev.cashbackpicker.track.StatementPasswordStore
import io.github.raghavsatyadev.cashbackpicker.track.StatementUnlocker
import io.github.raghavsatyadev.cashbackpicker.ui.components.BackArrow
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyScaffold
import io.github.raghavsatyadev.cashbackpicker.ui.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.energyTopBarColors
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Every credit card in the wallet with its statement password, then the passwords of other banks. */
@Composable
fun StatementPasswordsScreen(onBack: () -> Unit) {
  val passwordStore = koinInject<StatementPasswordStore>()
  val walletStore = koinInject<WalletStore>()
  val catalogRepo = koinInject<CatalogRepository>()
  val unlocker = koinInject<StatementUnlocker>()

  val entries by passwordStore.entries.collectAsStateWithLifecycle()
  val wallet by walletStore.wallet.collectAsStateWithLifecycle()
  val catalog by catalogRepo.catalogs.collectAsStateWithLifecycle(initialValue = catalogRepo.currentCatalog())
  val locked by koinInject<LockedStatements>().summary.collectAsStateWithLifecycle()

  val cards = remember(wallet, catalog) { catalog?.let { StatementCards.of(wallet, it) }.orEmpty().sortedBy { it.title } }
  val rows = remember(cards, entries, locked) { CardPasswords.rows(cards, entries, locked.items).toImmutableList() }
  val others = remember(rows, entries, locked) { CardPasswords.others(rows, cards, entries, locked).toImmutableList() }

  StatementPasswordsScreenContent(
    cards = rows,
    others = others,
    lockedCount = locked.lockedCount,
    onBack = onBack,
    onSaveCard = unlocker::saveForCard,
    onSaveBank = unlocker::saveForBank,
    onDelete = passwordStore::remove,
  )
}

@Composable
fun StatementPasswordsScreenContent(
  cards: ImmutableList<CardPasswordRow>,
  others: ImmutableList<OtherPasswordRow>,
  lockedCount: Int,
  onBack: () -> Unit,
  onSaveCard: suspend (row: CardPasswordRow, password: String) -> PasswordResult,
  onSaveBank: suspend (bank: String, row: OtherPasswordRow?, password: String) -> PasswordResult,
  onDelete: (id: String) -> Unit,
) {
  val s = MaterialTheme.colorScheme
  val haptics = rememberAppHaptics()
  var editingCard by remember { mutableStateOf<CardPasswordRow?>(null) }
  var editingOther by remember { mutableStateOf<OtherPasswordRow?>(null) }
  var adding by rememberSaveable { mutableStateOf(false) }

  EnergyScaffold(
    topBar = {
      TopAppBar(
        colors = energyTopBarColors(),
        title = { Text(stringResource(Res.string.settings_stmt_pw_title)) },
        navigationIcon = { BackArrow(onBack) },
      )
    },
  ) { innerPadding ->
    // innerPadding already holds the bars, so the list scrolls under them and adds them once.
    val direction = LocalLayoutDirection.current
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding =
        PaddingValues(
          start = innerPadding.calculateStartPadding(direction) + 20.dp,
          end = innerPadding.calculateEndPadding(direction) + 20.dp,
          top = innerPadding.calculateTopPadding() + 12.dp,
          bottom = innerPadding.calculateBottomPadding() + 24.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item(key = "intro") {
        Text(
          stringResource(Res.string.settings_stmt_pw_sheet_body),
          style = MaterialTheme.typography.bodyMedium,
          color = s.onSurfaceVariant,
        )
      }

      if (lockedCount > 0) {
        item(key = "locked-banner") {
          Surface(
            color = s.tertiaryContainer,
            contentColor = s.onTertiaryContainer,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              Modifier.padding(14.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.Top,
            ) {
              Icon(painterResource(Res.drawable.ic_info_outline), contentDescription = null, Modifier.size(20.dp))
              val msg = stringResource(Res.string.settings_stmt_pw_gmail_locked, lockedCount.toString())
              Text(msg, style = MaterialTheme.typography.bodySmall)
            }
          }
        }
      }

      if (cards.isNotEmpty()) {
        item(key = "cards-header") { GroupHeader(stringResource(Res.string.settings_stmt_pw_wallet_banks)) }
        item(key = "cards-list") {
          RowGroup(cards) { row -> CardRow(row) { haptics.tick(); editingCard = row } }
        }
      }

      if (others.isNotEmpty()) {
        item(key = "other-header") { GroupHeader(stringResource(Res.string.settings_stmt_pw_other_banks)) }
        item(key = "other-list") {
          RowGroup(others) { row ->
            OtherRow(row, onEdit = { haptics.tick(); editingOther = row }, onDelete = { haptics.tick(); onDelete(it) })
          }
        }
      }

      item(key = "add-another") {
        OutlinedButton(
          onClick = { haptics.tick(); adding = true },
          shapes = ButtonDefaults.shapes(),
          modifier = Modifier.fillMaxWidth().heightIn(min = ButtonDefaults.MediumContainerHeight),
        ) {
          Icon(painterResource(Res.drawable.ic_add), contentDescription = null, Modifier.size(18.dp))
          Spacer(Modifier.size(8.dp))
          Text(stringResource(Res.string.settings_stmt_pw_add_bank))
        }
      }
    }
  }

  editingCard?.let { row ->
    CardPasswordDialog(
      row = row,
      onSave = { onSaveCard(row, it) },
      onClear = { haptics.tick(); row.entryId?.let(onDelete); editingCard = null },
      onDismiss = { editingCard = null },
    )
  }
  if (adding || editingOther != null) {
    val row = editingOther
    val close = { editingOther = null; adding = false }
    BankPasswordDialog(
      row = row,
      onDismiss = close,
      onSave = { bank, password -> onSaveBank(bank, row, password) },
    )
  }
}

@Composable
private fun GroupHeader(title: String) {
  Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun <T> RowGroup(rows: ImmutableList<T>, row: @Composable (T) -> Unit) {
  val s = MaterialTheme.colorScheme
  GlassPanel(color = s.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
    Column(Modifier.fillMaxWidth()) {
      rows.forEachIndexed { idx, item ->
        row(item)
        if (idx < rows.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = s.outlineVariant.copy(alpha = 0.5f))
      }
    }
  }
}

@Composable
private fun CardRow(row: CardPasswordRow, onEdit: () -> Unit) {
  val s = MaterialTheme.colorScheme
  val status =
    when (row.state) {
      CardPasswordState.SAVED -> stringResource(Res.string.stmt_pw_saved)
      CardPasswordState.SHARED -> stringResource(Res.string.stmt_pw_shared, row.sharedFrom.orEmpty())
      CardPasswordState.BANK -> stringResource(Res.string.stmt_pw_for_bank, row.card.bank)
      CardPasswordState.NONE -> stringResource(Res.string.settings_stmt_pw_not_set)
    }
  val opens = row.state == CardPasswordState.SAVED || row.state == CardPasswordState.SHARED
  ListItem(
    headlineContent = { Text(row.card.title, fontWeight = FontWeight.Medium) },
    supportingContent = {
      Column {
        Text(row.card.name)
        Text(status, color = if (opens) s.primary else s.onSurfaceVariant)
        if (row.locked > 0) Text(stringResource(Res.string.stmt_pw_locked, row.locked.toString()), color = s.error)
      }
    },
    trailingContent = {
      if (opens) Icon(painterResource(Res.drawable.ic_edit), contentDescription = null, tint = s.onSurfaceVariant)
      else Icon(painterResource(Res.drawable.ic_add), contentDescription = null, tint = s.primary)
    },
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    modifier = Modifier.clickable(role = Role.Button, onClick = onEdit),
  )
}

@Composable
private fun OtherRow(row: OtherPasswordRow, onEdit: () -> Unit, onDelete: (id: String) -> Unit) {
  val s = MaterialTheme.colorScheme
  ListItem(
    headlineContent = { Text(row.label, fontWeight = FontWeight.Medium) },
    supportingContent = {
      when {
        row.locked != null -> Text(stringResource(Res.string.stmt_pw_locked, row.locked.count.toString()), color = s.error)
        row.opens.isNotEmpty() -> Text(stringResource(Res.string.stmt_pw_opens, row.opens.joinToString(", ")), color = s.primary)
        else -> Text(stringResource(Res.string.stmt_pw_saved), color = s.primary)
      }
    },
    trailingContent = {
      if (row.entryId != null) {
        IconButton(onClick = { onDelete(row.entryId) }) {
          Icon(
            painterResource(Res.drawable.ic_delete),
            contentDescription = stringResource(Res.string.settings_stmt_pw_delete_cd, row.label),
            tint = s.onSurfaceVariant,
          )
        }
      } else {
        Icon(painterResource(Res.drawable.ic_add), contentDescription = null, tint = s.primary)
      }
    },
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    modifier = Modifier.clickable(role = Role.Button, onClick = onEdit),
  )
}

@Preview(showBackground = true)
@Composable
private fun StatementPasswordsLightPreview() = StatementPasswordsPreview(dark = false)

@Preview(showBackground = true)
@Composable
private fun StatementPasswordsDarkPreview() = StatementPasswordsPreview(dark = true)

@Composable
private fun StatementPasswordsPreview(dark: Boolean) {
  PreviewHost(dark = dark) {
    StatementPasswordsScreenContent(
      cards =
        persistentListOf(
          CardPasswordRow(StatementCard("a", "HDFC Millennia", "HDFC Bank", setOf("hdfc"), listOf("1111")), CardPasswordState.SAVED, "1"),
          CardPasswordRow(StatementCard("b", "Swiggy HDFC", "HDFC Bank", setOf("hdfc"), listOf("2222")), locked = if (dark) 0 else 3),
          CardPasswordRow(
            StatementCard("c", "ICICI Sapphiro", "ICICI Bank", setOf("icici"), listOf("3333", "4444")),
            CardPasswordState.SHARED,
            sharedFrom = "YES Bank via Kiwi ••4821",
          ),
          CardPasswordRow(StatementCard("d", "Axis SuperMoney", "Axis Bank", setOf("axis"))),
        ),
      others = persistentListOf(OtherPasswordRow("HDFC Bank Cards 2", "2", listOf("••91"))),
      lockedCount = if (dark) 0 else 3,
      onBack = {},
      onSaveCard = { _, _ -> PasswordResult(PasswordCheck.WORKS) },
      onSaveBank = { _, _, _ -> PasswordResult(PasswordCheck.WORKS) },
      onDelete = {},
    )
  }
}
