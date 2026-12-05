package io.github.raghavsatyadev.cashbackpicker.track

/**
 * Decides whether a bank mail's From domain is backed by the mail system. A spoofed From header
 * is easy to forge; a signature or SPF pass for that domain (or a subdomain of it) is not.
 *
 * Accepts `dkim=pass header.d=<domain>` or `spf=pass smtp.mailfrom=<address in domain>`, read from
 * the `Authentication-Results` header. Anything else, including a missing header, is unverified.
 */
object MailAuth {
  private val dkimDomain = Regex("""header\.d=<?@?([^\s;>]+)""", RegexOption.IGNORE_CASE)
  private val spfMailFrom = Regex("""smtp\.mailfrom=<?([^\s;>]*)""", RegexOption.IGNORE_CASE)

  fun verifies(authResults: String?, from: String): Boolean {
    val base = fromDomain(from) ?: return false
    val header = authResults ?: return false
    return header.split(';').map { it.trim() }.any { clause ->
      when {
        clause.startsWith("dkim=pass", ignoreCase = true) ->
          dkimDomain.find(clause)?.groupValues?.get(1)?.let { inDomain(it, base) } == true
        clause.startsWith("spf=pass", ignoreCase = true) ->
          spfMailFrom.find(clause)?.groupValues?.get(1)?.let { mf -> fromDomain(mf)?.let { inDomain(it, base) } } == true
        else -> false
      }
    }
  }

  /** Domain of the address in a From value such as `HDFC Bank <alerts@hdfcbank.net>`. */
  fun fromDomain(from: String): String? {
    val address = Regex("""<([^>]+)>""").find(from)?.groupValues?.get(1) ?: from
    val domain = address.substringAfterLast('@', "").trim().trimEnd('>').lowercase()
    return domain.takeIf { it.isNotEmpty() && it.contains('.') }
  }

  private fun inDomain(domain: String, base: String): Boolean {
    val d = domain.lowercase()
    return d == base || d.endsWith(".$base")
  }
}
