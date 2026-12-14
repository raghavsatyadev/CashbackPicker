package io.github.raghavsatyadev.cashbackpicker

import android.app.Application
import io.github.raghavsatyadev.cashbackpicker.data.CatalogConfig
import io.github.raghavsatyadev.cashbackpicker.devserver.DevServerHost
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncWorker
import io.github.raghavsatyadev.cashbackpicker.data.SettingsTransfer
import io.github.raghavsatyadev.cashbackpicker.di.appModule
import io.github.raghavsatyadev.cashbackpicker.platform.NoUpdateAccess
import io.github.raghavsatyadev.cashbackpicker.platform.UpdateAccess
import io.github.raghavsatyadev.cashbackpicker.reminders.ReminderWorker
import io.github.raghavsatyadev.cashbackpicker.track.AlertScanWorker
import io.github.raghavsatyadev.cashbackpicker.update.AndroidUpdater
import io.github.raghavsatyadev.cashbackpicker.widget.WidgetRefresher
import io.github.raghavsatyadev.diagnostics.AndroidDiagnosticsPlatform
import io.github.raghavsatyadev.diagnostics.DiagnosticsConfig
import io.github.raghavsatyadev.diagnostics.DiagnosticsManager
import kotlinx.coroutines.MainScope
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.dsl.module

class CashbackApp : Application() {
  override fun onCreate() {
    super.onCreate()
    // Strictly opt-in: no crash handler or log file until the user agrees.
    DiagnosticsManager.initialize(
      config =
        DiagnosticsConfig(
          appName = "CashbackPicker",
          appVersion = BuildConfig.VERSION_NAME,
          githubRepo = "raghavsatyadev/CashbackPicker",
        ),
      platform = AndroidDiagnosticsPlatform(this),
      // Profile and benchmark builds must not be blocked by a first-run dialog.
      promptOnFirstRun = BuildConfig.BUILD_TYPE == "debug" || BuildConfig.BUILD_TYPE == "release",
    )
    val buildModule = module {
      single { CatalogConfig(DevServerHost.resolve(BuildConfig.CATALOG_URL), BuildConfig.VERSION_NAME, BuildConfig.CATALOG_PUBLIC_KEY) }
      single { io.github.raghavsatyadev.cashbackpicker.track.MailConfig(DevServerHost.resolve(BuildConfig.GMAIL_API_URL), BuildConfig.GMAIL_OAUTH_CLIENT_ID) }
      single<UpdateAccess> {
        if (BuildConfig.SELF_UPDATE_ENABLED) AndroidUpdater(androidContext(), BuildConfig.VERSION_NAME)
        else NoUpdateAccess
      }
    }
    startKoin {
      androidContext(this@CashbackApp)
      modules(appModule, buildModule)
    }
    val transfer = GlobalContext.get().get<SettingsTransfer>()
    registerActivityLifecycleCallbacks(
      AgentSettingsDrop(this, MainScope(), { transfer.exportJson() }, { transfer.importJson(it) })
    )
    CatalogSyncWorker.schedule(this)
    ReminderWorker.schedule(this)
    AlertScanWorker.schedule(this)
    WidgetRefresher.start(this)
  }
}
