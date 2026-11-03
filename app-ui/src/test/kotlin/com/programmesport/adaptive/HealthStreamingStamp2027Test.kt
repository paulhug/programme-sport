package com.programmesport.adaptive

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.experience.health.HistoryRead
import com.programmesport.experience.health.HistoryResolution
import com.programmesport.healtharchive.*
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/**
 * The 50_000_000 streamed-receipt ceiling withholds the whole stamp.
 * Framework SQLite via Robolectric. Not SQLCipher, not an instrumentation run, not a Galaxy archive.
 * A lowered ceiling uses the same refusal; it does not publish the rows already walked.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthStreamingStamp2027Test {
    private val zone = ZoneId.of("Europe/Paris")
    private val day = LocalDate.of(2024, 6, 17)
    private val types = setOf("WeightRecord")

    private fun database() = FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(ApplicationProvider.getApplicationContext())
            .name(ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()))
            .callback(object : SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
                override fun onConfigure(db: SupportSQLiteDatabase) = HealthDataStore.configureDatabase(db)
                override fun onCreate(db: SupportSQLiteDatabase) = HealthDataStore.createSchema(db)
                override fun onUpgrade(db: SupportSQLiteDatabase, a: Int, b: Int) = HealthDataStore.upgradeSchema(db, a, b)
            }).build())

    private fun put(data: HealthDataStore, records: List<RawHealthRecord>) {
        val spec = buildJsonObject { put("legacyArchive", "SYNTHETIC stamp") }
        records.chunked(250).forEach { page ->
            val run = data.begin(spec, listOf(HealthImportTask("synthetic", spec)))
            val cursor = ArchiveCursor("synthetic", run.id, null)
            data.append(run.id, "synthetic", ArchiveBatch(cursor, cursor.copy(page = 1, complete = true), page, requestContext = spec))
            data.confirm(run.id, true)
        }
    }

    private fun weight(index: Int) = RawHealthRecord(
        RecordKey("health_connect", "WeightRecord", "SYNTHETIC-stamp-$index"),
        MeasureTime(day.atTime(8, 0).atZone(zone).plusSeconds(index.toLong()).toInstant().toString()),
        Provenance("test.synthetic", deviceId = "SYNTHETIC-SCALE", sdkVersion = "SYNTHETIC", modifiedAt = "2026-10-11T00:00:00Z"),
        "2026-10-11T00:00:00Z",
        buildJsonObject { put("weight", buildJsonObject { put("value", 70); put("unit", "kg") }) })

    private fun heart(id: String) = RawHealthRecord(
        RecordKey("health_connect", "HeartRateRecord", id),
        MeasureTime(day.atTime(10, 0).atZone(zone).toInstant().toString(), day.atTime(10, 0).atZone(zone).plusSeconds(3).toInstant().toString()),
        Provenance("test.synthetic", deviceId = "SYNTHETIC-WATCH", sdkVersion = "SYNTHETIC", modifiedAt = "2026-10-11T00:00:00Z"),
        "2026-10-11T00:00:00Z",
        buildJsonObject {
            put("heartRate", buildJsonObject { put("value", 999); put("unit", "bpm") })
            putJsonArray("samples") {
                add(buildJsonObject {
                    put("time", day.atTime(10, 0).atZone(zone).toInstant().plusNanos(123456789).toString())
                    put("beatsPerMinute", buildJsonObject { put("value", 80); put("unit", "bpm") })
                })
            }
        })

    private fun window(): Pair<java.time.Instant, java.time.Instant> {
        val from = day.atStartOfDay(zone).toInstant()
        return from to day.plusDays(1).atStartOfDay(zone).toInstant()
    }

    @Test fun onePastTheCeilingWithholdsTheReceiptAndTheChunkBoundarySeesEveryRow() {
        val db = database()
        try {
            val data = HealthDataStore(db.writableDatabase)
            val (from, until) = window()
            assertThrows(IllegalArgumentException::class.java) {
                data.streamingProjectionStamp(from, until, types, ceiling = HealthDataStore.STREAMING_STAMP_CEILING + 1) {}
            }
            put(data, (0 until 1025).map(::weight))
            val whole = data.streamingProjectionStamp(from, until, types) {}
            val again = data.streamingProjectionStamp(from, until, types) {}
            assertNotNull(whole)
            assertEquals(whole, again)
            assertNotNull(data.streamingProjectionStamp(from, until, types, ceiling = 1025) {})
            assertNull(data.streamingProjectionStamp(from, until, types, ceiling = 1024) {})
            put(data, listOf(weight(1025)))
            val moved = data.streamingProjectionStamp(from, until, types) {}
            assertNotNull(moved)
            assertNotEquals(whole, moved)
        } finally {
            db.close()
            ApplicationProvider.getApplicationContext<android.content.Context>().deleteDatabase(db.databaseName)
        }
    }

    @Test fun aWriteDuringTheStampRefusesTheHistoryInsteadOfAPartialReady() = runBlocking {
        val db = database()
        try {
            val data = HealthDataStore(db.writableDatabase)
            val (from, until) = window()
            put(data, listOf(heart("SYNTHETIC-stamp-heart")))
            var seen = 0L
            var wrote = false
            val read = readHealthHistory2027(data, com.programmesport.experience.health.SeriesKey("heart_rate", "bpm", "health_connect:test.synthetic:SYNTHETIC-WATCH"),
                day, day, HistoryResolution.YEAR, zone) { scanned ->
                seen = scanned
                if (!wrote && scanned > 0) {
                    wrote = true
                    put(data, listOf(heart("SYNTHETIC-stamp-heart-2")))
                }
            }
            assertTrue(wrote)
            assertTrue(seen > 0)
            assertSame(HistoryRead.Refused, read)
            val (stableFrom, stableUntil) = window()
            val after = data.streamingProjectionStamp(stableFrom, stableUntil, setOf("HeartRateRecord")) {}
            assertNotNull(after)
            val quiet = readHealthHistory2027(data, com.programmesport.experience.health.SeriesKey("heart_rate", "bpm", "health_connect:test.synthetic:SYNTHETIC-WATCH"),
                day, day, HistoryResolution.YEAR, zone)
            assertTrue(quiet is HistoryRead.Ready)
            assertEquals(2, (quiet as HistoryRead.Ready).buckets.sumOf { it.count }.toInt())
        } finally {
            db.close()
            ApplicationProvider.getApplicationContext<android.content.Context>().deleteDatabase(db.databaseName)
        }
    }

    @Test fun cancellationDuringTheStampPublishesNothing() {
        val db = database()
        try {
            val data = HealthDataStore(db.writableDatabase)
            val (from, until) = window()
            put(data, listOf(weight(0)))
            var calls = 0
            val thrown = assertThrows(CancellationException::class.java) {
                data.streamingProjectionStamp(from, until, types) {
                    if (++calls > 1) throw CancellationException("SYNTHETIC-stamp-cancel")
                }
            }
            assertEquals("SYNTHETIC-stamp-cancel", thrown.message)
            assertTrue(calls > 1)
            assertNotNull(data.streamingProjectionStamp(from, until, types) {})
        } finally {
            db.close()
            ApplicationProvider.getApplicationContext<android.content.Context>().deleteDatabase(db.databaseName)
        }
    }
}
