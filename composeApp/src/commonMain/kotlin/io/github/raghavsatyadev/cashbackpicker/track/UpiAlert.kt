package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment

private val upiNameRx = Regex("""^(?:upi\s?[-/*_:]\s?\S.*|[a-z0-9._-]{2,}@[a-z][a-z0-9]+)$""", RegexOption.IGNORE_CASE)

/**
 * Whether the bank's alert says this was a UPI payment: it names the shop "Upi-cred" or by its UPI ID.
 * Read from the name because [LoggedPayment.mode] is only known for payments made in this app.
 */
internal val LoggedPayment.alertSaysUpi: Boolean
  get() = payeeName?.trim()?.let(upiNameRx::matches) == true
