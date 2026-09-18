package com.programmesport

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class ObservationAnalyticsTest {
    private fun time(date: String) = Instant.parse(date).toEpochMilli()

    private val day = time("2026-09-10T12:00:00Z")

    private fun observation(
        id: String,
        value: Double,
        at: Long = day,
        metric: String = "weight",
        unit: String = "kg",
        origin: Origin = Origin.MANUAL,
        source: String = "balance",
    ) = Observation(id, metric, value, unit, at, "UTC", Source(origin, source, at = at))

    private fun series(
        values: List<Observation>,
        grouping: MeasureGrouping = MeasureGrouping.DAY,
        zone: String = "UTC",
        origin: Origin? = null,
        source: String? = null,
    ) =
        ObservationAnalytics.series(
            values,
            "weight",
            "kg",
            day - 365L * 86400000,
            day + 365L * 86400000,
            zone,
            grouping,
            origin,
            source,
        )

    @Test
    fun unitsSourcesOriginsAndTimeBoundariesCannotBeSilentlyMixed() {
        val values =
            listOf(
                observation("a", 80.0),
                observation("b", 82.0, origin = Origin.IMPORTED, source = "Samsung"),
                observation("c", 176.0, unit = "lb"),
                observation("d", 20.0, metric = "fat_pct", unit = "%"),
                observation("e", 100.0, at = day - 1),
                observation("f", 105.0, at = day + 1),
            )
        val result =
            ObservationAnalytics.series(
                values,
                "weight",
                "kg",
                day,
                day,
                "UTC",
                origin = Origin.IMPORTED,
                source = "Samsung",
            )
        assertEquals(listOf("b"), result.raw.map { it.id })
        assertEquals(82.0, result.summary!!.mean, 0.0)
    }

    @Test
    fun globalMeanWeightsEveryMeasurementAndMissingDaysAreNotFilled() {
        val result =
            series(
                listOf(
                    observation("a", 70.0),
                    observation("b", 80.0, day + 1000),
                    observation("c", 90.0, day + 2000),
                    observation("d", 100.0, day + 3 * 86400000),
                )
            )
        assertEquals(2, result.buckets.size)
        assertEquals(listOf(3, 1), result.buckets.map { it.summary.count })
        assertEquals(85.0, result.summary!!.mean, .00001)
        assertEquals(85.0, result.summary.median, 0.0)
        assertEquals(70.0, result.summary.minimum, 0.0)
        assertEquals(100.0, result.summary.maximum, 0.0)
        assertEquals(4, result.distribution.sumOf { it.count })
    }

    @Test
    fun dailyBucketsFollowLocalCalendarAcrossDaylightSaving() {
        val first = time("2026-03-29T00:30:00Z")
        val second = time("2026-03-29T22:30:00Z")
        val result =
            series(
                listOf(observation("a", 80.0, first), observation("b", 81.0, second)),
                zone = "Europe/Paris",
            )
        assertEquals(
            listOf(time("2026-03-28T23:00:00Z"), time("2026-03-29T22:00:00Z")),
            result.buckets.map { it.at },
        )
        assertEquals(23 * 3600000L, result.buckets[1].at - result.buckets[0].at)
    }

    @Test
    fun weeksStartOnMondayAndMonthsOnFirstDayWithoutMovingTheFacts() {
        val values =
            listOf(
                observation("a", 80.0, time("2026-08-31T12:00:00Z")),
                observation("b", 81.0, day),
            )
        assertEquals(
            listOf(time("2026-08-31T00:00:00Z"), time("2026-09-07T00:00:00Z")),
            series(values, MeasureGrouping.WEEK).buckets.map { it.at },
        )
        assertEquals(
            listOf(time("2026-08-01T00:00:00Z"), time("2026-09-01T00:00:00Z")),
            series(values, MeasureGrouping.MONTH).buckets.map { it.at },
        )
        assertEquals(values, series(values).raw)
    }

    @Test
    fun percentPointsAndRelativePercentAreDifferentAndZeroHasNoRelativeChange() {
        val values =
            listOf(
                observation("a", 20.0, metric = "fat_pct", unit = "%"),
                observation("b", 18.0, at = day + 1, metric = "fat_pct", unit = "%"),
            )
        val s = ObservationAnalytics.series(values, "fat_pct", "%", day, day + 1, "UTC").summary!!
        assertEquals(-2.0, s.change!!, 0.0)
        assertEquals(-10.0, s.relativeChangePercent!!, .00001)
        assertNull(
            series(listOf(observation("a", 0.0), observation("b", 1.0, day + 1)))
                .summary!!
                .relativeChangePercent
        )
    }

    @Test
    fun rawModeKeepsDistinctRecordsEvenWhenValuesAndTimesMatch() {
        val values = listOf(observation("b", 80.0), observation("a", 80.0))
        val result = series(values, MeasureGrouping.RAW)
        assertEquals(listOf("a", "b"), result.raw.map { it.id })
        assertEquals(2, result.buckets.size)
        assertEquals(listOf(MeasureDistribution(80.0, 80.0, 2)), result.distribution)
        assertEquals(result, series(values.reversed(), MeasureGrouping.RAW))
    }

    @Test
    fun emptySingletonAndNonFiniteDataDoNotInventAnEvolution() {
        assertNull(series(emptyList()).summary)
        val singleton =
            series(
                listOf(
                    observation("a", 80.0),
                    observation("b", Double.NaN),
                    observation("c", Double.POSITIVE_INFINITY),
                )
            )
        assertEquals(1, singleton.raw.size)
        assertNull(singleton.summary!!.change)
        assertNull(singleton.summary.relativeChangePercent)
    }

    @Test
    fun distributionIncludesItsMaximumExactlyOnceAndStatisticsStayFiniteForLargeValues() {
        val result = series((0..16).map { observation("$it", it.toDouble()) })
        assertEquals(17, result.distribution.sumOf { it.count })
        assertEquals(16.0, result.distribution.last().upper, 0.0)
        assertEquals(3, result.distribution.last().count)
        val large = series(listOf(observation("a", 1e308), observation("b", 1e308)))
        assertTrue(large.summary!!.mean.isFinite())
        assertTrue(large.summary.median.isFinite())
    }
}
