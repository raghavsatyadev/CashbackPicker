package io.github.raghavsatyadev.cashbackpicker.data

/**
 * Where the catalogue server lives, the app version it is told, and the raw Ed25519 public key
 * (base64) that signs catalogue bodies. Set per build by the app module from BuildConfig.
 */
data class CatalogConfig(val baseUrl: String, val appVersion: String, val publicKey: String = "")
