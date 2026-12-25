package com.gabagool.app.domain

import kotlin.math.min
import kotlin.math.roundToInt

data class MacroTotals(
    val kcal: Double = 0.0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    val fiberG: Double = 0.0,
    val totalGrams: Double = 0.0
) {
    operator fun plus(other: MacroTotals): MacroTotals = MacroTotals(
        kcal = kcal + other.kcal,
        proteinG = proteinG + other.proteinG,
        carbsG = carbsG + other.carbsG,
        fatG = fatG + other.fatG,
        fiberG = fiberG + other.fiberG,
        totalGrams = totalGrams + other.totalGrams
    )
}

data class DailyBankEntry(
    val logicalDate: String,
    val loggedKcal: Double,
    val targetKcal: Double,
    val hasLogs: Boolean
)

data class WeeklyBankSummary(
    /** Positive = banked calories available; Negative = over weekly budget. */
    val bankedKcal: Double,
    val totalTargetKcal: Double,
    val totalLoggedKcal: Double,
    val activeDays: Int
)

object NutritionCalculator {

    fun macrosForGrams(
        grams: Double,
        kcalPer100g: Double,
        proteinPer100g: Double,
        carbsPer100g: Double,
        fatPer100g: Double,
        fiberPer100g: Double
    ): MacroTotals {
        val factor = grams / 100.0
        return MacroTotals(
            kcal = kcalPer100g * factor,
            proteinG = proteinPer100g * factor,
            carbsG = carbsPer100g * factor,
            fatG = fatPer100g * factor,
            fiberG = fiberPer100g * factor,
            totalGrams = grams
        )
    }

    /**
     * Satiety / "Hunger Shield" Score (0..100).
     * Rewards protein density, fiber density, and food volume (low energy density) per 100 kcal.
     */
    fun satietyScore(totals: MacroTotals): Int {
        if (totals.kcal <= 1.0) {
            return if (totals.fiberG > 0.5 || totals.totalGrams > 50.0) 95 else 0
        }
        val proteinPer100Kcal = (totals.proteinG / totals.kcal) * 100.0
        val fiberPer100Kcal = (totals.fiberG / totals.kcal) * 100.0
        val gramsPer100Kcal = (totals.totalGrams / totals.kcal) * 100.0

        // Normalize components:
        // - 12g protein / 100 kcal (e.g. Magerquark/chicken) -> full 45 pts
        // - 4g fiber / 100 kcal (e.g. veggies, oats, psyllium) -> full 30 pts
        // - 150g food mass / 100 kcal (e.g. potatoes, fruit, quark) -> full 25 pts
        val proteinPts = min(45.0, (proteinPer100Kcal / 12.0) * 45.0)
        val fiberPts = min(30.0, (fiberPer100Kcal / 4.0) * 30.0)
        val volumePts = min(25.0, (gramsPer100Kcal / 150.0) * 25.0)

        return (proteinPts + fiberPts + volumePts).roundToInt().coerceIn(0, 100)
    }

    /**
     * Computes rolling 7-day calorie bank.
     * Unlogged past days (before today with 0 kcal) are ignored so a skipped tracking day
     * doesn't falsely give you +2000 banked calories.
     */
    fun calculateWeeklyBank(entries: List<DailyBankEntry>, todayIso: String): WeeklyBankSummary {
        val counted = entries.filter { it.hasLogs || it.logicalDate == todayIso }
        if (counted.isEmpty()) {
            return WeeklyBankSummary(0.0, 0.0, 0.0, 0)
        }
        val totalTarget = counted.sumOf { it.targetKcal }
        val totalLogged = counted.sumOf { it.loggedKcal }
        return WeeklyBankSummary(
            bankedKcal = totalTarget - totalLogged,
            totalTargetKcal = totalTarget,
            totalLoggedKcal = totalLogged,
            activeDays = counted.size
        )
    }
}
