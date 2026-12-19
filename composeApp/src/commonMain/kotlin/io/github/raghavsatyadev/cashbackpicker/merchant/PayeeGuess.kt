package io.github.raghavsatyadev.cashbackpicker.merchant

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.upi.QrFormat
import io.github.raghavsatyadev.cashbackpicker.upi.UpiQr
import kotlinx.serialization.Serializable

@Serializable
enum class PayeeKind {
  SHOP,
  PERSON,
}

enum class Confidence {
  SURE,
  LIKELY,
  GUESS,
}

enum class GuessReason {
  USER_SAID,
  HAS_MCC,
  BHARAT_QR,
  SIGNED_OR_REF,
  MERCHANT_HANDLE,
  BUSINESS_NAME,
  NO_SHOP_SIGNS,
}

@Immutable
data class PayeeGuess(val kind: PayeeKind, val confidence: Confidence, val reason: GuessReason)

/**
 * Shop or person? A real MCC settles it. Without one, merchant VPA patterns and business words in
 * the name are hints; otherwise assume a person, with low confidence, so the user can correct it.
 */
object PayeeClassifier {
  private val merchantHandles =
    listOf(
      Regex("^paytmqr"),
      // Paytm's newer shop QRs: paytm.s3j63z6@pty.
      Regex("^paytm\\.s(?=[a-z]*[0-9])[0-9a-z]+$"),
      Regex("^q\\d{6,}$"),
      Regex("^bharatpe"),
      Regex("^mab\\."),
      Regex("\\.rzp$"),
      Regex("^gpay-\\d+"),
    )
  private val merchantBanks = listOf(Regex("^okbiz"), Regex("^pthdfc$"), Regex("^yespay$"))

  private val businessWords =
    listOf(
      "store",
      "stores",
      "mart",
      "traders",
      "trading",
      "enterprise",
      "enterprises",
      "pvt",
      "ltd",
      "llp",
      "limited",
      "restaurant",
      "cafe",
      "hotel",
      "medical",
      "pharmacy",
      "chemist",
      "kirana",
      "general",
      "agency",
      "agencies",
      "petroleum",
      "fuels",
      "services",
      "solutions",
      "industries",
      "bakery",
      "sweets",
      "dhaba",
      "supermarket",
      "electronics",
      "jewellers",
      "foods",
    )

  fun classify(qr: UpiQr, override: PayeeKind?): PayeeGuess {
    if (override != null) return PayeeGuess(override, Confidence.SURE, GuessReason.USER_SAID)
    if (qr.mcc != null) return PayeeGuess(PayeeKind.SHOP, Confidence.SURE, GuessReason.HAS_MCC)
    if (qr.format == QrFormat.BHARAT_QR) {
      return PayeeGuess(PayeeKind.SHOP, Confidence.LIKELY, GuessReason.BHARAT_QR)
    }
    if (qr.isSigned || qr.transactionRef != null) {
      return PayeeGuess(PayeeKind.SHOP, Confidence.LIKELY, GuessReason.SIGNED_OR_REF)
    }
    val local = qr.vpaLocal
    val handle = qr.vpaHandle
    if (merchantHandles.any { it.containsMatchIn(local) } || merchantBanks.any { it.containsMatchIn(handle) }) {
      return PayeeGuess(PayeeKind.SHOP, Confidence.LIKELY, GuessReason.MERCHANT_HANDLE)
    }
    val words = qr.payeeName?.lowercase()?.split(Regex("[^a-z]+"))?.toSet().orEmpty()
    if (businessWords.any { it in words }) {
      return PayeeGuess(PayeeKind.SHOP, Confidence.GUESS, GuessReason.BUSINESS_NAME)
    }
    return PayeeGuess(PayeeKind.PERSON, Confidence.GUESS, GuessReason.NO_SHOP_SIGNS)
  }
}
