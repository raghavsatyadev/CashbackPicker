package io.github.raghavsatyadev.cashbackpicker.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.raghavsatyadev.cashbackpicker.data.CardSecrets
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.CardVaultPanel
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.CardVaultUiState

private val saved = CardVaultUiState(loaded = true, digits = 16, last4 = "1111")

@Composable
private fun Panels(vararg states: CardVaultUiState) {
  ScreenHost {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      states.forEach { CardVaultPanel(it, {}, {}, {}, {}, {}, {}, {}, { _, _ -> }) }
    }
  }
}

/** Saved card details hidden and shown, with made-up test numbers. */
@PreviewTest
@ScreenPreviews
@Composable
fun CardVaultScreenshot() {
  Panels(saved, saved.copy(shown = CardSecrets("4111111111111111", "0929", "123"), secondsLeft = 42))
}

/** Nothing saved yet, then a form with a wrong digit and a wrong month. */
@PreviewTest
@ScreenPreviews
@Composable
fun CardVaultEditScreenshot() {
  Panels(CardVaultUiState(loaded = true), saved.copy(draft = CardSecrets("4111111111111112", "1329", "12")))
}
