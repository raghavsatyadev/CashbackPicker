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

  @Query("DELETE FROM reward_rules WHERE cardId IN (:cardIds)")
  suspend fun deleteRulesFor(cardIds: List<String>)

  @Query("DELETE FROM cards WHERE id IN (:ids)")
  suspend fun deleteCards(ids: List<String>)

  /** An update, never a REPLACE insert: that would cascade-delete the card's rules. */
  @Query("UPDATE cards SET sortOrder = :sortOrder WHERE id = :id")
  suspend fun setSortOrder(id: String, sortOrder: Int)

  @Query("UPDATE catalog_meta SET a2uiVersion = :a2uiVersion, a2uiSignatureB64 = :signatureB64 WHERE id = 1")
  suspend fun setA2uiMeta(a2uiVersion: Int, signatureB64: String?)

  @Upsert
  suspend fun upsertDiff(diff: CatalogDiffEntity)

  @Query("SELECT * FROM catalog_diffs WHERE `key` = :key LIMIT 1")
  suspend fun getCachedDiff(key: String): CatalogDiffEntity?

  @Query("SELECT * FROM catalog_diffs ORDER BY appliedAtMs DESC LIMIT :limit")
  suspend fun recentDiffs(limit: Int): List<CatalogDiffEntity>

  @Query("DELETE FROM catalog_diffs WHERE `key` NOT IN (SELECT `key` FROM catalog_diffs ORDER BY appliedAtMs DESC LIMIT :keep)")
  suspend fun pruneDiffs(keep: Int)

  /** [meta] with the stored A2UI columns, which a rules update must not touch. */
  private suspend fun keepingA2ui(meta: CatalogMetaEntity): CatalogMetaEntity {
    val old = getMeta()
    return meta.copy(a2uiVersion = old?.a2uiVersion ?: 0, a2uiSignatureB64 = old?.a2uiSignatureB64)
  }

  /** Replaces the cards, rules and meta; `a2ui_templates` stays. */
  @Transaction
  suspend fun replaceRulesOnly(meta: CatalogMetaEntity, cards: List<CardEntity>, rules: List<RewardRuleEntity>) {
    val next = keepingA2ui(meta)
    deleteAllRules()
    deleteAllCards()
    upsertMeta(next)
    insertCards(cards)
    insertRules(rules)
  }

  /** Writes only what a rules delta touched, plus the new order; `a2ui_templates` stays. */
  @Transaction
  suspend fun applyRulesDelta(
    meta: CatalogMetaEntity,
    upsertCards: List<CardEntity>,
    upsertRules: List<RewardRuleEntity>,
    removeCardIds: List<String>,
    cardOrder: List<String>,
    diffEntity: CatalogDiffEntity,
  ) {
    val touched = removeCardIds + upsertCards.map { it.id }
    deleteRulesFor(touched)
    deleteCards(touched)
    insertCards(upsertCards)
    insertRules(upsertRules)
    cardOrder.forEachIndexed { index, id -> setSortOrder(id, index) }
    upsertMeta(keepingA2ui(meta))
    upsertDiff(diffEntity)
    pruneDiffs(KEPT_DIFFS)
  }

  /** Replaces the A2UI templates; cards and rules stay. Needs a stored catalogue. */
  @Transaction
  suspend fun replaceA2uiOnly(a2uiVersion: Int, a2uiSignatureB64: String?, templates: List<A2uiTemplateEntity>) {
    deleteAllTemplates()
    if (templates.isNotEmpty()) insertTemplates(templates)
    setA2uiMeta(a2uiVersion, a2uiSignatureB64)
  }

  companion object {
    const val KEPT_DIFFS = 10
  }
}
