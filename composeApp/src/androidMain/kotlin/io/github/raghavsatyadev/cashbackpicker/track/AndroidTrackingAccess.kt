package io.github.raghavsatyadev.cashbackpicker.track

import android.Manifest
import android.app.AppOpsManager
import android.os.Process
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import io.github.raghavsatyadev.cashbackpicker.platform.RestrictedSettings
import io.github.raghavsatyadev.cashbackpicker.platform.TrackingAccess
import io.github.raghavsatyadev.cashbackpicker.platform.TrackingStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun rememberAndroidTrackingAccess(): TrackingAccess {
  val context = LocalContext.current
  val access = remember(context) { AndroidTrackingAccess(context) }
  access.smsLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
      access.onSmsResult(result[Manifest.permission.RECEIVE_SMS] == true)
    }
  return access
}

internal class AndroidTrackingAccess(private val context: Context) : TrackingAccess {
  lateinit var smsLauncher: ManagedActivityResultLauncher<Array<String>, Map<String, Boolean>>
  private var smsCallback: ((Boolean) -> Unit)? = null

  private fun granted(permission: String) =
    context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

  override fun status(): TrackingStatus {
    val listeners = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
    return TrackingStatus(
      smsGranted = granted(Manifest.permission.RECEIVE_SMS),
      listenerOn = listeners.split(':').any { ComponentName.unflattenFromString(it)?.packageName == context.packageName },
    )
  }

  override fun requestSms(onResult: (Boolean) -> Unit) {
    smsCallback = onResult
    smsLauncher.launch(arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS))
  }

  fun onSmsResult(granted: Boolean) {
    smsCallback?.invoke(granted)
    smsCallback = null
  }

  override fun openListenerSettings() {
    val component = ComponentName(context, AlertListenerService::class.java)
    val detail =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
          .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
      } else null
    val fallback = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    listOfNotNull(detail, fallback).firstOrNull { intent ->
      runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }
  }

  override fun openAppInfo() {
    runCatching {
      context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      )
    }
  }

  override fun restrictedLikely(): Boolean {
    val s = status()
    return RestrictedSettings.likely(Build.VERSION.SDK_INT, restrictedOp(), packageSource(), s.smsGranted, s.listenerOn)
  }

  /** The hidden ACCESS_RESTRICTED_SETTINGS op: ERRORED/IGNORED while blocked, ALLOWED once the user allows. */
  private fun restrictedOp(): RestrictedSettings.OpState {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return RestrictedSettings.OpState.UNKNOWN
    val ops = context.getSystemService(AppOpsManager::class.java) ?: return RestrictedSettings.OpState.UNKNOWN
    val mode =
      runCatching {
          ops.unsafeCheckOpNoThrow("android:access_restricted_settings", Process.myUid(), context.packageName)
        }
        .getOrNull() ?: return RestrictedSettings.OpState.UNKNOWN
    return when (mode) {
      AppOpsManager.MODE_ALLOWED -> RestrictedSettings.OpState.ALLOWED
      AppOpsManager.MODE_ERRORED, AppOpsManager.MODE_IGNORED -> RestrictedSettings.OpState.BLOCKED
      else -> RestrictedSettings.OpState.UNKNOWN
    }
  }

  private fun packageSource(): Int? =
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) null
    else runCatching { context.packageManager.getInstallSourceInfo(context.packageName).packageSource }.getOrNull()

  override suspend fun backfillSms(sinceMs: Long): Int {
    if (!granted(Manifest.permission.READ_SMS)) return 0
    return withContext(Dispatchers.IO) { SmsBackfill.run(context, sinceMs) }
  }
}
