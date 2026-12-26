package com.gabagool.app.domain

/**
 * Deterministic shorthand parser for fast local-DB logging (zero LLM required).
 * Examples:
 *  - "mq 250"         -> query="mq", amount=250.0, unitHint=null
 *  - "hf 500/3"       -> query="hf", amount=166.666..., unitHint=null
 *  - "whey 1.5x"      -> query="whey", amount=1.5, unitHint=UnitHint.DEFAULT_PORTION
 *  - "ei 3"           -> query="ei", amount=3.0, unitHint=null
 *  - "mq 250g"        -> query="mq", amount=250.0, unitHint=UnitHint.GRAMS
 *  - "oats 2oz"       -> query="oats", amount=2.0, unitHint=UnitHint.OUNCES
 *  - "kart 1.5kg"     -> query="kart", amount=1500.0, unitHint=UnitHint.GRAMS
 *  - "mq 500 / 3 g"   -> query="mq", amount=166.666..., unitHint=UnitHint.GRAMS
 */
data class ParsedQuickAdd(
    val query: String,
    val amount: Double?,
    val unitHint: UnitHint
)

enum class UnitHint {
    AUTO,
    GRAMS,
    OUNCES,
    DEFAULT_PORTION
}

object QuickAddParser {

    private const val PORTION_COUNT_LIMIT = 10.0
    private const val SPOON_COUNT_LIMIT = 4.0
    private const val SPOON_PORTION_MAX_GRAMS = 20.0
    private const val OPERATORS = "+-*/("
    private val UNIT_WORDS = setOf("g", "kg", "ml", "oz", "x")

    fun parse(rawInput: String): ParsedQuickAdd {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ParsedQuickAdd("", null, UnitHint.AUTO)

        val tokens = trimmed.split(Regex("\\s+"))
        if (tokens.size == 1) {
            return ParsedQuickAdd(query = tokens[0], amount = null, unitHint = UnitHint.AUTO)
        }

        // Longest quantity at the end wins, so "mq 500 / 3" and "mq 250 g" work with spaces too.
        for (start in 1 until tokens.size) {
            val tail = parseQuantityTokens(tokens.drop(start)) ?: continue
            val query = tokens.take(start).joinToString(" ")
            return ParsedQuickAdd(query = query, amount = tail.first, unitHint = tail.second)
        }

        // Check if the first token is a quantity (e.g., "250g mq" or "3 ei")
        val parsedHead = parseQuantityToken(tokens.first())
        if (parsedHead != null) {
            val query = tokens.drop(1).joinToString(" ").trim()
            return ParsedQuickAdd(query = query, amount = parsedHead.first, unitHint = parsedHead.second)
        }

        return ParsedQuickAdd(query = trimmed, amount = null, unitHint = UnitHint.AUTO)
    }

    /**
     * Resolves canonical grams and display unit quantity for a matched food.
     */
    fun resolveGrams(
        parsed: ParsedQuickAdd,
        defaultPortionLabel: String?,
        defaultPortionGrams: Double?,
        preferredMassUnit: FoodMassUnit
    ): ResolvedQuantity {
        val hasCustomPortion = !defaultPortionLabel.isNullOrBlank() && (defaultPortionGrams ?: 0.0) > 0.0
        val amount = parsed.amount

        if (amount == null) {
            return if (hasCustomPortion) {
                ResolvedQuantity(
                    canonicalGrams = defaultPortionGrams!!,
                    inputQuantity = 1.0,
                    unitLabel = defaultPortionLabel!!,
                    gramsPerUnit = defaultPortionGrams
                )
            } else {
                ResolvedQuantity(
                    canonicalGrams = 100.0,
                    inputQuantity = 100.0,
                    unitLabel = "g",
                    gramsPerUnit = 1.0
                )
            }
        }

        return when (parsed.unitHint) {
            UnitHint.GRAMS -> ResolvedQuantity(
                canonicalGrams = amount,
                inputQuantity = amount,
                unitLabel = "g",
                gramsPerUnit = 1.0
            )
            UnitHint.OUNCES -> ResolvedQuantity(
                canonicalGrams = UnitConverter.displayToGrams(amount, FoodMassUnit.OZ),
                inputQuantity = amount,
                unitLabel = "oz",
                gramsPerUnit = UnitConverter.GRAMS_PER_OZ
            )
            UnitHint.DEFAULT_PORTION -> {
                if (hasCustomPortion) {
                    ResolvedQuantity(
                        canonicalGrams = amount * defaultPortionGrams!!,
                        inputQuantity = amount,
                        unitLabel = defaultPortionLabel!!,
                        gramsPerUnit = defaultPortionGrams
                    )
                } else {
                    ResolvedQuantity(
                        canonicalGrams = amount * 100.0,
                        inputQuantity = amount,
                        unitLabel = "100g",
                        gramsPerUnit = 100.0
                    )
                }
            }
            UnitHint.AUTO -> {
                // Small numbers (<= 10) on foods with a custom portion default to portion count (e.g. "ei 3", "whey 1.5").
                // Larger numbers (> 10) default to mass (e.g. "mq 250", "hf 80").
                // Spoon-sized portions are the exception: "oil 10" means 10 g, not 10 tablespoons.
                val isSpoonSized = (defaultPortionGrams ?: 0.0) <= SPOON_PORTION_MAX_GRAMS
                val portionCountLimit = if (isSpoonSized) SPOON_COUNT_LIMIT else PORTION_COUNT_LIMIT
                if (hasCustomPortion && amount <= portionCountLimit) {
                    ResolvedQuantity(
                        canonicalGrams = amount * defaultPortionGrams!!,
                        inputQuantity = amount,
                        unitLabel = defaultPortionLabel!!,
                        gramsPerUnit = defaultPortionGrams
                    )
                } else if (preferredMassUnit == FoodMassUnit.OZ) {
                    ResolvedQuantity(
                        canonicalGrams = UnitConverter.displayToGrams(amount, FoodMassUnit.OZ),
                        inputQuantity = amount,
                        unitLabel = "oz",
                        gramsPerUnit = UnitConverter.GRAMS_PER_OZ
                    )
                } else {
                    ResolvedQuantity(
                        canonicalGrams = amount,
                        inputQuantity = amount,
                        unitLabel = "g",
                        gramsPerUnit = 1.0
                    )
                }
            }
        }
    }

    /** Joins spaced-out tokens, but only across an operator or before a unit, so "omega 3 2" never becomes 32. */
    private fun parseQuantityTokens(tokens: List<String>): Pair<Double, UnitHint>? {
        val joinable = tokens.zipWithNext().all { (left, right) ->
            left.last() in OPERATORS || right.first() in "+-*/)" || right.lowercase() in UNIT_WORDS
        }
        return if (joinable) parseQuantityToken(tokens.joinToString("")) else null
    }

    private fun parseQuantityToken(token: String): Pair<Double, UnitHint>? {
        val lower = token.lowercase()
        if (lower.endsWith("kg") && lower.length > 2) {
            val kilos = MathExpressionParser.evaluate(lower.dropLast(2)) ?: return null
            return if (kilos > 0.0) kilos * 1000.0 to UnitHint.GRAMS else null
        }
        val (expr, hint) = when {
            lower.endsWith("g") && lower.length > 1 ->
                lower.dropLast(1) to UnitHint.GRAMS
            lower.endsWith("ml") && lower.length > 2 ->
                lower.dropLast(2) to UnitHint.GRAMS
            lower.endsWith("oz") && lower.length > 2 ->
                lower.dropLast(2) to UnitHint.OUNCES
            lower.endsWith("x") && lower.length > 1 ->
                lower.dropLast(1) to UnitHint.DEFAULT_PORTION
            else -> lower to UnitHint.AUTO
        }
        val value = MathExpressionParser.evaluate(expr) ?: return null
        if (value <= 0.0) return null
        return value to hint
    }
}

data class ResolvedQuantity(
    val canonicalGrams: Double,
    val inputQuantity: Double,
    val unitLabel: String,
    val gramsPerUnit: Double
)
