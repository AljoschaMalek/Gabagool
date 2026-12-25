package com.gabagool.app.domain

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class SolverCandidate(
    val foodId: Long,
    val displayName: String,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val fiberPer100g: Double,
    val stepGrams: Double = 25.0,
    val maxGrams: Double = 500.0
)

data class SolverItemPick(
    val candidate: SolverCandidate,
    val grams: Double,
    val totals: MacroTotals
)

data class SolverSuggestion(
    val items: List<SolverItemPick>,
    val totals: MacroTotals,
    val satietyScore: Int,
    val score: Double
)

/**
 * Pure-math "What Fits My Remaining Macros?" solver.
 * Finds 1-item and 2-item combinations from user-tagged staple foods that fit remaining
 * calories while prioritizing remaining protein and fiber/satiety.
 */
object MacroSolver {

    fun solve(
        remainingKcal: Double,
        remainingProteinG: Double,
        remainingFiberG: Double,
        candidates: List<SolverCandidate>,
        maxSuggestions: Int = 5
    ): List<SolverSuggestion> {
        if (remainingKcal < 40.0 || candidates.isEmpty()) return emptyList()

        val usable = candidates
            .filter { it.kcalPer100g > 1.0 && it.stepGrams > 0.0 }
            .take(18)
        if (usable.isEmpty()) return emptyList()

        val suggestions = mutableListOf<SolverSuggestion>()
        val maxAllowedKcal = remainingKcal + 45.0

        // 1-item exact matches
        for (c in usable) {
            val idealGrams = (remainingKcal / c.kcalPer100g) * 100.0
            val snapped = snapGrams(idealGrams, c.stepGrams, c.maxGrams)
            if (snapped > 0.0) {
                val pick = buildPick(c, snapped)
                if (pick.totals.kcal <= maxAllowedKcal && pick.totals.kcal >= remainingKcal * 0.45) {
                    suggestions.add(scoreSuggestion(listOf(pick), remainingKcal, remainingProteinG, remainingFiberG))
                }
            }
        }

        // 2-item combinations
        val ratios = doubleArrayOf(0.35, 0.5, 0.65, 0.8)
        for (i in usable.indices) {
            for (j in i + 1 until usable.size) {
                val a = usable[i]
                val b = usable[j]
                var bestPair: SolverSuggestion? = null

                for (r in ratios) {
                    val gA = snapGrams(((remainingKcal * r) / a.kcalPer100g) * 100.0, a.stepGrams, a.maxGrams)
                    if (gA <= 0.0) continue
                    val pickA = buildPick(a, gA)
                    val remForB = remainingKcal - pickA.totals.kcal
                    if (remForB < 20.0) continue

                    val gB = snapGrams((remForB / b.kcalPer100g) * 100.0, b.stepGrams, b.maxGrams)
                    if (gB <= 0.0) continue
                    val pickB = buildPick(b, gB)

                    val combinedKcal = pickA.totals.kcal + pickB.totals.kcal
                    if (combinedKcal <= maxAllowedKcal && combinedKcal >= remainingKcal * 0.55) {
                        val candidateSuggestion = scoreSuggestion(
                            listOf(pickA, pickB),
                            remainingKcal,
                            remainingProteinG,
                            remainingFiberG
                        )
                        if (bestPair == null || candidateSuggestion.score > bestPair.score) {
                            bestPair = candidateSuggestion
                        }
                    }
                }
                if (bestPair != null) {
                    suggestions.add(bestPair)
                }
            }
        }

        return suggestions
            .sortedByDescending { it.score }
            .distinctBy { s -> s.items.map { it.candidate.foodId }.sorted() }
            .take(maxSuggestions)
    }

    private fun snapGrams(rawGrams: Double, step: Double, maxGrams: Double): Double {
        val clamped = min(rawGrams, maxGrams)
        val steps = (clamped / step).roundToInt().coerceAtLeast(1)
        return min(steps * step, maxGrams)
    }

    private fun buildPick(c: SolverCandidate, grams: Double): SolverItemPick {
        val totals = NutritionCalculator.macrosForGrams(
            grams = grams,
            kcalPer100g = c.kcalPer100g,
            proteinPer100g = c.proteinPer100g,
            carbsPer100g = c.carbsPer100g,
            fatPer100g = c.fatPer100g,
            fiberPer100g = c.fiberPer100g
        )
        return SolverItemPick(c, grams, totals)
    }

    private fun scoreSuggestion(
        picks: List<SolverItemPick>,
        remainingKcal: Double,
        remainingProteinG: Double,
        remainingFiberG: Double
    ): SolverSuggestion {
        val totals = picks.fold(MacroTotals()) { acc, item -> acc + item.totals }
        val satiety = NutritionCalculator.satietyScore(totals)

        val kcalError = abs(remainingKcal - totals.kcal)
        val overPenalty = max(0.0, totals.kcal - remainingKcal) * 1.5
        val kcalScore = max(0.0, 40.0 - (kcalError + overPenalty) / 6.0)

        val proteinScore = if (remainingProteinG > 2.0) {
            min(35.0, (totals.proteinG / remainingProteinG) * 35.0)
        } else {
            min(20.0, totals.proteinG * 0.5)
        }

        val fiberScore = if (remainingFiberG > 1.0) {
            min(15.0, (totals.fiberG / remainingFiberG) * 15.0)
        } else {
            min(10.0, totals.fiberG * 1.0)
        }

        val satietyBonus = satiety * 0.15
        val totalScore = kcalScore + proteinScore + fiberScore + satietyBonus

        return SolverSuggestion(
            items = picks,
            totals = totals,
            satietyScore = satiety,
            score = totalScore
        )
    }
}
