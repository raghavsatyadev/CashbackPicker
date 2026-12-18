package io.github.raghavsatyadev.cashbackpicker.reminders

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import io.github.raghavsatyadev.cashbackpicker.platform.ReminderAccess

@Composable
fun rememberAndroidReminderAccess(): ReminderAccess {
  val context = LocalContext.current
  val access = remember(context) { AndroidReminderAccess(context) }
  access.launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), access::onResult)
  return access
}

internal class AndroidReminderAccess(private val context: Context) : ReminderAccess {
  lateinit var launcher: ManagedActivityResultLauncher<String, Boolean>
  private var callback: ((Boolean) -> Unit)? = null

  override fun notificationsPermissionNeeded() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

  override fun notificationsAllowed() = ReminderNotifier.canPost(context)

  override fun requestNotifications(onResult: (Boolean) -> Unit) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || notificationsAllowed()) {
      onResult(notificationsAllowed())
      return
    }
    callback = onResult
    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
  }

  fun onResult(granted: Boolean) {
    callback?.invoke(granted)
    callback = null
  }

  override fun openNotificationSettings() {
    val intent =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
      } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", context.packageName, null))
      }
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
  }

  override fun runNow() = ReminderWorker.runNow(context, force = true)
}
