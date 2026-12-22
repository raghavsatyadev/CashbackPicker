package io.github.raghavsatyadev.cashbackpicker.scan

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContract
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.ui.theme.CashbackTheme
import org.koin.android.ext.android.inject

/** How a scan ended. */
internal sealed interface ScanOutcome {
  data class Text(val text: String) : ScanOutcome

  data object Cancelled : ScanOutcome

  /** The user would rather pick a photo of the QR. */
  data object PickPhoto : ScanOutcome

  /** The camera could not run; another scanner may still work. */
  data object CameraFailed : ScanOutcome
}

/**
 * Our own QR scanner. The camera is on only while this screen is open; each picture is read on the
 * phone and dropped, and only the text of the code goes back to the caller.
 */
class ScanActivity : ComponentActivity() {
  private val settingsStore: SettingsStore by inject()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val settings = settingsStore.settings.value
    val dark = settings.themeMode.isDark
    enableEdgeToEdge(
      // The status bar sits on the camera picture, the navigation bar on the themed panel.
      statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
    )
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    setContent {
      CashbackTheme(
        dark = dark,
        wallpaperColours = settings.useWallpaperColours,
        hapticsOn = settings.hapticsOn,
      ) {
        ScanScreen(onOutcome = ::finishWith)
      }
    }
  }

  private fun finishWith(outcome: ScanOutcome) {
    if (isFinishing) return
    when (outcome) {
      is ScanOutcome.Text -> setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_TEXT, outcome.text))
      ScanOutcome.PickPhoto -> setResult(RESULT_PICK_PHOTO)
      ScanOutcome.CameraFailed -> setResult(RESULT_CAMERA_FAILED)
      ScanOutcome.Cancelled -> setResult(Activity.RESULT_CANCELED)
    }
    finish()
  }

  /** Opens the scanner and hands back how it ended. */
  internal class Contract : ActivityResultContract<Unit, ScanOutcome>() {
    override fun createIntent(context: Context, input: Unit): Intent = Intent(context, ScanActivity::class.java)

    override fun parseResult(resultCode: Int, intent: Intent?): ScanOutcome =
      when (resultCode) {
        Activity.RESULT_OK -> intent?.getStringExtra(EXTRA_TEXT)?.let(ScanOutcome::Text) ?: ScanOutcome.Cancelled
        RESULT_PICK_PHOTO -> ScanOutcome.PickPhoto
        RESULT_CAMERA_FAILED -> ScanOutcome.CameraFailed
        else -> ScanOutcome.Cancelled
      }
  }

  private companion object {
    const val EXTRA_TEXT = "text"
    const val RESULT_PICK_PHOTO = Activity.RESULT_FIRST_USER
    const val RESULT_CAMERA_FAILED = Activity.RESULT_FIRST_USER + 1
  }
}
