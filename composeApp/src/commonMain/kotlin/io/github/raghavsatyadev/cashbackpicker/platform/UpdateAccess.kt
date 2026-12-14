package io.github.raghavsatyadev.cashbackpicker.platform

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class UpdatePhase {
  IDLE,
  CHECKING,
  UP_TO_DATE,
  CHECK_FAILED,
  AVAILABLE,
  DOWNLOADING,
  NEEDS_PERMISSION,
  READY,
  DOWNLOAD_FAILED,
}

@Immutable
data class UpdateState(
  val phase: UpdatePhase = UpdatePhase.IDLE,
  /** The newer release, set from [UpdatePhase.AVAILABLE] on. */
  val version: String = "",
  /** Download progress, 0..1. */
  val progress: Float = 0f,
)

/** Self-update from GitHub Releases (the GitRelease and DevDebug Android builds only). */
interface UpdateAccess {
  /** False where the store updates the app; Settings then hides the whole section. */
  val enabled: Boolean
  val currentVersion: String
  val state: StateFlow<UpdateState>

  /** Silent startup check, at most once per process and once a day. */
  fun autoCheck()

  /** "Check for updates" from Settings. */
  fun check()

  /** Downloads the newer release and opens the system installer. */
  fun update()

  fun dismiss()
}

/** For previews, the Play build and platforms without self-update. */
object NoUpdateAccess : UpdateAccess {
  override val enabled = false
  override val currentVersion = ""
  override val state: StateFlow<UpdateState> = MutableStateFlow(UpdateState())

  override fun autoCheck() = Unit

  override fun check() = Unit

  override fun update() = Unit

  override fun dismiss() = Unit
}

val LocalUpdateAccess = staticCompositionLocalOf<UpdateAccess> { NoUpdateAccess }
