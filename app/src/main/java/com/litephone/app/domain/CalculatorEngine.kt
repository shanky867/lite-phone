package com.litephone.app.domain

import java.text.DecimalFormat
import kotlin.math.abs

/**
 * Pure Kotlin arithmetic expression evaluator and offline unit converter.
 */
object CalculatorEngine {

    enum class UnitCategory(val label: String, val units: List<String>) {
        LENGTH("Length", listOf("m", "km", "cm", "mi", "ft", "in")),
        WEIGHT("Weight", listOf("kg", "g", "lb", "oz")),
        TEMP("Temp", listOf("°C", "°F", "K")),
        SPEED("Speed", listOf("km/h", "mph", "m/s")),
        DATA("Data", listOf("MB", "GB", "KB", "TB")),
    }

    private val NUMBER_FORMAT = DecimalFormat("#,##0.######")

    /** Evaluates `+`, `-`, `*`, `/`, `%`, parentheses, and decimals cleanly, or returns null on error. */
    fun evaluateExpression(expression: String): String? {
        val tokens = expression.replace("×", "*").replace("÷", "/").replace(",", "").trim()
        if (tokens.isEmpty()) return null
        val parser = Parser(tokens)
        val value = runCatching {
            val v = parser.parseExpression()
            parser.skipWhitespace()
            if (parser.pos < tokens.length || v.isNaN() || v.isInfinite()) return null
            v
        }.getOrNull() ?: return null
        return formatNumber(value)
    }

    fun convertUnit(
        value: Double,
        fromUnit: String,
        toUnit: String,
        category: UnitCategory,
    ): Double {
        if (fromUnit == toUnit) return value
        return when (category) {
            UnitCategory.TEMP -> convertTemp(value, fromUnit, toUnit)
            else -> {
                val base = value * factorToBase(fromUnit, category)
                base / factorToBase(toUnit, category)
            }
        }
    }

    fun formatNumber(value: Double): String {
        val safe = if (abs(value) < 1e-12) 0.0 else value
        return NUMBER_FORMAT.format(safe)
    }

    private fun convertTemp(value: Double, from: String, to: String): Double {
        val celsius = when (from) {
            "°C" -> value
            "°F" -> (value - 32.0) * 5.0 / 9.0
            "K" -> value - 273.15
            else -> value
        }
        return when (to) {
            "°C" -> celsius
            "°F" -> celsius * 9.0 / 5.0 + 32.0
            "K" -> celsius + 273.15
            else -> celsius
        }
    }

    private fun factorToBase(unit: String, category: UnitCategory): Double = when (category) {
        UnitCategory.LENGTH -> when (unit) {
            "m" -> 1.0
            "km" -> 1000.0
            "cm" -> 0.01
            "mi" -> 1609.344
            "ft" -> 0.3048
            "in" -> 0.0254
            else -> 1.0
        }
        UnitCategory.WEIGHT -> when (unit) {
            "kg" -> 1.0
            "g" -> 0.001
            "lb" -> 0.45359237
            "oz" -> 0.028349523125
            else -> 1.0
        }
        UnitCategory.SPEED -> when (unit) {
            "m/s" -> 1.0
            "km/h" -> 1.0 / 3.6
            "mph" -> 0.44704
            else -> 1.0
        }
        UnitCategory.DATA -> when (unit) {
            "KB" -> 1.0
            "MB" -> 1024.0
            "GB" -> 1024.0 * 1024.0
            "TB" -> 1024.0 * 1024.0 * 1024.0
            else -> 1.0
        }
        UnitCategory.TEMP -> 1.0
    }

    private class Parser(private val src: String) {
        var pos = 0

        fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                skipWhitespace()
                x = when {
                    match('+') -> x + parseTerm()
                    match('-') -> x - parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                skipWhitespace()
                x = when {
                    match('*') -> x * parseFactor()
                    match('/') -> {
                        val d = parseFactor()
                        if (abs(d) < 1e-15) Double.NaN else x / d
                    }
                    match('%') -> x / 100.0 * parseFactorOrOne()
                    else -> return x
                }
            }
        }

        private fun parseFactorOrOne(): Double {
            skipWhitespace()
            return if (pos < src.length && (src[pos].isDigit() || src[pos] == '(' || src[pos] == '.')) {
                parseFactor()
            } else {
                1.0
            }
        }

        private fun parseFactor(): Double {
            skipWhitespace()
            if (match('+')) return parseFactor()
            if (match('-')) return -parseFactor()
            if (match('(')) {
                val x = parseExpression()
                if (!match(')')) return Double.NaN
                return x
            }
            val start = pos
            while (pos < src.length && (src[pos].isDigit() || src[pos] == '.')) {
                pos++
            }
            if (pos == start) return Double.NaN
            return src.substring(start, pos).toDoubleOrNull() ?: Double.NaN
        }

        private fun match(ch: Char): Boolean {
            skipWhitespace()
            if (pos < src.length && src[pos] == ch) {
                pos++
                return true
            }
            return false
        }
    }
}
