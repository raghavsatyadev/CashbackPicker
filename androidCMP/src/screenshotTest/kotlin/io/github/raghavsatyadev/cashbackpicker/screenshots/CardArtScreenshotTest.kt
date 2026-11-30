package io.github.raghavsatyadev.cashbackpicker.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures

/** Card art: compact wallet size for each fixture card, and the large detail size with last 4. */
@PreviewTest
@ComponentPreviews
@Composable
fun CardArtScreenshot() {
  ComponentHost {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PreviewFixtures.cards.forEach { CardArt(it.name, it.issuer, it.network, it.artColor) }
      }
      val kiwi = PreviewFixtures.kiwiCard
      CardArt(kiwi.name, kiwi.issuer, kiwi.network, kiwi.artColor, width = 300.dp, last4 = "4821")
    }
  }
}
