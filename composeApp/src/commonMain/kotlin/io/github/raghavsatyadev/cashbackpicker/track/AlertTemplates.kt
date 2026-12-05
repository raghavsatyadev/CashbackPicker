package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import kotlinx.serialization.Serializable

/** One bank alert as it arrived. The raw text is parsed and dropped; it is never stored. */
data class RawAlert(
  val source: PaymentSource,
  /** SMS sender ID (`VM-AXISBK`) or notification package. */
  val sender: String,
  val text: String,
  val atEpochMs: Long,
  /** False when a mail's sender could not be authenticated (see [MailAuth]); such alerts never auto-log. */
  val senderVerified: Boolean = true,
)

/**
 * Which bank an alert comes from. Kept as data, not code, so the catalogue can ship new senders
 * when banks change them.
 */
@Serializable
data class SenderRule(
  val bank: String,
  /**
   * Codes inside SMS sender IDs, e.g. `AXISBK` in `VM-AXISBK-S`. Mail senders match by domain
   * substring too, e.g. `SBICARD.COM` in `SBI Card <customercare@sbicard.com>`.
   */
  val senderCodes: List<String> = emptyList(),
  /** App packages whose notifications are this bank's alerts. */
  val packages: List<String> = emptyList(),
  /** Upper-case words in a catalogue card's issuer that mean this bank. */
  val issuerWords: List<String> = emptyList(),
)

@Serializable
data class AlertTemplates(
  val senders: List<SenderRule> = emptyList(),
  /** UPI and mail apps whose notifications may carry a card payment, any bank. */
  val genericPackages: List<String> = emptyList(),
) {
  fun ruleFor(sender: String): SenderRule? {
    val up = sender.uppercase()
    return senders.firstOrNull { r -> sender in r.packages || r.senderCodes.any { it in up } }
  }

  /**
   * The rule whose mail domain owns this From address: equal to it or a subdomain of it, never a
   * substring, so `hdfcbank.net.evil.io` or `nothdfcbank.net` match nothing. Only codes with a dot
   * count as mail domains.
   */
  fun mailRuleFor(from: String): SenderRule? {
    val domain = MailAuth.fromDomain(from) ?: return null
    return senders.firstOrNull { r ->
      r.senderCodes.any { c -> c.contains('.') && c.lowercase().let { domain == it || domain.endsWith(".$it") } }
    }
  }

  fun bankInText(text: String): SenderRule? {
    val up = text.uppercase()
    return senders.firstOrNull { r -> r.issuerWords.any { Regex("\\b${Regex.escape(it)}\\b").containsMatchIn(up) } }
  }

  /** Notification packages worth reading at all. */
  val packages: Set<String>
    get() = (senders.flatMap { it.packages } + genericPackages).toSet()

  companion object {
    val Default =
      AlertTemplates(
        senders =
          listOf(
            SenderRule("AXIS", listOf("AXISBK", "AXISCC"), listOf("com.axis.mobile"), listOf("AXIS")),
            SenderRule("HDFC", listOf("HDFCBK", "HDFCCC"), listOf("com.snapwork.hdfc", "com.hdfcbank.payzapp"), listOf("HDFC")),
            SenderRule("BOB", listOf("BOBCRD", "BOBCARD", "BOBTXN"), listOf("com.bobcard.app"), listOf("BOBCARD", "BANK OF BARODA")),
            SenderRule("IDFC", listOf("IDFCFB", "IDFCBK"), listOf("com.idfcfirstbank.optimus"), listOf("IDFC")),
            SenderRule("YES", listOf("YESBNK", "YESBCC"), listOf("in.gokiwi.kiwitpap"), listOf("YES")),
            SenderRule("ICICI", listOf("ICICIB", "ICICIT"), listOf("com.csam.icici.bank.imobile"), listOf("ICICI")),
            SenderRule("SBI", listOf("SBICRD", "SBIINB", "SBMSMS"), listOf("com.sbicard.mobile"), listOf("SBI")),
            SenderRule("KOTAK", listOf("KOTAKB", "KMBANK"), listOf("com.msf.kbank.mobile"), listOf("KOTAK")),
          ),
        genericPackages =
          listOf(
            "com.google.android.apps.nbu.paisa.user",
            "com.phonepe.app",
            "net.one97.paytm",
            "com.dreamplug.androidapp",
            "in.org.npci.upiapp",
            "in.amazon.mShop.android.shopping",
            "com.mobikwik_new",
            "com.tatadigital.tcp",
            "money.super.payments",
            "com.google.android.gm",
          ),
      )
  }
}
