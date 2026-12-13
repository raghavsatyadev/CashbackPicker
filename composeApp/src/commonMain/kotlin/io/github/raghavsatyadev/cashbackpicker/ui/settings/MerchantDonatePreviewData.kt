package io.github.raghavsatyadev.cashbackpicker.ui.settings

import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantDonation
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import kotlinx.collections.immutable.toImmutableList

/** Fake history run through the real sanitizer, so previews and goldens show what would be sent. */
object MerchantDonatePreviewData {
  private fun payment(
    name: String,
    vpa: String = "",
    mcc: String? = null,
    funding: Funding = Funding.RUPAY_CREDIT,
  ) =
    LoggedPayment(
      id = name,
      atEpochMs = 0L,
      month = "2026-12",
      payeeVpa = vpa,
      payeeName = name,
      amount = 100.0,
      funding = funding,
      cardId = PreviewFixtures.kiwiCard.id,
      mcc = mcc,
    )

  private val payments =
    listOf(
      payment("UPI/9876543210/RAMESH"),
      payment("Ramesh Kumar", "ramesh@okaxis", funding = Funding.BANK_ACCOUNT),
      payment("shop@okhdfc"),
      payment("SWIGGY", "swiggy@icici"),
      payment("Snitch Fashion Pvt Ltd", "snitch@hdfcbank", mcc = "5651"),
      payment("Sharma Medical", "sharma@ybl", funding = Funding.BANK_ACCOUNT),
      payment("Anil Traders", "anil@okicici"),
      payment("ZOMATO", "zomato@hdfcbank"),
    )

  val rows =
    MerchantDonation.collect(
        payments,
        PreviewFixtures.wallet.copy(categoryOverrides = mapOf("zomato@hdfcbank" to Category.GROCERY)),
        PreviewFixtures.catalog,
      )
      .toImmutableList()

  /** What a fresh install gets. */
  val emptyRows =
    MerchantDonation.collect(emptyList(), PreviewFixtures.wallet, PreviewFixtures.catalog).toImmutableList()

  val checked = rows.filter { it.strong }.map { it.key }.toSet()
}
