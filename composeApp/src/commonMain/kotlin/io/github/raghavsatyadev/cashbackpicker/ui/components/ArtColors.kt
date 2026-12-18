package io.github.raghavsatyadev.cashbackpicker.ui.components

import kotlin.math.abs

/** Card-art colours, kept pure (ARGB longs) so they can be host-tested. */
object ArtColors {
  /**
   * Hues (degrees) we never derive for issuer-fallback card art: the teal-green band, so a
   * generated card never blends into the Card Green (`#005D31`, ~152°) app chrome.
   */
  private val TEAL = 150f..200f

  /** `#RRGGBB` → opaque ARGB, or null when malformed. */
  fun parseHex(hex: String?): Long? {
    val clean = hex?.trim()?.removePrefix("#") ?: return null
    if (clean.length != 6 || clean.any { it !in "0123456789abcdefABCDEF" }) return null
    return 0xFF000000L or clean.toLong(16)
  }

  /**
   * The catalogue's colour when set; otherwise a stable colour from the issuer name. The same
   * issuer always gets the same hue, it is never teal, and it is dark enough for white text.
   */
  fun forCard(artColor: String?, issuer: String): Long = parseHex(artColor) ?: fromIssuer(issuer)

  fun fromIssuer(issuer: String): Long {
    var h = 0
    for (c in issuer.lowercase()) h = 31 * h + c.code
    var hue = (abs(h.toLong()) % 360).toFloat()
    if (hue in TEAL) hue = (hue + 60f) % 360f
    // Yellows and greens are bright at the same lightness, so darken until white text reads.
    var l = 0.32f
    var c = hsl(hue, 0.55f, l)
    while (contrast(c, 0xFFFFFFFFL) < 4.5 && l > 0.1f) {
      l -= 0.02f
      c = hsl(hue, 0.55f, l)
    }
    return c
  }

  /** HSL (hue in degrees, s and l in 0..1) to opaque ARGB. */
  fun hsl(h: Float, s: Float, l: Float): Long {
    val c = (1 - abs(2 * l - 1)) * s
    val hp = (h % 360f) / 60f
    val x = c * (1 - abs(hp % 2 - 1))
    val (r1, g1, b1) =
      when (hp.toInt()) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c)
        4 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
      }
    val m = l - c / 2
    fun ch(v: Float) = ((v + m) * 255f + 0.5f).toInt().coerceIn(0, 255).toLong()
    return 0xFF000000L or (ch(r1) shl 16) or (ch(g1) shl 8) or ch(b1)
  }

  /** WCAG relative luminance of an ARGB colour. */
  fun luminance(argb: Long): Double {
    fun lin(c: Long): Double {
      val v = c / 255.0
      return if (v <= 0.03928) v / 12.92 else kotlin.math.exp(2.4 * kotlin.math.ln((v + 0.055) / 1.055))
    }
    return 0.2126 * lin((argb shr 16) and 0xFF) + 0.7152 * lin((argb shr 8) and 0xFF) + 0.0722 * lin(argb and 0xFF)
  }

  /** WCAG contrast ratio between two colours. */
  fun contrast(a: Long, b: Long): Double {
    val la = luminance(a)
    val lb = luminance(b)
    return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
  }

  /** Hue in degrees of an ARGB colour. */
  fun hue(argb: Long): Float {
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val d = max - minOf(r, g, b)
    if (d == 0f) return 0f
    val h =
      when (max) {
        r -> ((g - b) / d) % 6
        g -> (b - r) / d + 2
        else -> (r - g) / d + 4
      } * 60f
    return if (h < 0) h + 360f else h
  }
}
