package io.github.raghavsatyadev.cashbackpicker.screenshots

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.raghavsatyadev.cashbackpicker.ui.lookup.LookupContent
import io.github.raghavsatyadev.cashbackpicker.ui.lookup.LookupUiState
import io.github.raghavsatyadev.cashbackpicker.ui.lookup.sampleLookupState

@Composable
private fun Lookup(state: LookupUiState) {
  ScreenHost { LookupContent(state, onEvent = {}) }
}

/** Search by brand with an amount that fits under every cap. */
@PreviewTest @ScreenPreviews @Composable fun LookupScreenshot() = Lookup(sampleLookupState())

/** Search by MCC with an amount that goes over a card's cap. */
@PreviewTest
@ScreenPreviews
@Composable
fun LookupOverCapScreenshot() = Lookup(sampleLookupState(query = "5732", amount = 30_000))

/** A card whose cap is already used up this cycle. */
@PreviewTest
@ScreenPreviews
@Composable
fun LookupCapUsedUpScreenshot() = Lookup(sampleLookupState(capUsed = 1_000.0))
