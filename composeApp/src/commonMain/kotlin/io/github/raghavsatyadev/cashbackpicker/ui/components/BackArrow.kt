package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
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

/** Circular smoked-glass top-bar back button; draws nothing where [LocalShowBack] is false. */
@Composable
fun BackArrow(onBack: () -> Unit) {
  if (!LocalShowBack.current) return
  val backLabel = stringResource(Res.string.back)
  IconTooltip(backLabel) {
    EnergyIconButton(onClick = onBack, size = 40.dp, modifier = Modifier.padding(start = 6.dp)) {
      Icon(painterResource(Res.drawable.ic_arrow_back_filled), backLabel)
    }
  }
}
