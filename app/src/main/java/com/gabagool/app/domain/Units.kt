package com.gabagool.app.domain

import kotlinx.serialization.Serializable
import java.util.Locale
import kotlin.math.roundToInt

@Serializable
enum class WeightUnit(val symbol: String) {
    KG("kg"),
    LB("lb")
}

@Serializable
enum class FoodMassUnit(val symbol: String) {
    G("g"),
    OZ("oz")
}

@Serializable
enum class EnergyUnit(val symbol: String) {
    KCAL("kcal"),
    KJ("kJ")
}

@Serializable
enum class RetroactiveUnitPolicy {
    /** Keep the canonical gram amount of past logs unchanged; update their displayed unit count. */
    KEEP_CANONICAL_GRAMS,

    /** Keep the logged unit count (e.g. "2 scoops") and recalculate canonical grams & macros. */
    RECALCULATE_CANONICAL_GRAMS,

    /** Leave historical logs untouched as point-in-time snapshots. */
    KEEP_SNAPSHOT_UNCHANGED
}

object UnitConverter {
    const val KG_PER_LB = 0.45359237
    const val GRAMS_PER_OZ = 28.349523125
    const val KJ_PER_KCAL = 4.184

    fun kgToDisplay(kg: Double, unit: WeightUnit): Double = when (unit) {
        WeightUnit.KG -> kg
        WeightUnit.LB -> kg / KG_PER_LB
    }

    fun displayToKg(value: Double, unit: WeightUnit): Double = when (unit) {
        WeightUnit.KG -> value
        WeightUnit.LB -> value * KG_PER_LB
    }

    fun gramsToDisplay(grams: Double, unit: FoodMassUnit): Double = when (unit) {
        FoodMassUnit.G -> grams
        FoodMassUnit.OZ -> grams / GRAMS_PER_OZ
    }

    fun displayToGrams(value: Double, unit: FoodMassUnit): Double = when (unit) {
        FoodMassUnit.G -> value
        FoodMassUnit.OZ -> value * GRAMS_PER_OZ
    }

    fun kcalToDisplay(kcal: Double, unit: EnergyUnit): Double = when (unit) {
        EnergyUnit.KCAL -> kcal
        EnergyUnit.KJ -> kcal * KJ_PER_KCAL
    }

    fun displayToKcal(value: Double, unit: EnergyUnit): Double = when (unit) {
        EnergyUnit.KCAL -> value
        EnergyUnit.KJ -> value / KJ_PER_KCAL
    }

    /** Bare number in the display unit, for places that show the unit elsewhere. */
    fun energyValue(kcal: Double, unit: EnergyUnit): String = kcalToDisplay(kcal, unit).roundToInt().toString()

    fun formatEnergy(kcal: Double, unit: EnergyUnit): String {
        val value = kcalToDisplay(kcal, unit).roundToInt()
        return "$value ${unit.symbol}"
    }

    fun formatWeight(kg: Double, unit: WeightUnit): String {
        val value = kgToDisplay(kg, unit)
        return String.format(Locale.US, "%.1f %s", value, unit.symbol)
    }

    fun formatFoodMass(grams: Double, unit: FoodMassUnit): String {
        val value = gramsToDisplay(grams, unit)
        return when (unit) {
            FoodMassUnit.G -> if (value >= 10.0) "${value.roundToInt()} g" else String.format(Locale.US, "%.1f g", value)
            FoodMassUnit.OZ -> String.format(Locale.US, "%.2f oz", value)
        }
    }
}
