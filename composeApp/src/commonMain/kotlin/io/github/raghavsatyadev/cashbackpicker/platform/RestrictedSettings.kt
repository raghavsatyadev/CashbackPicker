package io.github.raghavsatyadev.cashbackpicker.platform

/**
 * Whether Android's "restricted settings" block probably applies to us. Android 13+ blocks the
 * notification listener (and 15+ SMS) for apps installed from a downloaded or local file until
 * the user taps "Allow restricted settings" in App info.
 *
 * There is no public API for the state: the `ACCESS_RESTRICTED_SETTINGS` app-op needs
 * `GET_APP_OPS_STATS` to read (verified on API 36). So this goes by the install source, and treats
 * a source that only works once allowed (listener on, or SMS granted on 15+) as proof it was allowed.
 */
object RestrictedSettings {
  /** PackageInstaller.PACKAGE_SOURCE_* values that trigger the block. */
  const val SOURCE_LOCAL_FILE = 3
  const val SOURCE_DOWNLOADED_FILE = 4

  fun likely(sdk: Int, packageSource: Int?, smsGranted: Boolean, listenerOn: Boolean): Boolean {
    if (sdk < 33) return false
    val sideloaded = packageSource == SOURCE_LOCAL_FILE || packageSource == SOURCE_DOWNLOADED_FILE
    if (!sideloaded) return false
    // The listener is blocked on 13+, SMS only on 15+ (API 35): either one working means allowed.
    val unblocked = listenerOn || (sdk >= 35 && smsGranted)
    return !unblocked
  }
}
