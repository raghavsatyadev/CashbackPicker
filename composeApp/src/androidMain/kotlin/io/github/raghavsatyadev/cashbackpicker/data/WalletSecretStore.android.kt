package io.github.raghavsatyadev.cashbackpicker.data

import io.github.raghavsatyadev.appkit.crypto.KeystoreSecretStore
import io.github.raghavsatyadev.appkit.crypto.SecretStore
import java.io.File
import org.koin.android.ext.koin.androidContext
import org.koin.core.scope.Scope

/** AES-256-GCM store for [WalletStore] (card list, last-4s, limits, dates), backed by Android Keystore. */
actual fun Scope.createWalletSecretStore(): SecretStore =
  KeystoreSecretStore(File(androidContext().noBackupFilesDir, "wallet-vault"), "cashbackpicker_wallet_v1")
