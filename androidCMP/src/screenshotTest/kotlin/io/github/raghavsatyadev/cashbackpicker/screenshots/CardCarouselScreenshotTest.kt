package io.github.raghavsatyadev.cashbackpicker.screenshots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.raghavsatyadev.cashbackpicker.ui.insights.CardCarousel
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures

/** Insights wallet stack: the front card whole, the others peeking below it (full-bleed L art). */
@PreviewTest
@ComponentPreviews
@Composable
fun CardCarouselScreenshot() {
  // A third card so the stack shows two peek strips. Fixed height keeps the whole stack in the golden.
  val fixtures = PreviewFixtures.sampleCardInsights
  val stack = fixtures + fixtures.last().copy(cardId = "sample-gold", name = "Gold Rewards", issuer = "Sample Bank", artColor = null, last4 = "1234")
  ComponentHost { Box(Modifier.height(720.dp)) { CardCarousel(stack, onCard = {}) } }
}
