package io.github.raghavsatyadev.cashbackpicker.devserver

import android.os.Build
import io.github.raghavsatyadev.cashbackpicker.BuildConfig

/**
 * Debug builds only. The local catalogue Worker and Gmail mock are baked in as the emulator's host
 * alias `10.0.2.2`, which a physical phone can't reach. On a phone the same ports are reached on
 * `127.0.0.1` through `adb reverse tcp:8787 tcp:8787` and `adb reverse tcp:8788 tcp:8788`.
 * Release URLs are never changed.
 */
object DevServerHost {
  private const val EMULATOR_HOST = "10.0.2.2"
  private const val LOOPBACK_HOST = "127.0.0.1"

  /** Android 17 private-network permission. Declared by the debug manifest only. */
  const val LOCAL_NETWORK_PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"
  const val LOCAL_NETWORK_SDK = 37

  /** A debug server URL as this device should reach it. */
  fun resolve(url: String): String =
    if (BuildConfig.DEBUG && !isEmulator()) url.replace(EMULATOR_HOST, LOOPBACK_HOST) else url

  /** True when debug traffic goes to the host alias, which Android 17 gates behind ACCESS_LOCAL_NETWORK. */
  fun needsLocalNetwork(): Boolean = BuildConfig.DEBUG && isEmulator()

  fun isEmulator(): Boolean =
    Build.FINGERPRINT.startsWith("generic") ||
      Build.FINGERPRINT.contains("emulator") ||
      Build.HARDWARE == "ranchu" ||
      Build.HARDWARE == "goldfish" ||
      Build.PRODUCT.contains("sdk")
}
