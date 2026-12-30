package dev.kbd01.ime.engine

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.pow

/**
 * Deterministic offline inline math & unit conversion evaluator.
 * Detects expressions ending in "=" immediately before the cursor, e.g.:
 *   "450*1.18="     -> "531"
 *   "200+15%="      -> "230"
 *   "70kg to lbs="  -> "154.32 lbs"
 *   "100 f to c="   -> "37.78 c"
 */
object InlineEvaluator {
    data class EvalResult(
        val expressionWithEquals: String,
        val displayResult: String,
        val charsToReplace: Int,
    )

    private val unitPattern = Regex(
        """(-?\d+(?:\.\d+)?)\s*([a-zA-Z]+)\s+(?:to|in)\s+([a-zA-Z]+)=$""",
        RegexOption.IGNORE_CASE,
    )

    private val mathTailPattern = Regex(
        """([0-9+\-*/^%().×÷]+)=$""",
    )

    private val lengthToMeters = mapOf(
        "mm" to 0.001,
        "cm" to 0.01,
        "m" to 1.0,
        "meter" to 1.0,
        "meters" to 1.0,
        "km" to 1000.0,
        "in" to 0.0254,
        "inch" to 0.0254,
        "inches" to 0.0254,
        "ft" to 0.3048,
        "foot" to 0.3048,
        "feet" to 0.3048,
        "yd" to 0.9144,
        "mi" to 1609.344,
        "mile" to 1609.344,
        "miles" to 1609.344,
    )

    private val massToKg = mapOf(
        "mg" to 0.000001,
        "g" to 0.001,
        "kg" to 1.0,
        "lb" to 0.45359237,
        "lbs" to 0.45359237,
        "oz" to 0.028349523125,
    )

    private val volumeToLiters = mapOf(
        "ml" to 0.001,
        "l" to 1.0,
        "gal" to 3.785411784,
        "qt" to 0.946352946,
        "floz" to 0.0295735295625,
    )

    private val speedToMps = mapOf(
        "ms" to 1.0,
        "kmh" to 1.0 / 3.6,
        "kph" to 1.0 / 3.6,
        "mph" to 0.44704,
    )

    private val dataToBytes = mapOf(
        "b" to 1.0,
        "kb" to 1024.0,
        "mb" to 1024.0 * 1024.0,
        "gb" to 1024.0 * 1024.0 * 1024.0,
        "tb" to 1024.0 * 1024.0 * 1024.0 * 1024.0,
    )

    fun evaluateBeforeCursor(textBeforeCursor: String): EvalResult? {
        if (!textBeforeCursor.endsWith("=")) return null

        // 1. Check unit conversion phrases first (allows spaces like "70kg to lbs=")
        val unitMatch = unitPattern.find(textBeforeCursor)
        if (unitMatch != null) {
            val rawVal = unitMatch.groupValues[1].toDoubleOrNull()
            val from = unitMatch.groupValues[2].lowercase()
            val to = unitMatch.groupValues[3].lowercase()
            if (rawVal != null) {
                val converted = convertUnits(rawVal, from, to)
                if (converted != null && converted.isFinite()) {
                    return EvalResult(
                        expressionWithEquals = unitMatch.value,
                        displayResult = "${formatNumber(converted)} $to",
                        charsToReplace = unitMatch.value.length,
                    )
                }
            }
        }

        // 2. Check arithmetic expression ending in '='
        val mathMatch = mathTailPattern.find(textBeforeCursor) ?: return null
        val expr = mathMatch.groupValues[1]
            .replace('×', '*')
            .replace('÷', '/')
        // Ignore trivial single numbers like "5=" with no operator
        if (expr.none { it in "+-*/^%" }) return null

        val value = runCatching { MathParser(preprocessPercent(expr)).parse() }.getOrNull() ?: return null
        if (!value.isFinite()) return null
        return EvalResult(
            expressionWithEquals = mathMatch.value,
            displayResult = formatNumber(value),
            charsToReplace = mathMatch.value.length,
        )
    }

    /**
     * Converts intuitive "200+15%" -> "200+(200*0.15)" and standalone "50%" -> "(50/100)".
     */
    private fun preprocessPercent(expr: String): String {
        val addSubPct = Regex("""(\d+(?:\.\d+)?)([+\-])(\d+(?:\.\d+)?)%""")
        var out = addSubPct.replace(expr) { m ->
            val base = m.groupValues[1]
            val op = m.groupValues[2]
            val pct = m.groupValues[3]
            "$base$op($base*$pct/100)"
        }
        val barePct = Regex("""(\d+(?:\.\d+)?)%""")
        out = barePct.replace(out) { m -> "(${m.groupValues[1]}/100)" }
        return out
    }

    private fun convertUnits(value: Double, from: String, to: String): Double? {
        if (from == to) return value
        // Temperature
        if (from in setOf("c", "f", "k") && to in setOf("c", "f", "k")) {
            val celsius = when (from) {
                "c" -> value
                "f" -> (value - 32.0) * 5.0 / 9.0
                "k" -> value - 273.15
                else -> return null
            }
            return when (to) {
                "c" -> celsius
                "f" -> celsius * 9.0 / 5.0 + 32.0
                "k" -> celsius + 273.15
                else -> null
            }
        }
        convertLinear(value, from, to, massToKg)?.let { return it }
        convertLinear(value, from, to, lengthToMeters)?.let { return it }
        convertLinear(value, from, to, volumeToLiters)?.let { return it }
        convertLinear(value, from, to, speedToMps)?.let { return it }
        convertLinear(value, from, to, dataToBytes)?.let { return it }
        return null
    }

    private fun convertLinear(value: Double, from: String, to: String, table: Map<String, Double>): Double? {
        val f = table[from] ?: return null
        val t = table[to] ?: return null
        return value * f / t
    }

    private fun formatNumber(value: Double): String {
        val cleaned = if (abs(value) < 1e-12) 0.0 else value
        val bd = BigDecimal.valueOf(cleaned).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros()
        // Round neatly to 2 decimals if non-integer and close, otherwise preserve precision up to 4
        val two = BigDecimal.valueOf(cleaned).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
        val display = if (bd.scale() <= 2) bd else two
        return display.toPlainString()
    }

    private class MathParser(private val input: String) {
        private var pos = 0

        fun parse(): Double {
            val result = parseExpression()
            require(pos == input.length) { "Unexpected token at $pos" }
            return result
        }

        private fun parseExpression(): Double {
            var left = parseTerm()
            while (pos < input.length) {
                when (input[pos]) {
                    '+' -> { pos++; left += parseTerm() }
                    '-' -> { pos++; left -= parseTerm() }
                    else -> break
                }
            }
            return left
        }

        private fun parseTerm(): Double {
            var left = parsePower()
            while (pos < input.length) {
                when (input[pos]) {
                    '*' -> { pos++; left *= parsePower() }
                    '/' -> {
                        pos++
                        val d = parsePower()
                        require(d != 0.0) { "Division by zero" }
                        left /= d
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parsePower(): Double {
            val base = parseUnary()
            if (pos < input.length && input[pos] == '^') {
                pos++
                val exp = parsePower()
                return base.pow(exp)
            }
            return base
        }

        private fun parseUnary(): Double {
            if (pos < input.length) {
                when (input[pos]) {
                    '+' -> { pos++; return parseUnary() }
                    '-' -> { pos++; return -parseUnary() }
                }
            }
            return parsePrimary()
        }

        private fun parsePrimary(): Double {
            if (pos < input.length && input[pos] == '(') {
                pos++
                val v = parseExpression()
                require(pos < input.length && input[pos] == ')') { "Missing closing paren" }
                pos++
                return v
            }
            val start = pos
            while (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) pos++
            require(pos > start) { "Expected number at $pos" }
            return input.substring(start, pos).toDouble()
        }
    }
}
