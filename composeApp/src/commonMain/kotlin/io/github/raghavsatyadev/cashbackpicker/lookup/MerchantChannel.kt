package io.github.raghavsatyadev.cashbackpicker.lookup

import io.github.raghavsatyadev.cashbackpicker.merchant.Category

/** The usual way to pay a merchant, used until the user picks another. */
object MerchantChannel {
  private val ONLINE_BRANDS =
    setOf(
      "amazon", "amazon_fresh", "flipkart", "flipkart_minutes", "swiggy_instamart", "swiggy", "zomato",
      "swiggy_genie", "blinkit", "zepto", "bigbasket", "milkbasket", "jiomart", "myntra", "ajio", "nykaa", "meesho",
      "tata_cliq", "makemytrip", "goibibo", "cleartrip", "ixigo", "easemytrip", "yatra", "irctc",
      "indigo", "air_india", "redbus", "uber", "ola", "rapido", "oyo", "bookmyshow", "district",
      "netflix", "hotstar", "spotify", "sony_liv", "cult_fit", "jio", "airtel", "vi", "bsnl", "act",
      "lic", "policybazaar", "dream11", "mpl", "urban_company", "pharmeasy", "tata_1mg", "netmeds",
    )

  fun defaultFor(entryId: String?, category: Category, mcc: String? = null): LookupMode =
    when {
      entryId != null && entryId in ONLINE_BRANDS -> LookupMode.ONLINE
      category == Category.UTILITIES || category == Category.INSURANCE -> LookupMode.ONLINE
      // A kind of shop rather than a brand.
      entryId == null && category in setOf(Category.TRAVEL, Category.TELECOM) -> LookupMode.ONLINE
      // The corner kirana takes a QR more readily than a card; an MCC search is about card spend.
      entryId == null && mcc == null && category == Category.GROCERY -> LookupMode.UPI_QR
      else -> LookupMode.POS
    }
}
