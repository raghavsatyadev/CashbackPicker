package io.github.raghavsatyadev.cashbackpicker.platform

/**
 * Whether Android's "restricted settings" block probably applies to us. Android 13+ blocks the
 * notification listener (and 15+ SMS) for apps installed from a downloaded or local file until
 * the user taps "Allow restricted settings" in App info. There is no public API for the state, so
 * this reads the app-op the system sets (when readable) and falls back to the install source.
 */
object RestrictedSettings {
  /** The app-op as the platform reports it; [UNKNOWN] when it couldn't be read. */
  enum class OpState { ALLOWED, BLOCKED, UNKNOWN }

  /** PackageInstaller.PACKAGE_SOURCE_* values that trigger the block. */
  const val SOURCE_LOCAL_FILE = 3
  const val SOURCE_DOWNLOADED_FILE = 4

  fun likely(sdk: Int, op: OpState, packageSource: Int?, smsGranted: Boolean, listenerOn: Boolean): Boolean {
    if (sdk < 33) return false
    // Both sources already work: nothing left to unblock.
    if (smsGranted && listenerOn) return false
    return when (op) {
      OpState.BLOCKED -> true
      OpState.ALLOWED -> false
      OpState.UNKNOWN -> packageSource == SOURCE_LOCAL_FILE || packageSource == SOURCE_DOWNLOADED_FILE
    }
  }
}
