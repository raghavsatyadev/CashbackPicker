package io.github.raghavsatyadev.cashbackpicker.lookup

import io.github.raghavsatyadev.cashbackpicker.rules.CatalogTips

/** Offers on top of the reward rate, matched by card, brand and network. */
object CardPerks {
  fun matching(tips: CatalogTips, cardId: String, merchantId: String?, activeNetworks: List<String>): List<CardPerk> =
    tips.perks
      .filter { e ->
        e.cardId == cardId &&
          merchantId != null &&
          merchantId in e.merchantIds &&
          (e.networks.isEmpty() || activeNetworks.any { a -> e.networks.any { it.equals(a, ignoreCase = true) } })
      }
      .map { CardPerk(it.title, it.detail, it.verified) }
}
