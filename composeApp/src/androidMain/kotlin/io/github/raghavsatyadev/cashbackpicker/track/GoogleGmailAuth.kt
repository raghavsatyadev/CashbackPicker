package io.github.raghavsatyadev.cashbackpicker.track

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Google sign-in for `gmail.readonly` through Play services' Authorization API. Google matches the
 * app by package name + signing SHA-1 against the Android OAuth client (BuildConfig
 * GMAIL_OAUTH_CLIENT_ID is the build's client; the id itself is not part of the request).
 * [MainActivity] attaches an activity so the account / consent sheet can be shown.
 */
object GoogleGmailAuth {
  private const val GMAIL_READONLY = "https://www.googleapis.com/auth/gmail.readonly"

  private var appContext: Context? = null
  private var launcher: ActivityResultLauncher<IntentSenderRequest>? = null
  private var pending: CompletableDeferred<Intent?>? = null

  /** Call from `Application.onCreate`: background scans run in a process that may never open an activity. */
  fun init(context: Context) {
    appContext = context.applicationContext
  }

  /** Call from `Activity.onCreate`, before the activity starts. */
  fun attach(activity: ComponentActivity) {
    launcher =
      activity.registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        pending?.complete(result.data.takeIf { result.resultCode == Activity.RESULT_OK })
        pending = null
      }
    activity.lifecycle.addObserver(
      object : DefaultLifecycleObserver {
        override fun onDestroy(owner: LifecycleOwner) {
          pending?.complete(null)
          pending = null
          launcher = null
        }
      }
    )
  }

  /**
   * A fresh access token, or null when there is none. [interactive] allows Google's account and
   * consent sheet (needs the attached activity); without it a token needing consent returns null.
   */
  suspend fun token(interactive: Boolean): String? {
    val context = appContext ?: return null
    val client = Identity.getAuthorizationClient(context)
    val request = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(GMAIL_READONLY))).build()
    var result = client.authorize(request).await()
    if (result.hasResolution()) {
      val sender = result.pendingIntent ?: return null
      if (!interactive) return null
      val data = resolve(sender) ?: return null
      result = client.getAuthorizationResultFromIntent(data)
    }
    return result.accessToken
  }

  /** Drops Google's cached copy of [token] on this device. */
  fun clear(token: String) {
    val context = appContext ?: return
    Identity.getAuthorizationClient(context).clearToken(ClearTokenRequest.builder().setToken(token).build())
  }

  private suspend fun resolve(sender: android.app.PendingIntent): Intent? {
    val launch = launcher ?: return null
    val done = CompletableDeferred<Intent?>()
    pending?.complete(null)
    pending = done
    launch.launch(IntentSenderRequest.Builder(sender).build())
    return done.await()
  }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
  addOnSuccessListener { cont.resume(it) }
  addOnFailureListener { cont.resumeWithException(it) }
  addOnCanceledListener { cont.cancel() }
}
