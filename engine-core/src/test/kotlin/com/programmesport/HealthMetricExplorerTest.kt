package com.programmesport

import com.programmesport.healtharchive.*
import java.math.BigDecimal
import java.time.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class HealthMetricExplorerTest {
    private val zone = ZoneId.of("Europe/Paris")
    private fun value(number: Int, id: String, at: String = "2026-10-07T10:00:00Z", source: String = "device-a") =
        HealthDashboardValue("heart_rate", "Cardio", "Fréquence cardiaque", BigDecimal(number), "bpm",
            Instant.parse(at), id, "Synthetic source", "fields.samples[$id].beatsPerMinute", source)
    private fun raw(unit: String = "bpm", number: Int = 64) = RawHealthRecord(
        RecordKey("health_connect", "HeartRateRecord", "synthetic"), MeasureTime("2026-10-07T10:00:00Z", "2026-10-07T10:30:00Z"),
        Provenance("test.synthetic", sdkVersion = "SYNTHETIC"), "2026-10-07T20:00:00Z",
        buildJsonObject { put("samples", buildJsonArray { add(buildJsonObject {
            put("time", "2026-10-07T10:12:34Z"); put("beatsPerMinute", buildJsonObject { put("value", number); put("unit", unit) })
        }) }) })

    @Test fun actualCalendarMonthIsNotThirtyDaysAndDstDayIsNotTwentyFourHours() {
        val month = HealthMetricPeriod.MONTH.range(LocalDate.of(2026, 2, 28), zone)
        assertEquals(LocalDate.of(2026, 2, 1), month.from.atZone(zone).toLocalDate())
        assertEquals(28, Duration.between(month.from, month.until).toDays())
        val autumn = HealthMetricPeriod.DAY.range(LocalDate.of(2026, 10, 25), zone)
        assertEquals(25, Duration.between(autumn.from, autumn.until).toHours())
        val spring = HealthMetricPeriod.DAY.range(LocalDate.of(2026, 3, 29), zone)
        assertEquals(23, Duration.between(spring.from, spring.until).toHours())
    }

    @Test fun repeatedHourKeepsTwoActualInstantsAndHalfOpenWindow() {
        val day = LocalDate.of(2026, 10, 25)
        val first = HealthMetricPeriod.HOUR.range(day, zone, hourOffset = 2 * 3600)
        val second = HealthMetricPeriod.HOUR.range(day, zone, hourOffset = 3 * 3600)
        assertEquals(first.until, second.from)
        assertEquals(first.from.atZone(zone).toLocalTime(), second.from.atZone(zone).toLocalTime())
        assertNotEquals(first.from.atZone(zone).offset, second.from.atZone(zone).offset)
        assertFalse(first.contains(first.until))
        assertTrue(second.contains(first.until))
    }

    @Test fun allBeforeArchiveStartRemainsAValidEmptyPastWindow() {
        val day = LocalDate.of(2024, 10, 7)
        val range = HealthMetricPeriod.ALL.range(day, zone, first = LocalDate.of(2026, 1, 1))
        assertEquals(day, range.from.atZone(zone).toLocalDate())
        assertEquals(day.plusDays(1), range.until.atZone(zone).toLocalDate())
        assertFalse(range.contains(Instant.parse("2026-01-01T10:00:00Z")))
    }

    @Test fun exactStatisticsDoNotDuplicateReplaysAndMissingNeverBecomesZero() {
        val a = value(60, "a"); val b = value(80, "b")
        val statistics = HealthMetricExplorer.statistics(listOf(a, b, a), zone)!!
        assertEquals(2, statistics.observations)
        assertEquals(BigDecimal("70.000000"), statistics.mean)
        assertEquals(BigDecimal("70.0"), statistics.median)
        assertEquals(a, statistics.minimum); assertEquals(b, statistics.maximum)
        assertNull(statistics.lowerQuartile)
        assertNull(HealthMetricExplorer.statistics(emptyList(), zone))
    }

    @Test fun descriptiveBaselineNeedsEightObservationsAndIncompatibleDevicesAreRejected() {
        val statistics = HealthMetricExplorer.statistics((1..8).map { value(it * 10, "$it") }, zone)!!
        assertEquals(0, BigDecimal("27.5").compareTo(statistics.lowerQuartile))
        assertEquals(0, BigDecimal("62.5").compareTo(statistics.upperQuartile))
        try { HealthMetricExplorer.statistics(listOf(value(60, "a"), value(80, "b", source = "device-b")), zone); fail("sources mixed") }
        catch (e: IllegalArgumentException) { assertEquals("HEALTH_INCOMPARABLE_SERIES", e.message) }
    }

    @Test fun fineCatalogKeepsNoSampleValueAndUnknownUnitsDoNotCreateMetrics() {
        val record = raw()
        val projection = HealthBrowseProjection.compact(record)
        assertFalse(projection.fields.containsKey("samples"))
        assertFalse(projection.fields.toString().contains("64"))
        val descriptor = HealthMetricExplorer.descriptors(VersionedHealthRecord("rev", projection)).single()
        assertEquals("heart_rate", descriptor.metric)
        assertEquals("bpm", descriptor.unit)
        assertEquals(Instant.parse("2026-10-07T10:12:34Z"), descriptor.at)
        assertTrue(HealthMetricExplorer.catalog(raw("UNVERIFIED_SOURCE_UNIT")).isEmpty())
        assertTrue(HealthMetricExplorer.catalog(raw(number = -1)).isEmpty())
        assertEquals(record, raw())
    }

    @Test fun pointValueKeepsItsSourceTimeAndExplicitExclusion() {
        val record = raw()
        val point = HealthEpisodes.points(VersionedHealthRecord("rev", record)).single()
        val metric = HealthMetricExplorer.value(point, record)!!
        assertEquals(Instant.parse("2026-10-07T10:12:34Z"), metric.at)
        assertEquals("fields.samples[0].beatsPerMinute", metric.path)
        assertNull(HealthMetricExplorer.value(point.copy(excludedByUser = true), record))
        assertNull(HealthMetricExplorer.value(point.copy(isSummary = true), record))
    }

    @Test fun simultaneousEventsRemainPluralAndUnmatchedCardioNeverInfersRest() {
        fun episode(id: String, kind: HealthEpisodeKind, from: String, until: String) = HealthEpisode(id, kind, id,
            Instant.parse(from), Instant.parse(until), ContextConfidence.OBSERVED, emptyList(), emptyList(), emptyList(), "Synthetic")
        val run = episode("run", HealthEpisodeKind.RUN, "2026-10-07T09:00:00Z", "2026-10-07T11:00:00Z")
        val sleep = episode("sleep", HealthEpisodeKind.SLEEP, "2026-10-07T09:30:00Z", "2026-10-07T10:30:00Z")
        val a = value(90, "a"); val b = value(60, "b", "2026-10-07T11:00:00Z")
        val contexts = HealthMetricExplorer.contextIndex(listOf(a, b), listOf(run, sleep))
        assertEquals(setOf("run", "sleep"), contexts.getValue(a.id).map { it.id }.toSet())
        assertTrue(contexts.getValue(b.id).isEmpty())
    }

    @Test fun pathologicallyOverlappingContextsStopBeforeAnUnboundedMatrix() {
        val events = (1..1000).map { HealthEpisode("event-$it", HealthEpisodeKind.SPORT, "Synthetic",
            Instant.parse("2026-10-07T09:00:00Z"), Instant.parse("2026-10-07T11:00:00Z"),
            ContextConfidence.OBSERVED, emptyList(), emptyList(), emptyList(), "Synthetic") }
        assertThrows(IllegalStateException::class.java) {
            HealthMetricExplorer.contextIndex((1..50).map { value(60, "$it") }, events)
        }.also { assertEquals("HEALTH_METRIC_CONTEXT_LIMIT", it.message) }
    }
}
