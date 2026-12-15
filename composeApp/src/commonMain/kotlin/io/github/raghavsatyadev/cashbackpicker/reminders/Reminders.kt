package io.github.raghavsatyadev.cashbackpicker.reminders

import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.JsonSlot
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.ReminderPrefs
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.insights.Insights
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Cycles
import io.github.raghavsatyadev.cashbackpicker.rules.Fees
import io.github.raghavsatyadev.cashbackpicker.rules.MilestoneKind
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import io.github.raghavsatyadev.cashbackpicker.rules.PointValues
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

enum class ReminderKind {
  BILL_DUE,
  NEAR_MILESTONE,
  FEE_WAIVER,
  CAP_USED,
  /** Monthly "update spent so far" nudge, so milestones count spend made outside the app. */
  SPENT_NUDGE,
}

/** One reminder to post. [key] names the event, so each one is posted once. */
data class Reminder(
  val kind: ReminderKind,
  val key: String,
  val cardId: String? = null,
  val cardName: String? = null,
  /** Days left: to the bill, or to the end of the card year. */
  val days: Int? = null,
  /** Rupees: spend still needed, or the cap that's used up. */
  val amount: Double? = null,
  /** For a rate tier: the rate it unlocks. */
  val ratePercent: Double? = null,
  val milestoneKind: MilestoneKind? = null,
  /** For a bonus milestone: what the bonus is worth. */
  val bonusRupees: Double? = null,
)

/** Works out which opted-in reminders are due. Pure; the platform posts them. India time. */
object Reminders {
  const val BILL_DAYS = 3
  const val FEE_DAYS = 30
  const val NEAR_FRACTION = 0.10

  fun due(nowMs: Long, prefs: ReminderPrefs, wallet: Wallet, catalog: Catalog, payments: List<LoggedPayment>): List<Reminder> =
    buildList {
      val yearSpend = Milestones.yearSpend(wallet.cards, payments, nowMs)
      for (owned in wallet.cards) {
        val card = catalog.card(owned.cardId)?.let { Fees.apply(PointValues.apply(it, owned), owned) } ?: continue
        val name = owned.nickname ?: card.name
        val spent = yearSpend[owned.cardId] ?: 0.0
        val yearStart = Milestones.cardYearStart(nowMs, owned.yearStartMonth, owned.yearStartDay)
        if (prefs.billDue && owned.dueDay != null) {
          val due = Cycles.nextDayOfMonth(nowMs, owned.dueDay)
          val days = Cycles.daysUntil(nowMs, due)
          if (days in 0..BILL_DAYS) {
            add(Reminder(ReminderKind.BILL_DUE, "bill|${card.id}|${IndiaTime.dayKey(due)}", card.id, name, days = days))
          }
        }
        if (prefs.nearMilestone) {
          val next = Milestones.next(card, card.upiRules.firstOrNull { it.tiers.isNotEmpty() }, spent)
          if (next != null && next.spendLeft > 0.0) {
            val threshold = spent + next.spendLeft
            if (next.spendLeft <= threshold * NEAR_FRACTION) {
              add(
                Reminder(
                  ReminderKind.NEAR_MILESTONE,
                  "milestone|${card.id}|$yearStart|${threshold.toLong()}",
                  card.id,
                  name,
                  amount = next.spendLeft,
                  ratePercent = next.ratePercent,
                  milestoneKind = next.kind,
                  bonusRupees = next.valueRupees,
                )
              )
            }
          }
        }
        if (prefs.feeWaiverAtRisk && card.annualFee != null) {
          val waiver = card.milestones.filter { it.kind == MilestoneKind.FEE_WAIVER }.minByOrNull { it.spend }
          if (waiver != null && spent < waiver.spend) {
            val days = Insights.daysLeftInCardYear(nowMs, yearStart)
            if (days in 1..FEE_DAYS) {
              add(Reminder(ReminderKind.FEE_WAIVER, "fee|${card.id}|$yearStart", card.id, name, days = days, amount = waiver.spend - spent))
            }
          }
        }
        if (prefs.capUsedUp) {
          val windowStart = Cycles.capWindowStart(card, owned, nowMs)
          // Rules that share a cap group are one cap, so remind once per group.
          card.upiRules.indices.distinctBy { Cycles.capKey(card, it) }.forEach { i ->
            val rule = card.upiRules[i]
            if (rule.monthlyCap == null && rule.monthlyCapPercentOfLimit == null) return@forEach
            if (Cycles.capLeft(card, i, owned, payments, nowMs) == 0.0) {
              val cap = Cycles.effectiveCap(card, i, Cycles.earnedByCap(wallet, catalog, payments, nowMs), owned) ?: return@forEach
              add(Reminder(ReminderKind.CAP_USED, "cap|${Cycles.capKey(card, i)}|${IndiaTime.dayKey(windowStart)}", card.id, name, amount = cap))
            }
          }
        }
      }
      if (prefs.spentNudge && wallet.cards.isNotEmpty()) {
        add(Reminder(ReminderKind.SPENT_NUDGE, "nudge|${IndiaTime.monthKey(nowMs)}"))
      }
    }

  /** Reminders whose key hasn't been posted yet. */
  fun fresh(due: List<Reminder>, sent: Map<String, Long>): List<Reminder> = due.filter { it.key !in sent }
}

/** Keys of reminders already posted, with when; kept on the device only. */
class ReminderLog(settings: Settings) {
  private val slot = JsonSlot(settings, "reminders.v1", MapSerializer(String.serializer(), Long.serializer()), emptyMap())

  val sent: Map<String, Long> get() = slot.flow.value

  /** Records [keys] and forgets keys older than about 13 months (a card year's keys outlive it). */
  fun markSent(keys: Collection<String>, nowMs: Long) = slot.update { old ->
    (old + keys.associateWith { nowMs }).filterValues { nowMs - it < KEEP_MS }
  }

  private companion object {
    const val KEEP_MS = 400L * 86_400_000L
  }
}
