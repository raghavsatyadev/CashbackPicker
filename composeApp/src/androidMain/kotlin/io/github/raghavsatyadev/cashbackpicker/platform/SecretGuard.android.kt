package io.github.raghavsatyadev.cashbackpicker.platform

import android.app.Activity
import android.app.KeyguardManager
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.os.PersistableBundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.util.UUID
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

@Composable
actual fun rememberSecretGuard(): SecretGuard {
  val activity = LocalActivity.current
  return remember(activity) { AndroidSecretGuard(activity) }
}

private class AndroidSecretGuard(private val activity: Activity?) : SecretGuard {
  private val keyguard = activity?.getSystemService(KeyguardManager::class.java)

  override fun hasScreenLock(): Boolean = keyguard?.isDeviceSecure == true

  override suspend fun confirmOwner(title: String): Boolean {
    if (activity == null || !hasScreenLock()) return false
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) promptOwner(activity, title)
    else askScreenLock(activity, title)
  }

  @RequiresApi(Build.VERSION_CODES.Q)
  private suspend fun promptOwner(activity: Activity, title: String): Boolean = suspendCancellableCoroutine { cont ->
    val cancel = CancellationSignal()
    cont.invokeOnCancellation { cancel.cancel() }
    val prompt =
      BiometricPrompt.Builder(activity)
        .setTitle(title)
        .apply {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
            setAllowedAuthenticators(
              BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
          else @Suppress("DEPRECATION") setDeviceCredentialAllowed(true)
        }
        .build()
    val callback =
      object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
          if (cont.isActive) cont.resume(true)
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
          if (cont.isActive) cont.resume(false)
        }
      }
    runCatching { prompt.authenticate(cancel, activity.mainExecutor, callback) }
      .onFailure { if (cont.isActive) cont.resume(false) }
  }

  /** Before Android 10 the prompt can't fall back to the PIN, so the system's own lock screen asks. */
  private suspend fun askScreenLock(activity: Activity, title: String): Boolean = suspendCancellableCoroutine { cont ->
    @Suppress("DEPRECATION") val intent = keyguard?.createConfirmDeviceCredentialIntent(title, null)
    if (intent == null || activity !is ComponentActivity) {
      cont.resume(false)
      return@suspendCancellableCoroutine
    }
    var launcher: ActivityResultLauncher<android.content.Intent>? = null
    launcher =
      activity.activityResultRegistry.register(
        "owner-${UUID.randomUUID()}",
        ActivityResultContracts.StartActivityForResult(),
      ) { result ->
        launcher?.unregister()
        if (cont.isActive) cont.resume(result.resultCode == Activity.RESULT_OK)
      }
    cont.invokeOnCancellation { activity.runOnUiThread { launcher.unregister() } }
    launcher.launch(intent)
  }

  override fun hideFromScreenshots(on: Boolean) {
    val window = activity?.window ?: return
    if (on) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
  }

  override fun copySecret(label: String, text: String) {
    val clip = ClipData.newPlainText(label, text)
    // The key works on every version; only its constant is new in Android 13.
    val key =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ClipDescription.EXTRA_IS_SENSITIVE
      else "android.content.extra.IS_SENSITIVE"
    clip.description.extras = PersistableBundle().apply { putBoolean(key, true) }
    runCatching { activity?.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip) }
  }
}
