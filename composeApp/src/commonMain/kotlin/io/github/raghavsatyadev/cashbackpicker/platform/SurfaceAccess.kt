package io.github.raghavsatyadev.cashbackpicker.platform

import androidx.compose.runtime.staticCompositionLocalOf

/** The Quick Settings tile and home-screen widget, as Settings and Home see them. */
interface SurfaceAccess {
  /** True when the system can show its "Add tile" dialog (Android 13+). */
  fun canRequestTile(): Boolean

  /** Shows the system "Add tile" dialog. [onResult] gets true when the tile was added or already there. */
  fun requestAddTile(onResult: (added: Boolean) -> Unit)

  /** True when the launcher supports pinning a widget from the app. */
  fun canPinWidget(): Boolean

  fun pinWidget()
}

/** For previews and platforms without these surfaces. */
object NoSurfaceAccess : SurfaceAccess {
  override fun canRequestTile() = false

  override fun requestAddTile(onResult: (Boolean) -> Unit) = onResult(false)

  override fun canPinWidget() = false

  override fun pinWidget() = Unit
}

val LocalSurfaceAccess = staticCompositionLocalOf<SurfaceAccess> { NoSurfaceAccess }
