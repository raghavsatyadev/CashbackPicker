package io.github.raghavsatyadev.cashbackpicker.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {
  @Query("SELECT * FROM catalog_meta WHERE id = 1 LIMIT 1")
  fun observeMeta(): Flow<CatalogMetaEntity?>

  @Query("SELECT * FROM catalog_meta WHERE id = 1 LIMIT 1")
  suspend fun getMeta(): CatalogMetaEntity?

  @Query("SELECT * FROM cards ORDER BY sortOrder ASC")
  suspend fun getAllCards(): List<CardEntity>

  @Query("SELECT * FROM reward_rules ORDER BY cardId ASC, ruleIndex ASC")
  suspend fun getAllRules(): List<RewardRuleEntity>

  @Query("SELECT * FROM a2ui_templates")
  suspend fun getAllTemplates(): List<A2uiTemplateEntity>

  @Query("SELECT * FROM a2ui_templates WHERE kind = :kind AND cardId = :cardId LIMIT 1")
  suspend fun getTemplate(kind: String, cardId: String): A2uiTemplateEntity?

  @Upsert
  suspend fun upsertMeta(meta: CatalogMetaEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertCards(cards: List<CardEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertRules(rules: List<RewardRuleEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertTemplates(templates: List<A2uiTemplateEntity>)

  @Query("DELETE FROM reward_rules")
  suspend fun deleteAllRules()

  @Query("DELETE FROM cards")
  suspend fun deleteAllCards()

  @Query("DELETE FROM a2ui_templates")
  suspend fun deleteAllTemplates()

  @Query("DELETE FROM catalog_meta")
  suspend fun deleteMeta()

  /**
   * Atomically replaces the entire persisted catalogue in a single SQLite transaction. If any step
   * fails, SQLite rolls back so the last known good catalogue stays intact.
   */
  @Transaction
  suspend fun replaceCatalog(
    meta: CatalogMetaEntity,
    cards: List<CardEntity>,
    rules: List<RewardRuleEntity>,
    templates: List<A2uiTemplateEntity>,
  ) {
    deleteAllRules()
    deleteAllCards()
    deleteAllTemplates()
    upsertMeta(meta)
    insertCards(cards)
    insertRules(rules)
    if (templates.isNotEmpty()) insertTemplates(templates)
  }
}
