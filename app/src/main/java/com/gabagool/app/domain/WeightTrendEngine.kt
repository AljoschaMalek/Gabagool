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

    /** Below this, day-to-day water weight swamps any real change. */
    private const val MIN_SPAN_DAYS = 10L
    private const val MIN_WEIGH_INS = 4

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
     *
     * The rate of change is a least-squares fit through the raw weigh-ins. The smoothed trend is good to
     * look at but lags by about [computeTrend]'s tau, which hides roughly a third of the real change
     * over a 28-day window and would pull the estimate towards the current intake.
     */
    fun estimateAdaptiveTdee(
        trendPoints: List<TrendPoint>,
        dailyKcalByDate: Map<LocalDate, Double>,
        windowDays: Long = 28L,
        minValidIntakeKcal: Double = 600.0
    ): AdaptiveTdeeResult {
        if (trendPoints.size < MIN_WEIGH_INS) {
            return AdaptiveTdeeResult(null, null, null, 0, 0, TdeeConfidence.INSUFFICIENT)
        }

        val endPoint = trendPoints.last()
        val windowStart = endPoint.date.minusDays(windowDays)
        val windowPoints = trendPoints.filter { !it.date.isBefore(windowStart) }
        val startPoint = windowPoints.first()

        val spanDays = ChronoUnit.DAYS.between(startPoint.date, endPoint.date)
        if (spanDays < MIN_SPAN_DAYS || windowPoints.size < MIN_WEIGH_INS) {
            return AdaptiveTdeeResult(null, null, null, 0, spanDays, TdeeConfidence.INSUFFICIENT)
        }

        val validIntakes = dailyKcalByDate.entries
            .filter { (date, kcal) ->
                !date.isBefore(startPoint.date) &&
                    // Food eaten on the last weigh-in day isn't on the scale yet (and may be half-logged).
                    date.isBefore(endPoint.date) &&
                    kcal >= minValidIntakeKcal
            }
            .map { it.value }

        val deltaKgPerDay = slopeKgPerDay(windowPoints)
        val deltaKgPerWeek = deltaKgPerDay * 7.0

        if (validIntakes.size < 5) {
            return AdaptiveTdeeResult(
                estimatedTdeeKcal = null,
                trendDeltaKgPerWeek = deltaKgPerWeek,
                avgDailyIntakeKcal = validIntakes.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
                validIntakeDays = validIntakes.size,
                spanDays = spanDays,
                confidence = TdeeConfidence.INSUFFICIENT
            )
        }

        val avgIntake = validIntakes.average()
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

    private fun slopeKgPerDay(points: List<TrendPoint>): Double {
        val origin = points.first().date
        val xs = points.map { ChronoUnit.DAYS.between(origin, it.date).toDouble() }
        val ys = points.map { it.rawWeightKg }
        val meanX = xs.average()
        val meanY = ys.average()
        val varianceX = xs.sumOf { (it - meanX) * (it - meanX) }
        if (varianceX == 0.0) return 0.0
        return xs.zip(ys).sumOf { (x, y) -> (x - meanX) * (y - meanY) } / varianceX
    }
}
