package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.data.db.AlertEvidenceEntity
import io.github.raghavsatyadev.cashbackpicker.data.db.amountToPaise
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import kotlin.math.abs

/**
 * Pure matching and enrichment rules for deferred cross-source reconciliation across SMS, Gmail,
 * notifications, and in-app/statement payments.
 */
object AlertReconciler {
  /** Tight window (±15 min): same amount with no card/bank conflict matches across sources. */
  const val TIGHT_WINDOW_MS = 15 * 60 * 1000L

  /** Wide window (±24 h): matches when same bank/last4 or same merchant/VPA confirms identity. */
  const val WIDE_WINDOW_MS = 24 * 60 * 60 * 1000L

  fun stableSourceItemId(alert: RawAlert, parsed: ParsedTxn): String =
    alert.sourceItemId?.takeIf { it.isNotBlank() }
      ?: "live:${alert.source.name}:${parsed.atEpochMs}:${alert.sender.trim().lowercase()}:${amountToPaise(parsed.amount)}"

  fun toEvidenceEntity(
    id: String,
    sourceItemId: String,
    parsed: ParsedTxn,
    matchedPaymentId: String?,
    createdAtMs: Long,
  ): AlertEvidenceEntity =
    AlertEvidenceEntity(
      id = id,
      source = parsed.source.name,
      sourceItemId = sourceItemId,
      amountPaise = amountToPaise(parsed.amount),
      kind = parsed.kind.name,
      bank = parsed.bank,
      last4 = parsed.last4,
      merchant = parsed.merchant?.takeIf { TxnParser.isValidMerchant(it) },
      vpa = parsed.vpa,
      atEpochMs = parsed.atEpochMs,
      matchedPaymentId = matchedPaymentId,
      createdAtMs = createdAtMs,
    )

  fun findMatchingPayment(
    parsed: ParsedTxn,
    candidateCardIds: List<String>,
    nearPayments: List<LoggedPayment>,
    evidenceByPaymentId: Map<String, List<AlertEvidenceEntity>>,
    wallet: Wallet,
    catalog: Catalog,
    templates: AlertTemplates,
  ): LoggedPayment? {
    val targetPaise = amountToPaise(parsed.amount)
    return nearPayments
      .filter { p ->
        amountToPaise(p.amount) == targetPaise &&
          matchesPayment(
            p = p,
            linkedEvidence = evidenceByPaymentId[p.id].orEmpty(),
            parsed = parsed,
            candidateCardIds = candidateCardIds,
            wallet = wallet,
            catalog = catalog,
            templates = templates,
          )
      }
      .minByOrNull { abs(it.atEpochMs - parsed.atEpochMs) }
  }

  fun findMatchingEvidence(
    parsed: ParsedTxn,
    nearEvidence: List<AlertEvidenceEntity>,
  ): AlertEvidenceEntity? {
    val targetPaise = amountToPaise(parsed.amount)
    return nearEvidence
      .filter { ev ->
        ev.kind == TxnKind.DEBIT.name &&
          ev.amountPaise == targetPaise &&
          matchesEvidence(ev, parsed)
      }
      .minByOrNull { abs(it.atEpochMs - parsed.atEpochMs) }
  }

  fun enrichPayment(
    existing: LoggedPayment,
    parsed: ParsedTxn,
    autoCardId: String?,
  ): LoggedPayment {
    val existingValid = !existing.payeeName.isNullOrBlank() && TxnParser.isValidMerchant(existing.payeeName)
    val existingIsVpa = existing.payeeName != null && existing.payeeName.equals(existing.payeeVpa, ignoreCase = true)
    val incomingMerchant = parsed.merchant?.trim()?.takeIf { it.isNotBlank() && TxnParser.isValidMerchant(it) }
    val nextName = if ((!existingValid || existingIsVpa) && incomingMerchant != null) incomingMerchant else existing.payeeName

    val incomingVpa = parsed.vpa?.trim()?.takeIf { it.isNotBlank() }
    val nextVpa = if (existing.payeeVpa.isBlank() && incomingVpa != null) incomingVpa else existing.payeeVpa

    val nextCardId = if (existing.cardId == null && autoCardId != null) autoCardId else existing.cardId
    return existing.copy(
      payeeName = nextName,
      payeeVpa = nextVpa,
      cardId = nextCardId,
    )
  }

  fun enrichPaymentFromEvidence(
    payment: LoggedPayment,
    evidences: List<AlertEvidenceEntity>,
  ): LoggedPayment {
    var current = payment
    for (ev in evidences) {
      val existingValid = !current.payeeName.isNullOrBlank() && TxnParser.isValidMerchant(current.payeeName)
      val existingIsVpa = current.payeeName != null && current.payeeName.equals(current.payeeVpa, ignoreCase = true)
      val evName = ev.merchant?.trim()?.takeIf { it.isNotBlank() && TxnParser.isValidMerchant(it) }
      val nextName = if ((!existingValid || existingIsVpa) && evName != null) evName else current.payeeName
      val evVpa = ev.vpa?.trim()?.takeIf { it.isNotBlank() }
      val nextVpa = if (current.payeeVpa.isBlank() && evVpa != null) evVpa else current.payeeVpa
      current = current.copy(payeeName = nextName, payeeVpa = nextVpa)
    }
    return current
  }

  private fun matchesPayment(
    p: LoggedPayment,
    linkedEvidence: List<AlertEvidenceEntity>,
    parsed: ParsedTxn,
    candidateCardIds: List<String>,
    wallet: Wallet,
    catalog: Catalog,
    templates: AlertTemplates,
  ): Boolean {
    val dt = abs(p.atEpochMs - parsed.atEpochMs)
    if (dt > WIDE_WINDOW_MS) return false

    if (p.cardId != null && candidateCardIds.isNotEmpty()) {
      val related = setOf(p.cardId) + (wallet.cards.firstOrNull { it.cardId == p.cardId }?.formerIds ?: emptyList())
      if (candidateCardIds.none { it in related }) return false
    }
    if (parsed.last4 != null && linkedEvidence.any { it.last4 != null && it.last4 != parsed.last4 }) return false
    if (parsed.bank != null && linkedEvidence.any { it.bank != null && it.bank != parsed.bank }) return false

    if (dt <= TIGHT_WINDOW_MS) return true

    val sameLast4 =
      parsed.last4 != null &&
        (linkedEvidence.any { it.last4 == parsed.last4 } ||
          (p.cardId != null && wallet.cards.any { it.cardId == p.cardId && it.last4 == parsed.last4 }))
    val sameBank =
      parsed.bank != null &&
        (linkedEvidence.any { it.bank == parsed.bank } || cardMatchesBank(p.cardId, parsed.bank, catalog, templates))
    val sameMerchant = sameMerchant(p.payeeName, parsed.merchant) || sameVpa(p.payeeVpa, parsed.vpa)
    return sameLast4 || sameBank || sameMerchant
  }

  private fun matchesEvidence(ev: AlertEvidenceEntity, parsed: ParsedTxn): Boolean {
    val dt = abs(ev.atEpochMs - parsed.atEpochMs)
    if (dt > WIDE_WINDOW_MS) return false
    if (ev.last4 != null && parsed.last4 != null && ev.last4 != parsed.last4) return false
    if (ev.bank != null && parsed.bank != null && ev.bank != parsed.bank) return false
    if (dt <= TIGHT_WINDOW_MS) return true
    val sameLast4 = ev.last4 != null && ev.last4 == parsed.last4
    val sameBank = ev.bank != null && ev.bank == parsed.bank
    val sameMerchant = sameMerchant(ev.merchant, parsed.merchant) || sameVpa(ev.vpa, parsed.vpa)
    return sameLast4 || sameBank || sameMerchant
  }

  private fun cardMatchesBank(cardId: String?, bank: String, catalog: Catalog, templates: AlertTemplates): Boolean {
    if (cardId == null) return false
    val issuer = catalog.card(cardId)?.issuer?.uppercase() ?: return false
    val rule = templates.senders.firstOrNull { it.bank == bank } ?: return false
    return rule.issuerWords.any { Regex("\\b${Regex.escape(it)}\\b").containsMatchIn(issuer) }
  }

  internal fun sameMerchant(a: String?, b: String?): Boolean {
    val na = normalizeMerchant(a) ?: return false
    val nb = normalizeMerchant(b) ?: return false
    if (na == nb) return true
    return na.length >= 4 && nb.length >= 4 && (na in nb || nb in na)
  }

  internal fun sameVpa(a: String?, b: String?): Boolean {
    val va = a?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return false
    val vb = b?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return false
    return va == vb
  }

  private fun normalizeMerchant(raw: String?): String? =
    raw
      ?.lowercase()
      ?.replace(Regex("[^a-z0-9]"), "")
      ?.takeIf { it.length >= 2 }
}
