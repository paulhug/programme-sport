package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class TodayHealthSignalsTest {
    private val now = Instant.parse("2026-10-07T12:00:00Z")
    private val zone = ZoneId.of("Europe/Paris")
    private fun record(id: Int, type: String, field: String, value: Int, unit: String, at: Instant) =
        EpisodeFixtures.record(id, type, buildJsonObject { put(field, buildJsonObject { put("value", value); put("unit", unit) }) })
            .copy(time = MeasureTime(at.toString(), if (type == "SleepType") at.plusSeconds(8 * 3600).toString() else null))

    @Test fun aDescriptiveSleepDecreaseKeepsItsSignAndNeverCrashesTheDetail() {
        assertEquals("−30 min", healthMetricValue(java.math.BigDecimal("-1800"), "s"))
        assertEquals("0 s", healthMetricValue(java.math.BigDecimal.ZERO, "s"))
    }

    @Test fun observedZeroRemainsRealAndSleepNeverUsesBedtimeEnvelope() = runBlocking {
        val database = SyntheticHealthDatabase()
        val data = database.data
        val records = listOf(
            record(1, "SleepType", "DURATION", 390, "min", now.minusSeconds(12 * 3600)),
            record(2, "RestingHeartRateRecord", "beatsPerMinute", 58, "bpm", now.minusSeconds(3600)),
            record(3, "StepsRecord", "count", 0, "step", now.minusSeconds(1800)),
        )
        data.confirm(EpisodeFixtures.put(data, records).id, true)
        try {
            val signals = readTodayHealthSignals(data, now, zone)
            assertEquals(3, signals.size)
            assertEquals("6 h 30 min", signals.single { it.key.startsWith("sleep_duration|") }.value)
            assertEquals("58 bpm", signals.single { it.key.startsWith("resting_heart_rate|") }.value)
            assertEquals("0 step", signals.single { it.key.startsWith("steps|") }.value)
            assertTrue(signals.all { it.source == "Autre application · Samsung direct" })
            assertEquals(records.toSet(), data.current(now.minusSeconds(24 * 3600), now).records.map { it.raw }.toSet())
        } finally { database.helper.close() }
    }

    @Test fun oldOrExcludedReadingsCannotBecomeTodaysSignals() = runBlocking {
        val database = SyntheticHealthDatabase()
        val data = database.data
        val old = record(1, "HeartRateType", "HEART_RATE", 62, "bpm", now.minusSeconds(2 * 86400))
        val recent = record(2, "RestingHeartRateRecord", "beatsPerMinute", 58, "bpm", now.minusSeconds(3600))
        data.confirm(EpisodeFixtures.put(data, listOf(old, recent)).id, true)
        try {
            val source = data.current(now.minusSeconds(7200), now).records.single()
            data.correct(HealthCorrection.exclude(HealthEpisodes.points(source).single()))
            assertTrue(readTodayHealthSignals(data, now, zone).isEmpty())
        } finally { database.helper.close() }
    }

    @Test fun healthConnectCardioUsesTheActualLatestPointBeyondTheDiscoverySampleAndHonorsCorrections() = runBlocking {
        val database = SyntheticHealthDatabase(); val data = database.data
        val from = now.minusSeconds(1800)
        val raw = EpisodeFixtures.record(4, "HeartRateRecord", buildJsonObject {
            putJsonArray("samples") { repeat(40) { index -> add(buildJsonObject {
                put("time", from.plusSeconds(index * 60L).toString())
                put("beatsPerMinute", buildJsonObject { put("value", 60 + index); put("unit", "bpm") })
            }) } }
        }).let { it.copy(key = it.key.copy(provider = "health_connect"),
            provenance = it.provenance.copy(application = "com.sec.android.app.shealth"),
            time = MeasureTime(from.toString(), now.plusSeconds(3600).toString())) }
        data.confirm(EpisodeFixtures.put(data, listOf(raw)).id, true)
        try {
            val first = readTodayHealthSignals(data, now, zone).single()
            assertEquals("90 bpm", first.value); assertEquals(now, first.at)
            assertEquals("Samsung Health · Health Connect", first.source)
            assertEquals("heart_rate|bpm|${HealthMetricExplorer.sourceKey(raw)}", first.key)
            val original = data.current(from, now.plusSeconds(3600)).records.single()
            val points = HealthEpisodes.points(original)
            data.correct(HealthCorrection.exclude(points.single { it.start == now }))
            val corrected = readTodayHealthSignals(data, now, zone).single()
            assertEquals("89 bpm", corrected.value); assertEquals(now.minusSeconds(60), corrected.at)
            points.filter { it.start < now }.forEach { data.correct(HealthCorrection.exclude(it)) }
            assertTrue(readTodayHealthSignals(data, now, zone).isEmpty())
            assertEquals(raw, data.current(from, now.plusSeconds(3600)).records.single().raw)
        } finally { database.helper.close() }
    }

    @Test fun aSeriesHeaderNeverReturnsAsTodaysCardioWhenItsActualPointsAreExcluded() = runBlocking {
        val database = SyntheticHealthDatabase(); val data = database.data
        val from = now.minusSeconds(3600)
        val raw = EpisodeFixtures.record(5, "HeartRateType", buildJsonObject {
            put("HEART_RATE", buildJsonObject { put("value", 99); put("unit", "bpm") })
            putJsonArray("SERIES_DATA") { add(buildJsonObject {
                put("time", now.minusSeconds(60).toString())
                put("heartRate", buildJsonObject { put("value", 101.25); put("unit", "bpm") })
            }) }
        }).copy(time = MeasureTime(from.toString(), now.toString()))
        data.confirm(EpisodeFixtures.put(data, listOf(raw)).id, true)
        try {
            assertEquals("101,25 bpm", readTodayHealthSignals(data, now, zone).single().value)
            val original = data.current(from, now.plusSeconds(1)).records.single()
            data.correct(HealthCorrection.exclude(HealthEpisodes.points(original).single()))
            assertTrue(readTodayHealthSignals(data, now, zone).isEmpty())
        } finally { database.helper.close() }
    }
}
