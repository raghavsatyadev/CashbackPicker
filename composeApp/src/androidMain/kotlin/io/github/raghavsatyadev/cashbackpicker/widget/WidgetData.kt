package io.github.raghavsatyadev.cashbackpicker.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.platform.AndroidPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.surfaces.WidgetSummaries
import io.github.raghavsatyadev.cashbackpicker.surfaces.WidgetSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext

/** Reads the widget's numbers from local storage; nothing leaves the phone. */
internal object WidgetData {
  suspend fun load(context: Context): WidgetSummary {
    val koin = GlobalContext.get()
    return WidgetSummaries.build(
      wallet = koin.get<WalletStore>().wallet.value,
      catalog = koin.get<CatalogRepository>().catalog(),
      payments = koin.get<PaymentLog>().payments.value,
      nowMs = System.currentTimeMillis(),
      installed = AndroidPlatformBridge(context).installedUpiApps(),
    )
  }

  /** Emits (debounced) after payments, the wallet or the catalogue change; not on start. */
  @OptIn(FlowPreview::class)
  fun changes(): Flow<Unit> {
    val koin = GlobalContext.get()
    return combine(
        koin.get<PaymentLog>().payments,
        koin.get<WalletStore>().wallet,
        koin.get<CatalogRepository>().catalogs,
      ) { _, _, _ -> Unit }
      .drop(1)
      .debounce(1_000)
  }
}

/** Redraws placed widgets whenever payments, the wallet or the catalogue change. */
object WidgetRefresher {
  fun start(context: Context) {
    val app = context.applicationContext
    CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
      // Starts a session for widgets with none open; an open one follows WidgetData.changes itself.
      WidgetData.changes().collect { runCatching { CashbackWidget().updateAll(app) } }
    }
  }
}
