package com.gabagool.app.domain

import kotlin.math.ceil

/** The day's budget as a salami: one slice per 100 kcal, so a maintenance day gets a longer salami. */
data class SalamiSlices(val total: Int, val left: Int) {
    companion object {
        const val KCAL_PER_SLICE = 100.0

        fun forDay(targetKcal: Double, eatenKcal: Double): SalamiSlices {
            val total = ceil(targetKcal / KCAL_PER_SLICE).toInt().coerceIn(1, 80)
            val left = ceil((targetKcal - eatenKcal) / KCAL_PER_SLICE).toInt().coerceIn(0, total)
            return SalamiSlices(total = total, left = left)
        }
    }
}
