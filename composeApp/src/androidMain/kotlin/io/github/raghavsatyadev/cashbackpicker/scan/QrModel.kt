package io.github.raghavsatyadev.cashbackpicker.scan

import android.content.Context
import android.util.Log
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.vision.barcode.BarcodeScanning

private const val TAG = "QrModel"

/**
 * Asks Google Play services for the barcode model now, so it is there before the first scan. The
 * manifest meta-data only fetches it for Play Store installs, and this app is sideloaded. A no-op
 * once installed.
 */
internal fun requestQrModel(context: Context) {
  val scanner = BarcodeScanning.getClient()
  ModuleInstall.getClient(context.applicationContext)
    .installModules(ModuleInstallRequest.newBuilder().addApi(scanner).build())
    .addOnSuccessListener { Log.i(TAG, "barcode model installed=${it.areModulesAlreadyInstalled()}") }
    .addOnFailureListener { Log.w(TAG, "barcode model request failed", it) }
    .addOnCompleteListener { scanner.close() }
}
