package io.github.raghavsatyadev.cashbackpicker.platform

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Opens a UPI app for scanning with a 3-step fallback chain:
 * 1. App-specific scanner deep link (only if resolved by the target package).
 * 2. Exported scanner activity component (only if resolved and exported).
 * 3. Normal launcher intent for the package.
 */
internal object UpiAppLauncher {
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

  fun openScannerOrApp(
    context: Context,
    packageName: String,
    scannerDeepLinks: List<String> = emptyList(),
    scannerActivities: List<String> = emptyList(),
  ): Boolean {
    val fallback = TARGETS[packageName]
    val deepLinks = (scannerDeepLinks + fallback?.deepLinks.orEmpty()).distinct()
    val activities = (scannerActivities + fallback?.activities.orEmpty()).distinct()

    // 1. Deep link first (server-synced first, then built-in fallback).
    for (uri in deepLinks) {
      val intent =
        Intent(Intent.ACTION_VIEW, Uri.parse(uri))
          .setPackage(packageName)
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      if (tryStart(context, intent, requireExported = false)) return true
    }
    // 2. Exported scanner activity second (server-synced first, then built-in fallback).
    for (activity in activities) {
      val intent =
        Intent()
          .setComponent(ComponentName(packageName, activity))
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      if (tryStart(context, intent, requireExported = true)) return true
    }
    // 3. Normal launcher open third.
    val launch = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
    return runCatching { context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
  }

  private fun tryStart(context: Context, intent: Intent, requireExported: Boolean): Boolean {
    val resolved = context.packageManager.resolveActivity(intent, 0) ?: return false
    if (requireExported && !resolved.activityInfo.exported) return false
    return runCatching { context.startActivity(intent) }.isSuccess
  }
}
