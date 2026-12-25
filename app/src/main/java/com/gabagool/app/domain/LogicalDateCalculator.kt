package com.gabagool.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Computes the logical logging date using a configurable day rollover hour (default 04:00).
 * Eating at 01:30 counts toward the previous logical day.
 */
object LogicalDateCalculator {

    fun logicalDateFor(
        instant: Instant = Instant.now(),
        rolloverHour: Int = 4,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): LocalDate {
        val clampedRollover = rolloverHour.coerceIn(0, 12)
        val zoned: ZonedDateTime = instant.atZone(zoneId)
        return if (zoned.hour < clampedRollover) {
            zoned.toLocalDate().minusDays(1)
        } else {
            zoned.toLocalDate()
        }
    }

    fun formatIso(date: LocalDate): String = date.toString()

    fun parseIso(iso: String): LocalDate = LocalDate.parse(iso)
}
