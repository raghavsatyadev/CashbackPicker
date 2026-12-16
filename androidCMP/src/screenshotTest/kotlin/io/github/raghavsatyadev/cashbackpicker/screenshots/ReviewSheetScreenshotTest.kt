package io.github.raghavsatyadev.cashbackpicker.screenshots

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.track.PendingTxn
import io.github.raghavsatyadev.cashbackpicker.ui.home.CardChoice
import io.github.raghavsatyadev.cashbackpicker.ui.home.ReviewSheetBody
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import kotlinx.collections.immutable.toImmutableList

/** The alert review sheet body: pinned header, compact alert summary, ringed card picker, and pinned actions. */
@PreviewTest
@ScreenPreviews
@Composable
fun ReviewSheetScreenshot() {
  ScreenHost {
    val cards =
      PreviewFixtures.cards
        .map { CardChoice(it.id, it.name, it.issuer, it.network, it.artColor, last4 = "8001") }
        .toImmutableList()
    val sample =
      PendingTxn(
        id = "preview-1",
        atEpochMs = 1_797_423_480_000L,
        amount = 906.44,
        bank = "ICICI",
        last4 = "8001",
        suggestedCardId = cards.getOrNull(1)?.id,
        source = PaymentSource.SMS,
        confidence = 0.85,
        sender = "AX-ICICIT-S",
        text =
          "INR 906.44 spent using ICICI Bank Card XX8001 on 16-Dec-26 on BOOK MY SHOW SM. Avl Limit: INR 10,20,657.88. If not you, call 1800 2662/SMS BLOCK 8001 to 9215676766.",
      )
    ReviewSheetBody(
      txn = sample,
      total = 200,
      nowEpochMs = 1_797_428_000_000L,
      cards = cards,
    )
  }
}
