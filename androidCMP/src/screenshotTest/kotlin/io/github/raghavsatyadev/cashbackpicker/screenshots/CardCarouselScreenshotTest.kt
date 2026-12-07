package io.github.raghavsatyadev.cashbackpicker.screenshots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.WalletCardDeck
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.sampleDeckCards

/**
 * Wallet card deck (replaced the Insights card carousel): the full-width hero card with its "View
 * details" pill, the tapered stack above the dock, and the dock. The deck fills its parent, so it
 * gets a fixed phone-sized height. Kept under the old name so goldens stay in one place.
 */
@PreviewTest
@ComponentPreviews
@Composable
fun CardCarouselScreenshot() {
  ComponentHost { Box(Modifier.height(720.dp)) { WalletCardDeck(sampleDeckCards(), onCard = {}) } }
}
