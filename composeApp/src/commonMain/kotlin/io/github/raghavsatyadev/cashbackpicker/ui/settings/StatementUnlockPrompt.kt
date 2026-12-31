package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.action_done
import io.github.raghavsatyadev.cashbackpicker.resources.common_cancel
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_dialog_title
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_locked_action
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_locked_cards
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_locked_dialog_body
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_locked_done_title
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_locked_offline
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_locked_opened
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_locked_rest
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_locked_signed_out
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_locked_skip
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_locked_wrong
import io.github.raghavsatyadev.cashbackpicker.track.BankCodes
import io.github.raghavsatyadev.cashbackpicker.track.LockedBank
import io.github.raghavsatyadev.cashbackpicker.track.LockedStatements
import io.github.raghavsatyadev.cashbackpicker.track.StatementCard
import io.github.raghavsatyadev.cashbackpicker.track.StatementCards
import io.github.raghavsatyadev.cashbackpicker.track.StatementUnlocker
import io.github.raghavsatyadev.cashbackpicker.track.UnlockError
import io.github.raghavsatyadev.cashbackpicker.track.UnlockState
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyButton
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Asks for the password of each bank with locked statements in Gmail, one bank after the other. */
@Composable
fun StatementUnlockPrompt(onClose: () -> Unit) {
  val unlocker = koinInject<StatementUnlocker>()
  val locked by koinInject<LockedStatements>().summary.collectAsStateWithLifecycle()
  val state by unlocker.state.collectAsStateWithLifecycle()
  val haptics = rememberAppHaptics()
  var skipped by rememberSaveable { mutableStateOf(emptyList<String>()) }
  var asked by rememberSaveable { mutableStateOf<String?>(null) }
  var started by rememberSaveable { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    if (!started) unlocker.reset()
    started = true
  }

  val waiting = locked.banks.filter { it.key !in skipped }
  // Stays on the bank being opened until that is over, though its statements leave the list one by one.
  var current by remember { mutableStateOf<LockedBank?>(null) }
  LaunchedEffect(state.busy, waiting) {
    if (!state.busy) current = waiting.firstOrNull { it.key == asked } ?: waiting.firstOrNull()
  }
  val bank = current ?: waiting.firstOrNull()

  if (bank == null || (!state.busy && waiting.isEmpty())) {
    if (state.opened > 0) StatementsOpenedDialog(state, onClose) else LaunchedEffect(Unit) { onClose() }
    return
  }
  val wallet = koinInject<StatementCards>()
  StatementUnlockDialog(
    bank = bank,
    cards =
      remember(bank.key) {
        val code = BankCodes.of(bank.key.substringBefore('|'))
        // Without digits in the mail it can still be the bank's only card.
        val endings = bank.cardEndings.map { listOf(it) }.ifEmpty { listOf(emptyList()) }
        endings.flatMap { StatementCards.find(wallet.current(), code, it) }.distinct()
      },
    state = state,
    // The same bank again, although the last password opened some of its statements.
    needsAnother = asked == bank.key && state.opened > 0 && state.error == null && !state.busy,
    canSkip = waiting.size > 1,
    onUnlock = {
      haptics.confirm()
      asked = bank.key
      unlocker.unlock(bank, it)
    },
    onSkip = {
      haptics.tick()
      unlocker.clearError()
      skipped = skipped + bank.key
    },
    onClose = onClose,
  )
}

@Composable
private fun StatementUnlockDialog(
  bank: LockedBank,
  /** The wallet cards these statements are for, as far as known. */
  cards: List<StatementCard>,
  state: UnlockState,
  needsAnother: Boolean,
  canSkip: Boolean,
  onUnlock: (password: String) -> Unit,
  onSkip: () -> Unit,
  onClose: () -> Unit,
) {
  // Not saveable: a password must not end up in the saved instance state.
  var password by remember(bank.key, needsAnother) { mutableStateOf("") }
  val submit = { if (password.isNotBlank() && !state.busy) onUnlock(password) }
  val error =
    when (state.error) {
      UnlockError.WRONG_PASSWORD -> Res.string.stmt_locked_wrong
      UnlockError.OFFLINE -> Res.string.stmt_locked_offline
      UnlockError.SIGNED_OUT -> Res.string.stmt_locked_signed_out
      null -> null
    }

  AlertDialog(
    modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
    properties = DialogProperties(usePlatformDefaultWidth = false),
    onDismissRequest = onClose,
    title = { Text(stringResource(Res.string.settings_stmt_pw_dialog_title, cards.singleOrNull()?.title ?: bank.title)) },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.opened > 0) {
          val opened = stringResource(Res.string.stmt_locked_opened, state.opened.toString(), state.payments.toString())
          Text(
            if (needsAnother) "$opened ${stringResource(Res.string.stmt_locked_rest)}" else opened,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Text(
          stringResource(Res.string.stmt_locked_dialog_body, bank.count.toString()),
          style = MaterialTheme.typography.bodyMedium,
        )
        if (cards.isNotEmpty()) {
          cards.forEach { Text(if (cards.size == 1) it.name else "${it.title} · ${it.name}", style = MaterialTheme.typography.titleSmall) }
        } else if (bank.cardEndings.isNotEmpty() && bank.cardDigits == null) {
          Text(
            stringResource(Res.string.stmt_locked_cards, bank.cardEndings.joinToString(", ")),
            style = MaterialTheme.typography.bodyMedium,
          )
        }
        // The file's name may give just two digits; the wallet knows all four.
        val digits = bank.cardDigits?.let { end -> cards.singleOrNull()?.last4s?.firstOrNull { it.endsWith(end) } ?: end }
        PasswordHintText(bank.name, bank.hint, fromMail = true, cardName = bank.cardName, cardDigits = digits)
        StatementPasswordField(
          password,
          onValueChange = { password = it },
          onDone = { submit() },
          enabled = !state.busy,
          error = error?.let { stringResource(it) },
        )
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
      }
    },
    confirmButton = {
      EnergyButton(onClick = submit, enabled = password.isNotBlank() && !state.busy) {
        Text(stringResource(Res.string.stmt_locked_action))
      }
    },
    dismissButton = {
      if (canSkip) {
        TextButton(onClick = onSkip, enabled = !state.busy) { Text(stringResource(Res.string.stmt_locked_skip)) }
      } else {
        TextButton(onClick = onClose) { Text(stringResource(Res.string.common_cancel)) }
      }
    },
  )
}

@Composable
private fun StatementsOpenedDialog(state: UnlockState, onClose: () -> Unit) {
  AlertDialog(
    onDismissRequest = onClose,
    title = { Text(stringResource(Res.string.stmt_locked_done_title)) },
    text = { Text(stringResource(Res.string.stmt_locked_opened, state.opened.toString(), state.payments.toString())) },
    confirmButton = { TextButton(onClick = onClose) { Text(stringResource(Res.string.action_done)) } },
  )
}

@Preview
@Composable
private fun StatementUnlockLightPreview() {
  PreviewHost(dark = false) {
    StatementUnlockDialog(
      bank = LockedBank("hdfc", "HDFC Bank", 12, cardEndings = listOf("22"), cardName = "ASHA RANI PATEL", needsCardDigits = true),
      cards = listOf(StatementCard("b", "Swiggy HDFC", "HDFC Bank", setOf("hdfc"), listOf("2222"))),
      state = UnlockState(),
      needsAnother = false,
      canSkip = true,
      onUnlock = {},
      onSkip = {},
      onClose = {},
    )
  }
}

@Preview
@Composable
private fun StatementUnlockErrorDarkPreview() {
  PreviewHost(dark = true) {
    StatementUnlockDialog(
      LockedBank("yes", "YES Bank", 2, "The password is your Date of Birth in DDMMYYYY format."),
      emptyList(),
      UnlockState(opened = 12, payments = 140, error = UnlockError.WRONG_PASSWORD),
      needsAnother = false,
      canSkip = false,
      onUnlock = {},
      onSkip = {},
      onClose = {},
    )
  }
}

@Preview
@Composable
private fun StatementsOpenedPreview() {
  PreviewHost(dark = false) { StatementsOpenedDialog(UnlockState(opened = 15, payments = 182), onClose = {}) }
}
