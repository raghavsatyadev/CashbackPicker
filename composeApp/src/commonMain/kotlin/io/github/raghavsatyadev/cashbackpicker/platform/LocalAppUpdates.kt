package io.github.raghavsatyadev.cashbackpicker.platform

import androidx.compose.runtime.staticCompositionLocalOf
import io.github.raghavsatyadev.appkit.updater.AppUpdates
import io.github.raghavsatyadev.appkit.updater.NoOpAppUpdates

/** The app's self-updater: GitHub Releases in Dev/Git builds, a no-op in Play (Prod) builds. */
val LocalAppUpdates = staticCompositionLocalOf<AppUpdates> { NoOpAppUpdates(currentVersion = "") }
