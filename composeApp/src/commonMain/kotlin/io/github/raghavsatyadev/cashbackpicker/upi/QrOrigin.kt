package io.github.raghavsatyadev.cashbackpicker.upi

import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import kotlinx.serialization.Serializable

/**
 * Where a payment code came from. NPCI's rules don't allow payments to people, or to shops that
 * aren't verified, when another app starts them; most shop QRs are one of the two. So a code the
 * user can scan again is always paid from inside the UPI app, and only a link is handed over.
 */
@Serializable
enum class QrOrigin {
  CAMERA,
  PHOTO,
  /** Pasted or shared text: there is nothing to scan. */
  LINK;

  /** The only way a payment from here can be made. */
  val payMode: PayMode
    get() = if (this == LINK) PayMode.HANDOFF else PayMode.SCAN
}
