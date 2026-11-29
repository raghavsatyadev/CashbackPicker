package io.github.raghavsatyadev.cashbackpicker.rules

import io.github.raghavsatyadev.cashbackpicker.platform.InstalledApp

object AppMatcher {
  /** Catalog app id to installed package, by known package first and launcher label second. */
  fun resolve(catalog: Catalog, installed: List<InstalledApp>): Map<String, String> {
    val out = LinkedHashMap<String, String>()
    for (app in catalog.apps) {
      val byPackage = installed.firstOrNull { it.packageName in app.packages }
      val byLabel =
        byPackage
          ?: installed.firstOrNull { inst ->
            val label = inst.label.lowercase()
            app.matchNames.any { label == it || label.startsWith("$it ") || label.contains(it) && it.length >= 5 }
          }
      if (byLabel != null) out[app.id] = byLabel.packageName
    }
    return out
  }
}
