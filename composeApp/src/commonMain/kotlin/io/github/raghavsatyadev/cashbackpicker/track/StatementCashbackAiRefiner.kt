package io.github.raghavsatyadev.cashbackpicker.track

/** Result of optional on-device AI cashback extraction for foreground manual statement imports. */
data class AiCashbackRefinement(
  val txns: List<ImportedTxn>,
  val enrichedCount: Int,
)

/**
 * Foreground-only on-device AI (Android AICore / Gemini Nano) cashback refiner.
 * Never runs in background workers and degrades silently to a no-op when unavailable.
 */
expect object StatementCashbackAiRefiner {
  suspend fun refine(
    rawTexts: List<String>,
    txns: List<ImportedTxn>,
    pointValueRupees: Double?,
  ): AiCashbackRefinement
}
