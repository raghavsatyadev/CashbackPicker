package io.github.raghavsatyadev.cashbackpicker.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.history_delete
import io.github.raghavsatyadev.cashbackpicker.resources.history_edit_action
import io.github.raghavsatyadev.cashbackpicker.resources.ic_delete
import io.github.raghavsatyadev.cashbackpicker.ui.components.PaymentRow
import io.github.raghavsatyadev.cashbackpicker.ui.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** 40dp category circle (20dp radius) about 8dp in. */
private val RowShape = RoundedCornerShape(28.dp)

/** A [PaymentRow] you can tap to edit or swipe left (or use the "Delete payment" accessibility action) to delete it. */
@Composable
internal fun SwipePaymentRow(
  p: LoggedPayment,
  names: Map<String, String>,
  onDelete: (LoggedPayment) -> Unit,
  modifier: Modifier = Modifier,
  onClick: ((LoggedPayment) -> Unit)? = null,
  /** 0 to 1: this reward beside the largest one in the list. Its light is as strong. */
  share: Float = 0f,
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
      modifier.clip(RowShape).semantics {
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
    GlassPanel(
      shape = RowShape,
      onClick = onClick?.let { edit -> { edit(p) } },
      onClickLabel = stringResource(Res.string.history_edit_action),
    ) {
      PaymentRow(p, names, container = Color.Transparent)
    }
  }
}
