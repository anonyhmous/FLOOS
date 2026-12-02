package com.example.parser

import com.example.model.UiNodeSnapshot
import kotlin.math.abs
import kotlin.math.pow

/**
 * Robust Arabic/Latin number & magnitude parser tailored for Pound Empire (إمبراطورية الجنيه).
 * Handles Arabic-Indic digits (٠-٩), Eastern Arabic digits (۰-۹), '٫' decimal, '٬' thousands,
 * RTL +/-/% signs, diacritics, bidi marks, full magnitude ladder up to 1e126 (أونكوادراجينتيليون),
 * and separate-node proximity combining.
 */
object ArabicNumberParser {

    private val BIDI_AND_TASHKEEL_REGEX =
        Regex("[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u200E\u200F\u202A-\u202E\u2066-\u2069\uFEFF]")

    private val MAGNITUDES: List<Pair<String, Double>> = listOf(
        // Largest / longest first to prevent partial prefix collisions
        "اونكوادراجينتيليون" to 1e126,
        "كوادراجينتيليون" to 1e123,
        "نوفمتريجينتيليون" to 1e120,
        "اوكتوتريجينتيليون" to 1e117,
        "سبتنتريجينتيليون" to 1e114,
        "سكستريجينتيليون" to 1e111,
        "كوينتريجينتيليون" to 1e108,
        "كواتورتريجينتيليون" to 1e105,
        "تريتريجينتيليون" to 1e102,
        "دوتريجينتيليون" to 1e99,
        "اونتريجينتيليون" to 1e96,
        "تريجينتيليون" to 1e93,
        "نوفمفيجينتيليون" to 1e90,
        "اوكتوفيجينتيليون" to 1e87,
        "سبتنفيجينتيليون" to 1e84,
        "سكسفيجينتيليون" to 1e81,
        "كوينفيجينتيليون" to 1e78,
        "كواتورفيجينتيليون" to 1e75,
        "تريفيجينتيليون" to 1e72,
        "دوفيجينتيليون" to 1e69,
        "اونفيجينتيليون" to 1e66,
        "فيجينتيليون" to 1e63,
        "نوفمديسيليون" to 1e60,
        "اوكتوديسيليون" to 1e57,
        "سبتنديسيليون" to 1e54,
        "سكسديسيليون" to 1e51,
        "كوينديسيليون" to 1e48,
        "كواتورديسيليون" to 1e45,
        "تريديسيليون" to 1e42,
        "دوديسيليون" to 1e39,
        "اونديسيليون" to 1e36,
        "ديسيليون" to 1e33,
        "ديسليون" to 1e33,
        "نونيليون" to 1e30,
        "نونليون" to 1e30,
        "اوكتيليون" to 1e27,
        "اوكتليون" to 1e27,
        "سبتيليون" to 1e24,
        "سبتليون" to 1e24,
        "سكستيليون" to 1e21,
        "سكستليون" to 1e21,
        "كوينتيليون" to 1e18,
        "كوينتليون" to 1e18,
        "كوادريليون" to 1e15,
        "كوادترليون" to 1e15,
        "تريليون" to 1e12,
        "ترليون" to 1e12,
        "مليار" to 1e9,
        "مليارات" to 1e9,
        "بليون" to 1e9,
        "مليون" to 1e6,
        "ملايين" to 1e6,
        "الاف" to 1e3,
        "الف" to 1e3
    )

    private val LATIN_MAGNITUDES: Map<String, Double> = mapOf(
        "dc" to 1e33,
        "no" to 1e30,
        "oc" to 1e27,
        "sp" to 1e24,
        "sx" to 1e21,
        "qi" to 1e18,
        "qa" to 1e15,
        "t" to 1e12,
        "b" to 1e9,
        "m" to 1e6,
        "k" to 1e3
    )

    private val NUMBER_TOKEN_REGEX = Regex("""[+\-−]?\s*\d+(?:[.,]\d+)?\s*[+\-−%]?""")

    fun normalizeArabic(raw: String): String {
        if (raw.isEmpty()) return ""
        val stripped = BIDI_AND_TASHKEEL_REGEX.replace(raw, "")
        val sb = StringBuilder(stripped.length)
        for (ch in stripped) {
            when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ؤ' -> sb.append('و')
                'ئ' -> sb.append('ي')
                'ى' -> sb.append('ي')
                'ة' -> sb.append('ه')
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                '٫' -> sb.append('.')
                '٬', '،' -> sb.append(',')
                '−', '–', '—' -> sb.append('-')
                '٪' -> sb.append('%')
                else -> sb.append(ch)
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    /**
     * Parses a single string containing a number with optional Arabic/Latin magnitude and sign.
     */
    fun parseNumber(raw: String): Double? {
        val norm = normalizeArabic(raw)
        if (norm.isEmpty()) return null

        val match = findNumericMatch(norm) ?: return null
        val numberStr = match.value
        val numericBase = cleanNumericString(numberStr) ?: return null

        val isNegative = norm.contains('-') && !norm.startsWith("0-")
        val remaining = norm.removeRange(match.range).lowercase()
        val multiplier = detectMagnitude(remaining) ?: detectMagnitude(norm.lowercase()) ?: 1.0

        val signed = if (isNegative && numericBase > 0) -numericBase else numericBase
        val result = signed * multiplier
        return if (result.isFinite()) result else null
    }

    /**
     * Parses percentage values like "+12.4%", "63%", "% 15.2 -", "٦٣٪".
     */
    fun parsePercentage(raw: String): Double? {
        val norm = normalizeArabic(raw)
        if (!norm.contains('%')) {
            return parseNumber(norm)
        }
        val match = findNumericMatch(norm) ?: return null
        val base = cleanNumericString(match.value) ?: return null
        val isNeg = norm.contains('-')
        return if (isNeg && base > 0) -base else base
    }

    /**
     * Extracts all numbers found in a single string.
     */
    fun parseAllNumbers(raw: String): List<Double> {
        val norm = normalizeArabic(raw)
        if (norm.isEmpty()) return emptyList()
        val results = mutableListOf<Double>()
        val tokens = norm.split(" ")
        var i = 0
        while (i < tokens.size) {
            val token = tokens[i]
            val num = parseSimpleNumberToken(token)
            if (num != null) {
                var mult = detectMagnitude(token.lowercase())
                if (mult == null && i + 1 < tokens.size) {
                    mult = detectMagnitude(tokens[i + 1].lowercase())
                    if (mult != null) i++
                }
                if (mult == null && i > 0) {
                    mult = detectMagnitude(tokens[i - 1].lowercase())
                }
                val finalVal = num * (mult ?: 1.0)
                if (finalVal.isFinite()) results.add(finalVal)
            }
            i++
        }
        return results
    }

    /**
     * Combines numeric values and magnitude words that appear in SEPARATE AccessibilityNodes
     * (e.g. node A = "23.5", node B = "ألف" or node A = "مليون", node B = "1.02").
     */
    fun parseNodesWithProximity(nodes: List<UiNodeSnapshot>): List<Pair<UiNodeSnapshot, Double>> {
        val out = mutableListOf<Pair<UiNodeSnapshot, Double>>()
        val usedIndices = mutableSetOf<Int>()

        for (i in nodes.indices) {
            if (i in usedIndices) continue
            val node = nodes[i]
            val norm = normalizeArabic(node.combinedText)
            if (norm.isEmpty()) continue

            // If this node already contains a number + magnitude together
            val directMag = detectMagnitude(norm.lowercase())
            val directNum = findNumericMatch(norm)?.let { cleanNumericString(it.value) }
            if (directNum != null && directMag != null) {
                val neg = norm.contains('-')
                val value = (if (neg && directNum > 0) -directNum else directNum) * directMag
                if (value.isFinite()) {
                    out.add(node to value)
                    usedIndices.add(i)
                }
                continue
            }

            // If this node is purely/mostly a number, look for a nearby magnitude-only node
            if (directNum != null) {
                var pairedMult = 1.0
                for (j in nodes.indices) {
                    if (j == i || j in usedIndices) continue
                    val candidate = nodes[j]
                    val candNorm = normalizeArabic(candidate.combinedText).lowercase()
                    if (candNorm.isEmpty()) continue
                    if (findNumericMatch(candNorm) != null) continue
                    val mag = detectMagnitude(candNorm) ?: continue
                    val sameRow = abs(node.centerY - candidate.centerY) <= 90
                    val nearX = abs(node.centerX - candidate.centerX) <= 320
                    val adjacentIndex = abs(i - j) <= 2
                    if ((sameRow && nearX) || adjacentIndex) {
                        pairedMult = mag
                        usedIndices.add(j)
                        break
                    }
                }
                val neg = norm.contains('-')
                val value = (if (neg && directNum > 0) -directNum else directNum) * pairedMult
                if (value.isFinite()) {
                    out.add(node to value)
                    usedIndices.add(i)
                }
            }
        }
        return out
    }

    fun detectMagnitude(normalizedLowerText: String): Double? {
        val cleaned = normalizedLowerText.replace("ج.م", "")
            .replace("جم", "")
            .replace("جنيه", "")
            .replace("جرام", "")
            .trim()
        for ((word, factor) in MAGNITUDES) {
            if (cleaned.contains(word)) return factor
        }
        val alphaSuffix = Regex("""(?:^|[\d\s])([a-z]{1,2})(?:$|[\s/])""")
            .find(cleaned)?.groupValues?.getOrNull(1)
        if (alphaSuffix != null) {
            LATIN_MAGNITUDES[alphaSuffix]?.let { return it }
        }
        return null
    }

    private fun findNumericMatch(norm: String): MatchResult? {
        val regex = Regex("""\d[\d,]*(?:\.\d+)?""")
        return regex.find(norm)
    }

    private fun parseSimpleNumberToken(token: String): Double? {
        val neg = token.contains('-')
        val match = findNumericMatch(token) ?: return null
        val base = cleanNumericString(match.value) ?: return null
        return if (neg && base > 0) -base else base
    }

    private fun cleanNumericString(rawNum: String): Double? {
        var s = rawNum.trim()
        if (s.isEmpty()) return null
        // Heuristic: if comma appears with exactly 3 trailing digits and no dot, it's thousands separator
        s = if (s.contains(',') && !s.contains('.')) {
            val parts = s.split(',')
            if (parts.size > 1 && parts.drop(1).all { it.length == 3 }) {
                s.replace(",", "")
            } else if (parts.size == 2 && parts[1].length != 3) {
                s.replace(",", ".")
            } else {
                s.replace(",", "")
            }
        } else {
            s.replace(",", "")
        }
        return s.toDoubleOrNull()
    }

    fun formatCompactArabic(value: Double): String {
        if (!value.isFinite()) return "0 ج.م"
        val sign = if (value < 0) "-" else ""
        val absVal = abs(value)
        val unit = when {
            absVal >= 1e33 -> 1e33 to "ديسيليون"
            absVal >= 1e30 -> 1e30 to "نونيليون"
            absVal >= 1e27 -> 1e27 to "أوكتيليون"
            absVal >= 1e24 -> 1e24 to "سبتيليون"
            absVal >= 1e21 -> 1e21 to "سكستيليون"
            absVal >= 1e18 -> 1e18 to "كوينتيليون"
            absVal >= 1e15 -> 1e15 to "كوادريليون"
            absVal >= 1e12 -> 1e12 to "تريليون"
            absVal >= 1e9 -> 1e9 to "مليار"
            absVal >= 1e6 -> 1e6 to "مليون"
            absVal >= 1e3 -> 1e3 to "ألف"
            else -> 1.0 to ""
        }
        return if (unit.second.isEmpty()) {
            val formatted = if (absVal >= 100) String.format("%.0f", absVal)
            else if (absVal >= 10) String.format("%.1f", absVal)
            else String.format("%.2f", absVal)
            "$sign$formatted ج.م"
        } else {
            val scaled = absVal / unit.first
            val formatted = if (scaled >= 100) String.format("%.1f", scaled)
            else String.format("%.2f", scaled)
            "$sign$formatted ${unit.second} ج.م"
        }
    }

    fun formatRateArabic(valuePerSec: Double): String {
        return "+${formatCompactArabic(valuePerSec)}/ث"
    }

    fun formatPercent(pct: Double): String {
        val sign = if (pct > 0) "+" else ""
        return "$sign${String.format("%.1f", pct)}%"
    }

    fun exp10(power: Int): Double = 10.0.pow(power.toDouble())
}
