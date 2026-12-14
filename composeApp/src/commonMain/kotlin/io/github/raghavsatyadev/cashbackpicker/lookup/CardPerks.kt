package io.github.raghavsatyadev.cashbackpicker.lookup

/** Offers on top of the reward rate, matched by card, brand and network. */
object CardPerks {
  private class Entry(
    val cardId: String,
    val merchantIds: Set<String>,
    val perk: CardPerk,
    /** Empty means any network of the card. */
    val networks: List<String> = emptyList(),
  )

  private val ENTRIES =
    listOf(
      // ICICI's BookMyShow page still shows a 2021 end date and names no District offer.
      Entry(
        "icici_sapphiro",
        setOf("bookmyshow", "district"),
        CardPerk("Buy 1 get 1 movies", "Free ticket up to ₹500, twice a month (once on dual cards). Check ICICI's terms.", verified = false),
      ),
      // BOBCARD Eterna leaflet and movie voucher PDF, read 2026-12-14; neither states an end date.
      Entry(
        "bob_eterna_rupay",
        setOf("district"),
        CardPerk("Buy 1 get 1 movies", "Second ticket up to ₹250 off on District, once a month, 2 tickets minimum."),
      ),
      Entry(
        "axis_my_zone",
        setOf("district"),
        CardPerk("Buy 1 get 1 movies", "BOGO on District movies, up to ₹200 a month."),
      ),
      Entry(
        "axis_my_zone",
        setOf("swiggy"),
        CardPerk("₹120 off Swiggy", "Twice a month on orders of ₹500 or more."),
      ),
    )

  fun matching(cardId: String, merchantId: String?, activeNetworks: List<String>): List<CardPerk> =
    ENTRIES.filter { e ->
        e.cardId == cardId &&
          merchantId != null &&
          merchantId in e.merchantIds &&
          (e.networks.isEmpty() || activeNetworks.any { a -> e.networks.any { it.equals(a, ignoreCase = true) } })
      }
      .map { it.perk }
}
