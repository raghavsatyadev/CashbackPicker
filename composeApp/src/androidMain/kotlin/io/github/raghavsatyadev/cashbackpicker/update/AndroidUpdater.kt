package io.github.raghavsatyadev.cashbackpicker.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import io.github.raghavsatyadev.cashbackpicker.platform.UpdateAccess
import io.github.raghavsatyadev.cashbackpicker.platform.UpdatePhase
import io.github.raghavsatyadev.cashbackpicker.platform.UpdateState
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val KEY_LAST_CHECK = "lastCheck"
private const val DAY_MS = 24 * 60 * 60 * 1000L

/** One per process. Every public call comes from the main thread. */
class AndroidUpdater(context: Context, override val currentVersion: String) : UpdateAccess {
  private val context = context.applicationContext
  private val prefs = this.context.getSharedPreferences("self_update", Context.MODE_PRIVATE)
  private val scope = MainScope()
  private val mutableState = MutableStateFlow(UpdateState())
  private var job: Job? = null
  private var autoChecked = false
  private var release: ReleaseApk? = null

  override val enabled = true
  override val state: StateFlow<UpdateState> = mutableState.asStateFlow()

  override fun autoCheck() {
    if (autoChecked) return
    autoChecked = true
    val since = System.currentTimeMillis() - prefs.getLong(KEY_LAST_CHECK, 0L)
    if (since in 0 until DAY_MS || mutableState.value.phase != UpdatePhase.IDLE) return
    startCheck(silent = true)
  }

  override fun check() {
    val phase = mutableState.value.phase
    if (phase == UpdatePhase.CHECKING || phase == UpdatePhase.DOWNLOADING) return
    startCheck(silent = false)
  }

  private fun startCheck(silent: Boolean) {
    job?.cancel()
    if (!silent) mutableState.value = UpdateState(UpdatePhase.CHECKING)
    job =
      scope.launch {
        try {
          val latest = withContext(Dispatchers.IO) { GitHubReleases.latestApk() }
          if (latest != null && isNewerVersion(latest.version, currentVersion)) {
            release = latest
            mutableState.value = UpdateState(UpdatePhase.AVAILABLE, latest.version)
          } else {
            withContext(Dispatchers.IO) { updatesDir().deleteRecursively() }
            rememberChecked()
            if (!silent) mutableState.value = UpdateState(UpdatePhase.UP_TO_DATE)
          }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          if (!silent) mutableState.value = UpdateState(UpdatePhase.CHECK_FAILED)
        }
      }
  }

  override fun update() {
    val apk = release ?: return
    if (mutableState.value.phase == UpdatePhase.DOWNLOADING) return
    val name = apk.version.replace(Regex("[^A-Za-z0-9._-]"), "_")
    val file = File(updatesDir(), "update-$name.apk")
    // Already downloaded: go straight to the installer.
    if (file.length() == apk.size) {
      install(apk, file)
      return
    }
    job?.cancel()
    mutableState.value = UpdateState(UpdatePhase.DOWNLOADING, apk.version)
    job =
      scope.launch {
        try {
          withContext(Dispatchers.IO) {
            val dir = updatesDir().apply { mkdirs() }
            val partial = File.createTempFile("download", ".part", dir)
            try {
              GitHubReleases.download(apk, partial) { progress ->
                ensureActive()
                mutableState.update {
                  if (it.phase == UpdatePhase.DOWNLOADING) it.copy(progress = progress) else it
                }
              }
              if (!partial.renameTo(file)) throw IOException("Could not save the update")
            } finally {
              partial.delete()
            }
          }
          install(apk, file)
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          mutableState.value = UpdateState(UpdatePhase.DOWNLOAD_FAILED, apk.version)
        }
      }
  }

  /** Opens the installer. Without "install unknown apps", a second tap opens that setting. */
  private fun install(apk: ReleaseApk, file: File) {
    try {
      if (!context.packageManager.canRequestPackageInstalls()) {
        if (mutableState.value.phase == UpdatePhase.NEEDS_PERMISSION) {
          val app = Uri.parse("package:${context.packageName}")
          context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, app)
              .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          )
        }
        mutableState.value = UpdateState(UpdatePhase.NEEDS_PERMISSION, apk.version)
        return
      }
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
      context.startActivity(
        Intent(Intent.ACTION_VIEW)
          .setDataAndType(uri, "application/vnd.android.package-archive")
          .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
      )
      mutableState.value = UpdateState(UpdatePhase.READY, apk.version)
    } catch (e: Exception) {
      mutableState.value = UpdateState(UpdatePhase.DOWNLOAD_FAILED, apk.version)
    }
  }

  /** "Later" or "Cancel": no more automatic prompt for a day. */
  override fun dismiss() {
    job?.cancel()
    rememberChecked()
    mutableState.value = UpdateState()
  }

  private fun rememberChecked() {
    prefs.edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
  }

  private fun updatesDir() = File(context.cacheDir, "updates")
}
