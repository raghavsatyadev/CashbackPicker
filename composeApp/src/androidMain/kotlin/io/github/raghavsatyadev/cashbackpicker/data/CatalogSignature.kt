package io.github.raghavsatyadev.cashbackpicker.data

import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * Checks the Worker's Ed25519 signature over the exact catalogue bytes. Uses the platform provider
 * when it has Ed25519 (API 33+ on most images) and the bundled [Ed25519] verifier otherwise.
 */
internal object CatalogSignature {
  // SubjectPublicKeyInfo prefix for a raw 32-byte Ed25519 key (OID 1.3.101.112).
  private val SPKI_PREFIX = byteArrayOf(0x30, 0x2a, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, 0x70, 0x03, 0x21, 0x00)

  fun verify(publicKeyB64: String, body: ByteArray, signatureB64: String): Boolean {
    val raw = runCatching { Base64.getDecoder().decode(publicKeyB64) }.getOrNull() ?: return false
    if (raw.size != 32) return false
    val sig = runCatching { Base64.getDecoder().decode(signatureB64.trim()) }.getOrNull() ?: return false
    if (sig.size != 64) return false
    val verifier =
      try {
        val key = KeyFactory.getInstance("Ed25519").generatePublic(X509EncodedKeySpec(SPKI_PREFIX + raw))
        Signature.getInstance("Ed25519").apply { initVerify(key) }
      } catch (_: GeneralSecurityException) {
        return Ed25519.verify(raw, body, sig)
      }
    return runCatching {
        verifier.update(body)
        verifier.verify(sig)
      }
      .getOrDefault(false)
  }
}
