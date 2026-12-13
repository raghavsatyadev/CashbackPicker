package io.github.raghavsatyadev.cashbackpicker.data.db

import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import org.koin.android.ext.koin.androidContext
import org.koin.core.scope.Scope

actual fun Scope.createCashbackDatabase(): CashbackDatabase {
  val appContext = androidContext().applicationContext
  val dbFile = appContext.getDatabasePath("cashbackpicker.db")
  return Room.databaseBuilder<CashbackDatabase>(
      context = appContext,
      name = dbFile.absolutePath,
    )
    .setDriver(BundledSQLiteDriver())
    .setQueryCoroutineContext(Dispatchers.IO)
    .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
    .build()
}
