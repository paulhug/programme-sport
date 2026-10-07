package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class HealthCoverageStoreTest {
    @Test fun confirmedMetadataCanBeReadWithCorruptRawChunksAndOnlyActualStartDatesArePresent() {
        val db = SyntheticHealthDatabase()
        try {
            val data = db.data
            val sourceTime = Instant.parse("2024-03-12T10:00:00Z")
            val samsung = EpisodeFixtures.record(1, "ExerciseType").copy(time = MeasureTime(sourceTime.toString(), sourceTime.plusSeconds(86400 * 12).toString()), importedAt = "2026-10-07T00:00:00Z")
            val hc = EpisodeFixtures.record(2, "HeartRateRecord").copy(key = RecordKey("health_connect", "HeartRateRecord", "HC-test"), time = MeasureTime("2024-03-14T10:00:00Z"))
            val run = EpisodeFixtures.put(data, listOf(samsung, hc))
            data.confirm(run.id, true)
            EpisodeFixtures.put(data, listOf(EpisodeFixtures.record(3).copy(time = MeasureTime("2024-03-20T10:00:00Z")))) // unconfirmed
            db.helper.writableDatabase.execSQL("UPDATE chunks SET body=X'00'")
            val result = data.coverageWindow(LocalDate.parse("2024-03-01"), LocalDate.parse("2024-03-31"), ZoneOffset.UTC)
            assertFalse(result.limited)
            val direct = result.channels.single { it.source == HealthImportSource.SAMSUNG_DIRECT }
            assertEquals(1, direct.records)
            assertEquals(listOf(LocalDate.parse("2024-03-12")), direct.days.map { it.day })
            assertEquals(sourceTime, direct.archiveFrom)
            assertEquals(sourceTime.plusSeconds(86400 * 12), direct.archiveUntil)
            assertEquals(1, result.channels.single { it.source == HealthImportSource.HEALTH_CONNECT }.records)
        } finally { db.helper.close() }
    }

    @Test fun aBoundReachedCannotMasqueradeAsAnEmptyDayOrFullTotal() {
        val db = SyntheticHealthDatabase()
        try {
            val data = db.data
            data.confirm(EpisodeFixtures.put(data, (1..3).map { EpisodeFixtures.record(it) }).id, true)
            val result = data.coverageWindow(LocalDate.parse("2026-10-01"), LocalDate.parse("2026-10-31"), ZoneOffset.UTC, limit = 2)
            assertTrue(result.limited)
        } finally { db.helper.close() }
    }

    @Test fun dstAndStartBoundariesAreCalendarDatesOfTheChosenZone() {
        val db = SyntheticHealthDatabase()
        try {
            val data = db.data
            val records = listOf("2026-02-28T23:30:00Z", "2026-03-28T23:30:00Z", "2026-03-29T01:30:00Z", "2026-03-31T22:30:00Z")
                .mapIndexed { i, at -> EpisodeFixtures.record(i).copy(time = MeasureTime(at)) }
            data.confirm(EpisodeFixtures.put(data, records).id, true)
            val result = data.coverageWindow(LocalDate.parse("2026-03-01"), LocalDate.parse("2026-03-31"), ZoneId.of("Europe/Paris"))
            val channel = result.channels.single { it.source == HealthImportSource.SAMSUNG_DIRECT }
            assertEquals(3, channel.records)
            assertEquals(listOf(LocalDate.parse("2026-03-01"), LocalDate.parse("2026-03-29")), channel.days.map { it.day })
            assertEquals(2, channel.days.last().records)
        } finally { db.helper.close() }
    }
}
