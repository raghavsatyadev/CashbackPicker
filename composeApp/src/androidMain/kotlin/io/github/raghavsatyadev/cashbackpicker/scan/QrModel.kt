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
  val appContext = context.applicationContext
  val client = ModuleInstall.getClient(appContext)
  val scanner = BarcodeScanning.getClient()
  client
    .areModulesAvailable(scanner)
    .addOnSuccessListener { avail ->
      if (avail.areModulesAvailable()) {
        scanner.close()
      } else {
        client
          .installModules(ModuleInstallRequest.newBuilder().addApi(scanner).build())
          .addOnSuccessListener {
            Log.d(TAG, "barcode model installed=${it.areModulesAlreadyInstalled()}")
          }
          .addOnFailureListener { Log.d(TAG, "barcode model install unavailable: ${it.message}") }
          .addOnCompleteListener { scanner.close() }
      }
    }
    .addOnFailureListener {
      scanner.close()
      Log.d(TAG, "barcode module check skipped: ${it.message}")
    }
}
