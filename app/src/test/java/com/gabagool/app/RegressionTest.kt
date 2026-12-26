package com.gabagool.app

import com.gabagool.app.data.backup.BackupCodec
import com.gabagool.app.data.backup.GabagoolBackup
import com.gabagool.app.data.db.FoodLogEntity
import com.gabagool.app.data.db.SeedFoods
import com.gabagool.app.data.network.BarcodeLookupResult
import com.gabagool.app.data.network.OpenFoodFactsClient
import com.gabagool.app.domain.FoodMassUnit
import com.gabagool.app.domain.QuickAddParser
import com.gabagool.app.domain.SalamiSlices
import com.gabagool.app.domain.WeightSample
import com.gabagool.app.domain.WeightTrendEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** One test per bug that was found and fixed, so none of them can come back quietly. */
class RegressionTest {

    private fun grams(input: String, label: String?, portionGrams: Double?): Pair<String, Double> {
        val parsed = QuickAddParser.parse(input)
        return parsed.query to QuickAddParser.resolveGrams(parsed, label, portionGrams, FoodMassUnit.G).canonicalGrams
    }

    @Test
    fun quickAdd_acceptsSpacesAndKilograms() {
        assertEquals("mq" to 250.0, grams("mq 250 g", "tub", 250.0))
        assertEquals("mq" to 250.0, grams("mq 500 / 2", "tub", 250.0))
        assertEquals("mq" to 165.0, grams("mq 120 + 45", "tub", 250.0))
        assertEquals("kart" to 1500.0, grams("kart 1,5kg", "medium", 150.0))
        assertEquals("kart" to 1000.0, grams("kart 1 kg", "medium", 150.0))
    }

    @Test
    fun quickAdd_neverGluesSeparateNumbersTogether() {
        val parsed = QuickAddParser.parse("omega 3 2")
        assertEquals("omega 3", parsed.query)
        assertEquals(2.0, parsed.amount!!, 0.001)
    }

    @Test
    fun quickAdd_treatsSpoonSizedPortionsAsGramsFromFiveUp() {
        assertEquals(10.0, grams("oil 10", "tbsp (10g)", 10.0).second, 0.001)
        assertEquals(20.0, grams("oil 2", "tbsp (10g)", 10.0).second, 0.001)
        assertEquals(100.0, grams("oil 10x", "tbsp (10g)", 10.0).second, 0.001)
        assertEquals(348.0, grams("ei 6", "piece", 58.0).second, 0.001)
    }

    @Test
    fun backup_rejectsFilesThatAreNotBackups() {
        for (junk in listOf("{}", "[]", "not json", "{\"schemaVersion\":1}", "{\"foods\":[],\"foodLogs\":[]}")) {
            assertTrue("Accepted: $junk", runCatching { BackupCodec.decode(junk) }.isFailure)
        }
        val newer = BackupCodec.encode(GabagoolBackup(schemaVersion = 999))
        assertTrue(runCatching { BackupCodec.decode(newer) }.isFailure)
    }

    @Test
    fun backup_roundTrips() {
        val original = GabagoolBackup(foods = SeedFoods.initialFoods(), foodLogs = listOf(sampleLog))
        assertEquals(original, BackupCodec.decode(BackupCodec.encode(original)))
    }

    @Test
    fun tdee_ignoresHalfLoggedLastDay() {
        val start = LocalDate.of(2026, 11, 1)
        val trend = WeightTrendEngine.computeTrend((0L..14L).map { WeightSample(start.plusDays(it), 80.0) })
        val intake = (0L..13L).associate { start.plusDays(it) to 2000.0 } + (start.plusDays(14) to 650.0)
        assertEquals(2000, WeightTrendEngine.estimateAdaptiveTdee(trend, intake).estimatedTdeeKcal)
    }

    @Test
    fun tdee_waitsForEnoughData() {
        val start = LocalDate.of(2026, 11, 1)
        val intake = (0L..30L).associate { start.plusDays(it) to 2000.0 }
        val shortSpan = WeightTrendEngine.computeTrend((0L..7L).map { WeightSample(start.plusDays(it), 80.0) })
        assertNull(WeightTrendEngine.estimateAdaptiveTdee(shortSpan, intake).estimatedTdeeKcal)
        val twoPoints = WeightTrendEngine.computeTrend(listOf(0L, 20L).map { WeightSample(start.plusDays(it), 80.0) })
        assertNull(WeightTrendEngine.estimateAdaptiveTdee(twoPoints, intake).estimatedTdeeKcal)
    }

    @Test
    fun rescalingALog_movesEverythingTogether() {
        val doubled = sampleLog.scaledBy(2.0)
        assertEquals(500.0, doubled.canonicalGrams, 0.001)
        assertEquals(2.0, doubled.inputQuantity, 0.001)
        assertEquals(335.0, doubled.kcal, 0.001)
        assertEquals(60.0, doubled.proteinG, 0.001)
        assertEquals(1.0, sampleLog.copy(isQuickEstimate = true).scaledBy(2.0).inputQuantity, 0.001)
    }

    @Test
    fun salami_hasOneSlicePerHundredKcal() {
        assertEquals(SalamiSlices(total = 19, left = 12), SalamiSlices.forDay(1900.0, 702.0))
        assertEquals(SalamiSlices(total = 24, left = 24), SalamiSlices.forDay(2400.0, 0.0))
        assertEquals(SalamiSlices(total = 19, left = 1), SalamiSlices.forDay(1900.0, 1899.0))
        assertEquals(SalamiSlices(total = 19, left = 0), SalamiSlices.forDay(1900.0, 2500.0))
    }

    @Test
    fun openFoodFacts_readsPlainEnergyFieldAsKilojoules() {
        val json = """{"status":1,"product":{"product_name":"X","nutriments":{"energy_100g":418.4}}}"""
        val result = OpenFoodFactsClient().parseOffResponse("4388844000010", json) as BarcodeLookupResult.Found
        assertEquals(100.0, result.food.kcalPer100g, 0.01)
    }

    private val sampleLog = FoodLogEntity(
        id = 7, logicalDate = "2026-12-25", loggedAtEpochMs = 1, foodId = 1, labelSnapshot = "Quark",
        canonicalGrams = 250.0, inputQuantity = 1.0, unitLabel = "tub", gramsPerUnitAtLogTime = 250.0,
        kcal = 167.5, proteinG = 30.0, carbsG = 10.0, fatG = 0.5, fiberG = 0.0
    )
}
