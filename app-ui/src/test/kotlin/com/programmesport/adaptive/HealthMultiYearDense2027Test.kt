package com.programmesport.adaptive

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.SupportSQLiteQuery
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.experience.health.HistoryRead
import com.programmesport.experience.health.HistoryResolution
import com.programmesport.experience.health.SeriesKey
import com.programmesport.healtharchive.*
import java.io.File
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Several years plus a dense series. Framework SQLite under Robolectric, not SQLCipher or Galaxy. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthMultiYearDense2027Test {
    private val zone = ZoneId.of("Europe/Paris")
    private fun open(name: String) = FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration
        .builder(ApplicationProvider.getApplicationContext()).name(name)
        .callback(object : SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
            override fun onConfigure(db: SupportSQLiteDatabase) = HealthDataStore.configureDatabase(db)
            override fun onCreate(db: SupportSQLiteDatabase) = HealthDataStore.createSchema(db)
            override fun onUpgrade(db: SupportSQLiteDatabase, a: Int, b: Int) = HealthDataStore.upgradeSchema(db, a, b)
        }).build())
    private fun put(data: HealthDataStore, records: List<RawHealthRecord>) {
        val spec = buildJsonObject { put("legacyArchive", "SYNTHETIC multi-year") }
        records.chunked(24).forEach { page ->
            var run = data.begin(spec, listOf(HealthImportTask("fixture", spec)))
            val cursor = run.tasks.single().cursor ?: ArchiveCursor("fixture", run.id, null)
            run = data.append(run.id, "fixture", ArchiveBatch(cursor, cursor.copy(page = cursor.page + 1, complete = true), page, requestContext = spec))
            data.confirm(run.id, true)
        }
    }
    private class Trace(private val db: SupportSQLiteDatabase) : SupportSQLiteDatabase by db {
        var rawQueries = 0
        override fun query(query: SupportSQLiteQuery): Cursor {
            if (query.sql.contains("FROM chunks")) rawQueries++
            return db.query(query)
        }
    }

    @Test fun severalYearsAndADenseSeriesStayExactWithoutHourSplitting() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        var db = open(name)
        val from = LocalDate.of(2021, 1, 4)
        val through = LocalDate.of(2025, 12, 29)
        val denseDay = LocalDate.of(2024, 6, 15)
        val importedAt = Instant.parse(HealthMixedArchiveFixture.RECEIVED)
        val results = mutableListOf<JsonObject>()
        try {
            val trace = Trace(db.writableDatabase)
            var data = HealthDataStore(trace)
            val weekly = generateSequence(from) { it.plusWeeks(1) }.takeWhile { it <= through }.map { day ->
                HealthMixedArchiveFixture.heart("week-$day", day.atTime(12, 0).atZone(zone), 40, 60)
            }.toList()
            val dense = (0 until 8).flatMap { offset ->
                val day = denseDay.plusDays(offset.toLong())
                listOf(
                    HealthMixedArchiveFixture.heart("dense-$day", day.atTime(10, 0).atZone(zone), 21_000, 1),
                    HealthMixedArchiveFixture.heart("dense-$day-b", day.atTime(10, 0).atZone(zone), 100, 30, 1),
                )
            }
            val dst = LocalDate.of(2025, 10, 26)
            val dstRecord = HealthMixedArchiveFixture.heart("dst-$dst", dst.atTime(0, 30).atZone(zone), 40, 60)
            put(data, weekly + dstRecord)
            dense.chunked(1).forEach { put(data, it) }
            val selected = SeriesKey("heart_rate", "bpm", HealthMetricExplorer.sourceKey(weekly.first()))
            val other = SeriesKey("heart_rate", "bpm", HealthMetricExplorer.sourceKey(dense[1]))
            val expectedMine = weekly.size * 40L + 40L + 8 * 21_000L
            val expectedOther = 8 * 100L
            suspend fun read(label: String, start: LocalDate, end: LocalDate, resolution: HistoryResolution): HistoryRead.Ready {
                trace.rawQueries = 0
                val before = System.nanoTime()
                val heapBefore = Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() }
                val actual = readHealthHistory2027(data, selected, start, end, resolution, zone) as HistoryRead.Ready
                results += buildJsonObject {
                    put("reading", label); put("resolution", resolution.name)
                    put("elapsedMs", (System.nanoTime() - before) / 1e6)
                    put("rawChunkQueries", trace.rawQueries)
                    put("heapBeforeBytes", heapBefore)
                    put("heapAfterBytes", Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() })
                    put("buckets", actual.buckets.size)
                }
                return actual
            }
            val years = read("five-years", from, through, HistoryResolution.YEAR)
            assertEquals(expectedMine, years.buckets.filter { it.series == selected }.sumOf { it.count })
            assertEquals(expectedOther, years.buckets.filter { it.series == other }.sumOf { it.count })
            assertEquals(2, years.buckets.map { it.series.sourceKey }.distinct().size)
            assertTrue(years.buckets.all { it.latestAt != importedAt })
            assertTrue("Dense days were reread by the hour: ${trace.rawQueries} chunk queries", trace.rawQueries < 80)
            val months = read("same-range-months", from, through, HistoryResolution.MONTH)
            assertEquals(expectedMine, months.buckets.filter { it.series == selected }.sumOf { it.count })
            assertEquals(0, trace.rawQueries)
            val empty = read("empty-days", LocalDate.of(2022, 1, 1), LocalDate.of(2022, 1, 2), HistoryResolution.DAY)
            assertTrue(empty.buckets.isEmpty())
            val days = read("dense-days", denseDay, denseDay.plusDays(7), HistoryResolution.DAY)
            assertEquals(8 * 21_000L + 40L, days.buckets.filter { it.series == selected }.sumOf { it.count })
            assertEquals(8, days.buckets.filter { it.series == selected }.size)
            assertTrue(days.buckets.none { it.from == denseDay.plusDays(8) })
            val fullDay = HealthMetricRange(denseDay.atStartOfDay(zone).toInstant(), denseDay.plusDays(1).atStartOfDay(zone).toInstant())
            val whole = runCatching { readHealthMetricWindow(data, fullDay, zone) }
            val refusedDay = whole.exceptionOrNull()?.let { healthViewLimit(it) } == true
            val limitedDay = whole.getOrNull()?.let { it.limited && it.values.isEmpty() } == true
            assertTrue("A dense day must not be returned as a shortened list", refusedDay || limitedDay)
            val sliceEnd = denseDay.atTime(10, 15).atZone(zone).toInstant()
            val slice = readHealthMetricWindow(data, HealthMetricRange(denseDay.atTime(10, 0).atZone(zone).toInstant(), sliceEnd), zone)
            assertFalse(slice.limited)
            assertEquals(900, slice.values.count { it.sourceKey == selected.sourceKey && it.metric == "heart_rate" })
            val dstRead = read("dst-day", dst, dst, HistoryResolution.DAY)
            assertEquals(40L, dstRead.buckets.filter { it.series == selected }.sumOf { it.count })
            assertEquals(dst, dstRead.buckets.single { it.series == selected }.from)
            val raw = data.current(fullDay.from, fullDay.until).records.single { it.raw.key.externalId.endsWith("dense-$denseDay") }
            data.correct(HealthCorrection.exclude(HealthEpisodes.points(raw).first { !it.isSummary }))
            val revised = readHealthHistory2027(data, selected, denseDay, denseDay, HistoryResolution.DAY, zone) as HistoryRead.Ready
            assertEquals(20_999L, revised.buckets.filter { it.series == selected }.sumOf { it.count })
            assertEquals(raw.raw, data.current(fullDay.from, fullDay.until).records.single { it.raw.key == raw.raw.key }.raw)
            var changed = false
            val refused = readHealthHistory2027(data, selected, denseDay, denseDay.plusDays(1), HistoryResolution.DAY, zone) {
                if (!changed) {
                    changed = true
                    put(data, listOf(HealthMixedArchiveFixture.heart("concurrent", denseDay.plusDays(1).atTime(11, 0).atZone(zone), 3, 60)))
                }
            }
            assertTrue(changed)
            assertSame(HistoryRead.Refused, refused)
            try {
                readHealthHistory2027(data, selected, from, from.plusWeeks(2), HistoryResolution.DAY, zone) {
                    throw CancellationException("SYNTHETIC-multiyear-cancel")
                }
                fail("a cancelled multi-year read cannot publish Ready")
            } catch (expected: CancellationException) {
                assertEquals("SYNTHETIC-multiyear-cancel", expected.message)
            }
            db.close()
            db = open(name)
            data = HealthDataStore(db.writableDatabase)
            val reopened = readHealthHistory2027(data, selected, denseDay, denseDay, HistoryResolution.DAY, zone) as HistoryRead.Ready
            assertEquals(20_999L, reopened.buckets.filter { it.series == selected }.sumOf { it.count })
            assertEquals(BigDecimal("58.125"), reopened.buckets.single { it.series == selected }.min)
            File("build/reports/experience-2027-native/multi-year-dense.json").also { it.parentFile.mkdirs() }.writeText(buildJsonObject {
                put("runtime", "SDK 34 Robolectric native Framework SQLite, NOT SQLCipher/ART/Galaxy")
                put("weeklyRecords", weekly.size)
                put("denseRecords", dense.size)
                put("densePointsPerDay", 21_000)
                put("from", from.toString()); put("through", through.toString())
                put("method", "cold YEAR on 2021-2025, cached MONTH, DAY on eight dense days; heap endpoints are not peak")
                put("readings", JsonArray(results))
            }.toString())
        } finally {
            db.close()
            ApplicationProvider.getApplicationContext<android.content.Context>().deleteDatabase(name)
        }
    }
}
