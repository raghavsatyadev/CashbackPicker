package io.github.raghavsatyadev.cashbackpicker.track

import android.content.Context
import java.io.ByteArrayOutputStream
import java.util.zip.DataFormatException
import java.util.zip.Inflater
import kotlin.math.abs

actual fun extractPdfText(bytes: ByteArray, passwords: List<String>): PdfExtractResult =
  PdfTextExtractor.extract(bytes, passwords)

/**
 * On-device PDF text extractor: fast lightweight path (FlateDecode + BT..ET + ToUnicode CMap) for
 * unencrypted PDFs, with PDFBox-Android fallback for encrypted or complex PDFs.
 * Purely local: never invokes network or external services.
 */
internal object PdfTextExtractor {
  private const val MAX_STREAM_OUT_BYTES = 4 * 1024 * 1024
  private const val MAX_TOTAL_OUT_BYTES = 16 * 1024 * 1024

  private val encryptRx = Regex("""/Encrypt(?:\s+\d+\s+\d+\s+R|\s*<<)""")
  private val streamStart = "stream".toByteArray(Charsets.US_ASCII)
  private val streamEnd = "endstream".toByteArray(Charsets.US_ASCII)

  fun init(context: Context) {
    PdfBoxExtractor.ensureInitialized(context)
  }

  fun extract(
    bytes: ByteArray,
    passwords: List<String> = emptyList(),
    context: Context? = null,
  ): PdfExtractResult {
    if (context != null) PdfBoxExtractor.ensureInitialized(context)
    if (bytes.size < 8) return PdfExtractResult.Empty
    val headerProbe = String(bytes, 0, minOf(bytes.size, 1024), Charsets.ISO_8859_1)
    if (!headerProbe.contains("%PDF-")) return PdfExtractResult.Empty

    val tailStart = maxOf(0, bytes.size - 8192)
    val tailProbe = String(bytes, tailStart, bytes.size - tailStart, Charsets.ISO_8859_1)
    if (encryptRx.containsMatchIn(headerProbe) || encryptRx.containsMatchIn(tailProbe)) {
      return PdfBoxExtractor.extract(bytes, passwords)
    }

    val fast = extractLightweight(bytes)
    if (fast is PdfExtractResult.Text) return fast
    return PdfBoxExtractor.extract(bytes, passwords)
  }

  private fun extractLightweight(bytes: ByteArray): PdfExtractResult {

    val decodedStreams = mutableListOf<String>()
    val unicodeMap = HashMap<Int, String>()
    var totalOut = 0
    var pos = 0

    while (pos < bytes.size && totalOut < MAX_TOTAL_OUT_BYTES) {
      val idx = indexOf(bytes, streamStart, pos)
      if (idx < 0) break

      // Confirm keyword boundary before 'stream'
      if (idx > 0 && !isWhitespace(bytes[idx - 1])) {
        pos = idx + streamStart.size
        continue
      }

      var dataStart = idx + streamStart.size
      if (dataStart < bytes.size && bytes[dataStart] == '\r'.code.toByte()) dataStart++
      if (dataStart < bytes.size && bytes[dataStart] == '\n'.code.toByte()) {
        dataStart++
      } else {
        pos = idx + streamStart.size
        continue
      }

      val endIdx = indexOf(bytes, streamEnd, dataStart)
      if (endIdx < 0) break

      val dictStart = maxOf(0, idx - 512)
      val dict = String(bytes, dictStart, idx - dictStart, Charsets.ISO_8859_1)
      pos = endIdx + streamEnd.size

      if (dict.contains("/Subtype/Image") || dict.contains("/Subtype /Image") || dict.contains("/Type/XRef") || dict.contains("/Type /XRef")) {
        continue
      }

      val rawSlice = trimTrailingLineBreak(bytes, dataStart, endIdx)
      val streamBytes =
        if (dict.contains("/FlateDecode") || dict.contains("/Fl")) {
          inflate(rawSlice) ?: continue
        } else {
          rawSlice
        }

      totalOut += streamBytes.size
      val streamText = String(streamBytes, Charsets.ISO_8859_1)
      if (streamText.contains("begincmap") && (streamText.contains("beginbfchar") || streamText.contains("beginbfrange"))) {
        parseToUnicode(streamText, unicodeMap)
      } else if (streamText.contains("BT") && (streamText.contains("Tj") || streamText.contains("TJ"))) {
        decodedStreams.add(streamText)
      }
    }

    if (decodedStreams.isEmpty()) return PdfExtractResult.Empty

    val out = StringBuilder()
    for (stream in decodedStreams) {
      extractTextOperators(stream, unicodeMap, out)
      if (out.isNotEmpty() && !out.endsWith("\n")) out.append('\n')
    }
    val finalText = out.toString().replace(Regex("""[ \t]+\n"""), "\n").replace(Regex("""\n{3,}"""), "\n\n").trim()
    return if (finalText.any { it.isLetterOrDigit() }) PdfExtractResult.Text(finalText) else PdfExtractResult.Empty
  }

  private fun inflate(input: ByteArray): ByteArray? =
    inflateWith(input, nowrap = false) ?: inflateWith(input, nowrap = true)

  private fun inflateWith(input: ByteArray, nowrap: Boolean): ByteArray? {
    val inflater = Inflater(nowrap)
    return try {
      inflater.setInput(input)
      val out = ByteArrayOutputStream(minOf(input.size * 3, 65536))
      val buf = ByteArray(8192)
      while (!inflater.finished() && out.size() < MAX_STREAM_OUT_BYTES) {
        val count = inflater.inflate(buf)
        if (count == 0) {
          if (inflater.needsInput() || inflater.needsDictionary()) break
        } else {
          out.write(buf, 0, count)
        }
      }
      out.toByteArray()
    } catch (_: DataFormatException) {
      null
    } finally {
      inflater.end()
    }
  }

  private fun extractTextOperators(stream: String, unicodeMap: Map<Int, String>, out: StringBuilder) {
    var i = 0
    val n = stream.length
    var inText = false
    val numStack = ArrayList<Double>(8)
    var curX = 0.0
    var curY = 0.0
    var lastY: Double? = null
    var pendingString: String? = null
    var pendingArray: List<Any>? = null

    fun ensureNewline() {
      if (out.isNotEmpty() && !out.endsWith("\n")) out.append('\n')
    }

    fun ensureSpace() {
      if (out.isNotEmpty() && !out.endsWith("\n") && !out.endsWith(" ")) out.append(' ')
    }

    while (i < n) {
      val ch = stream[i]
      when {
        ch.isWhitespace() -> i++
        ch == '%' -> {
          while (i < n && stream[i] != '\n' && stream[i] != '\r') i++
        }
        ch == '(' -> {
          val (str, nextIdx) = readLiteralString(stream, i)
          pendingString = str
          pendingArray = null
          i = nextIdx
        }
        ch == '<' -> {
          if (i + 1 < n && stream[i + 1] == '<') {
            i += 2
          } else {
            val (str, nextIdx) = readHexString(stream, i, unicodeMap)
            pendingString = str
            pendingArray = null
            i = nextIdx
          }
        }
        ch == '>' -> {
          if (i + 1 < n && stream[i + 1] == '>') i += 2 else i++
        }
        ch == '[' -> {
          val (arr, nextIdx) = readArray(stream, i, unicodeMap)
          pendingArray = arr
          pendingString = null
          i = nextIdx
        }
        ch == '/' -> {
          i++
          while (i < n && !stream[i].isWhitespace() && stream[i] !in "()<>[]{}/%") i++
        }
        ch.isDigit() || ch == '-' || ch == '+' || ch == '.' -> {
          val start = i
          i++
          while (i < n && (stream[i].isDigit() || stream[i] == '.')) i++
          stream.substring(start, i).toDoubleOrNull()?.let {
            if (numStack.size >= 8) numStack.removeAt(0)
            numStack.add(it)
          }
        }
        ch.isLetter() || ch == '\'' || ch == '"' || ch == '*' -> {
          val op =
            if (ch == '\'' || ch == '"') {
              i++
              ch.toString()
            } else {
              val start = i
              while (i < n && !stream[i].isWhitespace() && stream[i] !in "()<>[]{}/%") i++
              stream.substring(start, i)
            }
          when (op) {
            "BT" -> {
              inText = true
              curX = 0.0
              curY = 0.0
              numStack.clear()
            }
            "ET" -> {
              inText = false
              numStack.clear()
            }
            "Tm" -> if (inText && numStack.size >= 6) {
              val e = numStack[numStack.size - 2]
              val f = numStack[numStack.size - 1]
              val prevY = lastY
              if (prevY != null && abs(f - prevY) > 2.0) ensureNewline()
              else if (prevY != null && e > curX + 2.0) ensureSpace()
              curX = e
              curY = f
              lastY = f
              numStack.clear()
            }
            "Td", "TD" -> if (inText && numStack.size >= 2) {
              val tx = numStack[numStack.size - 2]
              val ty = numStack[numStack.size - 1]
              curX += tx
              curY += ty
              if (abs(ty) > 2.0) ensureNewline() else if (tx > 2.0) ensureSpace()
              lastY = curY
              numStack.clear()
            }
            "T*" -> if (inText) {
              ensureNewline()
              numStack.clear()
            }
            "Tj" -> if (inText) {
              pendingString?.let { out.append(it) }
              pendingString = null
              numStack.clear()
            }
            "TJ" -> if (inText) {
              pendingArray?.forEach { item ->
                when (item) {
                  is String -> out.append(item)
                  is Double -> if (item < -120.0) ensureSpace()
                }
              }
              pendingArray = null
              numStack.clear()
            }
            "'", "\"" -> if (inText) {
              ensureNewline()
              pendingString?.let { out.append(it) }
              pendingString = null
              numStack.clear()
            }
            else -> numStack.clear()
          }
        }
        else -> i++
      }
    }
  }

  private fun readLiteralString(s: String, start: Int): Pair<String, Int> {
    val sb = StringBuilder()
    var depth = 1
    var i = start + 1
    while (i < s.length && depth > 0) {
      val c = s[i]
      when {
        c == '\\' && i + 1 < s.length -> {
          val next = s[i + 1]
          when (next) {
            'n' -> { sb.append('\n'); i += 2 }
            'r' -> { sb.append('\r'); i += 2 }
            't' -> { sb.append('\t'); i += 2 }
            'b' -> { sb.append('\b'); i += 2 }
            'f' -> { sb.append(' '); i += 2 }
            '(', ')', '\\' -> { sb.append(next); i += 2 }
            '\r' -> { i += if (i + 2 < s.length && s[i + 2] == '\n') 3 else 2 }
            '\n' -> i += 2
            in '0'..'7' -> {
              var oct = 0
              var k = 0
              while (k < 3 && i + 1 + k < s.length && s[i + 1 + k] in '0'..'7') {
                oct = oct * 8 + (s[i + 1 + k] - '0')
                k++
              }
              if (oct in 32..255) sb.append(oct.toChar())
              i += 1 + k
            }
            else -> { sb.append(next); i += 2 }
          }
        }
        c == '(' -> { depth++; sb.append(c); i++ }
        c == ')' -> { depth--; if (depth > 0) sb.append(c); i++ }
        else -> {
          if (c.code in 32..255) sb.append(c)
          i++
        }
      }
    }
    return sb.toString() to i
  }

  private fun readHexString(s: String, start: Int, unicodeMap: Map<Int, String>): Pair<String, Int> {
    val end = s.indexOf('>', start + 1).let { if (it < 0) s.length else it }
    val hex = s.substring(start + 1, end).filter { !it.isWhitespace() }
    val padded = if (hex.length % 2 == 1) "${hex}0" else hex
    val raw = ByteArray(padded.length / 2) { idx ->
      padded.substring(idx * 2, idx * 2 + 2).toIntOrNull(16)?.toByte() ?: 0
    }
    val decoded = decodeHexBytes(raw, unicodeMap)
    return decoded to minOf(end + 1, s.length)
  }

  private fun decodeHexBytes(raw: ByteArray, unicodeMap: Map<Int, String>): String {
    if (raw.isEmpty()) return ""
    if (raw.size >= 2 && raw[0] == 0xFE.toByte() && raw[1] == 0xFF.toByte()) {
      return String(raw, 2, raw.size - 2, Charsets.UTF_16BE)
    }
    if (raw.size % 2 == 0) {
      val sb = StringBuilder()
      var mappedAll = unicodeMap.isNotEmpty()
      var asciiUtf16 = true
      var idx = 0
      while (idx < raw.size) {
        val code = ((raw[idx].toInt() and 0xFF) shl 8) or (raw[idx + 1].toInt() and 0xFF)
        val mapped = unicodeMap[code]
        if (mapped != null) sb.append(mapped) else mappedAll = false
        if (raw[idx].toInt() != 0 || (raw[idx + 1].toInt() and 0xFF) !in 32..126) asciiUtf16 = false
        idx += 2
      }
      if (mappedAll && sb.isNotEmpty()) return sb.toString()
      if (asciiUtf16) return String(raw, Charsets.UTF_16BE)
    }
    if (unicodeMap.isNotEmpty()) {
      val sb = StringBuilder()
      var allMapped = true
      for (b in raw) {
        val mapped = unicodeMap[b.toInt() and 0xFF]
        if (mapped != null) sb.append(mapped) else allMapped = false
      }
      if (allMapped && sb.isNotEmpty()) return sb.toString()
    }
    return buildString {
      for (b in raw) {
        val v = b.toInt() and 0xFF
        if (v in 32..126 || v in 160..255) append(v.toChar())
      }
    }
  }

  private fun readArray(s: String, start: Int, unicodeMap: Map<Int, String>): Pair<List<Any>, Int> {
    val out = mutableListOf<Any>()
    var i = start + 1
    while (i < s.length && s[i] != ']') {
      val c = s[i]
      when {
        c.isWhitespace() -> i++
        c == '(' -> {
          val (str, nextIdx) = readLiteralString(s, i)
          out.add(str)
          i = nextIdx
        }
        c == '<' -> {
          val (str, nextIdx) = readHexString(s, i, unicodeMap)
          out.add(str)
          i = nextIdx
        }
        c.isDigit() || c == '-' || c == '+' || c == '.' -> {
          val numStart = i
          i++
          while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
          s.substring(numStart, i).toDoubleOrNull()?.let { out.add(it) }
        }
        else -> i++
      }
    }
    return out to minOf(i + 1, s.length)
  }

  private fun parseToUnicode(cmap: String, out: MutableMap<Int, String>) {
    val bfCharRx = Regex("""<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>""")
    val charBlocks = Regex("""beginbfchar(.*?)endbfchar""", RegexOption.DOT_MATCHES_ALL)
    for (block in charBlocks.findAll(cmap)) {
      for (m in bfCharRx.findAll(block.groupValues[1])) {
        val src = m.groupValues[1].toIntOrNull(16) ?: continue
        val dst = decodeUtf16Hex(m.groupValues[2])
        if (dst.isNotEmpty()) out[src] = dst
      }
    }
    val bfRangeRx = Regex("""<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>""")
    val rangeBlocks = Regex("""beginbfrange(.*?)endbfrange""", RegexOption.DOT_MATCHES_ALL)
    for (block in rangeBlocks.findAll(cmap)) {
      for (m in bfRangeRx.findAll(block.groupValues[1])) {
        val start = m.groupValues[1].toIntOrNull(16) ?: continue
        val end = m.groupValues[2].toIntOrNull(16) ?: continue
        val dstStart = m.groupValues[3].toIntOrNull(16) ?: continue
        if (end - start in 0..512) {
          for (offset in 0..(end - start)) {
            val ch = dstStart + offset
            if (ch in 32..0xFFFF) out[start + offset] = ch.toChar().toString()
          }
        }
      }
    }
  }

  private fun decodeUtf16Hex(hex: String): String {
    if (hex.length % 4 != 0) {
      val code = hex.toIntOrNull(16) ?: return ""
      return if (code in 32..0xFFFF) code.toChar().toString() else ""
    }
    return buildString {
      var i = 0
      while (i + 4 <= hex.length) {
        val code = hex.substring(i, i + 4).toIntOrNull(16) ?: 0
        if (code in 32..0xFFFF) append(code.toChar())
        i += 4
      }
    }
  }

  private fun trimTrailingLineBreak(bytes: ByteArray, start: Int, end: Int): ByteArray {
    var actualEnd = end
    if (actualEnd > start && bytes[actualEnd - 1] == '\n'.code.toByte()) actualEnd--
    if (actualEnd > start && bytes[actualEnd - 1] == '\r'.code.toByte()) actualEnd--
    return bytes.copyOfRange(start, actualEnd)
  }

  private fun isWhitespace(b: Byte): Boolean =
    b == ' '.code.toByte() || b == '\n'.code.toByte() || b == '\r'.code.toByte() || b == '\t'.code.toByte()

  private fun indexOf(haystack: ByteArray, needle: ByteArray, fromIndex: Int): Int {
    if (needle.isEmpty()) return fromIndex
    val limit = haystack.size - needle.size
    var i = fromIndex
    while (i <= limit) {
      var match = true
      for (j in needle.indices) {
        if (haystack[i + j] != needle[j]) {
          match = false
          break
        }
      }
      if (match) return i
      i++
    }
    return -1
  }
}
