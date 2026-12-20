package io.github.raghavsatyadev.cashbackpicker.data.db

import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import org.koin.core.scope.Scope

@Database(
  entities = [
    PaymentEntity::class,
    AlertEvidenceEntity::class,
    ScanCheckpointEntity::class,
    CatalogMetaEntity::class,
    CardEntity::class,
    RewardRuleEntity::class,
    A2uiTemplateEntity::class,
    CatalogDiffEntity::class,
  ],
  version = 11,
)
@ConstructedBy(CashbackDatabaseConstructor::class)
abstract class CashbackDatabase : RoomDatabase() {
  abstract fun paymentDao(): PaymentDao

  abstract fun alertEvidenceDao(): AlertEvidenceDao

  abstract fun scanCheckpointDao(): ScanCheckpointDao

  abstract fun catalogDao(): CatalogDao
}

@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object CashbackDatabaseConstructor : RoomDatabaseConstructor<CashbackDatabase> {
  override fun initialize(): CashbackDatabase
}

expect fun Scope.createCashbackDatabase(): CashbackDatabase
