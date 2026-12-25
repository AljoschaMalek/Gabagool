package com.gabagool.app.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.exp
import kotlin.math.roundToInt

data class WeightSample(
    val date: LocalDate,
    val weightKg: Double
)

data class TrendPoint(
    val date: LocalDate,
    val rawWeightKg: Double,
    val trendWeightKg: Double,
    val gapDaysSincePrevious: Long
)

enum class TdeeConfidence {
    INSUFFICIENT,
    LOW,
    MEDIUM,
    HIGH
}

data class AdaptiveTdeeResult(
    val estimatedTdeeKcal: Int?,
    val trendDeltaKgPerWeek: Double?,
    val avgDailyIntakeKcal: Int?,
    val validIntakeDays: Int,
    val spanDays: Long,
    val confidence: TdeeConfidence
)

/**
 * Gap-safe weight trend smoothing and adaptive TDEE estimation.
 * Handles skipped weigh-in days and skipped food-log days gracefully.
 */
object WeightTrendEngine {

    private const val KCAL_PER_KG_BODY_TISSUE = 7700.0

    /**
     * Continuous-time exponential moving average:
     *   alpha(dt) = 1 - exp(-dt / tauDays)
     * For daily weigh-ins (dt = 1, tau = 9.5), alpha ≈ 0.10 (classic Hacker's Diet).
     * When days are skipped (e.g. dt = 4 or 10), alpha scales smoothly with elapsed time
     * instead of over-lagging or snapping to raw scale noise.
     */
    fun computeTrend(
        samples: List<WeightSample>,
        tauDays: Double = 9.5
    ): List<TrendPoint> {
        if (samples.isEmpty()) return emptyList()

        // Deduplicate same-day entries by taking the average, then sort ascending by date.
        val sorted = samples
            .groupBy { it.date }
            .map { (date, list) -> WeightSample(date, list.map { it.weightKg }.average()) }
            .sortedBy { it.date }

        val result = mutableListOf<TrendPoint>()
        var currentTrend = sorted.first().weightKg
        var prevDate = sorted.first().date

        for ((index, sample) in sorted.withIndex()) {
            if (index == 0) {
                result.add(
                    TrendPoint(
                        date = sample.date,
                        rawWeightKg = sample.weightKg,
                        trendWeightKg = currentTrend,
                        gapDaysSincePrevious = 0L
                    )
                )
            } else {
                val deltaDays = ChronoUnit.DAYS.between(prevDate, sample.date).coerceAtLeast(1L)
                val alpha = 1.0 - exp(-deltaDays.toDouble() / tauDays)
                currentTrend += alpha * (sample.weightKg - currentTrend)
                result.add(
                    TrendPoint(
                        date = sample.date,
                        rawWeightKg = sample.weightKg,
                        trendWeightKg = currentTrend,
                        gapDaysSincePrevious = deltaDays
                    )
                )
                prevDate = sample.date
            }
        }
        return result
    }

    /**
     * Adaptive TDEE estimation over a trailing window (default 28 days).
     * Ignores unlogged or clearly incomplete days (< minValidIntakeKcal) so missed logging
     * does not corrupt the maintenance calorie estimate.
     */
    fun estimateAdaptiveTdee(
        trendPoints: List<TrendPoint>,
        dailyKcalByDate: Map<LocalDate, Double>,
        windowDays: Long = 28L,
        minValidIntakeKcal: Double = 600.0
    ): AdaptiveTdeeResult {
        if (trendPoints.size < 2) {
            return AdaptiveTdeeResult(null, null, null, 0, 0, TdeeConfidence.INSUFFICIENT)
        }

        val endPoint = trendPoints.last()
        val windowStart = endPoint.date.minusDays(windowDays)
        val startPoint = trendPoints.firstOrNull { !it.date.isBefore(windowStart) } ?: trendPoints.first()

        val spanDays = ChronoUnit.DAYS.between(startPoint.date, endPoint.date)
        if (spanDays < 6L) {
            return AdaptiveTdeeResult(null, null, null, 0, spanDays, TdeeConfidence.INSUFFICIENT)
        }

        val validIntakes = dailyKcalByDate.entries
            .filter { (date, kcal) ->
                !date.isBefore(startPoint.date) &&
                    !date.isAfter(endPoint.date) &&
                    kcal >= minValidIntakeKcal
            }
            .map { it.value }

        if (validIntakes.size < 5) {
            val deltaPerWeek = ((endPoint.trendWeightKg - startPoint.trendWeightKg) / spanDays.toDouble()) * 7.0
            return AdaptiveTdeeResult(
                estimatedTdeeKcal = null,
                trendDeltaKgPerWeek = deltaPerWeek,
                avgDailyIntakeKcal = validIntakes.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
                validIntakeDays = validIntakes.size,
                spanDays = spanDays,
                confidence = TdeeConfidence.INSUFFICIENT
            )
        }

        val avgIntake = validIntakes.average()
        val deltaKg = endPoint.trendWeightKg - startPoint.trendWeightKg
        val deltaKgPerDay = deltaKg / spanDays.toDouble()
        val deltaKgPerWeek = deltaKgPerDay * 7.0
        val dailyEnergyImbalanceKcal = deltaKgPerDay * KCAL_PER_KG_BODY_TISSUE
        val rawTdee = (avgIntake - dailyEnergyImbalanceKcal).coerceIn(1000.0, 5500.0)

        val coverage = validIntakes.size.toDouble() / spanDays.toDouble()
        val confidence = when {
            spanDays >= 21L && validIntakes.size >= 16 && coverage >= 0.7 -> TdeeConfidence.HIGH
            spanDays >= 12L && validIntakes.size >= 9 && coverage >= 0.5 -> TdeeConfidence.MEDIUM
            else -> TdeeConfidence.LOW
        }

        return AdaptiveTdeeResult(
            estimatedTdeeKcal = rawTdee.roundToInt(),
            trendDeltaKgPerWeek = deltaKgPerWeek,
            avgDailyIntakeKcal = avgIntake.roundToInt(),
            validIntakeDays = validIntakes.size,
            spanDays = spanDays,
            confidence = confidence
        )
    }
}
