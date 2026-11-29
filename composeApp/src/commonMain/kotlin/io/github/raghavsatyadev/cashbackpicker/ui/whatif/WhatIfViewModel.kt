package io.github.raghavsatyadev.cashbackpicker.ui.whatif

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.smart.WhatIf
import io.github.raghavsatyadev.cashbackpicker.smart.WhatIfResult
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

@Immutable
data class WhatIfUiState(
  val loading: Boolean = true,
  val result: WhatIfResult? = null,
  /** True when the catalogue has no card the user doesn't already hold. */
  val allOwned: Boolean = false,
)

@OptIn(ExperimentalTime::class)
class WhatIfViewModel(catalogs: CatalogRepository, walletStore: WalletStore, paymentLog: PaymentLog) : ViewModel() {
  val state: StateFlow<WhatIfUiState> =
    combine(catalogs.catalogs, walletStore.wallet, paymentLog.payments) { catalog, wallet, payments ->
        val result = WhatIf.whatIf(catalog, wallet, payments, Clock.System.now().toEpochMilliseconds())
        WhatIfUiState(
          loading = false,
          result = result,
          allOwned = catalog.cards.all { wallet.ownsCard(it.id) },
        )
      }
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WhatIfUiState())
}
