package io.github.raghavsatyadev.cashbackpicker.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.home_month_empty
import io.github.raghavsatyadev.cashbackpicker.resources.home_month_payments
import io.github.raghavsatyadev.cashbackpicker.resources.home_month_title
import io.github.raghavsatyadev.cashbackpicker.resources.home_paste
import io.github.raghavsatyadev.cashbackpicker.resources.home_pick_image
import io.github.raghavsatyadev.cashbackpicker.resources.home_scan
import io.github.raghavsatyadev.cashbackpicker.resources.home_setup_action
import io.github.raghavsatyadev.cashbackpicker.resources.home_setup_hint
import io.github.raghavsatyadev.cashbackpicker.resources.ic_link_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_qr_code_scanner_filled
import io.github.raghavsatyadev.cashbackpicker.resources.rounded_image_24
import io.github.raghavsatyadev.cashbackpicker.resources.scan_explain_body
import io.github.raghavsatyadev.cashbackpicker.resources.scan_explain_ok
import io.github.raghavsatyadev.cashbackpicker.resources.scan_explain_title
import io.github.raghavsatyadev.cashbackpicker.resources.scanner_unavailable_body
import io.github.raghavsatyadev.cashbackpicker.resources.scanner_unavailable_title
import io.github.raghavsatyadev.cashbackpicker.ui.components.EmptyState
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.rememberRupeeSpeech
import io.github.raghavsatyadev.cashbackpicker.ui.components.spokenAs
import io.github.raghavsatyadev.cashbackpicker.ui.theme.animateCountUp
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Smaller pieces of the Home screen: scan buttons, setup nudge, month summary, recent row, sheets.
 */
@Composable
internal fun ScanActions(onScan: () -> Unit, onPickImage: () -> Unit, onPaste: () -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Button(
      onClick = onScan,
      shapes = ButtonDefaults.shapes(),
      modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight),
      contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
    ) {
      Icon(
        painterResource(Res.drawable.ic_qr_code_scanner_filled),
        contentDescription = null,
        modifier = Modifier.size(ButtonDefaults.iconSizeFor(ButtonDefaults.MediumContainerHeight)),
      )
      Text(
        stringResource(Res.string.home_scan),
        style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight),
        modifier = Modifier.padding(start = 10.dp),
      )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      FilledTonalButton(
        onClick = onPickImage,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.weight(1f),
      ) {
        Icon(
          painterResource(Res.drawable.rounded_image_24),
          contentDescription = null,
          Modifier.size(18.dp),
        )
        Text(stringResource(Res.string.home_pick_image), Modifier.padding(start = 8.dp))
      }
      FilledTonalButton(
        onClick = onPaste,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.weight(1f),
      ) {
        Icon(
          painterResource(Res.drawable.ic_link_filled),
          contentDescription = null,
          Modifier.size(18.dp),
        )
        Text(stringResource(Res.string.home_paste), Modifier.padding(start = 8.dp))
      }
    }
  }
}

@Composable
internal fun SetupCard(onWallet: () -> Unit) {
  val s = MaterialTheme.colorScheme
  Surface(
    color = s.tertiaryContainer,
    contentColor = s.onTertiaryContainer,
    shape = MaterialTheme.shapes.extraLarge,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      Modifier.padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        stringResource(Res.string.home_setup_hint),
        style = MaterialTheme.typography.bodyLarge,
        color = s.onTertiaryContainer,
        modifier = Modifier.weight(1f),
      )
      OutlinedButton(
        onClick = onWallet,
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = s.onTertiaryContainer),
        border = BorderStroke(1.dp, s.onTertiaryContainer.copy(alpha = 0.45f)),
      ) {
        Text(stringResource(Res.string.home_setup_action))
      }
    }
  }
}

@Composable
internal fun MonthCard(state: HomeUiState, onClick: () -> Unit) {
  val counted by animateCountUp(state.earnedThisMonth)
  val speech = rememberRupeeSpeech()
  Surface(
    color = MaterialTheme.colorScheme.primaryContainer,
    shape = MaterialTheme.shapes.extraLarge,
    modifier = Modifier.fillMaxWidth(),
    onClick = onClick,
  ) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(stringResource(Res.string.home_month_title), style = MaterialTheme.typography.titleSmall)
      Text(
        formatRupees(counted.toDouble()),
        Modifier.spokenAs(speech.speak(state.earnedThisMonth)),
        style = MaterialTheme.typography.displaySmall,
        fontWeight = FontWeight.Bold,
      )
      Text(
        if (state.paymentsThisMonth == 0) stringResource(Res.string.home_month_empty)
        else
          pluralStringResource(
            Res.plurals.home_month_payments,
            state.paymentsThisMonth,
            state.paymentsThisMonth.toString(),
          ),
        style = MaterialTheme.typography.bodyMedium,
      )
    }
  }
}

@Composable
internal fun RecentRow(p: LoggedPayment, modifier: Modifier) {
  val speech = rememberRupeeSpeech()
  ListItem(
    modifier = modifier,
    headlineContent = { Text(p.payeeName ?: p.payeeVpa, maxLines = 1) },
    supportingContent = { Text(formatRupees(p.amount), Modifier.spokenAs(speech.speak(p.amount))) },
    trailingContent = {
      Text(
        "+" + formatRupees(p.earned),
        Modifier.spokenAs("+" + speech.speak(p.earned)),
        color = MaterialTheme.colorScheme.tertiary,
        fontWeight = FontWeight.SemiBold,
      )
    },
    colors =
      ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
  )
}

@Composable
internal fun ScannerUnavailableSheet(onDismiss: () -> Unit, onPickImage: () -> Unit) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    EmptyState(
      lottie = LottieFiles.SCANNER_UNAVAILABLE,
      title = stringResource(Res.string.scanner_unavailable_title),
      body = stringResource(Res.string.scanner_unavailable_body),
      action = stringResource(Res.string.home_pick_image),
      onAction = onPickImage,
      modifier = Modifier.padding(bottom = 24.dp),
    )
  }
}

/** Shown once before the first scan: the camera runs in Play services and we only get the text. */
@Composable
internal fun ScanExplainSheet(onDismiss: () -> Unit, onOpen: () -> Unit) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    EmptyState(
      lottie = LottieFiles.ONBOARD_SCAN,
      title = stringResource(Res.string.scan_explain_title),
      body = stringResource(Res.string.scan_explain_body),
      action = stringResource(Res.string.scan_explain_ok),
      onAction = onOpen,
      modifier = Modifier.padding(bottom = 24.dp),
    )
  }
}
