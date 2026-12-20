package io.github.raghavsatyadev.cashbackpicker.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import io.github.raghavsatyadev.cashbackpicker.a2ui.A2UI_SCHEMA_VERSION
import io.github.raghavsatyadev.cashbackpicker.a2ui.A2uiCardDetailTemplate
import io.github.raghavsatyadev.cashbackpicker.a2ui.A2uiCardFaceTemplate
import io.github.raghavsatyadev.cashbackpicker.a2ui.A2uiCatalogBundle
import io.github.raghavsatyadev.cashbackpicker.data.appJson
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantEntry
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.rules.CapPeriod
import io.github.raghavsatyadev.cashbackpicker.rules.CardGroup
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.CardMotif
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.CatalogTips
import io.github.raghavsatyadev.cashbackpicker.rules.Milestone
import io.github.raghavsatyadev.cashbackpicker.rules.PayApp
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import io.github.raghavsatyadev.cashbackpicker.rules.RateTier
import io.github.raghavsatyadev.cashbackpicker.rules.RewardRule
import io.github.raghavsatyadev.cashbackpicker.rules.Source
import io.github.raghavsatyadev.cashbackpicker.track.AlertTemplates
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

@Entity(tableName = "catalog_meta")
data class CatalogMetaEntity(
  @PrimaryKey val id: Int = SINGLETON_ID,
  val version: Int,
  val updatedOn: String,
  val syncedAtMs: Long,
  val appsJson: String,
  val groupsJson: String,
  val alertTemplatesJson: String?,
  val signatureB64: String?,
  @ColumnInfo(defaultValue = "'[]'") val merchantsJson: String = "[]",
  /** A2UI content version; [signatureB64] signs the rules (or delta), [a2uiSignatureB64] the templates. */
  @ColumnInfo(defaultValue = "0") val a2uiVersion: Int = 0,
  val a2uiSignatureB64: String? = null,
  @ColumnInfo(defaultValue = "'{}'") val tipsJson: String = "{}",
) {
  companion object {
    const val SINGLETON_ID = 1
  }
}

@Entity(
  tableName = "cards",
  indices = [
    Index(value = ["sortOrder"]),
    Index(value = ["issuer"]),
    Index(value = ["groupId"]),
  ],
)
data class CardEntity(
  @PrimaryKey val id: String,
  val sortOrder: Int,
  val name: String,
  val issuer: String,
  val kind: String,
  val network: String,
  val portrait: Boolean,
  val virtualOnly: Boolean,
  val provider: String?,
  val groupId: String?,
  val variant: String?,
  val artColor: String?,
  val artAccentColor: String?,
  val artMotif: String,
  val annualFee: Double?,
  val capPeriod: String,
  val pointValueRupees: Double?,
  val pointProgramme: String?,
  val excludedJson: String,
  val excludedMccsJson: String,
  val excludedWhenMccUnknownJson: String,
  val milestonesJson: String,
  val sourceJson: String?,
  val custom: Boolean,
  @ColumnInfo(defaultValue = "'[]'") val availableNetworksJson: String = "[]",
  @ColumnInfo(defaultValue = "1") val maxNetworks: Int = 1,
)

@Entity(
  tableName = "reward_rules",
  foreignKeys = [
    ForeignKey(
      entity = CardEntity::class,
      parentColumns = ["id"],
      childColumns = ["cardId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [Index(value = ["cardId", "ruleIndex"])],
)
data class RewardRuleEntity(
  @PrimaryKey val id: String,
  val cardId: String,
  val ruleIndex: Int,
  val ratePercent: Double,
  val viaAppsJson: String,
  val modesJson: String,
  val categoriesJson: String,
  val mccsJson: String,
  val minAmount: Double?,
  val monthlyCap: Double?,
  val capMatchesOtherCashback: Boolean,
  val capMultiplierOfOtherCashback: Double?,
  val capGroup: String?,
  val monthlyCapPercentOfLimit: Double?,
  val blockRupees: Double?,
  val tiersJson: String,
  val tiersRetroactive: Boolean,
  val note: String?,
  val sourceJson: String?,
  val lastVerified: String?,
  @ColumnInfo(defaultValue = "'[]'") val merchantIdsJson: String = "[]",
  @ColumnInfo(defaultValue = "'[]'") val excludedMerchantIdsJson: String = "[]",
  @ColumnInfo(defaultValue = "'[]'") val networksJson: String = "[]",
)

@Entity(
  tableName = "a2ui_templates",
  indices = [Index(value = ["kind", "cardId"], unique = true)],
)
data class A2uiTemplateEntity(
  @PrimaryKey val id: String,
  val kind: String,
  val cardId: String,
  val schemaVersion: Int,
  val payloadJson: String,
  val updatedAtMs: Long,
) {
  companion object {
    const val KIND_CARD_FACE = "CARD_FACE"
    const val KIND_CARD_DETAIL = "CARD_DETAIL"
  }
}

/** A signed rules delta this device applied, keyed `from->to`. */
@Entity(tableName = "catalog_diffs")
data class CatalogDiffEntity(
  @PrimaryKey val key: String,
  val fromVersion: Int,
  val toVersion: Int,
  val appliedAtMs: Long,
  val payloadJson: String,
  val signatureB64: String,
)

private val stringListSer = ListSerializer(String.serializer())
private val categoryListSer = ListSerializer(Category.serializer())
private val payModeListSer = ListSerializer(PayMode.serializer())
private val rateTierListSer = ListSerializer(RateTier.serializer())
private val milestoneListSer = ListSerializer(Milestone.serializer())
private val payAppListSer = ListSerializer(PayApp.serializer())
private val cardGroupListSer = ListSerializer(CardGroup.serializer())
private val merchantListSer = ListSerializer(MerchantEntry.serializer())

internal data class CatalogDbSnapshot(
  val meta: CatalogMetaEntity,
  val cards: List<CardEntity>,
  val rules: List<RewardRuleEntity>,
  val templates: List<A2uiTemplateEntity>,
)

internal fun Catalog.toDbSnapshot(syncedAtMs: Long, signatureB64: String?): CatalogDbSnapshot {
  val meta =
    CatalogMetaEntity(
      id = CatalogMetaEntity.SINGLETON_ID,
      version = version,
      updatedOn = updatedOn,
      syncedAtMs = syncedAtMs,
      appsJson = appJson.encodeToString(payAppListSer, apps),
      groupsJson = appJson.encodeToString(cardGroupListSer, groups),
      alertTemplatesJson = alertTemplates?.let { appJson.encodeToString(AlertTemplates.serializer(), it) },
      signatureB64 = signatureB64,
      merchantsJson = appJson.encodeToString(merchantListSer, merchants),
      a2uiVersion = a2uiVersion,
      tipsJson = appJson.encodeToString(CatalogTips.serializer(), tips),
    )
  val cardEntities = ArrayList<CardEntity>(cards.size)
  val ruleEntities = ArrayList<RewardRuleEntity>(cards.size * 2)
  cards.forEachIndexed { index, card ->
    cardEntities += card.toEntity(sortOrder = index)
    card.upiRules.forEachIndexed { ruleIndex, rule ->
      ruleEntities += rule.toEntity(cardId = card.id, ruleIndex = ruleIndex)
    }
  }
  return CatalogDbSnapshot(meta, cardEntities, ruleEntities, a2ui?.toTemplateEntities(syncedAtMs).orEmpty())
}

internal fun A2uiCatalogBundle.toTemplateEntities(syncedAtMs: Long): List<A2uiTemplateEntity> {
  val templateEntities = mutableListOf<A2uiTemplateEntity>()
  cardFaces.forEach { (cardId, tpl) ->
    templateEntities +=
      A2uiTemplateEntity(
        id = "${A2uiTemplateEntity.KIND_CARD_FACE}:$cardId",
        kind = A2uiTemplateEntity.KIND_CARD_FACE,
        cardId = cardId,
        schemaVersion = tpl.schemaVersion,
        payloadJson = appJson.encodeToString(A2uiCardFaceTemplate.serializer(), tpl),
        updatedAtMs = syncedAtMs,
      )
  }
  cardDetails.forEach { (cardId, tpl) ->
    templateEntities +=
      A2uiTemplateEntity(
        id = "${A2uiTemplateEntity.KIND_CARD_DETAIL}:$cardId",
        kind = A2uiTemplateEntity.KIND_CARD_DETAIL,
        cardId = cardId,
        schemaVersion = tpl.schemaVersion,
        payloadJson = appJson.encodeToString(A2uiCardDetailTemplate.serializer(), tpl),
        updatedAtMs = syncedAtMs,
      )
  }
  return templateEntities
}

internal fun assembleCatalogFromDb(
  meta: CatalogMetaEntity,
  cards: List<CardEntity>,
  rules: List<RewardRuleEntity>,
  templates: List<A2uiTemplateEntity>,
): Catalog {
  val rulesByCard = rules.groupBy { it.cardId }
  val domainCards =
    cards.sortedBy { it.sortOrder }.map { entity ->
      val cardRules = rulesByCard[entity.id].orEmpty().sortedBy { it.ruleIndex }.map { it.toDomain() }
      entity.toDomain(cardRules)
    }
  val apps = runCatching { appJson.decodeFromString(payAppListSer, meta.appsJson) }.getOrDefault(emptyList())
  val groups = runCatching { appJson.decodeFromString(cardGroupListSer, meta.groupsJson) }.getOrDefault(emptyList())
  val alertTemplates =
    meta.alertTemplatesJson?.let {
      runCatching { appJson.decodeFromString(AlertTemplates.serializer(), it) }.getOrNull()
    }
  val merchants = runCatching { appJson.decodeFromString(merchantListSer, meta.merchantsJson) }.getOrDefault(emptyList())
  val tips = runCatching { appJson.decodeFromString(CatalogTips.serializer(), meta.tipsJson) }.getOrDefault(CatalogTips())
  val faces = linkedMapOf<String, A2uiCardFaceTemplate>()
  val details = linkedMapOf<String, A2uiCardDetailTemplate>()
  templates.forEach { entity ->
    when (entity.kind) {
      A2uiTemplateEntity.KIND_CARD_FACE ->
        runCatching { appJson.decodeFromString(A2uiCardFaceTemplate.serializer(), entity.payloadJson) }
          .getOrNull()
          ?.let { faces[entity.cardId] = it }
      A2uiTemplateEntity.KIND_CARD_DETAIL ->
        runCatching { appJson.decodeFromString(A2uiCardDetailTemplate.serializer(), entity.payloadJson) }
          .getOrNull()
          ?.let { details[entity.cardId] = it }
    }
  }
  val bundle =
    if (faces.isEmpty() && details.isEmpty()) null
    else A2uiCatalogBundle(schemaVersion = A2UI_SCHEMA_VERSION, cardFaces = faces, cardDetails = details)
  return Catalog(
    version = meta.version,
    updatedOn = meta.updatedOn,
    cards = domainCards,
    apps = apps,
    alertTemplates = alertTemplates,
    groups = groups,
    a2ui = bundle,
    merchants = merchants,
    a2uiVersion = meta.a2uiVersion,
    tips = tips,
  )
}

private fun CardProduct.toEntity(sortOrder: Int): CardEntity =
  CardEntity(
    id = id,
    sortOrder = sortOrder,
    name = name,
    issuer = issuer,
    kind = kind.name,
    network = network,
    portrait = portrait,
    virtualOnly = virtualOnly,
    provider = provider,
    groupId = group,
    variant = variant,
    artColor = artColor,
    artAccentColor = artAccentColor,
    artMotif = artMotif.name,
    annualFee = annualFee,
    capPeriod = capPeriod.name,
    pointValueRupees = pointValueRupees,
    pointProgramme = pointProgramme,
    excludedJson = appJson.encodeToString(categoryListSer, excluded),
    excludedMccsJson = appJson.encodeToString(stringListSer, excludedMccs),
    excludedWhenMccUnknownJson = appJson.encodeToString(categoryListSer, excludedWhenMccUnknown),
    milestonesJson = appJson.encodeToString(milestoneListSer, milestones),
    sourceJson = source?.let { appJson.encodeToString(Source.serializer(), it) },
    custom = custom,
    availableNetworksJson = appJson.encodeToString(stringListSer, availableNetworks),
    maxNetworks = maxNetworks,
  )

private fun CardEntity.toDomain(rules: List<RewardRule>): CardProduct =
  CardProduct(
    id = id,
    name = name,
    issuer = issuer,
    upiRules = rules,
    excluded = runCatching { appJson.decodeFromString(categoryListSer, excludedJson) }.getOrDefault(emptyList()),
    excludedMccs = runCatching { appJson.decodeFromString(stringListSer, excludedMccsJson) }.getOrDefault(emptyList()),
    excludedWhenMccUnknown =
      runCatching { appJson.decodeFromString(categoryListSer, excludedWhenMccUnknownJson) }.getOrDefault(emptyList()),
    source = sourceJson?.let { runCatching { appJson.decodeFromString(Source.serializer(), it) }.getOrNull() },
    annualFee = annualFee,
    milestones = runCatching { appJson.decodeFromString(milestoneListSer, milestonesJson) }.getOrDefault(emptyList()),
    artColor = artColor,
    artAccentColor = artAccentColor,
    artMotif = CardMotif.entries.firstOrNull { it.name == artMotif } ?: CardMotif.CLASSIC,
    capPeriod = CapPeriod.entries.firstOrNull { it.name == capPeriod } ?: CapPeriod.MONTH,
    pointValueRupees = pointValueRupees,
    pointProgramme = pointProgramme,
    network = network,
    availableNetworks =
      runCatching { appJson.decodeFromString(stringListSer, availableNetworksJson) }.getOrDefault(emptyList()),
    maxNetworks = maxNetworks,
    kind = CardKind.entries.firstOrNull { it.name == kind } ?: CardKind.CREDIT,
    portrait = portrait,
    virtualOnly = virtualOnly,
    provider = provider,
    custom = custom,
    group = groupId,
    variant = variant,
  )

private fun RewardRule.toEntity(cardId: String, ruleIndex: Int): RewardRuleEntity =
  RewardRuleEntity(
    id = "$cardId#$ruleIndex",
    cardId = cardId,
    ruleIndex = ruleIndex,
    ratePercent = ratePercent,
    viaAppsJson = appJson.encodeToString(stringListSer, viaApps),
    modesJson = appJson.encodeToString(payModeListSer, modes),
    categoriesJson = appJson.encodeToString(categoryListSer, categories),
    mccsJson = appJson.encodeToString(stringListSer, mccs),
    merchantIdsJson = appJson.encodeToString(stringListSer, merchantIds),
    excludedMerchantIdsJson = appJson.encodeToString(stringListSer, excludedMerchantIds),
    networksJson = appJson.encodeToString(stringListSer, networks),
    minAmount = minAmount,
    monthlyCap = monthlyCap,
    capMatchesOtherCashback = capMatchesOtherCashback,
    capMultiplierOfOtherCashback = capMultiplierOfOtherCashback,
    capGroup = capGroup,
    monthlyCapPercentOfLimit = monthlyCapPercentOfLimit,
    blockRupees = blockRupees,
    tiersJson = appJson.encodeToString(rateTierListSer, tiers),
    tiersRetroactive = tiersRetroactive,
    note = note,
    sourceJson = source?.let { appJson.encodeToString(Source.serializer(), it) },
    lastVerified = lastVerified,
  )

private fun RewardRuleEntity.toDomain(): RewardRule =
  RewardRule(
    ratePercent = ratePercent,
    viaApps = runCatching { appJson.decodeFromString(stringListSer, viaAppsJson) }.getOrDefault(emptyList()),
    modes = runCatching { appJson.decodeFromString(payModeListSer, modesJson) }.getOrDefault(RewardRule.UPI_MODES),
    categories = runCatching { appJson.decodeFromString(categoryListSer, categoriesJson) }.getOrDefault(emptyList()),
    minAmount = minAmount,
    monthlyCap = monthlyCap,
    capMatchesOtherCashback = capMatchesOtherCashback,
    capMultiplierOfOtherCashback = capMultiplierOfOtherCashback,
    note = note,
    source = sourceJson?.let { runCatching { appJson.decodeFromString(Source.serializer(), it) }.getOrNull() },
    lastVerified = lastVerified,
    tiers = runCatching { appJson.decodeFromString(rateTierListSer, tiersJson) }.getOrDefault(emptyList()),
    tiersRetroactive = tiersRetroactive,
    blockRupees = blockRupees,
    mccs = runCatching { appJson.decodeFromString(stringListSer, mccsJson) }.getOrDefault(emptyList()),
    merchantIds = runCatching { appJson.decodeFromString(stringListSer, merchantIdsJson) }.getOrDefault(emptyList()),
    excludedMerchantIds =
      runCatching { appJson.decodeFromString(stringListSer, excludedMerchantIdsJson) }.getOrDefault(emptyList()),
    capGroup = capGroup,
    monthlyCapPercentOfLimit = monthlyCapPercentOfLimit,
    networks = runCatching { appJson.decodeFromString(stringListSer, networksJson) }.getOrDefault(emptyList()),
  )
