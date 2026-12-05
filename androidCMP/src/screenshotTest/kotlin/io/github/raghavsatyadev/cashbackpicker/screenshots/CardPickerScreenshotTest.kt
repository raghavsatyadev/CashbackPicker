package io.github.raghavsatyadev.cashbackpicker.screenshots

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_card
import io.github.raghavsatyadev.cashbackpicker.ui.home.CardChoice
import io.github.raghavsatyadev.cashbackpicker.ui.home.CardPicker
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import kotlinx.collections.immutable.toImmutableList

/** The Paid-elsewhere card row: the picked card is ringed and the fourth card peeks past the edge. */
@PreviewTest
@ComponentPreviews
@Composable
fun CardPickerScreenshot() {
  ComponentHost {
    val cards =
      PreviewFixtures.cards.map { CardChoice(it.id, it.name, it.issuer, it.network, it.artColor, last4 = "4821") } +
        (1..2).map { CardChoice("sample-$it", "Sample card $it", "Sample Bank", "RuPay", null, "900$it") }
    CardPicker(cards.toImmutableList(), picked = cards[1].id, title = Res.string.track_review_card) {}
  }
}
