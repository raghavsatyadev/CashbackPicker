package io.github.raghavsatyadev.cashbackpicker.platform

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri

/**
 * Opens a UPI app for scanning with a 3-step fallback chain (and optional WardenPlus handoff):
 * 0. If [viaWardenPlus] is true and WardenPlus is installed with a matching signature, delegate to
 *    WardenPlus's ProtectedLaunchActivity with the deep links & scanner activities attached.
 * 1. App-specific scanner deep link (server-synced first, then built-in fallback).
 * 2. Exported scanner activity component (only if resolved and exported).
 * 3. Normal launcher intent for the package.
 */
internal object UpiAppLauncher {
  private const val WARDEN_ACTION_PROTECTED_LAUNCH =
    "io.github.raghavsatyadev.wardenplus.action.PROTECTED_LAUNCH"
  private const val WARDEN_EXTRA_PACKAGE = "io.github.raghavsatyadev.wardenplus.extra.LAUNCH_PACKAGE"
  private const val WARDEN_EXTRA_DEEP_LINKS = "io.github.raghavsatyadev.wardenplus.extra.DEEP_LINKS"
  private const val WARDEN_EXTRA_SCANNER_ACTIVITIES =
    "io.github.raghavsatyadev.wardenplus.extra.SCANNER_ACTIVITIES"
  private val WARDEN_PACKAGES =
    listOf("io.github.raghavsatyadev.wardenplus", "io.github.raghavsatyadev.wardenplus.debug")

  private data class ScannerTarget(
    val deepLinks: List<String> = emptyList(),
    val activities: List<String> = emptyList(),
  )

  private val TARGETS: Map<String, ScannerTarget> =
    mapOf(
      "com.phonepe.app" to
        ScannerTarget(
          deepLinks = listOf("phonepe://scan"),
          activities = listOf("com.phonepe.app.v4.nativeapps.scanner.ScannerActivity"),
        ),
      "net.one97.paytm" to
        ScannerTarget(
          deepLinks = listOf("paytmmp://scan", "paytmmp://cash_wallet?featureType=scan"),
          activities = listOf("net.one97.paytm.acceptPayment.activities.AcceptPaymentInitActivity"),
        ),
      "com.google.android.apps.nbu.paisa.user" to
        ScannerTarget(
          deepLinks = listOf("tez://upi/scan", "gpay://upi/scan"),
          activities =
            listOf(
              "com.google.android.apps.nbu.paisa.user.qrcode.QrCodeScanActivity",
              "com.google.android.apps.nbu.paisa.user.scan.ScanActivity",
            ),
        ),
      "in.org.npci.upiapp" to
        ScannerTarget(
          activities = listOf("in.org.npci.upiapp.scanner.QrScannerActivity"),
        ),
      "com.dreamplug.androidapp" to
        ScannerTarget(
          deepLinks = listOf("cred://upi/scan", "cred://app/launch"),
        ),
      "in.amazon.mShop.android.shopping" to
        ScannerTarget(
          deepLinks = listOf("in.amazon.mShop.android.shopping://amazon.in/amazonpay/home/scan"),
        ),
      "in.gokiwi.kiwitpap" to
        ScannerTarget(
          deepLinks = listOf("gokiwi://scan", "kiwi://scan"),
        ),
      "money.super.payments" to
        ScannerTarget(
          deepLinks = listOf("supermoney://open/scan"),
        ),
      "com.mobikwik_new" to
        ScannerTarget(
          deepLinks = listOf("mobikwik://moneytransferQrCode", "mobikwik://moneytransferBarCode"),
        ),
      "com.tatadigital.tcp" to
        ScannerTarget(
          deepLinks = listOf("tcp://open/scan", "tcpscheme://open/scan"),
        ),
      "com.popclub.android" to
        ScannerTarget(
          deepLinks = listOf("popclubapp://scan"),
        ),
    )

  private fun orderedWardenPackages(context: Context): List<String> {
    val debug = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    return if (debug) WARDEN_PACKAGES.reversed() else WARDEN_PACKAGES
  }

  fun wardenPlusPackage(context: Context): String? =
    orderedWardenPackages(context).firstOrNull { pkg ->
      runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess
    }

  fun openWardenPlusSetup(context: Context, packages: List<String>): Boolean {
    for (wardenPkg in orderedWardenPackages(context)) {
      if (runCatching { context.packageManager.getPackageInfo(wardenPkg, 0) }.isFailure) continue
      if (packages.isNotEmpty()) {
        val uri =
          Uri.Builder()
            .scheme("wardenplus")
            .authority("add-apps")
            .appendQueryParameter("packages", packages.distinct().joinToString(","))
            .build()
        val deepLink =
          Intent(Intent.ACTION_VIEW, uri).setPackage(wardenPkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (tryStart(context, deepLink, requireExported = false)) return true
      }
      if (openLauncher(context, wardenPkg)) return true
    }
    return false
  }

  fun openScannerOrApp(
    context: Context,
    packageName: String,
    scannerDeepLinks: List<String> = emptyList(),
    scannerActivities: List<String> = emptyList(),
    viaWardenPlus: Boolean = false,
  ): Boolean {
    val fallback = TARGETS[packageName]
    val deepLinks = (scannerDeepLinks + fallback?.deepLinks.orEmpty()).distinct()
    val activities = (scannerActivities + fallback?.activities.orEmpty()).distinct()

    if (viaWardenPlus && tryOpenViaWardenPlus(context, packageName, deepLinks, activities)) {
      return true
    }

    // 1. Deep link first (server-synced first, then built-in fallback).
    for (uri in deepLinks) {
      if (openDeepLink(context, packageName, uri)) return true
    }
    // 2. Exported scanner activity second (server-synced first, then built-in fallback).
    for (activity in activities) {
      if (openScannerActivity(context, packageName, activity)) return true
    }
    // 3. Normal launcher open third.
    return openLauncher(context, packageName)
  }

  fun openDeepLink(context: Context, packageName: String, uri: String): Boolean {
    val intent =
      Intent(Intent.ACTION_VIEW, Uri.parse(uri))
        .setPackage(packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return tryStart(context, intent, requireExported = false)
  }

  fun openScannerActivity(context: Context, packageName: String, activity: String): Boolean {
    val intent =
      Intent()
        .setComponent(ComponentName(packageName, activity))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return tryStart(context, intent, requireExported = true)
  }

  fun openLauncher(context: Context, packageName: String): Boolean {
    val launch = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
    return runCatching { context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
  }

  private fun tryOpenViaWardenPlus(
    context: Context,
    packageName: String,
    deepLinks: List<String>,
    activities: List<String>,
  ): Boolean {
    for (wardenPkg in orderedWardenPackages(context)) {
      if (runCatching { context.packageManager.getPackageInfo(wardenPkg, 0) }.isFailure) continue
      val intent =
        Intent(WARDEN_ACTION_PROTECTED_LAUNCH)
          .setPackage(wardenPkg)
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          .putExtra(WARDEN_EXTRA_PACKAGE, packageName)
          .putStringArrayListExtra(WARDEN_EXTRA_DEEP_LINKS, ArrayList(deepLinks))
          .putStringArrayListExtra(WARDEN_EXTRA_SCANNER_ACTIVITIES, ArrayList(activities))
      if (tryStart(context, intent, requireExported = false)) return true
    }
    return false
  }

  private fun tryStart(context: Context, intent: Intent, requireExported: Boolean): Boolean {
    val resolved = context.packageManager.resolveActivity(intent, 0) ?: return false
    if (requireExported && !resolved.activityInfo.exported) return false
    return runCatching { context.startActivity(intent) }.isSuccess
  }
}
