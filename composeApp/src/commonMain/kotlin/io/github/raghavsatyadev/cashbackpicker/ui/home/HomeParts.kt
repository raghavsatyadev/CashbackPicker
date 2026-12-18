package io.github.raghavsatyadev.cashbackpicker.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import io.github.raghavsatyadev.cashbackpicker.ui.components.shiftHueLuminance
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import io.github.raghavsatyadev.appkit.theme.ui.controlBorder
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val ScanPanelPadding = 14.dp
private val ScanPillHeight = 48.dp
private val ScanTopRadius = ButtonDefaults.MediumContainerHeight / 2 + ScanPanelPadding
private val ScanBottomRadius = ScanPillHeight / 2 + ScanPanelPadding

/**
 * Smaller pieces of the Home screen: scan buttons, setup nudge, month summary, recent row, sheets.
 */
@Composable
internal fun ScanActions(onScan: () -> Unit, onPickImage: () -> Unit, onPaste: () -> Unit) {
  val s = MaterialTheme.colorScheme
  val warmHalo = remember(s.primary) { s.primary.shiftHueLuminance(hueDeltaDegrees = 16f, lightnessDelta = 0.08f) }
  val coolHalo = remember(s.tertiary) { s.tertiary.shiftHueLuminance(hueDeltaDegrees = -14f, lightnessDelta = 0.06f) }
  val rimBrush =
    remember(warmHalo, coolHalo) {
      Brush.linearGradient(listOf(warmHalo.copy(alpha = 0.36f), Color.Transparent, coolHalo.copy(alpha = 0.28f)))
    }
  Surface(
    // Concentric with the pills inside: Scan QR (56dp, 28dp radius) on top, the 48dp pills below.
    shape =
      RoundedCornerShape(
        topStart = ScanTopRadius,
        topEnd = ScanTopRadius,
        bottomStart = ScanBottomRadius,
        bottomEnd = ScanBottomRadius,
      ),
    color = s.surfaceContainerLow,
    border = BorderStroke(1.dp, rimBrush),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      Modifier.drawWithCache {
          // Cached translucent "1 + 1 = 3" ambient entry wash in the app's own domain seed hues.
          val warmBrush =
            Brush.radialGradient(
              colors = listOf(warmHalo.copy(alpha = 0.14f), Color.Transparent),
              center = Offset(size.width * 0.18f, size.height * 0.15f),
              radius = (size.maxDimension * 0.72f).coerceAtLeast(1f),
            )
          val coolBrush =
            Brush.radialGradient(
              colors = listOf(coolHalo.copy(alpha = 0.12f), Color.Transparent),
              center = Offset(size.width * 0.85f, size.height * 0.88f),
              radius = (size.maxDimension * 0.65f).coerceAtLeast(1f),
            )
          onDrawBehind {
            drawRect(brush = warmBrush)
            drawRect(brush = coolBrush)
          }
        }
        .padding(ScanPanelPadding),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Button(
        onClick = onScan,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.fillMaxWidth().heightIn(min = ButtonDefaults.MediumContainerHeight),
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
          border = controlBorder(),
          shapes = ButtonDefaults.shapes(),
          modifier = Modifier.weight(1f).heightIn(min = ScanPillHeight),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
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
          border = controlBorder(),
          shapes = ButtonDefaults.shapes(),
          modifier = Modifier.weight(1f).heightIn(min = ScanPillHeight),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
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
}

@Composable
internal fun SetupCard(onWallet: () -> Unit) {
  val s = MaterialTheme.colorScheme
  Surface(
    color = s.tertiaryContainer,
    contentColor = s.onTertiaryContainer,
    // 48dp button (24dp radius) set 16dp in.
    shape = RoundedCornerShape(40.dp),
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
        border = BorderStroke(1.dp, s.onTertiaryContainer),
        modifier = Modifier.heightIn(min = 48.dp),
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
        style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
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
        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
      )
    }
  }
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
