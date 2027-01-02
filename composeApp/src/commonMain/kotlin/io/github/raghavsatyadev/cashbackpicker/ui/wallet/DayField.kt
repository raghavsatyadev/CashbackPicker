package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_due_day
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_statement_day
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The days every month has. */
private val Days = 1..28

/** A day of the month: its name on the left, a small box for the number on the right. Sends null when cleared. */
@Composable
internal fun DayField(label: StringResource, day: Int?, onDay: (Int?) -> Unit) {
  val s = MaterialTheme.colorScheme
  val name = stringResource(label)
  var text by rememberSaveable { mutableStateOf(day?.toString().orEmpty()) }
  var focused by remember { mutableStateOf(false) }
  val focusRequester = remember { FocusRequester() }
  // A statement read meanwhile can fill it in, but never while typing.
  LaunchedEffect(day) { if (!focused && day != null) text = day.toString() }
  val style =
    MaterialTheme.typography.titleMedium.copy(color = s.onSurface, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
  Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(
      name,
      Modifier.weight(1f)
        .padding(end = 12.dp)
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = { focusRequester.requestFocus() },
        ),
      style = MaterialTheme.typography.bodyLarge,
    )
    BasicTextField(
      value = text,
      onValueChange = { raw ->
        val clean = raw.filter { it.isDigit() }.take(2)
        // A key that would leave the month does nothing.
        if (clean.isEmpty() || clean.toInt() in Days) {
          text = clean
          onDay(clean.toIntOrNull())
        }
      },
      textStyle = style,
      singleLine = true,
      cursorBrush = SolidColor(s.primary),
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      modifier =
        Modifier.widthIn(min = 76.dp, max = 96.dp)
          .focusRequester(focusRequester)
          .onFocusChanged { focused = it.isFocused }
          .semantics { contentDescription = name },
    ) { field ->
      Box(
        Modifier.heightIn(min = 48.dp)
          .border(if (focused) 2.dp else 1.dp, if (focused) s.primary else s.outline.copy(alpha = 0.8f), CircleShape)
          .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
      ) {
        if (text.isEmpty()) Text("${Days.first}–${Days.last}", style = style.copy(color = s.onSurfaceVariant, fontWeight = null))
        field()
      }
    }
  }
}

@Composable
private fun DayFieldSamples() {
  Column(Modifier.padding(16.dp)) {
    DayField(Res.string.wallet_statement_day, 20) {}
    DayField(Res.string.wallet_due_day, null) {}
  }
}

@Preview
@Composable
private fun DayFieldLightPreview() {
  PreviewHost(dark = false) { DayFieldSamples() }
}

@Preview
@Composable
private fun DayFieldDarkPreview() {
  PreviewHost(dark = true) { DayFieldSamples() }
}
