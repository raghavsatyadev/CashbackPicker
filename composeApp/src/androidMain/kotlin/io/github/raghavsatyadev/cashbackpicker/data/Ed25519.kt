package io.github.raghavsatyadev.cashbackpicker.data

import java.math.BigInteger
import java.security.MessageDigest

/**
 * Ed25519 signature check (RFC 8032 §5.1.7, cofactorless) in plain BigInteger arithmetic, for
 * devices whose platform provider lacks Ed25519 (before API 33, and some emulator images). Slow
 * next to a native verifier, but it runs once per weekly catalogue download. Verify only; no
 * secrets pass through here, so constant time does not matter.
 */
internal object Ed25519 {
  private val P = BigInteger.ONE.shiftLeft(255) - BigInteger.valueOf(19)
  private val L = BigInteger.ONE.shiftLeft(252) + BigInteger("27742317777372353535851937790883648493")
  private val D = BigInteger.valueOf(-121665).mod(P) * BigInteger.valueOf(121666).modInverse(P) % P
  private val SQRT_M1 = BigInteger.valueOf(2).modPow((P - BigInteger.ONE).shiftRight(2), P)
  private val TWO = BigInteger.valueOf(2) // BigInteger.TWO is API 33+

  /** Extended coordinates (X, Y, Z, T) with x = X/Z, y = Y/Z, xy = T/Z. */
  private class Pt(val x: BigInteger, val y: BigInteger, val z: BigInteger, val t: BigInteger)

  private val IDENTITY = Pt(BigInteger.ZERO, BigInteger.ONE, BigInteger.ONE, BigInteger.ZERO)
  private val BASE: Pt = run {
    val y = BigInteger.valueOf(4) * BigInteger.valueOf(5).modInverse(P) % P
    val x = recoverX(y, 0)!!
    Pt(x, y, BigInteger.ONE, x * y % P)
  }

  fun verify(publicKey: ByteArray, message: ByteArray, signature: ByteArray): Boolean {
    if (publicKey.size != 32 || signature.size != 64) return false
    val a = decodePoint(publicKey) ?: return false
    val rBytes = signature.copyOfRange(0, 32)
    val r = decodePoint(rBytes) ?: return false
    val s = littleEndian(signature.copyOfRange(32, 64))
    if (s >= L) return false
    val h =
      MessageDigest.getInstance("SHA-512").run {
        update(rBytes)
        update(publicKey)
        update(message)
        littleEndian(digest()).mod(L)
      }
    return equal(mul(s, BASE), add(r, mul(h, a)))
  }

  private fun add(p: Pt, q: Pt): Pt {
    val a = (p.y - p.x) * (q.y - q.x) % P
    val b = (p.y + p.x) * (q.y + q.x) % P
    val c = TWO * p.t * q.t * D % P
    val d = TWO * p.z * q.z % P
    val e = b - a
    val f = d - c
    val g = d + c
    val h = b + a
    return Pt(e * f % P, g * h % P, f * g % P, e * h % P)
  }

  private fun mul(scalar: BigInteger, point: Pt): Pt {
    var q = IDENTITY
    var p = point
    for (i in 0 until scalar.bitLength()) {
      if (scalar.testBit(i)) q = add(q, p)
      p = add(p, p)
    }
    return q
  }

  private fun equal(p: Pt, q: Pt): Boolean =
    (p.x * q.z - q.x * p.z).mod(P).signum() == 0 && (p.y * q.z - q.y * p.z).mod(P).signum() == 0

  private fun decodePoint(bytes: ByteArray): Pt? {
    val le = bytes.copyOf()
    val sign = (le[31].toInt() shr 7) and 1
    le[31] = (le[31].toInt() and 0x7f).toByte()
    val y = littleEndian(le)
    if (y >= P) return null
    val x = recoverX(y, sign) ?: return null
    return Pt(x, y, BigInteger.ONE, x * y % P)
  }

  private fun recoverX(y: BigInteger, sign: Int): BigInteger? {
    val yy = y * y % P
    val x2 = (yy - BigInteger.ONE) * (D * yy + BigInteger.ONE).modInverse(P) % P
    if (x2.signum() == 0) return if (sign == 1) null else BigInteger.ZERO
    var x = x2.modPow((P + BigInteger.valueOf(3)).shiftRight(3), P)
    if ((x * x - x2).mod(P).signum() != 0) x = x * SQRT_M1 % P
    if ((x * x - x2).mod(P).signum() != 0) return null
    if (x.testBit(0) != (sign == 1)) x = P - x
    return x
  }

  private fun littleEndian(bytes: ByteArray): BigInteger = BigInteger(1, bytes.reversedArray())
}
