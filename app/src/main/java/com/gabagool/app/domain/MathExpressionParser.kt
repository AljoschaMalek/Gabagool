package com.gabagool.app.domain

/**
 * Safe recursive-descent arithmetic expression parser for inline kitchen math
 * (e.g. "500/3", "120+45", "1,5 * 250", "(300-60)/2").
 * Supports both '.' and ',' decimal separators.
 */
object MathExpressionParser {

    fun evaluate(rawInput: String): Double? {
        val normalized = rawInput
            .trim()
            .replace(',', '.')
            .replace(" ", "")
        if (normalized.isEmpty()) return null

        val parser = Parser(normalized)
        val result = parser.parseExpression() ?: return null
        if (!parser.isAtEnd()) return null
        if (result.isNaN() || result.isInfinite()) return null
        return result
    }

    private class Parser(private val input: String) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= input.length

        fun parseExpression(): Double? {
            var left = parseTerm() ?: return null
            while (!isAtEnd()) {
                when (peek()) {
                    '+' -> {
                        pos++
                        val right = parseTerm() ?: return null
                        left += right
                    }
                    '-' -> {
                        pos++
                        val right = parseTerm() ?: return null
                        left -= right
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parseTerm(): Double? {
            var left = parseFactor() ?: return null
            while (!isAtEnd()) {
                when (peek()) {
                    '*', 'x', 'X' -> {
                        pos++
                        val right = parseFactor() ?: return null
                        left *= right
                    }
                    '/' -> {
                        pos++
                        val right = parseFactor() ?: return null
                        if (right == 0.0) return null
                        left /= right
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parseFactor(): Double? {
            if (isAtEnd()) return null
            return when (peek()) {
                '+' -> {
                    pos++
                    parseFactor()
                }
                '-' -> {
                    pos++
                    parseFactor()?.let { -it }
                }
                '(' -> {
                    pos++
                    val value = parseExpression() ?: return null
                    if (isAtEnd() || peek() != ')') return null
                    pos++
                    value
                }
                else -> parseNumber()
            }
        }

        private fun parseNumber(): Double? {
            val start = pos
            var seenDot = false
            while (!isAtEnd()) {
                val c = peek()
                if (c.isDigit()) {
                    pos++
                } else if (c == '.' && !seenDot) {
                    seenDot = true
                    pos++
                } else {
                    break
                }
            }
            if (start == pos) return null
            return input.substring(start, pos).toDoubleOrNull()
        }

        private fun peek(): Char = input[pos]
    }
}
