package io.github.raghavsatyadev.cashbackpicker.screenshots

import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures

/** Card art in S, M and L: bundled art and drawn faces, with the last four on L. */
@PreviewTest
@ComponentPreviews
@Composable
fun CardArtSizesScreenshot() {
  ComponentHost {
    val cards = PreviewFixtures.cards
    val kiwi = PreviewFixtures.kiwiCard
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        cards.take(4).forEach { CardArt(it.name, it.issuer, it.network, it.artColor, size = CardArtSize.S, cardId = it.id) }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
        cards.take(2).forEach { CardArt(it.name, it.issuer, it.network, it.artColor, size = CardArtSize.M, cardId = it.id) }
      }
      CardArt(kiwi.name, kiwi.issuer, kiwi.network, kiwi.artColor, size = CardArtSize.L, last4 = "4821", cardId = kiwi.id)
      CardArt(
        "Gold Rewards",
        "Sample Bank",
        "RuPay",
        null,
        modifier = Modifier.widthIn(max = 240.dp),
        size = CardArtSize.L,
        last4 = "1234",
      )
    }
  }
}
