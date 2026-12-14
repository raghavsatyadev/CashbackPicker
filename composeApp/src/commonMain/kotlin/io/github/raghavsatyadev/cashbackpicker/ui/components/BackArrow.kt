package io.github.raghavsatyadev.cashbackpicker.ui.components

import io.github.raghavsatyadev.appkit.components.IconTooltip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.back
import io.github.raghavsatyadev.cashbackpicker.resources.ic_arrow_back_filled
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * False on a rail root (the rail already gets you back) and on a detail shown beside its list.
 * Defaults to true, so phones and Previews keep their back arrows.
 */
val LocalShowBack = compositionLocalOf { true }

/** The top-bar back arrow; draws nothing where [LocalShowBack] says there is nowhere to go. */
@Composable
fun BackArrow(onBack: () -> Unit) {
  if (!LocalShowBack.current) return
  val backLabel = stringResource(Res.string.back)
  IconTooltip(backLabel) {
    IconButton(onClick = onBack) {
      Icon(painterResource(Res.drawable.ic_arrow_back_filled), backLabel)
    }
  }
}
