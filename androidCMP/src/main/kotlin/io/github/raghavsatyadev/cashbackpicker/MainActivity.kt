package io.github.raghavsatyadev.cashbackpicker

import android.app.UiModeManager
import android.content.ContentResolver
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import io.github.raghavsatyadev.cashbackpicker.devserver.LocalNetworkPrompt
import io.github.raghavsatyadev.cashbackpicker.platform.BridgeEvent
import io.github.raghavsatyadev.cashbackpicker.platform.LocalReminderAccess
import io.github.raghavsatyadev.cashbackpicker.platform.LocalSurfaceAccess
import io.github.raghavsatyadev.cashbackpicker.platform.LocalTrackingAccess
import io.github.raghavsatyadev.appkit.updater.AppUpdates
import io.github.raghavsatyadev.cashbackpicker.platform.LocalAppUpdates
import io.github.raghavsatyadev.cashbackpicker.platform.rememberAndroidPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.reminders.ReminderNotifier
import io.github.raghavsatyadev.cashbackpicker.reminders.rememberAndroidReminderAccess
import io.github.raghavsatyadev.cashbackpicker.surfaces.EntryIntents
import io.github.raghavsatyadev.cashbackpicker.surfaces.rememberAndroidSurfaceAccess
import io.github.raghavsatyadev.cashbackpicker.track.GoogleGmailAuth
import io.github.raghavsatyadev.cashbackpicker.track.rememberAndroidTrackingAccess
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.App
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {
  private val updates: AppUpdates by inject()

  /** UPI links shared to us from other apps, held until the UI picks them up. */
  private val shared = Channel<String>(Channel.BUFFERED)

  /** Gallery images shared to us, decoded for a QR. */
  private val images = Channel<Uri>(Channel.BUFFERED)

  /** Taps on reminder notifications, shortcuts, the tile and the widget. */
  private val opens = Channel<BridgeEvent>(Channel.BUFFERED)

  override fun onCreate(savedInstanceState: Bundle?) {
    // Before super: swaps the Starting theme (animated coin) for the app theme once the first frame
    // draws.
    installSplashScreen()
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)
    GoogleGmailAuth.attach(this)
    updates.check(manual = false)
    if (savedInstanceState == null) {
      takeShared(intent)
      takeOpen(intent)
    }
    val flow = shared.receiveAsFlow()
    val openFlow = opens.receiveAsFlow()
    val imageFlow = images.receiveAsFlow()
    setContent {
      // Tells the system (and macrobenchmarks) when the first screen is drawn: TTFD / fully drawn.
      var firstContentLoaded by remember { mutableStateOf(false) }
      ReportDrawnWhen { firstContentLoaded }
      CompositionLocalProvider(
        LocalTrackingAccess provides rememberAndroidTrackingAccess(BuildConfig.SMS_TRACKING_ENABLED),
        LocalReminderAccess provides rememberAndroidReminderAccess(),
        LocalSurfaceAccess provides rememberAndroidSurfaceAccess(),
        LocalAppUpdates provides updates,
      ) {
        // Test tags double as resource ids, so UiAutomator journeys find controls in any language.
        @OptIn(ExperimentalComposeUiApi::class)
        val root = Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }
        Box(root) {
          App(
            rememberAndroidPlatformBridge(flow, openFlow, imageFlow),
            onFirstContentLoaded = { firstContentLoaded = true },
          ) { dark ->
            // Status and navigation bar icons follow the saved light/dark choice.
            val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
            enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            // The next launch's splash and window background follow the app's theme, not the
            // system's (below API 31 they still follow the system).
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
              getSystemService(UiModeManager::class.java)
                .setApplicationNightMode(if (dark) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO)
            }
          }
          // Debug builds only: renders nothing in release.
          LocalNetworkPrompt(Modifier.align(Alignment.BottomCenter))
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    takeShared(intent)
    takeOpen(intent)
  }

  private fun takeOpen(intent: Intent?) {
    // Shortcut / tile / widget: only the action string is read and mapped to a closed set.
    EntryIntents.parse(intent)?.let {
      opens.trySend(BridgeEvent.Entry(it))
      intent?.action = Intent.ACTION_MAIN
    }
    val card = intent?.getStringExtra(ReminderNotifier.EXTRA_CARD)
    when {
      card != null -> opens.trySend(BridgeEvent.OpenCard(card))
      intent?.getBooleanExtra(ReminderNotifier.EXTRA_REVIEW, false) == true ->
        opens.trySend(BridgeEvent.OpenReview)
      intent?.getBooleanExtra(ReminderNotifier.EXTRA_WALLET, false) == true ->
        opens.trySend(BridgeEvent.OpenWallet)
    }
    // A recreated activity keeps its intent; don't open the card again.
    intent?.removeExtra(ReminderNotifier.EXTRA_CARD)
    intent?.removeExtra(ReminderNotifier.EXTRA_REVIEW)
    intent?.removeExtra(ReminderNotifier.EXTRA_WALLET)
  }

  private fun takeShared(intent: Intent?) {
    if (intent?.action != Intent.ACTION_SEND) return
    if (intent.type?.startsWith("image/") == true) {
      sharedImage(intent)?.let(images::trySend)
      return
    }
    intent
      .getStringExtra(Intent.EXTRA_TEXT)
      ?.trim()
      ?.takeIf { it.isNotEmpty() }
      ?.let(shared::trySend)
  }

  /** A shared image stream: content:// from another app only, never our own files. */
  private fun sharedImage(intent: Intent): Uri? {
    val uri =
      runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
          @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
        }
      }
        .getOrNull() ?: return null
    if (uri.scheme != ContentResolver.SCHEME_CONTENT) return null
    val authority = uri.authority ?: return null
    if (authority == packageName || authority.startsWith("$packageName.")) return null
    return uri
  }
}
