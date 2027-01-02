package io.github.raghavsatyadev.cashbackpicker.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergySheet
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.home_paste
import io.github.raghavsatyadev.cashbackpicker.resources.home_pick_image
import io.github.raghavsatyadev.cashbackpicker.resources.home_setup_action
import io.github.raghavsatyadev.cashbackpicker.resources.home_setup_hint
import io.github.raghavsatyadev.cashbackpicker.resources.ic_link_filled
import io.github.raghavsatyadev.cashbackpicker.resources.paste_sheet_action
import io.github.raghavsatyadev.cashbackpicker.resources.paste_sheet_hint
import io.github.raghavsatyadev.cashbackpicker.resources.paste_sheet_title
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_not_upi
import io.github.raghavsatyadev.cashbackpicker.resources.rounded_image_24
import io.github.raghavsatyadev.cashbackpicker.resources.scan_explain_body
import io.github.raghavsatyadev.cashbackpicker.resources.scan_explain_ok
import io.github.raghavsatyadev.cashbackpicker.resources.scan_explain_title
import io.github.raghavsatyadev.cashbackpicker.resources.scanner_unavailable_body
import io.github.raghavsatyadev.cashbackpicker.resources.scanner_unavailable_title
import io.github.raghavsatyadev.cashbackpicker.surfaces.PasteCheck
import io.github.raghavsatyadev.cashbackpicker.ui.components.EmptyState
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Secondary QR entry actions surfaced directly on Home (`"From photo"` and `"Paste link"`),
 * working without `CAMERA` permission and matching Play Store reviewer instructions.
 */
@Composable
internal fun HomeQuickActions(
  onPickImage: () -> Unit,
  onPasteLink: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    EnergySecondaryButton(
      onClick = onPickImage,
      modifier = Modifier.weight(1f).heightIn(min = 48.dp),
    ) {
      Icon(
        painterResource(Res.drawable.rounded_image_24),
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
      Spacer(Modifier.width(8.dp))
      Text(
        stringResource(Res.string.home_pick_image),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    EnergySecondaryButton(
      onClick = onPasteLink,
      modifier = Modifier.weight(1f).heightIn(min = 48.dp),
    ) {
      Icon(
        painterResource(Res.drawable.ic_link_filled),
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
      Spacer(Modifier.width(8.dp))
      Text(
        stringResource(Res.string.home_paste),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

/** Sheet opened when `"Paste link"` is tapped with no `upi://` link currently on the clipboard. */
@Composable
internal fun PasteLinkSheet(
  onSubmit: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var text by rememberSaveable { mutableStateOf("") }
  var isError by rememberSaveable { mutableStateOf(false) }

  fun submit() {
    val parsed = PasteCheck.upiText(text)
    if (parsed != null) {
      onSubmit(parsed)
    } else {
      isError = true
    }
  }

  EnergySheet(onDismissRequest = onDismiss) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp)
          .navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = stringResource(Res.string.paste_sheet_title),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
      )
      EnergyTextField(
        value = text,
        onValueChange = {
          text = it
          if (isError) isError = false
        },
        label = stringResource(Res.string.home_paste),
        placeholder = stringResource(Res.string.paste_sheet_hint),
        singleLine = true,
        isError = isError,
        supportingText = if (isError) stringResource(Res.string.recommend_not_upi) else null,
        keyboardOptions =
          KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { if (text.isNotBlank()) submit() }),
        modifier = Modifier.fillMaxWidth(),
      )
      EnergyButton(
        onClick = ::submit,
        enabled = text.isNotBlank(),
        hue = EnergyHue.Emerald,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
      ) {
        Text(stringResource(Res.string.paste_sheet_action))
      }
    }
  }
}

@Composable
internal fun SetupCard(onWallet: () -> Unit) {
  GlassPanel(
    hue = EnergyHue.Gold,
    glow = { 0.7f },
    shape = RoundedCornerShape(32.dp),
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
        modifier = Modifier.weight(1f),
      )
      EnergyButton(
        onClick = onWallet,
        hue = EnergyHue.Gold,
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text(stringResource(Res.string.home_setup_action))
      }
    }
  }
}

@Composable
internal fun ScannerUnavailableSheet(
  onDismiss: () -> Unit,
  onPickImage: () -> Unit,
  onPasteLink: (() -> Unit)? = null,
) {
  EnergySheet(onDismissRequest = onDismiss) {
    EmptyState(
      lottie = LottieFiles.SCANNER_UNAVAILABLE,
      title = stringResource(Res.string.scanner_unavailable_title),
      body = stringResource(Res.string.scanner_unavailable_body),
      action = stringResource(Res.string.home_pick_image),
      onAction = onPickImage,
      modifier = Modifier.padding(bottom = if (onPasteLink != null) 8.dp else 24.dp),
    )
    if (onPasteLink != null) {
      Row(
        Modifier.fillMaxWidth().padding(bottom = 24.dp).navigationBarsPadding(),
        horizontalArrangement = Arrangement.Center,
      ) {
        EnergyGhostButton(onClick = onPasteLink) {
          Text(stringResource(Res.string.home_paste))
        }
      }
    }
  }
}

/** Shown once before the first scan, ahead of the system camera prompt. */
@Composable
internal fun ScanExplainSheet(onDismiss: () -> Unit, onOpen: () -> Unit) {
  EnergySheet(onDismissRequest = onDismiss) {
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
