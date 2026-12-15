package io.github.raghavsatyadev.cashbackpicker.track

import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Android foreground-only Gemini Nano (ML Kit GenAI Prompt / AICore) refiner for bank statements
 * whose tabular reward/cashback columns were not captured deterministically.
 */
actual object StatementCashbackAiRefiner {
  private const val MAX_EXCERPT_CHARS = 2800
  private const val MAX_MISSING_ROWS = 40
  private const val MAX_CASHBACK_RATIO = 0.25

  private val lenientJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }

  @Serializable
  private data class AiRowCashback(
    val i: Int,
    val cb: Double? = null,
    val pts: Double? = null,
  )

  actual suspend fun refine(
    rawTexts: List<String>,
    txns: List<ImportedTxn>,
    pointValueRupees: Double?,
  ): AiCashbackRefinement =
    withContext(Dispatchers.IO) {
      if (txns.isEmpty() || rawTexts.isEmpty()) {
        return@withContext AiCashbackRefinement(txns, 0)
      }
      val missingIndices = txns.indices.filter { txns[it].cashback == null }
      if (missingIndices.isEmpty()) {
        return@withContext AiCashbackRefinement(txns, 0)
      }
      if (rawTexts.none(StatementCashbackParser::hasCashbackCues)) {
        return@withContext AiCashbackRefinement(txns, 0)
      }

      val client =
        try {
          Generation.getClient()
        } catch (e: CancellationException) {
          throw e
        } catch (_: Throwable) {
          return@withContext AiCashbackRefinement(txns, 0)
        }

      try {
        val status = client.checkStatus()
        if (status != FeatureStatus.AVAILABLE) {
          return@withContext AiCashbackRefinement(txns, 0)
        }

        val targetIndices = missingIndices.take(MAX_MISSING_ROWS)
        val prompt = buildPrompt(rawTexts, txns, targetIndices)
        val request =
          generateContentRequest(TextPart(prompt)) {
            temperature = 0.0f
            topK = 5
            maxOutputTokens = 256
          }
        val response = client.generateContent(request)
        val rawOutput = response.candidates.firstOrNull()?.text.orEmpty()
        applyValidatedOutput(rawOutput, txns, pointValueRupees)
      } catch (e: CancellationException) {
        throw e
      } catch (_: Throwable) {
        AiCashbackRefinement(txns, 0)
      } finally {
        runCatching { client.close() }
      }
    }

  private fun buildPrompt(
    rawTexts: List<String>,
    txns: List<ImportedTxn>,
    targetIndices: List<Int>,
  ): String {
    val excerpt = buildBoundedExcerpt(rawTexts)
    val rowsBlock =
      targetIndices.joinToString("\n") { idx ->
        val t = txns[idx]
        val day = t.dateEpochMs?.let(IndiaTime::dayKey) ?: "-"
        val merchant = t.merchant?.take(32) ?: "-"
        "$idx|$day|$merchant|${t.amount}"
      }
    return buildString {
      appendLine("Extract per-transaction cashback or reward points from the statement excerpt below.")
      appendLine("Match ONLY to the provided indexed rows (format: index|date|merchant|amount_inr). Never invent rows.")
      appendLine("Return ONLY a strict JSON array: [{\"i\":0,\"cb\":45.0}] for INR cashback or [{\"i\":0,\"pts\":180}] for reward points.")
      appendLine("Omit rows with no explicit cashback/points in the statement. If none match, return [].")
      appendLine()
      appendLine("ROWS:")
      appendLine(rowsBlock)
      appendLine()
      appendLine("STATEMENT EXCERPT:")
      append(excerpt)
    }
  }

  private fun buildBoundedExcerpt(rawTexts: List<String>): String {
    val sb = StringBuilder()
    for (text in rawTexts) {
      val lines = text.replace("\r\n", "\n").lines().map { it.trim() }.filter { it.isNotEmpty() }
      for (line in lines) {
        val relevant =
          StatementCashbackParser.hasCashbackCues(line) ||
            line.any { it.isDigit() }
        if (!relevant) continue
        if (sb.length + line.length + 1 > MAX_EXCERPT_CHARS) return sb.toString()
        if (sb.isNotEmpty()) sb.append('\n')
        sb.append(line)
      }
    }
    return sb.toString()
  }

  private fun applyValidatedOutput(
    rawOutput: String,
    txns: List<ImportedTxn>,
    pointValueRupees: Double?,
  ): AiCashbackRefinement {
    val start = rawOutput.indexOf('[')
    val end = rawOutput.lastIndexOf(']')
    if (start < 0 || end <= start) return AiCashbackRefinement(txns, 0)
    val jsonSlice = rawOutput.substring(start, end + 1)
    val parsed =
      runCatching { lenientJson.decodeFromString(ListSerializer(AiRowCashback.serializer()), jsonSlice) }
        .getOrElse { return AiCashbackRefinement(txns, 0) }
    if (parsed.isEmpty()) return AiCashbackRefinement(txns, 0)

    val updated = txns.toMutableList()
    var enriched = 0
    for (item in parsed) {
      val idx = item.i
      if (idx !in updated.indices) continue
      val row = updated[idx]
      if (row.cashback != null) continue
      val resolvedRupees =
        when {
          item.cb != null && item.cb > 0.0 -> item.cb
          item.pts != null && item.pts > 0.0 && pointValueRupees != null && pointValueRupees > 0.0 ->
            item.pts * pointValueRupees
          else -> null
        } ?: continue
      if (resolvedRupees <= 0.0 || resolvedRupees > row.amount * MAX_CASHBACK_RATIO) continue
      updated[idx] = row.copy(cashback = StatementTextParser.roundPaise(resolvedRupees))
      enriched++
    }
    return AiCashbackRefinement(txns = updated, enrichedCount = enriched)
  }
}
