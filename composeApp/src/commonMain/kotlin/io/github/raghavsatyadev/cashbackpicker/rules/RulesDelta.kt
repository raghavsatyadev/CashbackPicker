package io.github.raghavsatyadev.cashbackpicker.rules

import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantEntry
import io.github.raghavsatyadev.cashbackpicker.track.AlertTemplates
import kotlinx.serialization.Serializable

/**
 * The rules changes between two catalogue versions, from `GET /v1/rules/diff`. Built by
 * server/catalog-worker `src/delta.ts`. A null section is unchanged; A2UI templates travel apart.
 */
@Serializable
data class RulesDelta(
  val fromVersion: Int,
  val toVersion: Int,
  val updatedOn: String = "",
  /** Cards added or changed, whole. */
  val upsertCards: List<CardProduct> = emptyList(),
  val removeCardIds: List<String> = emptyList(),
  /** Every card id at [toVersion], in catalogue order. */
  val cardOrder: List<String>,
  val apps: List<PayApp>? = null,
  val groups: List<CardGroup>? = null,
  val alertTemplates: AlertTemplates? = null,
  val merchants: List<MerchantEntry>? = null,
  val tips: CatalogTips? = null,
) {
  /**
   * The catalogue at [toVersion]. Throws when [current] is not at [fromVersion] or the result would
   * not hold exactly the cards in [cardOrder]; the caller then downloads the whole rules bundle.
   */
  fun applyTo(current: Catalog): Catalog {
    require(current.version == fromVersion && toVersion > fromVersion) { "delta version" }
    val byId = current.cards.associateByTo(LinkedHashMap()) { it.id }
    removeCardIds.forEach { byId.remove(it) }
    upsertCards.forEach { byId[it.id] = it }
    require(cardOrder.isNotEmpty() && cardOrder.size == byId.size && cardOrder.toSet() == byId.keys) { "delta cards" }
    return current.copy(
      version = toVersion,
      updatedOn = updatedOn,
      cards = cardOrder.map { byId.getValue(it) },
      apps = apps ?: current.apps,
      groups = groups ?: current.groups,
      alertTemplates = alertTemplates ?: current.alertTemplates,
      merchants = merchants ?: current.merchants,
      tips = tips ?: current.tips,
    )
  }
}
