package com.programmesport

import com.programmesport.healtharchive.*
import java.math.BigDecimal
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class HealthMetricAggregatesTest {
    private val day = LocalDate.of(2026, 10, 7)
    private val zone = ZoneId.of("Europe/Paris")
    private fun point(day: LocalDate, value: Int, id: String, source: String = "watch-a") = HealthDashboardValue(
        "heart_rate", "Cardio", "Cardio", BigDecimal(value), "bpm", day.atTime(10, 0).atZone(zone).toInstant(),
        id, "SYNTHETIC", "samples[$id]", source)
    private fun aggregate(day: LocalDate, vararg values: HealthDashboardValue): HealthMetricDayAggregate? {
        val range = HealthMetricPeriod.DAY.range(day, zone)
        return HealthMetricDayAccumulator(day, range.from, range.until).also { it.add(values.toList()) }.build()
    }
    @Test fun globalMeanIsWeightedByActualSampleCountNotByObservedDays() {
        val a = point(day, 80, "a"); val b = point(day, 120, "b"); val c = point(day.plusDays(2), 60, "c")
        val first = aggregate(day, a, b, a)!!
        assertEquals(2L, first.count)
        assertNull(aggregate(day.plusDays(1)))
        val result = HealthMetricAggregates.statistics(listOf(first, aggregate(day.plusDays(2), c)!!, first))!!
        assertEquals(3L, result.observations); assertEquals(2, result.daysObserved)
        assertEquals(BigDecimal("86.666667"), result.mean)
        assertEquals(c, result.minimum); assertEquals(b, result.maximum); assertEquals(c, result.latest)
        assertNull(result.dayLowerQuartile)
    }
    @Test fun sourceMixingAndConflictingSameDayResultsAreRejected() {
        val a = aggregate(day, point(day, 80, "a"))!!
        val b = aggregate(day, point(day, 90, "b", "watch-b"))!!
        assertThrows(IllegalArgumentException::class.java) { HealthMetricAggregates.statistics(listOf(a, b)) }
        val changed = aggregate(day, point(day, 100, "c"))!!
        assertThrows(IllegalArgumentException::class.java) { HealthMetricAggregates.statistics(listOf(a, changed)) }
    }
    @Test fun baselineQuartilesAreDailyMeansAndNeedEightObservedDays() {
        val days = (0..7).map { offset -> val date = day.plusDays(offset.toLong()); aggregate(date, point(date, 60 + offset * 2, "$offset"))!! }
        val result = HealthMetricAggregates.statistics(days)!!
        assertEquals(0, BigDecimal("63.5").compareTo(result.dayLowerQuartile))
        assertEquals(0, BigDecimal("70.5").compareTo(result.dayUpperQuartile))
        assertNull(HealthMetricAggregates.statistics(days.take(7))!!.dayLowerQuartile)
    }
    @Test fun dstAndPartialCalendarWindowKeepsOriginalPointTimes() {
        val date = LocalDate.of(2026, 10, 25); val range = HealthMetricPeriod.DAY.range(date, zone)
        assertEquals(25, Duration.between(range.from, range.until).toHours())
        val a = point(date, 80, "a").copy(at = range.from.plusSeconds(3600).plusNanos(123456789))
        val result = HealthMetricDayAccumulator(date, a.at, a.at.plusSeconds(1)).also { it.add(listOf(a)) }.build()!!
        assertEquals(a.at, result.minimum.at)
        assertThrows(IllegalArgumentException::class.java) { HealthMetricDayAccumulator(date, a.at.plusNanos(1), a.at.plusSeconds(1)).add(listOf(a)) }
    }
}
