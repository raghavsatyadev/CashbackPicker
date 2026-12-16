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
      listOf(
        PreviewFixtures.cards.first().let {
          CardChoice(it.id, it.name, it.issuer, it.network, it.artColor, last4 = "4821")
        },
        CardChoice("jupiter_edge_plus_csb", "Jupiter Edge+", "CSB Bank", "RuPay", "#23252C", last4 = "8001 / 8002", portrait = true),
      ) +
        PreviewFixtures.cards.drop(1).map {
          CardChoice(it.id, it.name, it.issuer, it.network, it.artColor, last4 = "4821")
        }
    CardPicker(cards.toImmutableList(), picked = cards[1].id, title = Res.string.track_review_card) {}
  }
}
