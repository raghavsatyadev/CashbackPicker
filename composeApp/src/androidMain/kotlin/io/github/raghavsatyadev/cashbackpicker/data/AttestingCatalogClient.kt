package io.github.raghavsatyadev.cashbackpicker.data

import android.security.keystore.KeyGenParameterSpec
import android.util.Log
import android.security.keystore.KeyProperties
import com.russhwolf.settings.Settings
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

actual fun createCatalogClient(config: CatalogConfig, settings: Settings): CatalogClient =
  AttestingCatalogClient(config, settings)

/**
 * Gets a 7-day token by attesting a fresh AndroidKeyStore key (challenge from the Worker baked
 * into the certificate), then fetches the catalogue and checks its Ed25519 signature. The token
 * and its expiry are the only things kept; requests carry no user data.
 */
internal class AttestingCatalogClient(private val config: CatalogConfig, private val settings: Settings) : CatalogClient {

  override suspend fun fetchManifest(): CatalogManifest? =
    withContext(Dispatchers.IO) {
      if (config.baseUrl.isBlank() || config.publicKey.isBlank()) return@withContext null
      var token = cachedToken() ?: attest() ?: return@withContext null
      var res = get("/v1/manifest", token)
      if (res.code == 401) {
        clearToken()
        token = attest() ?: return@withContext null
        res = get("/v1/manifest", token)
      }
      if (res.code != 200) return@withContext null
      runCatching { appJson.decodeFromString(CatalogManifest.serializer(), res.body.decodeToString()) }.getOrNull()
    }

  override suspend fun fetch(
    sinceVersion: Int,
    a2uiSinceVersion: Int,
    onStage: suspend (CatalogSyncStage) -> Unit,
  ): CatalogFetch = fetchSigned("/v1/catalog?since=$sinceVersion&a2uiSince=$a2uiSinceVersion", onStage)

  override suspend fun fetchRules(version: Int, onStage: suspend (CatalogSyncStage) -> Unit): CatalogFetch =
    fetchSigned("/v1/rules?v=$version", onStage)

  override suspend fun fetchRulesDelta(
    fromVersion: Int,
    toVersion: Int,
    onStage: suspend (CatalogSyncStage) -> Unit,
  ): CatalogFetch = fetchSigned("/v1/rules/diff?from=$fromVersion&to=$toVersion", onStage)

  override suspend fun fetchA2ui(version: Int, onStage: suspend (CatalogSyncStage) -> Unit): CatalogFetch =
    fetchSigned("/v1/a2ui?v=$version", onStage)

  private suspend fun fetchSigned(path: String, onStage: suspend (CatalogSyncStage) -> Unit): CatalogFetch =
    fetchInner(path, onStage).also {
      if (it is CatalogFetch.Failed) Log.w("CatalogSync", "fetch failed: ${it.reason}")
    }

  /** GETs [path] with the token and accepts the body only when its signature covers the exact bytes. */
  private suspend fun fetchInner(path: String, onStage: suspend (CatalogSyncStage) -> Unit): CatalogFetch =
    withContext(Dispatchers.IO) {
      if (config.baseUrl.isBlank() || config.publicKey.isBlank()) return@withContext CatalogFetch.Failed("not-configured")
      onStage(CatalogSyncStage.FETCHING)
      var token = cachedToken() ?: attest() ?: return@withContext CatalogFetch.Failed("attest")
      var res = get(path, token)
      if (res.code == 401) {
        clearToken()
        token = attest() ?: return@withContext CatalogFetch.Failed("attest")
        res = get(path, token)
      }
      when (res.code) {
        204 -> CatalogFetch.UpToDate
        200 -> {
          onStage(CatalogSyncStage.VERIFYING)
          val sig = res.headers["x-catalog-signature"] ?: return@withContext CatalogFetch.Failed("unsigned")
          if (CatalogSignature.verify(config.publicKey, res.body, sig)) {
            CatalogFetch.Fresh(res.body.decodeToString(), sig)
          } else {
            CatalogFetch.Failed("bad-signature")
          }
        }
        else -> CatalogFetch.Failed("http-${res.code}")
      }
    }

  private fun cachedToken(): String? {
    val token = settings.getStringOrNull(TOKEN_KEY) ?: return null
    val exp = settings.getLongOrNull(TOKEN_EXP_KEY) ?: return null
    // Renew a day early so a weekly job never lands on an expired token.
    return token.takeIf { exp - System.currentTimeMillis() > 24 * 3600_000L }
  }

  private fun clearToken() {
    settings.remove(TOKEN_KEY)
    settings.remove(TOKEN_EXP_KEY)
  }

  private fun attest(): String? {
    val ch = get("/v1/challenge", null).takeIf { it.code == 200 } ?: return null
    val challenge = appJson.decodeFromString(ChallengeResponse.serializer(), ch.body.decodeToString()).challenge
    val chain = attestedChain(Base64.getUrlDecoder().decode(challenge))
    val body = appJson.encodeToString(AttestRequest.serializer(), AttestRequest(chain, config.appVersion))
    val res = post("/v1/attest", body)
    if (res.code != 200) return null
    val t = appJson.decodeFromString(TokenResponse.serializer(), res.body.decodeToString())
    settings.putString(TOKEN_KEY, t.token)
    settings.putLong(TOKEN_EXP_KEY, t.expiresAt)
    return t.token
  }

  /** New EC key whose attestation certificate carries [challenge]; returns the chain, leaf first. */
  private fun attestedChain(challenge: ByteArray): List<String> {
    val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    if (ks.containsAlias(ALIAS)) ks.deleteEntry(ALIAS)
    val spec =
      KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN)
        .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
        .setDigests(KeyProperties.DIGEST_SHA256)
        .setAttestationChallenge(challenge)
        .build()
    KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore").apply { initialize(spec) }.generateKeyPair()
    val chain = ks.getCertificateChain(ALIAS) ?: throw IOException("no attestation chain")
    return chain.map { Base64.getEncoder().encodeToString(it.encoded) }
  }

  private class Res(val code: Int, val body: ByteArray, val headers: Map<String, String>)

  private fun get(path: String, token: String?) = request("GET", path, token, null)

  private fun post(path: String, json: String) = request("POST", path, null, json.encodeToByteArray())

  private fun request(method: String, path: String, token: String?, body: ByteArray?): Res {
    val conn = URL(config.baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection
    try {
      conn.requestMethod = method
      conn.connectTimeout = 15_000
      conn.readTimeout = 20_000
      conn.instanceFollowRedirects = false
      conn.setRequestProperty("User-Agent", "CashbackPicker/${config.appVersion}")
      conn.setRequestProperty("Accept", "application/json")
      token?.let { conn.setRequestProperty("Authorization", "Bearer $it") }
      if (body != null) {
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json")
        conn.outputStream.use { it.write(body) }
      }
      val code = conn.responseCode
      val stream = if (code >= 400) conn.errorStream else conn.inputStream
      val bytes = stream?.use { it.readBytes() } ?: ByteArray(0)
      val headers = conn.headerFields.filterKeys { it != null }.mapKeys { it.key.lowercase() }.mapValues { it.value.first() }
      return Res(code, bytes, headers)
    } finally {
      conn.disconnect()
    }
  }

  @Serializable private class ChallengeResponse(val challenge: String)

  @Serializable private class AttestRequest(val chain: List<String>, val appVersion: String)

  @Serializable private class TokenResponse(val token: String, val expiresAt: Long)

  private companion object {
    const val ALIAS = "catalog-attestation"
    const val TOKEN_KEY = "catalog.token.v1"
    const val TOKEN_EXP_KEY = "catalog.token.exp.v1"
  }
}
