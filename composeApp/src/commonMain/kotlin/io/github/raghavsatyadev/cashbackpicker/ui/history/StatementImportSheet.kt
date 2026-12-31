package io.github.raghavsatyadev.cashbackpicker.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_upload
import io.github.raghavsatyadev.cashbackpicker.resources.import_apply
import io.github.raghavsatyadev.cashbackpicker.resources.import_close
import io.github.raghavsatyadev.cashbackpicker.resources.import_file_label
import io.github.raghavsatyadev.cashbackpicker.resources.import_files_count
import io.github.raghavsatyadev.cashbackpicker.resources.import_matches_section
import io.github.raghavsatyadev.cashbackpicker.resources.import_new_section
import io.github.raghavsatyadev.cashbackpicker.resources.import_no_matches
import io.github.raghavsatyadev.cashbackpicker.resources.import_partial_skipped
import io.github.raghavsatyadev.cashbackpicker.resources.import_pick_another
import io.github.raghavsatyadev.cashbackpicker.resources.import_pick_file
import io.github.raghavsatyadev.cashbackpicker.resources.import_subtitle
import io.github.raghavsatyadev.cashbackpicker.resources.import_title
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.track.CycleCashbackPlan
import io.github.raghavsatyadev.cashbackpicker.track.ImportedTxn
import io.github.raghavsatyadev.cashbackpicker.track.ReconcileMatch
import io.github.raghavsatyadev.cashbackpicker.track.StatementReadFailure
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyButton
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Immutable
data class ImportCardOption(
  val id: String,
  val label: String,
  val kind: CardKind,
)

@Immutable
data class ImportNewPayment(
  val id: String,
  val txn: ImportedTxn,
  val dedupeKey: String,
  val displayEarned: Double,
  val isEstimated: Boolean,
  val capKey: String?,
)

@Immutable
data class StatementImportUiState(
  val reading: Boolean = false,
  val readingCompleted: Int = 0,
  val readingTotal: Int = 0,
  val downloadingOcrModel: Boolean = false,
  val ocrDownloadPercent: Int? = null,
  val fileNames: ImmutableList<String> = persistentListOf(),
  val partialFailureCount: Int = 0,
  val lockedFileNames: ImmutableList<String> = persistentListOf(),
  val unlockedCountBeforePrompt: Int = 0,
  val wrongPasswordAttempt: Boolean = false,
  val cards: ImmutableList<ImportCardOption> = persistentListOf(),
  val selectedCardId: String? = null,
  val parsedLoaded: Boolean = false,
  val matches: ImmutableList<ReconcileMatch> = persistentListOf(),
  val selectedMatchIds: ImmutableSet<String> = persistentSetOf(),
  val newPayments: ImmutableList<ImportNewPayment> = persistentListOf(),
  val selectedNewIds: ImmutableSet<String> = persistentSetOf(),
  val cycleCashbackPlans: ImmutableList<CycleCashbackPlan> = persistentListOf(),
  val aiCashbackCount: Int = 0,
  val failure: StatementReadFailure? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatementImportSheet(
  state: StatementImportUiState,
  canRetry: Boolean,
  onPickFile: () -> Unit,
  onRetry: () -> Unit,
  onSelectCard: (String?) -> Unit,
  onToggleMatch: (String) -> Unit,
  onSelectAllMatches: () -> Unit,
  onClearMatches: () -> Unit,
  onToggleNew: (String) -> Unit,
  onSelectAllNew: () -> Unit,
  onClearNew: () -> Unit,
  onUnlockPassword: (password: String, label: String, saveToVault: Boolean) -> Unit = { _, _, _ -> },
  onSkipLocked: () -> Unit = {},
  onDismissPasswordPrompt: () -> Unit = {},
  onApply: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    StatementImportSheetContent(
      state = state,
      canRetry = canRetry,
      onPickFile = onPickFile,
      onRetry = onRetry,
      onSelectCard = onSelectCard,
      onToggleMatch = onToggleMatch,
      onSelectAllMatches = onSelectAllMatches,
      onClearMatches = onClearMatches,
      onToggleNew = onToggleNew,
      onSelectAllNew = onSelectAllNew,
      onClearNew = onClearNew,
      onApply = onApply,
      onClose = onDismiss,
    )
  }
  if (state.lockedFileNames.isNotEmpty()) {
    val selectedCardLabel =
      remember(state.cards, state.selectedCardId) {
        state.cards.firstOrNull { it.id == state.selectedCardId }?.label.orEmpty()
      }
    StatementPasswordDialog(
      lockedFileNames = state.lockedFileNames,
      unlockedCount = state.unlockedCountBeforePrompt,
      wrongPasswordAttempt = state.wrongPasswordAttempt,
      busy = state.reading,
      defaultLabel = selectedCardLabel,
      onUnlock = onUnlockPassword,
      onSkipLocked = onSkipLocked,
      onDismiss = onDismissPasswordPrompt,
    )
  }
}

@Composable
fun StatementImportSheetContent(
  state: StatementImportUiState,
  canRetry: Boolean = false,
  onPickFile: () -> Unit,
  onRetry: () -> Unit = {},
  onSelectCard: (String?) -> Unit = {},
  onToggleMatch: (String) -> Unit,
  onSelectAllMatches: () -> Unit,
  onClearMatches: () -> Unit,
  onToggleNew: (String) -> Unit = {},
  onSelectAllNew: () -> Unit = {},
  onClearNew: () -> Unit = {},
  onApply: () -> Unit,
  onClose: () -> Unit,
) {
  val s = MaterialTheme.colorScheme
  val haptics = rememberAppHaptics()
  val busy = state.reading || state.downloadingOcrModel
  val selectedMatchCount = state.matches.count { it.payment.id in state.selectedMatchIds }
  val selectedNewCount = state.newPayments.count { it.id in state.selectedNewIds }
  val totalSelected = selectedMatchCount + selectedNewCount + state.cycleCashbackPlans.size
  val cardNames = remember(state.cards) { state.cards.associate { it.id to it.label } }
  val selectedCardLabel = state.selectedCardId?.let { cardNames[it] }

  Column(
    Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 16.dp).navigationBarsPadding(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(stringResource(Res.string.import_title), style = MaterialTheme.typography.headlineSmall)
    Text(
      stringResource(Res.string.import_subtitle),
      style = MaterialTheme.typography.bodyMedium,
      color = s.onSurfaceVariant,
    )

    if (state.cards.isNotEmpty()) {
      CardSelectorRow(
        cards = state.cards,
        selectedCardId = state.selectedCardId,
        enabled = !busy,
        onSelectCard = {
          haptics.tick()
          onSelectCard(it)
        },
      )
    }

    if (!state.parsedLoaded) {
      EnergyButton(
        onClick = {
          haptics.tick()
          onPickFile()
        },
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().heightIn(min = ButtonDefaults.MediumContainerHeight),
      ) {
        Icon(painterResource(Res.drawable.ic_upload), contentDescription = null, Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text(stringResource(Res.string.import_pick_file))
      }
    } else {
      val headerLabel =
        when (state.fileNames.size) {
          0 -> stringResource(Res.string.import_title)
          1 -> stringResource(Res.string.import_file_label, state.fileNames.first())
          else -> stringResource(Res.string.import_files_count, state.fileNames.size.toString())
        }
      Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          headerLabel,
          style = MaterialTheme.typography.labelLarge,
          color = s.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.size(8.dp))
        OutlinedButton(
          onClick = {
            haptics.tick()
            onPickFile()
          },
          enabled = !busy,
          shapes = ButtonDefaults.shapes(),
        ) {
          Text(stringResource(Res.string.import_pick_another))
        }
      }
    }

    if (busy) ImportProgressBlock(state)

    state.failure?.let { reason ->
      ImportFailureBanner(reason = reason, canRetry = canRetry, onRetry = onRetry)
    }

    if (state.parsedLoaded && !busy && state.failure == null) {
      if (state.aiCashbackCount > 0) {
        AiCashbackBadge(state.aiCashbackCount)
      }
      state.cycleCashbackPlans.forEach { CycleCashbackCard(it) }
      if (state.partialFailureCount > 0) {
        Text(
          stringResource(Res.string.import_partial_skipped, state.partialFailureCount.toString()),
          style = MaterialTheme.typography.labelMedium,
          color = s.onSurfaceVariant,
        )
      }

      if (state.matches.isEmpty() && state.newPayments.isEmpty() && state.cycleCashbackPlans.isEmpty()) {
        Surface(
          color = s.surfaceContainerHigh,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            stringResource(Res.string.import_no_matches),
            style = MaterialTheme.typography.bodyMedium,
            color = s.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp),
          contentPadding = PaddingValues(vertical = 2.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (state.matches.isNotEmpty()) {
            item(key = "header-matches") {
              val allMatchesSelected = selectedMatchCount == state.matches.size
              ImportSectionHeader(
                title = stringResource(Res.string.import_matches_section, state.matches.size.toString()),
                allSelected = allMatchesSelected,
                onToggleAll = {
                  haptics.tick()
                  if (allMatchesSelected) onClearMatches() else onSelectAllMatches()
                },
              )
            }
            items(state.matches, key = { "m:${it.payment.id}" }) { match ->
              ReconcileMatchRow(
                match = match,
                cardNames = cardNames,
                checked = match.payment.id in state.selectedMatchIds,
                onToggle = {
                  haptics.tick()
                  onToggleMatch(match.payment.id)
                },
              )
            }
          }
          if (state.newPayments.isNotEmpty()) {
            item(key = "header-new") {
              val allNewSelected = selectedNewCount == state.newPayments.size
              ImportSectionHeader(
                title = stringResource(Res.string.import_new_section, state.newPayments.size.toString()),
                allSelected = allNewSelected,
                onToggleAll = {
                  haptics.tick()
                  if (allNewSelected) onClearNew() else onSelectAllNew()
                },
              )
            }
            items(state.newPayments, key = { "n:${it.id}" }) { item ->
              NewImportedPaymentRow(
                item = item,
                selectedCardLabel = selectedCardLabel,
                checked = item.id in state.selectedNewIds,
                onToggle = {
                  haptics.tick()
                  onToggleNew(item.id)
                },
              )
            }
          }
        }
      }
    }

    Row(
      Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      TextButton(onClick = onClose, shapes = ButtonDefaults.shapes()) {
        Text(stringResource(Res.string.import_close))
      }
      if (state.matches.isNotEmpty() || state.newPayments.isNotEmpty() || state.cycleCashbackPlans.isNotEmpty()) {
        EnergyButton(
          onClick = {
            haptics.confirm()
            onApply()
          },
          enabled = totalSelected > 0 && !busy,
          modifier = Modifier.weight(1f).heightIn(min = ButtonDefaults.MediumContainerHeight),
        ) {
          Text(stringResource(Res.string.import_apply, totalSelected.toString()))
        }
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun StatementImportIdleLightPreview() {
  PreviewHost(dark = false) {
    StatementImportSheetContent(
      state = StatementImportUiState(cards = sampleImportCards()),
      onPickFile = {},
      onToggleMatch = {},
      onSelectAllMatches = {},
      onClearMatches = {},
      onApply = {},
      onClose = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun StatementImportOcrDownloadDarkPreview() {
  PreviewHost(dark = true) {
    StatementImportSheetContent(
      state =
        StatementImportUiState(
          cards = sampleImportCards(),
          downloadingOcrModel = true,
          ocrDownloadPercent = 42,
        ),
      onPickFile = {},
      onToggleMatch = {},
      onSelectAllMatches = {},
      onClearMatches = {},
      onApply = {},
      onClose = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun StatementImportMatchesLightPreview() {
  PreviewHost(dark = false) { StatementImportMatchesSample() }
}

@Preview(showBackground = true)
@Composable
private fun StatementImportMatchesDarkPreview() {
  PreviewHost(dark = true) { StatementImportMatchesSample() }
}

@Preview(showBackground = true)
@Composable
private fun StatementImportErrorPreview() {
  PreviewHost(dark = false) {
    StatementImportSheetContent(
      state =
        StatementImportUiState(
          cards = sampleImportCards(),
          failure = StatementReadFailure.OCR_MODEL_UNAVAILABLE,
        ),
      canRetry = true,
      onPickFile = {},
      onToggleMatch = {},
      onSelectAllMatches = {},
      onClearMatches = {},
      onApply = {},
      onClose = {},
    )
  }
}

private fun sampleImportCards() =
  persistentListOf(
    ImportCardOption(PreviewFixtures.kiwiCard.id, "${PreviewFixtures.kiwiCard.name} ••4821", CardKind.CREDIT),
    ImportCardOption("hdfc_millennia_debit", "HDFC Millennia Debit ••1092", CardKind.DEBIT),
  )

@Composable
private fun StatementImportMatchesSample() {
  val p1 = PreviewFixtures.samplePayments[0]
  val p2 = PreviewFixtures.samplePayments[2]
  val matches =
    persistentListOf(
      ReconcileMatch(
        payment = p1.copy(payeeName = null, earned = 0.0, cardId = null),
        imported = ImportedTxn(p1.amount, p1.atEpochMs, "Blinkit Instant", 37.5),
        proposedPayee = "Blinkit Instant",
        proposedEarned = 37.5,
        proposedCardId = PreviewFixtures.kiwiCard.id,
      ),
    )
  val newItems =
    persistentListOf(
      ImportNewPayment(
        id = "new-1",
        txn = ImportedTxn(420.0, p2.atEpochMs, "Blue Tokai Coffee", null),
        dedupeKey = "stmt|42000|2026-12-10|blue tokai coffee|kiwi_yes_rupay|0",
        displayEarned = 12.6,
        isEstimated = true,
        capKey = null,
      ),
    )
  StatementImportSheetContent(
    state =
      StatementImportUiState(
        fileNames = persistentListOf("shot1.png", "shot2.png"),
        cards = sampleImportCards(),
        selectedCardId = PreviewFixtures.kiwiCard.id,
        parsedLoaded = true,
        matches = matches,
        selectedMatchIds = persistentSetOf(p1.id),
        newPayments = newItems,
        selectedNewIds = persistentSetOf("new-1"),
      ),
    onPickFile = {},
    onToggleMatch = {},
    onSelectAllMatches = {},
    onClearMatches = {},
    onApply = {},
    onClose = {},
  )
}
