package com.programmesport

import java.time.LocalDate
import java.time.ZoneId

/** A date-only intention reserves its own civil day, independently from the current settings zone.
 * Existing ActivityCivilTime policy owns explicit source zones and the historical Outdoor fallback. */
internal object PlannedActivityCalendar {
    data class Day(val date: LocalDate, val zone: ZoneId, val fromAt: Long, val untilAt: Long)
    fun sourceDay(activity: Activity, display: ZoneId): Day {
        val source = ActivityCivilTime.at(activity, display)
        val date = source.toLocalDate()
        return Day(date, source.zone, CivilInstant.startOfDay(date, source.zone),
            CivilInstant.startOfDay(date.plusDays(1), source.zone))
    }
}
