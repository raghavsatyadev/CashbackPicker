package io.github.raghavsatyadev.cashbackpicker.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.history_delete
import io.github.raghavsatyadev.cashbackpicker.resources.ic_delete
import io.github.raghavsatyadev.cashbackpicker.resources.option_any_app
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.rememberRupeeSpeech
import io.github.raghavsatyadev.cashbackpicker.ui.components.spokenAs
import io.github.raghavsatyadev.cashbackpicker.ui.theme.rememberAppHaptics
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** A logged payment. Swipe it left (or use the "Delete payment" accessibility action) to delete it. */
@Composable
internal fun SwipePaymentRow(
  p: LoggedPayment,
  names: Map<String, String>,
  onDelete: (LoggedPayment) -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = rememberAppHaptics()
  val delete by rememberUpdatedState(onDelete)
  val label = stringResource(Res.string.history_delete)
  val state = rememberSwipeToDismissBoxState()
  LaunchedEffect(state.targetValue) {
    if (state.targetValue == SwipeToDismissBoxValue.EndToStart) haptics.threshold()
  }
  val payment by rememberUpdatedState(p)
  LaunchedEffect(state) {
    // The list saves this state under the payment's id, so a row put back by Undo comes back
    // already swiped away. Show it again, and only delete on a swipe made after that.
    if (state.currentValue != SwipeToDismissBoxValue.Settled) state.snapTo(SwipeToDismissBoxValue.Settled)
    snapshotFlow { state.currentValue }
      .drop(1)
      .collect {
        if (it == SwipeToDismissBoxValue.EndToStart) {
          haptics.reject()
          delete(payment)
        }
      }
  }
  SwipeToDismissBox(
    state = state,
    enableDismissFromStartToEnd = false,
    modifier =
      modifier.clip(MaterialTheme.shapes.medium).semantics {
        customActions = listOf(CustomAccessibilityAction(label) {
          delete(p)
          true
        })
      },
    backgroundContent = {
      Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 24.dp),
        contentAlignment = Alignment.CenterEnd,
      ) {
        Icon(painterResource(Res.drawable.ic_delete), contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
      }
    },
  ) {
    PaymentRow(p, names)
  }
}

@Composable
private fun PaymentRow(p: LoggedPayment, names: Map<String, String>) {
  val via =
    listOfNotNull(p.cardId?.let { names[it] ?: it }, p.appId?.let { names[it] ?: it })
      .ifEmpty { listOf(stringResource(Res.string.option_any_app)) }
      .joinToString(" · ")
  val speech = rememberRupeeSpeech()
  ListItem(
    headlineContent = { Text(p.payeeName ?: p.payeeVpa, maxLines = 1) },
    supportingContent = { Text("${IndiaTime.dayKey(p.atEpochMs)} · ${formatRupees(p.amount)}\n$via", maxLines = 2) },
    trailingContent = {
      Text(
        "+" + formatRupees(p.earned),
        Modifier.spokenAs("+" + speech.speak(p.earned)),
        color = MaterialTheme.colorScheme.tertiary,
        fontWeight = FontWeight.SemiBold,
      )
    },
    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
  )
}
