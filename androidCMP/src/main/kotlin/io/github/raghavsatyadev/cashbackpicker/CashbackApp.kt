package io.github.raghavsatyadev.cashbackpicker

import android.app.Application
import io.github.raghavsatyadev.cashbackpicker.data.CatalogClient
import io.github.raghavsatyadev.cashbackpicker.data.CatalogConfig
import io.github.raghavsatyadev.cashbackpicker.devserver.DevServerHost
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncWorker
import io.github.raghavsatyadev.cashbackpicker.data.SettingsTransfer
import io.github.raghavsatyadev.cashbackpicker.di.appModule
import io.github.raghavsatyadev.cashbackpicker.reminders.ReminderNotifier
import io.github.raghavsatyadev.cashbackpicker.reminders.ReminderWorker
import io.github.raghavsatyadev.cashbackpicker.track.AlertScanWorker
import io.github.raghavsatyadev.cashbackpicker.track.GoogleGmailAuth
import io.github.raghavsatyadev.cashbackpicker.widget.WidgetRefresher
import io.github.raghavsatyadev.appkit.diagnostics.AndroidDiagnosticsPlatform
import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsConfig
import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsManager
import io.github.raghavsatyadev.appkit.settings.AgentSettingsDrop
import io.github.raghavsatyadev.appkit.updater.AppUpdates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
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
      // Dev/Git: GitHub Releases self-updater; Prod (Play): no-op. See src/{Dev,Git,Prod}/.../AppUpdatesFactory.kt.
      single<AppUpdates> { createAppUpdates(androidContext()) }
      if (LabCatalogClient.isPacked(this@CashbackApp)) single<CatalogClient> { LabCatalogClient(androidContext()) }
    }
    startKoin {
      androidContext(this@CashbackApp)
      modules(appModule, buildModule)
    }
    GoogleGmailAuth.init(this)
    val transfer = GlobalContext.get().get<SettingsTransfer>()
    registerActivityLifecycleCallbacks(
      AgentSettingsDrop(this, MainScope(), { transfer.exportJson() }, { transfer.importJson(it) })
    )
    CatalogSyncWorker.schedule(this)
    ReminderWorker.schedule(this)
    AlertScanWorker.schedule(this)
    WidgetRefresher.start(this)
    MainScope().launch(Dispatchers.Default) {
      runCatching { ReminderNotifier.ensureChannels(this@CashbackApp) }
    }
  }
}
