package io.github.raghavsatyadev.cashbackpicker.platform

import android.app.PendingIntent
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
  private const val WARDEN_EXTRA_CALLER_TOKEN =
    "io.github.raghavsatyadev.wardenplus.extra.CALLER_TOKEN"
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
          deepLinks = listOf("phonepe://native?id=scanQR"),
          activities = listOf("com.phonepe.app.v4.nativeapps.scanner.ScannerActivity"),
        ),
      "net.one97.paytm" to
        ScannerTarget(
          deepLinks = listOf("paytmmp://cash_wallet?featureType=scan"),
          activities = listOf("net.one97.paytm.acceptPayment.activities.AcceptPaymentInitActivity"),
        ),
      "com.google.android.apps.nbu.paisa.user" to
        ScannerTarget(
          deepLinks =
            listOf(
              "https://pay.google.com/app?destination=CCKiBAsKCQoH0gIECAEQAQ==&utm_source=android_scan_qr_home_screen_widget_scan_button",
            ),
          activities =
            listOf(
              "com.google.android.apps.nbu.paisa.user.qrcode.QrCodeScanActivity",
              "com.google.android.apps.nbu.paisa.user.scan.ScanActivity",
            ),
        ),
      "in.org.npci.upiapp" to
        ScannerTarget(
          deepLinks =
            listOf(
              "intent:#Intent;action=android.intent.action.MAIN;category=android.intent.category.LAUNCHER;component=in.org.npci.upiapp/in.org.npci.upiapp.LauncherDefault;S.android.intent.extra.shortcut.NAME=ScanQRNavigator;end",
            ),
          activities = listOf("in.org.npci.upiapp.scanner.QrScannerActivity"),
        ),
      "com.dreamplug.androidapp" to
        ScannerTarget(
          deepLinks =
            listOf(
              "cred://app/launch?target=scan_pay",
              "cred://app/launch?source=upi_cc&target=scan_pay&is_flutter_target=true",
            ),
        ),
      "in.amazon.mShop.android.shopping" to
        ScannerTarget(
          deepLinks =
            listOf(
              "https://www.amazon.in/gp/pwain/landing?ref_=scan_widget&ref_tag=scan_widget",
              "com.amazon.mobile.shopping://www.amazon.in/gp/pwain/landing?ref_tag=apay_launcher",
            ),
        ),
      "in.gokiwi.kiwitpap" to
        ScannerTarget(
          deepLinks = listOf("gokiwi://scan"),
        ),
      "money.super.payments" to
        ScannerTarget(
          deepLinks = listOf("super.money://widgetShortcut?path=%2Fhomepage"),
        ),
      "com.mobikwik_new" to
        ScannerTarget(
          deepLinks = listOf("mobikwik://moneytransferQrCode", "mobikwik://moneytransferBarCode"),
        ),
      "com.tatadigital.tcp" to
        ScannerTarget(
          deepLinks =
            listOf(
              "tcp://open/upi/scan-qr",
              "tcpscheme://open/upi/scan-qr",
              "https://www.tataneu.com/upi/scan-qr",
            ),
        ),
      "com.popclub.android" to
        ScannerTarget(
          deepLinks =
            listOf(
              "intent:#Intent;action=android.intent.action.VIEW;component=com.popclub.android/com.popclub.android.POPMainActivity;S.shortcut_target=scan;end",
            ),
        ),
    )

  /** Old guessed paths verified on-device to fail or fall back to Home; ignore if cached in an older catalog. */
  private val KNOWN_BROKEN_LINKS: Set<String> =
    setOf(
      "tez://upi/scan",
      "gpay://upi/scan",
      "phonepe://scan",
      "phonepe://qrcode",
      "paytmmp://scan",
      "cred://upi/scan",
      "cred://app/launch",
      "in.amazon.mShop.android.shopping://amazon.in/amazonpay/home/scan",
      "kiwi://scan",
      "supermoney://open/scan",
      "popclubapp://scan",
      "tcp://open/scan",
      "tcpscheme://open/scan",
    )

  fun effectiveDeepLinks(packageName: String, scannerDeepLinks: List<String> = emptyList()): List<String> {
    val fallback = TARGETS[packageName]
    val liveLinks = scannerDeepLinks.filterNot { it in KNOWN_BROKEN_LINKS }
    return (liveLinks + fallback?.deepLinks.orEmpty()).distinct()
  }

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
    val deepLinks = effectiveDeepLinks(packageName, scannerDeepLinks)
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

  /** Debug helper: launches strictly via WardenPlus with no silent fallback to direct launch. */
  fun openViaWardenPlusOnly(
    context: Context,
    packageName: String,
    scannerDeepLinks: List<String> = emptyList(),
    scannerActivities: List<String> = emptyList(),
  ): Boolean {
    val fallback = TARGETS[packageName]
    val deepLinks = effectiveDeepLinks(packageName, scannerDeepLinks)
    val activities = (scannerActivities + fallback?.activities.orEmpty()).distinct()
    return tryOpenViaWardenPlus(context, packageName, deepLinks, activities)
  }

  fun openDeepLink(context: Context, packageName: String, uri: String): Boolean {
    val intent = buildDeepLinkIntent(packageName, uri, Intent.FLAG_ACTIVITY_NEW_TASK) ?: return false
    return tryStart(context, intent, requireExported = intent.component != null)
  }

  private fun buildDeepLinkIntent(packageName: String, uri: String, flags: Int): Intent? {
    if (uri.startsWith("intent:", ignoreCase = true)) {
      val parsed = runCatching { Intent.parseUri(uri, Intent.URI_INTENT_SCHEME) }.getOrNull() ?: return null
      val component = parsed.component
      if (component != null && component.packageName != packageName) return null
      parsed.selector = null
      parsed.`package` = packageName
      return parsed.addFlags(flags)
    }
    return Intent(Intent.ACTION_VIEW, Uri.parse(uri)).setPackage(packageName).addFlags(flags)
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
    val callerToken =
      PendingIntent.getBroadcast(
        context,
        0,
        Intent().setPackage(context.packageName),
        PendingIntent.FLAG_IMMUTABLE,
      )
    for (wardenPkg in orderedWardenPackages(context)) {
      if (runCatching { context.packageManager.getPackageInfo(wardenPkg, 0) }.isFailure) continue
      val intent =
        Intent(WARDEN_ACTION_PROTECTED_LAUNCH)
          .setPackage(wardenPkg)
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          .putExtra(WARDEN_EXTRA_PACKAGE, packageName)
          .putStringArrayListExtra(WARDEN_EXTRA_DEEP_LINKS, ArrayList(deepLinks))
          .putStringArrayListExtra(WARDEN_EXTRA_SCANNER_ACTIVITIES, ArrayList(activities))
          .putExtra(WARDEN_EXTRA_CALLER_TOKEN, callerToken)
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
