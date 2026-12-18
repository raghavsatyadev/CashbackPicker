@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.common_cancel
import io.github.raghavsatyadev.cashbackpicker.resources.ic_add
import io.github.raghavsatyadev.cashbackpicker.resources.ic_arrow_back_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_delete
import io.github.raghavsatyadev.cashbackpicker.resources.ic_info_outline
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_add_bank
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_change
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_custom_bank_label
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_delete_cd
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_dialog_title
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_gmail_locked
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_gmail_locked_senders
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_masked_hint
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_not_set
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_other_banks
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_save
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_set
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_sheet_body
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_title
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_wallet_banks
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_bank_hint
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_hide
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_label_placeholder
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_password_label
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_show
import io.github.raghavsatyadev.cashbackpicker.track.GmailLockedPdfSummary
import io.github.raghavsatyadev.cashbackpicker.track.GmailPdfAttachmentProcessor
import io.github.raghavsatyadev.cashbackpicker.track.SavedStatementPassword
import io.github.raghavsatyadev.cashbackpicker.track.StatementPasswordStore
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.window.DialogProperties

/** One bank row on the dedicated Statement Passwords screen. */
data class BankPasswordRow(
  val bankName: String,
  val savedEntry: SavedStatementPassword?,
)

private val COMMON_INDIAN_BANKS =
  listOf(
    "HDFC Bank", "ICICI Bank", "Axis Bank", "SBI Card",
    "IDFC FIRST Bank", "Kotak Mahindra", "YES Bank", "IndusInd Bank",
  )

/** Dedicated full screen for managing per-bank encrypted PDF statement passwords. */
@Composable
fun StatementPasswordsScreen(onBack: () -> Unit) {
  val passwordStore = koinInject<StatementPasswordStore>()
  val walletStore = koinInject<WalletStore>()
  val catalogRepo = koinInject<CatalogRepository>()
  val pdfProcessor = koinInject<GmailPdfAttachmentProcessor>()

  val entries by passwordStore.entries.collectAsStateWithLifecycle()
  val wallet by walletStore.wallet.collectAsStateWithLifecycle()
  val catalog by catalogRepo.catalogs.collectAsStateWithLifecycle(initialValue = catalogRepo.currentCatalog())
  val lockedSummary by pdfProcessor.lockedSummary.collectAsStateWithLifecycle()

  val walletBanks =
    remember(wallet, catalog) {
      wallet.cards
        .mapNotNull { owned -> catalog?.card(owned.cardId)?.issuer?.trim()?.takeIf { it.isNotEmpty() } }
        .distinctBy { normalizeBankKey(it) }
        .sorted()
    }

  val (walletRows, otherRows) =
    remember(walletBanks, entries, lockedSummary) {
      buildBankPasswordRows(walletBanks, entries, lockedSummary.senders)
    }

  StatementPasswordsScreenContent(
    walletRows = walletRows.toImmutableList(),
    otherRows = otherRows.toImmutableList(),
    lockedSummary = lockedSummary,
    onBack = onBack,
    onSaveBankPassword = { bankName, existingId, password ->
      if (existingId != null) passwordStore.remove(existingId)
      passwordStore.save(label = bankName.trim(), password = password)
    },
    onDeletePassword = { id -> passwordStore.remove(id) },
  )
}

@Composable
fun StatementPasswordsScreenContent(
  walletRows: ImmutableList<BankPasswordRow>,
  otherRows: ImmutableList<BankPasswordRow>,
  lockedSummary: GmailLockedPdfSummary,
  onBack: () -> Unit,
  onSaveBankPassword: (bankName: String, existingId: String?, password: String) -> Unit,
  onDeletePassword: (id: String) -> Unit,
) {
  val s = MaterialTheme.colorScheme
  val haptics = rememberAppHaptics()
  var editingBank by remember { mutableStateOf<BankPasswordRow?>(null) }
  var addingCustomBank by rememberSaveable { mutableStateOf(false) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(stringResource(Res.string.settings_stmt_pw_title)) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(painterResource(Res.drawable.ic_arrow_back_filled), contentDescription = null)
          }
        },
      )
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item(key = "intro") {
        Text(
          stringResource(Res.string.settings_stmt_pw_sheet_body),
          style = MaterialTheme.typography.bodyMedium,
          color = s.onSurfaceVariant,
        )
      }

      if (lockedSummary.lockedCount > 0) {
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
              val msg =
                if (lockedSummary.senders.isNotEmpty()) {
                  stringResource(
                    Res.string.settings_stmt_pw_gmail_locked_senders,
                    lockedSummary.lockedCount.toString(),
                    lockedSummary.senders.joinToString(", "),
                  )
                } else {
                  stringResource(Res.string.settings_stmt_pw_gmail_locked, lockedSummary.lockedCount.toString())
                }
              Text(msg, style = MaterialTheme.typography.bodySmall)
            }
          }
        }
      }

      if (walletRows.isNotEmpty()) {
        item(key = "wallet-header") {
          BankGroupHeader(stringResource(Res.string.settings_stmt_pw_wallet_banks))
        }
        item(key = "wallet-list") {
          BankPasswordGroupCard(
            rows = walletRows,
            onEdit = { haptics.tick(); editingBank = it },
            onDelete = { haptics.tick(); onDeletePassword(it) },
          )
        }
      }

      if (otherRows.isNotEmpty()) {
        item(key = "other-header") {
          BankGroupHeader(stringResource(Res.string.settings_stmt_pw_other_banks))
        }
        item(key = "other-list") {
          BankPasswordGroupCard(
            rows = otherRows,
            onEdit = { haptics.tick(); editingBank = it },
            onDelete = { haptics.tick(); onDeletePassword(it) },
          )
        }
      }

      item(key = "add-another") {
        OutlinedButton(
          onClick = { haptics.tick(); addingCustomBank = true },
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

  editingBank?.let { row ->
    BankPasswordDialog(
      bankName = row.bankName,
      allowRename = false,
      onDismiss = { editingBank = null },
      onSave = { bank, password -> haptics.confirm(); onSaveBankPassword(bank, row.savedEntry?.id, password); editingBank = null },
    )
  }

  if (addingCustomBank) {
    BankPasswordDialog(
      bankName = "",
      allowRename = true,
      onDismiss = { addingCustomBank = false },
      onSave = { bank, password -> haptics.confirm(); onSaveBankPassword(bank, null, password); addingCustomBank = false },
    )
  }
}

@Composable
private fun BankGroupHeader(title: String) {
  Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun BankPasswordGroupCard(
  rows: ImmutableList<BankPasswordRow>,
  onEdit: (BankPasswordRow) -> Unit,
  onDelete: (id: String) -> Unit,
) {
  val s = MaterialTheme.colorScheme
  Surface(
    color = s.surfaceContainerLow,
    shape = MaterialTheme.shapes.large,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(Modifier.fillMaxWidth()) {
      rows.forEachIndexed { idx, row ->
        val saved = row.savedEntry
        ListItem(
          headlineContent = {
            Text(row.bankName, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
          },
          supportingContent = {
            Text(
              stringResource(if (saved != null) Res.string.settings_stmt_pw_masked_hint else Res.string.settings_stmt_pw_not_set),
              color = if (saved != null) s.primary else s.onSurfaceVariant,
            )
          },
          trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              if (saved != null) {
                TextButton(onClick = { onEdit(row) }) {
                  Text(stringResource(Res.string.settings_stmt_pw_change))
                }
                IconButton(onClick = { onDelete(saved.id) }) {
                  Icon(
                    painterResource(Res.drawable.ic_delete),
                    contentDescription = stringResource(Res.string.settings_stmt_pw_delete_cd, row.bankName),
                    tint = s.onSurfaceVariant,
                  )
                }
              } else {
                FilledTonalButton(
                  onClick = { onEdit(row) },
                  shapes = ButtonDefaults.shapes(),
                  contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                ) {
                  Text(stringResource(Res.string.settings_stmt_pw_set))
                }
              }
            }
          },
          colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
        if (idx < rows.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = s.outlineVariant.copy(alpha = 0.5f))
      }
    }
  }
}

@Composable
private fun BankPasswordDialog(
  bankName: String,
  allowRename: Boolean,
  onDismiss: () -> Unit,
  onSave: (bank: String, password: String) -> Unit,
) {
  var bank by rememberSaveable(bankName) { mutableStateOf(bankName) }
  var password by rememberSaveable { mutableStateOf("") }
  var passwordVisible by rememberSaveable { mutableStateOf(false) }
  val canSave = bank.isNotBlank() && password.isNotBlank()

  AlertDialog(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).widthIn(max = 520.dp),
      properties = DialogProperties(usePlatformDefaultWidth = false),
    onDismissRequest = onDismiss,
    title = {
      Text(
        if (allowRename) {
          stringResource(Res.string.settings_stmt_pw_add_bank)
        } else {
          stringResource(Res.string.settings_stmt_pw_dialog_title, bankName)
        }
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          bankFormatHint(bank) ?: stringResource(Res.string.stmt_pw_bank_hint),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (allowRename) {
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            COMMON_INDIAN_BANKS.forEach { preset ->
              FilterChip(selected = bank.equals(preset, ignoreCase = true), onClick = { bank = preset }, label = { Text(preset) })
            }
          }
          OutlinedTextField(
            value = bank,
            onValueChange = { bank = it },
            label = { Text(stringResource(Res.string.settings_stmt_pw_custom_bank_label)) },
            placeholder = { Text(stringResource(Res.string.stmt_pw_label_placeholder)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
          )
        }
        OutlinedTextField(
          value = password,
          onValueChange = { password = it },
          label = { Text(stringResource(Res.string.stmt_pw_password_label)) },
          singleLine = true,
          visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { if (canSave) onSave(bank.trim(), password) }),
          trailingIcon = {
            TextButton(onClick = { passwordVisible = !passwordVisible }) {
              Text(stringResource(if (passwordVisible) Res.string.stmt_pw_hide else Res.string.stmt_pw_show))
            }
          },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(onClick = { if (canSave) onSave(bank.trim(), password) }, enabled = canSave, shapes = ButtonDefaults.shapes()) {
        Text(stringResource(Res.string.settings_stmt_pw_save))
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) } },
  )
}

private fun buildBankPasswordRows(
  walletBanks: List<String>,
  entries: List<SavedStatementPassword>,
  lockedSenders: List<String>,
): Pair<List<BankPasswordRow>, List<BankPasswordRow>> {
  val usedEntryIds = mutableSetOf<String>()
  val walletRows =
    walletBanks.map { bank ->
      val key = normalizeBankKey(bank)
      val matched = entries.firstOrNull { normalizeBankKey(it.label) == key && it.id !in usedEntryIds }
      if (matched != null) usedEntryIds += matched.id
      BankPasswordRow(bankName = bank, savedEntry = matched)
    }
  val walletKeys = walletBanks.map(::normalizeBankKey).toSet()
  val remainingSaved =
    entries.filter { it.id !in usedEntryIds }.map { BankPasswordRow(bankName = it.label, savedEntry = it) }
  val savedKeys = remainingSaved.map { normalizeBankKey(it.bankName) }.toSet()
  val extraLocked =
    lockedSenders
      .map { it.trim() }
      .filter { it.isNotEmpty() && normalizeBankKey(it) !in walletKeys && normalizeBankKey(it) !in savedKeys }
      .distinctBy(::normalizeBankKey)
      .map { BankPasswordRow(bankName = it, savedEntry = null) }
  return walletRows to (remainingSaved + extraLocked)
}

private fun normalizeBankKey(name: String): String =
  name.lowercase().replace("bank", "").replace("card", "").replace(Regex("[^a-z0-9]"), "")

private fun bankFormatHint(bank: String): String? {
  val k = bank.lowercase()
  return when {
    "hdfc" in k -> "HDFC format: first 4 letters of your name (UPPERCASE) + DDMM of birth (or last 4 card digits)."
    "icici" in k -> "ICICI format: first 4 letters of your name (lowercase) + DDMM of birth."
    "sbi" in k -> "SBI Card format: DDMMYYYY of birth + last 4 digits of card (or first 4 letters + DDMM)."
    "axis" in k -> "Axis format: first 4 letters of your name (UPPERCASE) + DDMM of birth."
    "idfc" in k -> "IDFC FIRST format: DDMM of birth (4 digits)."
    "kotak" in k -> "Kotak format: first 4 letters of your name (lowercase) + DDMM of birth."
    "yes" in k -> "YES Bank format: first 4 letters of your name (UPPERCASE) + DDMM of birth."
    "indusind" in k -> "IndusInd format: first 4 letters of your name + DDMM of birth."
    "amex" in k || "american" in k -> "Amex format: check your statement email for your custom passphrase."
    else -> null
  }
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
      walletRows =
        persistentListOf(
          BankPasswordRow("HDFC Bank", SavedStatementPassword("1", "HDFC Bank", 1_760_000_000_000L)),
          BankPasswordRow("Axis Bank", null),
          BankPasswordRow("IDFC FIRST Bank", null),
        ),
      otherRows =
        persistentListOf(BankPasswordRow("ICICI Bank", SavedStatementPassword("2", "ICICI Bank", 1_760_100_000_000L))),
      lockedSummary = if (dark) GmailLockedPdfSummary() else GmailLockedPdfSummary(1, listOf("Axis Bank")),
      onBack = {},
      onSaveBankPassword = { _, _, _ -> },
      onDeletePassword = {},
    )
  }
}
