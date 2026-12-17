package io.github.raghavsatyadev.cashbackpicker.merchant

/**
 * Built-in brands, so classification works before the first catalogue sync. A catalogue entry with the
 * same id replaces its seed. No VPAs here: a wrong handle is worse than none.
 */
object MerchantSeeds {
  val BUILTIN: List<MerchantEntry> =
    buildList {
      // Grocery
      seed("swiggy_instamart", Category.GROCERY, "swiggy instamart", "instamart")
      seed("blinkit", Category.GROCERY, "blinkit", "grofers")
      seed("zepto", Category.GROCERY, "zepto", "zeptonow", "kiranakart")
      seed("bigbasket", Category.GROCERY, "bigbasket", "big basket", "bbnow", "bb now")
      seed("milkbasket", Category.GROCERY, "milkbasket", "milk basket", "aaidea solutions")
      seed("amazon_fresh", Category.GROCERY, "amazon fresh")
      seed("flipkart_minutes", Category.GROCERY, "flipkart minutes", "flipkart grocery")
      seed("jiomart", Category.GROCERY, "jiomart", "jio mart")
      seed("dmart", Category.GROCERY, "dmart", "d mart", "avenue supermarts")
      seed("reliance_grocery", Category.GROCERY, "reliance fresh", "reliance smart")
      seed("more_retail", Category.GROCERY, "more retail", "more supermarket")
      seed("spencers", Category.GROCERY, "spencers")
      seed("natures_basket", Category.GROCERY, "natures basket")
      seed("ratnadeep", Category.GROCERY, "ratnadeep", "ratnadeep supermarket", "ratnadeep retail")
      seed("star_bazaar", Category.GROCERY, "star bazaar")
      // Dining
      seed("swiggy_dineout", Category.DINING, "swiggy dineout", "dineout")
      seed("eazydiner", Category.DINING, "eazydiner", "eazy diner")
      seed("swiggy", Category.DINING, "swiggy", "bundl technologies")
      seed("zomato", Category.DINING, "zomato")
      seed("dominos", Category.DINING, "dominos", "dominos pizza", "jubilant foodworks")
      seed("mcdonalds", Category.DINING, "mcdonalds", "mc donalds")
      seed("kfc", Category.DINING, "kfc")
      seed("burger_king", Category.DINING, "burger king")
      seed("pizza_hut", Category.DINING, "pizza hut", "pizzahut")
      seed("starbucks", Category.DINING, "starbucks")
      seed("haldirams", Category.DINING, "haldiram", "haldirams")
      seed("chaayos", Category.DINING, "chaayos")
      seed("third_wave", Category.DINING, "third wave coffee")
      // Shopping
      seed("amazon", Category.SHOPPING, "amazon")
      seed("flipkart", Category.SHOPPING, "flipkart")
      seed("myntra", Category.SHOPPING, "myntra")
      seed("ajio", Category.SHOPPING, "ajio")
      seed("nykaa", Category.SHOPPING, "nykaa")
      seed("meesho", Category.SHOPPING, "meesho")
      seed("tata_cliq", Category.SHOPPING, "tata cliq", "tatacliq")
      seed("ikea", Category.SHOPPING, "ikea")
      seed("decathlon", Category.SHOPPING, "decathlon")
      // Electronics
      seed("croma", Category.ELECTRONICS, "croma")
      seed("reliance_digital", Category.ELECTRONICS, "reliance digital")
      seed("vijay_sales", Category.ELECTRONICS, "vijay sales")
      // Travel
      seed("irctc", Category.TRAVEL, "irctc")
      seed("makemytrip", Category.TRAVEL, "makemytrip", "make my trip")
      seed("goibibo", Category.TRAVEL, "goibibo")
      seed("cleartrip", Category.TRAVEL, "cleartrip")
      seed("ixigo", Category.TRAVEL, "ixigo")
      seed("indigo", Category.TRAVEL, "indigo", "goindigo", "interglobe aviation")
      seed("air_india", Category.TRAVEL, "air india", "airindia")
      seed("uber", Category.TRAVEL, "uber", "uber rides", "uberrides")
      seed("ola", Category.TRAVEL, "ola", "ola cabs", "olacabs")
      seed("rapido", Category.TRAVEL, "rapido")
      seed("redbus", Category.TRAVEL, "redbus")
      // Fuel
      seed("indian_oil", Category.FUEL, "indian oil", "indianoil", "iocl")
      seed("bharat_petroleum", Category.FUEL, "bharat petroleum", "bpcl")
      seed("hindustan_petroleum", Category.FUEL, "hindustan petroleum", "hpcl")
      seed("jio_bp", Category.FUEL, "jio bp", "jiobp")
      seed("shell", Category.FUEL, "shell")
      seed("nayara", Category.FUEL, "nayara")
      // Telecom
      seed("jio", Category.TELECOM, "jio", "reliance jio")
      seed("airtel", Category.TELECOM, "airtel")
      seed("vi", Category.TELECOM, "vodafone", "vodafone idea", "vi recharge", "vi prepaid", "vi postpaid")
      seed("bsnl", Category.TELECOM, "bsnl")
      seed("act", Category.TELECOM, "act fibernet", "act broadband", "atria convergence")
      // Utilities
      seed("bescom", Category.UTILITIES, "bescom")
      seed("msedcl", Category.UTILITIES, "msedcl", "mahavitaran")
      seed("tata_power", Category.UTILITIES, "tata power")
      seed("adani_electricity", Category.UTILITIES, "adani electricity")
      seed("torrent_power", Category.UTILITIES, "torrent power")
      seed("tangedco", Category.UTILITIES, "tangedco", "tneb")
      seed("bses", Category.UTILITIES, "bses")
      seed("mahanagar_gas", Category.UTILITIES, "mahanagar gas")
      seed("igl", Category.UTILITIES, "igl", "indraprastha gas")
      // Financial
      seed("airtel_payments_bank", Category.FINANCIAL, "airtel payments bank")
      // Health
      seed("apollo", Category.HEALTH, "apollo pharmacy", "apollo hospitals", "apollo 247")
      seed("pharmeasy", Category.HEALTH, "pharmeasy")
      seed("tata_1mg", Category.HEALTH, "tata 1mg", "1mg")
      seed("netmeds", Category.HEALTH, "netmeds")
      seed("medplus", Category.HEALTH, "medplus")
      // Entertainment
      seed("bookmyshow", Category.ENTERTAINMENT, "bookmyshow", "book my show")
      seed("pvr_inox", Category.ENTERTAINMENT, "pvr", "inox", "pvr inox")
      seed("district", Category.ENTERTAINMENT, "district by zomato", "district movies", "zomato district")
      seed("netflix", Category.ENTERTAINMENT, "netflix")
      seed("hotstar", Category.ENTERTAINMENT, "hotstar", "jio hotstar", "jiohotstar")
      seed("spotify", Category.ENTERTAINMENT, "spotify")
      // Jewellery
      seed("tanishq", Category.JEWELLERY, "tanishq", "tanishq jewellery", "titan tanishq")
      seed("kalyan", Category.JEWELLERY, "kalyan jewellers", "kalyan jewellery")
      seed("malabar", Category.JEWELLERY, "malabar gold", "malabar gold and diamonds")
      // Insurance
      seed("lic", Category.INSURANCE, "lic", "life insurance corporation")
      seed("policybazaar", Category.INSURANCE, "policybazaar")
      // Gambling
      seed("dream11", Category.GAMBLING, "dream11")
      seed("mpl", Category.GAMBLING, "mpl")
      // Services
      seed("swiggy_genie", Category.SERVICES, "swiggy genie")
      seed("urban_company", Category.SERVICES, "urban company", "urbancompany")
    }

  private fun MutableList<MerchantEntry>.seed(id: String, category: Category, vararg names: String) {
    add(MerchantEntry(id, category, names.toList()))
  }
}
