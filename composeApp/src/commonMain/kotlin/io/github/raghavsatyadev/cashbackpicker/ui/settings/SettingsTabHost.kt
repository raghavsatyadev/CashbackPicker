package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.runtime.Composable
import org.koin.compose.viewmodel.koinViewModel

/** Composes all Settings sections in their canonical order around [SettingsScreen]. */
@Composable
fun SettingsTabHost(
  onBack: () -> Unit,
  onEditWallet: () -> Unit,
  onRedoSetup: () -> Unit,
  onOpenStatementPasswords: () -> Unit,
) {
  UpdateSettings { updates ->
    BackupSettings { backup ->
      PayeeMemorySettings { payees ->
        MerchantDonateSettings { donate ->
          PayAppSettings { payApp ->
            SurfaceSettings { surfaces ->
              ReminderSettings { reminders ->
                TrackingSettings(onOpenStatementPasswords = onOpenStatementPasswords) { tracking ->
                  SettingsScreen(
                    koinViewModel(),
                    onBack = onBack,
                    onEditWallet = onEditWallet,
                    onRedoSetup = onRedoSetup,
                    extra = {
                      payApp()
                      tracking()
                      reminders()
                      surfaces()
                      payees()
                      donate()
                      backup()
                      updates()
                      diagnosticsSettings()
                    },
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}
