package com.gabagool.app

import com.gabagool.app.data.network.BarcodeLookupResult
import com.gabagool.app.data.network.OpenFoodFactsClient
import com.gabagool.app.domain.DailyBankEntry
import com.gabagool.app.domain.EnergyUnit
import com.gabagool.app.domain.FoodMassUnit
import com.gabagool.app.domain.LogicalDateCalculator
import com.gabagool.app.domain.MacroSolver
import com.gabagool.app.domain.MacroTotals
import com.gabagool.app.domain.MathExpressionParser
import com.gabagool.app.domain.NutritionCalculator
import com.gabagool.app.domain.QuickAddParser
import com.gabagool.app.domain.SolverCandidate
import com.gabagool.app.domain.TdeeConfidence
import com.gabagool.app.domain.UnitConverter
import com.gabagool.app.domain.WeightSample
import com.gabagool.app.domain.WeightTrendEngine
import com.gabagool.app.domain.WeightUnit
import com.gabagool.app.reminders.ReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class DomainEnginesTest {

    @Test
    fun mathExpressionParser_handlesKitchenMathAndGermanCommas() {
        assertEquals(166.6667, MathExpressionParser.evaluate("500/3")!!, 0.01)
        assertEquals(165.0, MathExpressionParser.evaluate("120+45")!!, 0.001)
        assertEquals(3.0, MathExpressionParser.evaluate("1,5 * 2")!!, 0.001)
        assertEquals(120.0, MathExpressionParser.evaluate("(300-60)/2")!!, 0.001)
        assertNull(MathExpressionParser.evaluate("100/0"))
        assertNull(MathExpressionParser.evaluate("abc"))
    }

    @Test
    fun quickAddParser_parsesAliasesExpressionsAndUnits() {
        val parsed1 = QuickAddParser.parse("mq 250")
        assertEquals("mq", parsed1.query)
        assertEquals(250.0, parsed1.amount!!, 0.001)
        val res1 = QuickAddParser.resolveGrams(parsed1, "tub", 250.0, FoodMassUnit.G)
        assertEquals(250.0, res1.canonicalGrams, 0.001)

        val parsed2 = QuickAddParser.parse("ei 3")
        val res2 = QuickAddParser.resolveGrams(parsed2, "piece", 58.0, FoodMassUnit.G)
        assertEquals(174.0, res2.canonicalGrams, 0.001)
        assertEquals("piece", res2.unitLabel)

        val parsed3 = QuickAddParser.parse("hf 500/3")
        assertEquals("hf", parsed3.query)
        assertEquals(166.6667, parsed3.amount!!, 0.01)

        val parsed4 = QuickAddParser.parse("whey 1.5x")
        val res4 = QuickAddParser.resolveGrams(parsed4, "scoop", 30.0, FoodMassUnit.G)
        assertEquals(45.0, res4.canonicalGrams, 0.001)
    }

    @Test
    fun logicalDateCalculator_respects4AmRollover() {
        val zone = ZoneId.of("Europe/Berlin")
        val lateNight = ZonedDateTime.of(2026, 12, 26, 2, 30, 0, 0, zone).toInstant()
        val morning = ZonedDateTime.of(2026, 12, 26, 4, 5, 0, 0, zone).toInstant()

        assertEquals(LocalDate.of(2026, 12, 25), LogicalDateCalculator.logicalDateFor(lateNight, 4, zone))
        assertEquals(LocalDate.of(2026, 12, 26), LogicalDateCalculator.logicalDateFor(morning, 4, zone))
    }

    @Test
    fun unitConverter_roundTripsCleanly() {
        val kg = 82.4
        val lb = UnitConverter.kgToDisplay(kg, WeightUnit.LB)
        assertEquals(kg, UnitConverter.displayToKg(lb, WeightUnit.LB), 0.0001)

        val g = 250.0
        val oz = UnitConverter.gramsToDisplay(g, FoodMassUnit.OZ)
        assertEquals(g, UnitConverter.displayToGrams(oz, FoodMassUnit.OZ), 0.0001)

        val kcal = 1900.0
        val kj = UnitConverter.kcalToDisplay(kcal, EnergyUnit.KJ)
        assertEquals(kcal, UnitConverter.displayToKcal(kj, EnergyUnit.KJ), 0.0001)
    }

    @Test
    fun satietyAndWeeklyBank_workAsExpected() {
        val quark = NutritionCalculator.macrosForGrams(250.0, 67.0, 12.0, 4.0, 0.2, 0.0)
        val oil = NutritionCalculator.macrosForGrams(20.0, 884.0, 0.0, 0.0, 100.0, 0.0)
        assertTrue(NutritionCalculator.satietyScore(quark) > NutritionCalculator.satietyScore(oil) + 50)

        val bank = NutritionCalculator.calculateWeeklyBank(
            listOf(
                DailyBankEntry("2026-12-20", 1700.0, 1900.0, hasLogs = true),
                DailyBankEntry("2026-12-21", 0.0, 1900.0, hasLogs = false), // skipped day ignored!
                DailyBankEntry("2026-12-22", 1800.0, 1900.0, hasLogs = true)
            )
        )
        assertEquals(300.0, bank.bankedKcal, 0.001)
        assertEquals(2, bank.activeDays)
        assertEquals(0.0, NutritionCalculator.calculateWeeklyBank(emptyList()).bankedKcal, 0.001)
    }

    @Test
    fun weightTrendEngine_handlesSkippedDaysAndEstimatesTdee() {
        val start = LocalDate.of(2026, 11, 1)
        // Simulate steady loss of 0.5 kg/week (~550 kcal/day deficit at 1950 intake => TDEE ~2500)
        // Deliberately skip several weigh-in days and a couple of food logging days!
        val weightOffsets = listOf(0L, 1L, 3L, 7L, 8L, 12L, 16L, 20L, 24L, 28L)
        val samples = weightOffsets.map { day ->
            WeightSample(start.plusDays(day), 85.0 - (day * (0.5 / 7.0)))
        }
        val trend = WeightTrendEngine.computeTrend(samples)
        assertEquals(samples.size, trend.size)
        assertEquals(4L, trend[3].gapDaysSincePrevious)
        assertTrue(trend.last().trendWeightKg < trend.first().trendWeightKg)

        val intakeMap = (0L..28L)
            .filter { it % 5L != 0L } // skip every 5th day of food logging
            .associate { start.plusDays(it) to 1950.0 }

        val tdee = WeightTrendEngine.estimateAdaptiveTdee(trend, intakeMap)
        assertNotNull(tdee.estimatedTdeeKcal)
        assertTrue("Expected TDEE near 2500, got ${tdee.estimatedTdeeKcal}", tdee.estimatedTdeeKcal!! in 2480..2520)
        assertTrue(tdee.confidence == TdeeConfidence.MEDIUM || tdee.confidence == TdeeConfidence.HIGH)
    }

    @Test
    fun macroSolver_suggestsValidHighProteinCombos() {
        val staples = listOf(
            SolverCandidate(1, "Magerquark", 67.0, 12.0, 4.0, 0.2, 0.0, stepGrams = 50.0),
            SolverCandidate(2, "Psyllium Husk", 190.0, 2.0, 2.0, 0.5, 85.0, stepGrams = 5.0, maxGrams = 15.0),
            SolverCandidate(3, "Berries", 45.0, 1.0, 7.5, 0.4, 4.5, stepGrams = 25.0)
        )
        val suggestions = MacroSolver.solve(
            remainingKcal = 250.0,
            remainingProteinG = 30.0,
            remainingFiberG = 10.0,
            candidates = staples
        )
        assertTrue(suggestions.isNotEmpty())
        assertTrue(suggestions.first().totals.kcal <= 295.0)
        assertTrue(suggestions.first().totals.proteinG >= 20.0)
    }

    @Test
    fun openFoodFactsClient_parsesGermanProductWithKjFallback() {
        val sampleJson = """
            {
              "status": 1,
              "product": {
                "product_name_de": "Ja! Speisequark Magerstufe",
                "brands": "Ja!, REWE",
                "serving_quantity": 250,
                "serving_size": "250 g",
                "nutriments": {
                  "energy-kj_100g": 280,
                  "proteins_100g": 12.0,
                  "carbohydrates_100g": 4.1,
                  "fat_100g": 0.2,
                  "fiber_100g": 0.0
                }
              }
            }
        """.trimIndent()
        val result = OpenFoodFactsClient().parseOffResponse("4388844000010", sampleJson)
        assertTrue(result is BarcodeLookupResult.Found)
        val food = (result as BarcodeLookupResult.Found).food
        assertEquals("Ja! Speisequark Magerstufe", food.nameDe)
        assertEquals("Ja!", food.brand)
        assertEquals(280.0 / 4.184, food.kcalPer100g, 0.1)
        assertEquals(12.0, food.proteinPer100g, 0.01)
    }

    @Test
    fun openFoodFactsClient_prefersGermanNameOverEnglishEditWarText() {
        val sampleJson = """
            {
              "status": 1,
              "product": {
                "product_name": "Bio Räucherlachs",
                "product_name_de": "Bio Räucherlachs",
                "product_name_en": "Stop adding English and deleting correct data!",
                "brands": "ALDI",
                "nutriments": { "energy-kcal_100g": 185, "proteins_100g": 22.0 }
              }
            }
        """.trimIndent()
        val result = OpenFoodFactsClient().parseOffResponse("2000000000000", sampleJson)
        val food = (result as BarcodeLookupResult.Found).food
        assertEquals("Bio Räucherlachs", food.nameEn)
        assertEquals("Bio Räucherlachs", food.nameDe)
    }

    @Test
    fun reminderScheduler_respectsWeekdayBitmask() {
        val zone = ZoneId.of("Europe/Berlin")
        // Friday 2026-12-25 10:00 -> weekdays only (Mon..Fri = 31) at 08:00 should jump to Monday 2026-12-28 08:00
        val fridayMorning = ZonedDateTime.of(2026, 12, 25, 10, 0, 0, 0, zone)
        val nextMillis = ReminderScheduler.nextTriggerEpochMillis(
            hour = 8,
            minute = 0,
            daysOfWeekMask = 31,
            now = fridayMorning
        )
        assertNotNull(nextMillis)
        val nextDate = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(nextMillis!!), zone)
        assertEquals(DayOfWeek.MONDAY, nextDate.dayOfWeek)
        assertEquals(8, nextDate.hour)
    }
}
