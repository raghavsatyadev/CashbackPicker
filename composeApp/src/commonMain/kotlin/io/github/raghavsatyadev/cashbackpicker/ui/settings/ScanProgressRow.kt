package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyBar
import io.github.raghavsatyadev.appkit.energy.EnergyCometPill
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanCheckpoint
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanSource
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanStatus
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.gmail_signin_action
import io.github.raghavsatyadev.cashbackpicker.resources.gmail_signin_body
import io.github.raghavsatyadev.cashbackpicker.resources.scan_full_pause
import io.github.raghavsatyadev.cashbackpicker.resources.scan_full_rescan
import io.github.raghavsatyadev.cashbackpicker.resources.scan_full_resume
import io.github.raghavsatyadev.cashbackpicker.resources.scan_full_start
import io.github.raghavsatyadev.cashbackpicker.resources.scan_status_completed
import io.github.raghavsatyadev.cashbackpicker.resources.scan_status_failed
import io.github.raghavsatyadev.cashbackpicker.resources.scan_status_idle
import io.github.raghavsatyadev.cashbackpicker.resources.scan_status_paused
import io.github.raghavsatyadev.cashbackpicker.resources.scan_status_paused_unknown
import io.github.raghavsatyadev.cashbackpicker.resources.scan_status_running
import io.github.raghavsatyadev.cashbackpicker.resources.scan_status_running_unknown
import io.github.raghavsatyadev.cashbackpicker.resources.scan_status_with_saved
import io.github.raghavsatyadev.cashbackpicker.track.MailClient
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.stringResource

/** Stateless live scan status & Start / Resume / Pause controls for SMS or Gmail full-history scans. */
@Composable
fun ScanProgressRow(
  checkpoint: ScanCheckpoint?,
  enabled: Boolean = true,
  /** The source needs a new sign-in: explains why and offers that instead of a scan. */
  needsSignIn: Boolean = false,
  onStartOrResume: () -> Unit,
  onPause: () -> Unit,
  modifier: Modifier = Modifier,
) {
  // A scan stopped by a lost sign-in is only paused once the sign-in is back.
  val status =
    if (checkpoint?.status == ScanStatus.FAILED && checkpoint.lastError == MailClient.NOT_SIGNED_IN) ScanStatus.PAUSED
    else checkpoint?.status ?: ScanStatus.IDLE
  val askSignIn = needsSignIn && status != ScanStatus.RUNNING
  val scanned = checkpoint?.scannedCount ?: 0
  val total = checkpoint?.estimatedTotal ?: 0
  val matched = checkpoint?.matchedCount ?: 0
  val saved = checkpoint?.savedCount ?: 0

  val baseText =
    if (askSignIn) stringResource(Res.string.gmail_signin_body)
    else when (status) {
      ScanStatus.IDLE -> stringResource(Res.string.scan_status_idle)
      ScanStatus.RUNNING ->
        if (total > 0) stringResource(Res.string.scan_status_running, scanned.toString(), total.toString(), matched.toString())
        else stringResource(Res.string.scan_status_running_unknown, scanned.toString(), matched.toString())
      ScanStatus.PAUSED ->
        if (total > 0) stringResource(Res.string.scan_status_paused, scanned.toString(), total.toString(), matched.toString())
        else stringResource(Res.string.scan_status_paused_unknown, scanned.toString(), matched.toString())
      ScanStatus.COMPLETED ->
        stringResource(Res.string.scan_status_completed, scanned.toString(), matched.toString())
      ScanStatus.FAILED ->
        stringResource(Res.string.scan_status_failed, checkpoint?.lastError ?: "")
    }
  // Left out at 0: a scan from an older version never counted them.
  val statusText =
    if (saved > 0 && !askSignIn && status != ScanStatus.IDLE && status != ScanStatus.FAILED) {
      stringResource(Res.string.scan_status_with_saved, baseText, saved.toString())
    } else {
      baseText
    }

  val scanHue =
    when {
      status == ScanStatus.FAILED && !askSignIn -> EnergyHue.Coral
      status == ScanStatus.RUNNING -> EnergyHue.Emerald
      status == ScanStatus.COMPLETED -> EnergyHue.Gold
      else -> null
    }
  GlassPanel(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    hue = scanHue,
    glow = { if (status == ScanStatus.RUNNING) 0.85f else if (scanHue != null) 0.45f else 0f },
    modifier = modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (status == ScanStatus.RUNNING) {
        EnergyCometPill(
          text = statusText,
          active = true,
          hue = EnergyHue.Emerald,
        )
      } else {
        Text(
          text = statusText,
          style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
          color =
            if (status == ScanStatus.FAILED && !askSignIn) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.fillMaxWidth(),
        )
      }

      if (status == ScanStatus.RUNNING || (status == ScanStatus.PAUSED && !askSignIn)) {
        if (total > 0) {
          val progress = (scanned.toFloat() / total.toFloat()).coerceIn(0f, 1f)
          EnergyBar(progress = { progress }, hue = EnergyHue.Emerald, modifier = Modifier.fillMaxWidth())
        } else if (status == ScanStatus.RUNNING) {
          EnergyOpenRing(size = 24.dp, strokeWidth = 3.dp, hue = EnergyHue.Emerald)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (status == ScanStatus.RUNNING) {
          EnergySecondaryButton(
            onClick = onPause,
            modifier = Modifier.heightIn(min = 40.dp),
          ) {
            Text(stringResource(Res.string.scan_full_pause))
          }
        } else {
          val actionLabel =
            if (askSignIn) stringResource(Res.string.gmail_signin_action)
            else when (status) {
              ScanStatus.PAUSED,
              ScanStatus.FAILED -> stringResource(Res.string.scan_full_resume)
              ScanStatus.COMPLETED -> stringResource(Res.string.scan_full_rescan)
              ScanStatus.IDLE,
              ScanStatus.RUNNING -> stringResource(Res.string.scan_full_start)
            }
          EnergySecondaryButton(
            onClick = onStartOrResume,
            enabled = enabled,
            modifier = Modifier.heightIn(min = 40.dp),
          ) {
            Text(actionLabel)
          }
        }
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun ScanProgressRowLightPreview() {
  PreviewHost(dark = false) {
    Column {
      ScanProgressRow(
        checkpoint =
          ScanCheckpoint(
            source = ScanSource.SMS,
            status = ScanStatus.RUNNING,
            scannedCount = 24_500,
            matchedCount = 138,
            estimatedTotal = 104_000,
          ),
        onStartOrResume = {},
        onPause = {},
      )
      ScanProgressRow(
        checkpoint =
          ScanCheckpoint(
            source = ScanSource.GMAIL,
            status = ScanStatus.PAUSED,
            scannedCount = 1_250,
            matchedCount = 0,
            savedCount = 41,
            estimatedTotal = 6_000,
          ),
        onStartOrResume = {},
        onPause = {},
      )
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun ScanProgressRowDarkPreview() {
  PreviewHost(dark = true) {
    Column {
      ScanProgressRow(
        checkpoint =
          ScanCheckpoint(
            source = ScanSource.SMS,
            status = ScanStatus.COMPLETED,
            scannedCount = 104_000,
            matchedCount = 12,
            savedCount = 400,
            estimatedTotal = 104_000,
          ),
        onStartOrResume = {},
        onPause = {},
      )
      ScanProgressRow(
        checkpoint =
          ScanCheckpoint(
            source = ScanSource.GMAIL,
            status = ScanStatus.FAILED,
            lastError = "gmail http-429",
          ),
        onStartOrResume = {},
        onPause = {},
      )
      ScanProgressRow(
        checkpoint =
          ScanCheckpoint(
            source = ScanSource.GMAIL,
            status = ScanStatus.FAILED,
            lastError = MailClient.NOT_SIGNED_IN,
          ),
        needsSignIn = true,
        onStartOrResume = {},
        onPause = {},
      )
    }
  }
}
