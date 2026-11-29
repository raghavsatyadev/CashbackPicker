package io.github.raghavsatyadev.cashbackpicker.ui.filter

import androidx.compose.runtime.Composable
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.sort_amount
import io.github.raghavsatyadev.cashbackpicker.resources.sort_app
import io.github.raghavsatyadev.cashbackpicker.resources.sort_best
import io.github.raghavsatyadev.cashbackpicker.resources.sort_earned
import io.github.raghavsatyadev.cashbackpicker.resources.sort_name
import io.github.raghavsatyadev.cashbackpicker.resources.sort_newest
import io.github.raghavsatyadev.cashbackpicker.resources.sort_oldest
import io.github.raghavsatyadev.cashbackpicker.resources.sort_rate
import org.jetbrains.compose.resources.stringResource

@Composable
fun OptionSort.label(): String =
  stringResource(
    when (this) {
      OptionSort.BEST -> Res.string.sort_best
      OptionSort.RATE -> Res.string.sort_rate
      OptionSort.APP -> Res.string.sort_app
    }
  )

@Composable
fun WalletSort.label(): String =
  stringResource(
    when (this) {
      WalletSort.NAME -> Res.string.sort_name
      WalletSort.RATE -> Res.string.sort_rate
    }
  )

@Composable
fun HistorySort.label(): String =
  stringResource(
    when (this) {
      HistorySort.NEWEST -> Res.string.sort_newest
      HistorySort.OLDEST -> Res.string.sort_oldest
      HistorySort.EARNED -> Res.string.sort_earned
      HistorySort.AMOUNT -> Res.string.sort_amount
    }
  )
