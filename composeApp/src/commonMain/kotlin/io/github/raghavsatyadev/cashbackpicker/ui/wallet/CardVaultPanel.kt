package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.data.CardSecrets
import io.github.raghavsatyadev.cashbackpicker.platform.rememberSecretGuard
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_content_copy
import io.github.raghavsatyadev.cashbackpicker.resources.vault_add
import io.github.raghavsatyadev.cashbackpicker.resources.vault_add_body
import io.github.raghavsatyadev.cashbackpicker.resources.vault_auth_title
import io.github.raghavsatyadev.cashbackpicker.resources.vault_cancel
import io.github.raghavsatyadev.cashbackpicker.resources.vault_copy
import io.github.raghavsatyadev.cashbackpicker.resources.vault_cvv
import io.github.raghavsatyadev.cashbackpicker.resources.vault_edit
import io.github.raghavsatyadev.cashbackpicker.resources.vault_expiry
import io.github.raghavsatyadev.cashbackpicker.resources.vault_expiry_wrong
import io.github.raghavsatyadev.cashbackpicker.resources.vault_forget
import io.github.raghavsatyadev.cashbackpicker.resources.vault_hide
import io.github.raghavsatyadev.cashbackpicker.resources.vault_hides_in
import io.github.raghavsatyadev.cashbackpicker.resources.vault_no_lock
import io.github.raghavsatyadev.cashbackpicker.resources.vault_number
import io.github.raghavsatyadev.cashbackpicker.resources.vault_number_ends
import io.github.raghavsatyadev.cashbackpicker.resources.vault_number_wrong
import io.github.raghavsatyadev.cashbackpicker.resources.vault_save
import io.github.raghavsatyadev.cashbackpicker.resources.vault_save_failed
import io.github.raghavsatyadev.cashbackpicker.resources.vault_title
import io.github.raghavsatyadev.cashbackpicker.resources.vault_view
import io.github.raghavsatyadev.appkit.energy.EnergyBar
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.HalftoneSparkleSurface
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The full number, expiry and CVV of an owned card. [ids]: every id it has had, the current one first. */
@Composable
internal fun CardVaultHost(ids: List<String>, viewModel: CardVaultViewModel, modifier: Modifier = Modifier) {
  val guard = rememberSecretGuard()
  val scope = rememberCoroutineScope()
  val haptics = rememberAppHaptics()
  val state by viewModel.state.collectAsStateWithLifecycle()
  var noLock by remember { mutableStateOf(false) }
  val authTitle = stringResource(Res.string.vault_auth_title)
  LaunchedEffect(ids) { viewModel.bind(ids) }
  DisposableEffect(guard, state.private) {
    guard.hideFromScreenshots(state.private)
    onDispose { guard.hideFromScreenshots(false) }
  }
  fun afterOwner(then: () -> Unit) {
    noLock = !guard.hasScreenLock()
    if (!noLock) scope.launch { if (guard.confirmOwner(authTitle)) then() }
  }
  if (!state.loaded) return
  CardVaultPanel(
    state = state,
    noLock = noLock,
    modifier = modifier,
    onView = { afterOwner(viewModel::show) },
    onHide = viewModel::hide,
    // Nothing is saved yet, so there is nothing to protect from whoever holds the phone.
    onEdit = {
      noLock = !guard.hasScreenLock()
      if (state.last4 != null) afterOwner(viewModel::edit) else if (!noLock) viewModel.edit()
    },
    onType = viewModel::type,
    onSave = viewModel::save,
    onCancel = viewModel::cancelEdit,
    onForget = viewModel::forget,
    onCopy = { label, text ->
      haptics.tick()
      guard.copySecret(label, text)
    },
  )
}

@Composable
fun CardVaultPanel(
  state: CardVaultUiState,
  onView: () -> Unit,
  onHide: () -> Unit,
  onEdit: () -> Unit,
  onType: (CardSecrets) -> Unit,
  onSave: () -> Unit,
  onCancel: () -> Unit,
  onForget: () -> Unit,
  onCopy: (label: String, text: String) -> Unit,
  modifier: Modifier = Modifier,
  noLock: Boolean = false,
) {
  val s = MaterialTheme.colorScheme
  val dark = isDarkEnergy
  val lockedShield = state.draft == null && state.last4 != null && state.shown == null
  GlassPanel(modifier.fillMaxWidth(), hue = EnergyHue.Emerald, glow = { if (state.shown != null) 0.7f else 0f }) {
    Box(Modifier.fillMaxWidth()) {
      if (lockedShield) {
        HalftoneSparkleSurface(
          modifier =
            Modifier.matchParentSize().graphicsLayer {
              alpha = if (dark) 0.34f else 0.24f
            },
          shape = MaterialTheme.shapes.extraLarge,
        )
      }
      Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(Res.string.vault_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        when {
          state.draft != null -> EditDetails(state.draft, state.last4 != null, state.saveFailed, onType, onSave, onCancel, onForget)
          state.last4 == null -> {
            Text(stringResource(Res.string.vault_add_body), style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant)
            EnergyButton(onEdit) { Text(stringResource(Res.string.vault_add)) }
          }
          else -> SavedDetails(state, state.last4, onView, onHide, onEdit, onCopy)
        }
        if (noLock) Text(stringResource(Res.string.vault_no_lock), style = MaterialTheme.typography.bodyMedium, color = s.error)
      }
    }
  }
}

@Composable
private fun SavedDetails(
  state: CardVaultUiState,
  last4: String,
  onView: () -> Unit,
  onHide: () -> Unit,
  onEdit: () -> Unit,
  onCopy: (String, String) -> Unit,
) {
  val shown = state.shown
  Column {
    val hidden = "•".repeat((state.digits - 4).coerceAtLeast(0)) + last4
    DetailRow(
      stringResource(Res.string.vault_number),
      (shown?.number ?: hidden).chunked(4).joinToString(" "),
      copy = shown?.number,
      spoken = if (shown == null) stringResource(Res.string.vault_number_ends, last4) else null,
      onCopy,
    )
    // The same height hidden or shown, so View moves nothing.
    DetailRow(stringResource(Res.string.vault_expiry), shown?.expiry?.chunked(2)?.joinToString("/") ?: "••/••", copy = shown?.expiry, onCopy = onCopy)
    DetailRow(stringResource(Res.string.vault_cvv), shown?.cvv ?: "•••", copy = shown?.cvv, onCopy = onCopy)
  }
  if (shown != null) {
    EnergyBar({ state.secondsLeft / SHOW_SECONDS.toFloat() }, EnergyHue.Emerald, thickness = 4.dp)
  }
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    if (shown == null) EnergyButton(onView) { Text(stringResource(Res.string.vault_view)) }
    else {
      Text(
        stringResource(Res.string.vault_hides_in, state.secondsLeft),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      EnergyGhostButton(onHide, Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.vault_hide)) }
    }
    Spacer(Modifier.weight(1f))
    EnergyGhostButton(onEdit, Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.vault_edit)) }
  }
}

/** One value with its copy button; [copy] is null while hidden and blank when it was never entered. */
@Composable
private fun DetailRow(label: String, value: String, copy: String?, spoken: String? = null, onCopy: (String, String) -> Unit) {
  val s = MaterialTheme.colorScheme
  Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
      Text(label, style = MaterialTheme.typography.labelMedium, color = s.onSurfaceVariant)
      Text(
        value.ifEmpty { "–" },
        modifier = if (spoken == null) Modifier else Modifier.semantics { contentDescription = spoken },
        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
        maxLines = 1,
      )
    }
    if (!copy.isNullOrEmpty()) {
      EnergyIconButton(onClick = { onCopy(label, copy) }) {
        Icon(painterResource(Res.drawable.ic_content_copy), stringResource(Res.string.vault_copy, label), tint = s.primary)
      }
    }
  }
}

@Composable
private fun EditDetails(
  draft: CardSecrets,
  saved: Boolean,
  saveFailed: Boolean,
  onType: (CardSecrets) -> Unit,
  onSave: () -> Unit,
  onCancel: () -> Unit,
  onForget: () -> Unit,
) {
  val s = MaterialTheme.colorScheme
  // Only once enough is typed to judge, so nothing turns red under the first digit.
  val badNumber = draft.number.length >= 16 && !draft.numberOk
  val badExpiry = draft.expiry.length == 4 && !draft.expiryOk
  DigitsField(stringResource(Res.string.vault_number), draft.number, CardSecrets.NUMBER_DIGITS.last, NumberGroups, if (badNumber) stringResource(Res.string.vault_number_wrong) else null) {
    onType(draft.copy(number = it))
  }
  Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    DigitsField(stringResource(Res.string.vault_expiry), draft.expiry, 4, ExpiryGroups, if (badExpiry) stringResource(Res.string.vault_expiry_wrong) else null, Modifier.weight(1f), "MM/YY") {
      onType(draft.copy(expiry = it))
    }
    DigitsField(stringResource(Res.string.vault_cvv), draft.cvv, 4, VisualTransformation.None, null, Modifier.weight(1f)) {
      onType(draft.copy(cvv = it))
    }
  }
  if (saveFailed) Text(stringResource(Res.string.vault_save_failed), style = MaterialTheme.typography.bodyMedium, color = s.error)
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    EnergyButton(onSave, enabled = draft.numberOk && draft.expiryOk && draft.cvvOk) { Text(stringResource(Res.string.vault_save)) }
    EnergyGhostButton(onCancel, Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.vault_cancel)) }
    Spacer(Modifier.weight(1f))
    if (saved) EnergyGhostButton(onForget, Modifier.heightIn(min = 48.dp), danger = true) { Text(stringResource(Res.string.vault_forget)) }
  }
}

/** Digits only. The number-password keyboard keeps them out of the keyboard's own learning and suggestions. */
@Composable
private fun DigitsField(
  label: String,
  value: String,
  max: Int,
  groups: VisualTransformation,
  error: String?,
  modifier: Modifier = Modifier.fillMaxWidth(),
  hint: String? = null,
  onDigits: (String) -> Unit,
) {
  EnergyTextField(
    value = value,
    onValueChange = { raw -> onDigits(raw.filter { it in '0'..'9' }.take(max)) },
    label = label,
    placeholder = hint,
    isError = error != null,
    supportingText = error,
    singleLine = true,
    visualTransformation = groups,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Next, autoCorrectEnabled = false),
    modifier = modifier,
  )
}

private val NumberGroups = DigitGroups(4, " ")
private val ExpiryGroups = DigitGroups(2, "/")

/** Shows [separator] after every [size] digits without storing it. */
private class DigitGroups(private val size: Int, private val separator: String) : VisualTransformation {
  override fun filter(text: AnnotatedString): TransformedText {
    val length = text.length
    fun toShown(at: Int) = at + (if (at == 0) 0 else (at - 1) / size) * separator.length
    return TransformedText(
      AnnotatedString(text.text.chunked(size).joinToString(separator)),
      object : OffsetMapping {
        override fun originalToTransformed(offset: Int) = toShown(offset)

        override fun transformedToOriginal(offset: Int) = (0..length).last { toShown(it) <= offset }
      },
    )
  }
}

@Composable
private fun VaultSamples() {
  val saved = CardVaultUiState(loaded = true, digits = 16, last4 = "1111")
  Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    listOf(
        CardVaultUiState(loaded = true),
        saved,
        saved.copy(shown = CardSecrets("4111111111111111", "0929", "123"), secondsLeft = 42),
        saved.copy(draft = CardSecrets("4111111111111112", "1329", "12")),
      )
      .forEach { CardVaultPanel(it, {}, {}, {}, {}, {}, {}, {}, { _, _ -> }) }
  }
}

@Preview
@Composable
private fun CardVaultPanelLightPreview() {
  PreviewHost(dark = false) { VaultSamples() }
}

@Preview
@Composable
private fun CardVaultPanelDarkPreview() {
  PreviewHost(dark = true) { VaultSamples() }
}
