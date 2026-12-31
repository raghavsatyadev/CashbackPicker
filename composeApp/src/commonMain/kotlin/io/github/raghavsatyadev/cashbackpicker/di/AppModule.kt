package io.github.raghavsatyadev.cashbackpicker.di

import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.cashbackpicker.data.BackupService
import io.github.raghavsatyadev.cashbackpicker.data.CardVault
import io.github.raghavsatyadev.cashbackpicker.data.createCardSecretStore
import io.github.raghavsatyadev.cashbackpicker.data.ExportRunner
import io.github.raghavsatyadev.cashbackpicker.data.RestoreRunner
import io.github.raghavsatyadev.cashbackpicker.data.CatalogClient
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSync
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncTrigger
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.data.SettingsTransfer
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.data.createWalletSecretStore
import io.github.raghavsatyadev.cashbackpicker.data.createCatalogClient
import io.github.raghavsatyadev.cashbackpicker.data.createCatalogSyncTrigger
import io.github.raghavsatyadev.cashbackpicker.data.db.CashbackDatabase
import io.github.raghavsatyadev.cashbackpicker.data.db.createCashbackDatabase
import io.github.raghavsatyadev.cashbackpicker.reminders.ReminderLog
import io.github.raghavsatyadev.cashbackpicker.track.AlertFeedbackStore
import io.github.raghavsatyadev.cashbackpicker.track.GmailPdfAttachmentProcessor
import io.github.raghavsatyadev.cashbackpicker.track.GmailSync
import io.github.raghavsatyadev.cashbackpicker.track.LockedStatements
import io.github.raghavsatyadev.cashbackpicker.track.StatementCards
import io.github.raghavsatyadev.cashbackpicker.track.StatementUnlocker
import io.github.raghavsatyadev.cashbackpicker.track.MailClient
import io.github.raghavsatyadev.cashbackpicker.track.PasswordTester
import io.github.raghavsatyadev.cashbackpicker.track.StatementSamples
import io.github.raghavsatyadev.cashbackpicker.track.PendingStore
import io.github.raghavsatyadev.cashbackpicker.track.ScanCoordinator
import io.github.raghavsatyadev.cashbackpicker.track.ScanPlatformDriver
import io.github.raghavsatyadev.cashbackpicker.track.StatementPasswordStore
import io.github.raghavsatyadev.cashbackpicker.track.Tracker
import io.github.raghavsatyadev.cashbackpicker.track.createMailClient
import io.github.raghavsatyadev.cashbackpicker.track.createScanPlatformDriver
import io.github.raghavsatyadev.cashbackpicker.track.createStatementPasswordStore
import io.github.raghavsatyadev.cashbackpicker.ui.history.HistoryViewModel
import io.github.raghavsatyadev.cashbackpicker.ui.home.HomeViewModel
import io.github.raghavsatyadev.cashbackpicker.ui.insights.InsightsViewModel
import io.github.raghavsatyadev.cashbackpicker.ui.lookup.LookupViewModel
import io.github.raghavsatyadev.cashbackpicker.ui.onboarding.OnboardingViewModel
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.RecommendViewModel
import io.github.raghavsatyadev.cashbackpicker.ui.settings.SettingsViewModel
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.CardDetailViewModel
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.CardVaultViewModel
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.WalletViewModel
import io.github.raghavsatyadev.cashbackpicker.ui.whatif.WhatIfViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
  single<Settings> { Settings() }
  single<CashbackDatabase> { createCashbackDatabase() }
  single { get<CashbackDatabase>().paymentDao() }
  single { get<CashbackDatabase>().alertEvidenceDao() }
  single { get<CashbackDatabase>().scanCheckpointDao() }
  single { get<CashbackDatabase>().catalogDao() }
  single { WalletStore(get(), createWalletSecretStore()) }
  single { PaymentLog(get(), get()) }
  single { CatalogRepository(get(), get(), get<WalletStore>().wallet) }
  // CatalogConfig comes from the app module (BuildConfig URL + public key).
  single<CatalogClient> { createCatalogClient(get(), get()) }
  single { CatalogSync(get<CatalogClient>(), get<CatalogRepository>()) }
  single<CatalogSyncTrigger> { createCatalogSyncTrigger() }
  single { SettingsStore(get()) }
  single { PendingStore(get()) }
  single { AlertFeedbackStore(get()) }
  single { ReminderLog(get()) }
  single { Tracker(get(), get(), get(), get(), get(), get(), get()) }
  single<StatementPasswordStore> { createStatementPasswordStore() }
  // At start: it wipes the details of a card the moment it leaves the wallet, on any screen.
  single(createdAtStart = true) { CardVault(createCardSecretStore(), get<WalletStore>().wallet) }
  single<MailClient> { createMailClient(get(), get()) }
  single { LockedStatements(get()) }
  single { StatementCards(get(), get()) }
  single { StatementSamples(get()) }
  single { GmailPdfAttachmentProcessor(get(), get(), get(), get(), get(), get()) }
  single { PasswordTester(get(), get(), get()) }
  single { StatementUnlocker(get(), get(), get(), get(), get(), get()) }
  single { GmailSync(get(), get(), get(), get(), get()) }
  single<ScanPlatformDriver> { createScanPlatformDriver() }
  single { ScanCoordinator(get(), get(), get()) }
  single { BackupService(get(), get(), get(), get(), get(), get(), get()) }
  single { ExportRunner(get()) }
  single { RestoreRunner(get()) }
  single { SettingsTransfer(get(), get()) }
  viewModel { params -> RecommendViewModel(params.get(), params.get(), get(), get(), get(), get(), get()) }
  viewModel { HomeViewModel(get(), get(), get(), get(), get()) }
  viewModel { WalletViewModel(get(), get(), get()) }
  viewModel { params -> CardDetailViewModel(params.get(), get(), get(), get(), get(), get(), get(), get()) }
  viewModel { CardVaultViewModel(get()) }
  viewModel { WhatIfViewModel(get(), get(), get()) }
  viewModel { HistoryViewModel(get(), get(), get(), get()) }
  viewModel { InsightsViewModel(get(), get(), get(), get()) }
  viewModel { SettingsViewModel(get()) }
  viewModel { params -> LookupViewModel(get(), get(), get(), params.getOrNull()) }
  viewModel { OnboardingViewModel(get(), get(), get()) }
}
