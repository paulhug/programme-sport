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
            assertTrue(signals.all { it.source == "test.synthetic" })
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
}
