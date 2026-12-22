package io.github.raghavsatyadev.cashbackpicker.data.db

import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import io.github.raghavsatyadev.appkit.database.EncryptedDatabaseDriver
import kotlinx.coroutines.Dispatchers
import org.koin.android.ext.koin.androidContext
import org.koin.core.scope.Scope

/** Encrypted with a key that stays in this phone's Keystore. Never rename it: the data is in it. */
private const val ENCRYPTED_DATABASE_NAME = "cashbackpicker_encrypted.db"

/** The unencrypted database of versions up to 0.2.2; the driver moves its data across, then deletes it. */
private const val PLAIN_DATABASE_NAME = "cashbackpicker.db"

private val MIGRATION_1_2 =
  object : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
      connection.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `catalog_meta` (
          `id` INTEGER NOT NULL,
          `version` INTEGER NOT NULL,
          `updatedOn` TEXT NOT NULL,
          `syncedAtMs` INTEGER NOT NULL,
          `appsJson` TEXT NOT NULL,
          `groupsJson` TEXT NOT NULL,
          `alertTemplatesJson` TEXT,
          `signatureB64` TEXT,
          PRIMARY KEY(`id`)
        )
        """.trimIndent()
      )
      connection.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `cards` (
          `id` TEXT NOT NULL,
          `sortOrder` INTEGER NOT NULL,
          `name` TEXT NOT NULL,
          `issuer` TEXT NOT NULL,
          `kind` TEXT NOT NULL,
          `network` TEXT NOT NULL,
          `portrait` INTEGER NOT NULL,
          `virtualOnly` INTEGER NOT NULL,
          `provider` TEXT,
          `groupId` TEXT,
          `variant` TEXT,
          `artColor` TEXT,
          `artAccentColor` TEXT,
          `artMotif` TEXT NOT NULL,
          `annualFee` REAL,
          `capPeriod` TEXT NOT NULL,
          `pointValueRupees` REAL,
          `pointProgramme` TEXT,
          `excludedJson` TEXT NOT NULL,
          `excludedMccsJson` TEXT NOT NULL,
          `excludedWhenMccUnknownJson` TEXT NOT NULL,
          `milestonesJson` TEXT NOT NULL,
          `sourceJson` TEXT,
          `custom` INTEGER NOT NULL,
          PRIMARY KEY(`id`)
        )
        """.trimIndent()
      )
      connection.execSQL("CREATE INDEX IF NOT EXISTS `index_cards_sortOrder` ON `cards` (`sortOrder`)")
      connection.execSQL("CREATE INDEX IF NOT EXISTS `index_cards_issuer` ON `cards` (`issuer`)")
      connection.execSQL("CREATE INDEX IF NOT EXISTS `index_cards_groupId` ON `cards` (`groupId`)")
      connection.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `reward_rules` (
          `id` TEXT NOT NULL,
          `cardId` TEXT NOT NULL,
          `ruleIndex` INTEGER NOT NULL,
          `ratePercent` REAL NOT NULL,
          `viaAppsJson` TEXT NOT NULL,
          `modesJson` TEXT NOT NULL,
          `categoriesJson` TEXT NOT NULL,
          `mccsJson` TEXT NOT NULL,
          `minAmount` REAL,
          `monthlyCap` REAL,
          `capMatchesOtherCashback` INTEGER NOT NULL,
          `capMultiplierOfOtherCashback` REAL,
          `capGroup` TEXT,
          `monthlyCapPercentOfLimit` REAL,
          `blockRupees` REAL,
          `tiersJson` TEXT NOT NULL,
          `tiersRetroactive` INTEGER NOT NULL,
          `note` TEXT,
          `sourceJson` TEXT,
          `lastVerified` TEXT,
          PRIMARY KEY(`id`),
          FOREIGN KEY(`cardId`) REFERENCES `cards`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
        )
        """.trimIndent()
      )
      connection.execSQL("CREATE INDEX IF NOT EXISTS `index_reward_rules_cardId_ruleIndex` ON `reward_rules` (`cardId`, `ruleIndex`)")
      connection.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `a2ui_templates` (
          `id` TEXT NOT NULL,
          `kind` TEXT NOT NULL,
          `cardId` TEXT NOT NULL,
          `schemaVersion` INTEGER NOT NULL,
          `payloadJson` TEXT NOT NULL,
          `updatedAtMs` INTEGER NOT NULL,
          PRIMARY KEY(`id`)
        )
        """.trimIndent()
      )
      connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_a2ui_templates_kind_cardId` ON `a2ui_templates` (`kind`, `cardId`)")
    }
  }

private val MIGRATION_2_3 =
  object : Migration(2, 3) {
    override suspend fun migrate(connection: SQLiteConnection) {
      connection.execSQL("ALTER TABLE `catalog_meta` ADD COLUMN `merchantsJson` TEXT NOT NULL DEFAULT '[]'")
    }
  }

private val MIGRATION_3_4 =
  object : Migration(3, 4) {
    override suspend fun migrate(connection: SQLiteConnection) {
      connection.execSQL("ALTER TABLE `reward_rules` ADD COLUMN `merchantIdsJson` TEXT NOT NULL DEFAULT '[]'")
      // A build without the column may hold a newer catalogue minus its merchantIds; fetch it again.
      connection.execSQL("UPDATE `catalog_meta` SET `version` = 20 WHERE `version` > 20")
    }
  }

private val MIGRATION_4_5 =
  object : Migration(4, 5) {
    override suspend fun migrate(connection: SQLiteConnection) {
      connection.execSQL("ALTER TABLE `cards` ADD COLUMN `availableNetworksJson` TEXT NOT NULL DEFAULT '[]'")
      connection.execSQL("ALTER TABLE `cards` ADD COLUMN `maxNetworks` INTEGER NOT NULL DEFAULT 1")
      connection.execSQL("ALTER TABLE `reward_rules` ADD COLUMN `networksJson` TEXT NOT NULL DEFAULT '[]'")
      // A build without the columns may hold a newer catalogue minus its network fields; fetch it again.
      connection.execSQL("UPDATE `catalog_meta` SET `version` = 22 WHERE `version` > 22")
    }
  }

private val MIGRATION_5_6 =
  object : Migration(5, 6) {
    override suspend fun migrate(connection: SQLiteConnection) {
      connection.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `catalog_diffs` (
          `key` TEXT NOT NULL,
          `fromVersion` INTEGER NOT NULL,
          `toVersion` INTEGER NOT NULL,
          `appliedAtMs` INTEGER NOT NULL,
          `payloadJson` TEXT NOT NULL,
          `signatureB64` TEXT NOT NULL,
          PRIMARY KEY(`key`)
        )
        """.trimIndent()
      )
      // 0 makes the next sync fetch the A2UI bundle once.
      connection.execSQL("ALTER TABLE `catalog_meta` ADD COLUMN `a2uiVersion` INTEGER NOT NULL DEFAULT 0")
      connection.execSQL("ALTER TABLE `catalog_meta` ADD COLUMN `a2uiSignatureB64` TEXT")
    }
  }

private val MIGRATION_6_7 =
  object : Migration(6, 7) {
    override suspend fun migrate(connection: SQLiteConnection) {
      connection.execSQL("ALTER TABLE `payments` ADD COLUMN `spendContextId` TEXT")
    }
  }

private val MIGRATION_7_8 =
  object : Migration(7, 8) {
    override suspend fun migrate(connection: SQLiteConnection) {
      connection.execSQL("ALTER TABLE `reward_rules` ADD COLUMN `excludedMerchantIdsJson` TEXT NOT NULL DEFAULT '[]'")
      // A build without the column may hold a newer catalogue minus its excludedMerchantIds; fetch it again.
      connection.execSQL("UPDATE `catalog_meta` SET `version` = 24 WHERE `version` > 24")
    }
  }

private val MIGRATION_8_9 =
  object : Migration(8, 9) {
    override suspend fun migrate(connection: SQLiteConnection) {
      connection.execSQL("ALTER TABLE `payments` ADD COLUMN `refunded` REAL NOT NULL DEFAULT 0")
    }
  }

private val MIGRATION_9_10 =
  object : Migration(9, 10) {
    override suspend fun migrate(connection: SQLiteConnection) {
      connection.execSQL("ALTER TABLE `payments` ADD COLUMN `missingAppId` TEXT")
      connection.execSQL("ALTER TABLE `payments` ADD COLUMN `missingAppReward` REAL")
    }
  }

private val MIGRATION_10_11 =
  object : Migration(10, 11) {
    override suspend fun migrate(connection: SQLiteConnection) {
      connection.execSQL("ALTER TABLE `catalog_meta` ADD COLUMN `tipsJson` TEXT NOT NULL DEFAULT '{}'")
      // A build without the column may hold a newer catalogue minus its tips; fetch it again.
      connection.execSQL("UPDATE `catalog_meta` SET `version` = 28 WHERE `version` > 28")
    }
  }

private val MIGRATION_11_12 =
  object : Migration(11, 12) {
    override suspend fun migrate(connection: SQLiteConnection) {
      connection.execSQL("ALTER TABLE `scan_checkpoints` ADD COLUMN `savedCount` INTEGER NOT NULL DEFAULT 0")
    }
  }

actual fun Scope.createCashbackDatabase(): CashbackDatabase {
  val appContext = androidContext().applicationContext
  val dbFile = appContext.getDatabasePath(ENCRYPTED_DATABASE_NAME)
  return Room.databaseBuilder<CashbackDatabase>(
      context = appContext,
      name = dbFile.absolutePath,
    )
    .addMigrations(
      MIGRATION_1_2,
      MIGRATION_2_3,
      MIGRATION_3_4,
      MIGRATION_4_5,
      MIGRATION_5_6,
      MIGRATION_6_7,
      MIGRATION_7_8,
      MIGRATION_8_9,
      MIGRATION_9_10,
      MIGRATION_10_11,
      MIGRATION_11_12,
    )
    // The copy keeps the old schema version, so the migrations above still run on it.
    .setDriver(
      EncryptedDatabaseDriver(
        appContext,
        plainFile = appContext.getDatabasePath(PLAIN_DATABASE_NAME),
      )
    )
    .setQueryCoroutineContext(Dispatchers.IO)
    .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
    .build()
}
