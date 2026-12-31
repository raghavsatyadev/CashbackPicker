package io.github.raghavsatyadev.cashbackpicker.data

import io.github.raghavsatyadev.appkit.crypto.KeystoreSecretStore
import io.github.raghavsatyadev.appkit.crypto.SecretStore
import java.io.File
import org.koin.android.ext.koin.androidContext
import org.koin.core.scope.Scope

/** AES-256-GCM with a key that never leaves the Android Keystore; the files are left out of every device backup. */
actual fun Scope.createCardSecretStore(): SecretStore =
  KeystoreSecretStore(File(androidContext().noBackupFilesDir, "card-vault"), "cashbackpicker_card_vault_v1")
