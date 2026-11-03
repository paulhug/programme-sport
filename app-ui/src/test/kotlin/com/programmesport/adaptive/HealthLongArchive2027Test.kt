package com.programmesport.adaptive

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.SupportSQLiteQuery
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.experience.health.HealthFamily
import com.programmesport.experience.health.HistoryRead
import com.programmesport.experience.health.HistoryResolution
import com.programmesport.experience.health.SeriesKey
import com.programmesport.healtharchive.*
import java.io.File
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/**
 * Several years and several measurement families on the readers that already exist.
 * Framework SQLite via Robolectric. Not SQLCipher, not ART, not a Galaxy archive.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthLongArchive2027Test {
    private val zone = ZoneId.of("Europe/Paris")
    private val from = LocalDate.of(2021, 1, 1)
    private val through = LocalDate.of(2025, 12, 31)
    private val missing = LocalDate.of(2023, 6, 15)
    private val received = "2026-10-08T12:00:00Z"

    private fun open(name: String) = FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(ApplicationProvider.getApplicationContext())
            .name(name)
            .callback(object : SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
                override fun onConfigure(db: SupportSQLiteDatabase) = HealthDataStore.configureDatabase(db)
                override fun onCreate(db: SupportSQLiteDatabase) = HealthDataStore.createSchema(db)
                override fun onUpgrade(db: SupportSQLiteDatabase, a: Int, b: Int) = HealthDataStore.upgradeSchema(db, a, b)
            }).build())

    private class Trace(private val db: SupportSQLiteDatabase) : SupportSQLiteDatabase by db {
        var queries = 0
        var rawQueries = 0
        override fun query(query: SupportSQLiteQuery): Cursor {
            queries++
            if (query.sql.contains("FROM chunks")) rawQueries++
            return db.query(query)
        }
    }

    private fun put(data: HealthDataStore, records: List<RawHealthRecord>) {
        val spec = buildJsonObject { put("legacyArchive", "SYNTHETIC long families") }
        records.chunked(40).forEach { page ->
            var run = data.begin(spec, listOf(HealthImportTask("fixture", spec)))
            val cursor = run.tasks.single().cursor ?: ArchiveCursor("fixture", run.id, null)
            run = data.append(run.id, "fixture", ArchiveBatch(cursor, cursor.copy(page = cursor.page + 1, complete = true), page, requestContext = spec))
            data.confirm(run.id, true)
        }
    }

    private fun quantity(value: String, unit: String) = buildJsonObject {
        put("value", JsonPrimitive(BigDecimal(value)))
        put("unit", unit)
    }

    private fun record(id: String, type: String, start: ZonedDateTime, end: ZonedDateTime?, producer: Int, fields: JsonObject) =
        RawHealthRecord(
            RecordKey("health_connect", type, "SYNTHETIC-long-$id"),
            MeasureTime(start.toInstant().toString(), end?.toInstant()?.toString(), start.offset.totalSeconds, end?.offset?.totalSeconds),
            Provenance("synthetic.producer.$producer", deviceId = "SYNTHETIC-DEVICE-$producer", manufacturer = "SYNTHETIC",
                model = if (producer == 0) "watch" else "phone", clientRecordId = "SYNTHETIC-$id", clientRecordVersion = 1,
                modifiedAt = "2026-10-01T00:00:00Z", sdkVersion = "SYNTHETIC"),
            received, fields)

    private fun heart(day: LocalDate, producer: Int, samples: Int): RawHealthRecord {
        val start = day.atTime(10, 0).atZone(zone)
        return record("heart-$day-$producer", "HeartRateRecord", start, start.plusSeconds(samples * 60L), producer, buildJsonObject {
            put("heartRate", quantity("999", "bpm"))
            putJsonArray("samples") {
                repeat(samples) { index ->
                    add(buildJsonObject {
                        put("time", start.toInstant().plusSeconds(index * 60L).plusNanos(123456789).toString())
                        put("beatsPerMinute", quantity((if (producer == 0) 58 else 70).plus(index).toString(), "bpm"))
                    })
                }
            }
        })
    }

    private fun scalar(id: String, type: String, at: ZonedDateTime, end: ZonedDateTime?, field: String, value: String, unit: String) =
        record(id, type, at, end, 0, buildJsonObject { put(field, quantity(value, unit)) })

    @Test fun aSpanBeyondTheReaderIsRefusedWhole() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val db = open(name)
        try {
            val data = HealthDataStore(db.writableDatabase)
            assertNull(HealthReading2027.familySeriesDoors(data, HealthFamily.CARDIO, from, from.plusDays(36600), zone))
        } finally {
            db.close()
            ApplicationProvider.getApplicationContext<android.content.Context>().deleteDatabase(name)
        }
    }

    @Test fun fiveYearsOfSeveralFamiliesStayExactAcrossOpenNavigationFilterReturnAndReopen() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        var db = open(name)
        val days = ChronoUnit.DAYS.between(from, through).toInt() + 1
        val results = mutableListOf<JsonObject>()
        try {
            val trace = Trace(db.writableDatabase)
            var data = HealthDataStore(trace)
            var resting = 0
            var heart0 = 0
            var heart1 = 0
            var weight = 0
            var steps = 0
            var oxygen = 0
            var sleep = 0
            var hrv = 0
            var weightSample: RawHealthRecord? = null
            var restingSample: RawHealthRecord? = null
            val stepsOn = mutableMapOf<LocalDate, String>()
            val page = ArrayList<RawHealthRecord>(40)
            fun flush() {
                if (page.isNotEmpty()) { put(data, page.toList()); page.clear() }
            }
            var day = from
            while (!day.isAfter(through)) {
                page += heart(day, 0, 8)
                heart0 += 8
                if (day.dayOfMonth == 1) {
                    page += heart(day, 1, 4)
                    heart1 += 4
                    val kilos = BigDecimal("70.250").add(BigDecimal(weight).movePointLeft(2)).toPlainString()
                    val written = scalar("weight-$day", "WeightRecord", day.atTime(8, 30).atZone(zone), null, "weight", kilos, "kg")
                    page += written
                    if (weightSample == null) weightSample = written
                    weight++
                    page += scalar("hrv-$day", "HeartRateVariabilityRmssdRecord", day.atTime(7, 0).atZone(zone), null,
                        "heartRateVariabilityMillis", "42", "ms")
                    hrv++
                }
                if (day != missing) {
                    val rest = scalar("rest-$day", "RestingHeartRateRecord", day.atTime(8, 0).atZone(zone), null,
                        "beatsPerMinute", (50 + (resting % 10)).toString(), "bpm")
                    page += rest
                    if (day == LocalDate.of(2024, 1, 2)) restingSample = rest
                    resting++
                    val count = (2000 + (steps % 50)).toString()
                    val start = day.atStartOfDay(zone)
                    val end = day.plusDays(1).atStartOfDay(zone)
                    page += record("steps-$day", "StepsRecord", start, end, 0, buildJsonObject { put("count", quantity(count, "count")) })
                    stepsOn[day] = count
                    steps++
                    page += record("sleep-$day", "SleepSessionRecord", day.atTime(22, 0).atZone(zone),
                        day.plusDays(1).atTime(7, 0).atZone(zone), 0, buildJsonObject { put("title", "SYNTHETIC sommeil") })
                    sleep++
                }
                if (ChronoUnit.DAYS.between(from, day) % 7L == 0L) {
                    page += scalar("spo2-$day", "OxygenSaturationRecord", day.atTime(9, 0).atZone(zone), null, "percentage", "97", "%")
                    oxygen++
                }
                if (page.size >= 40) flush()
                day = day.plusDays(1)
            }
            flush()
            val weightOriginal = weightSample!!
            val restingOriginal = restingSample!!
            val heartKey = SeriesKey("heart_rate", "bpm", HealthMetricExplorer.sourceKey(heart(from, 0, 8)))
            val restingKey = SeriesKey("resting_heart_rate", "bpm", HealthMetricExplorer.sourceKey(restingOriginal))
            val stepsKey = SeriesKey("steps", "count", HealthMetricExplorer.sourceKey(weightOriginal))

            suspend fun time(label: String, block: suspend () -> Unit) {
                trace.queries = 0
                trace.rawQueries = 0
                val before = System.nanoTime()
                val heapBefore = Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() }
                block()
                results += buildJsonObject {
                    put("reading", label)
                    put("elapsedMs", (System.nanoTime() - before) / 1e6)
                    put("queries", trace.queries)
                    put("rawChunkQueries", trace.rawQueries)
                    put("heapBeforeBytes", heapBefore)
                    put("heapAfterBytes", Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() })
                }
            }

            trace.queries = 0
            trace.rawQueries = 0
            var firstProgressMs: Double? = null
            val openStart = System.nanoTime()
            val heapBeforeOpen = Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() }
            val opened = readHealthSummary(data, HealthMetricRange(from.atStartOfDay(zone).toInstant(), through.plusDays(1).atStartOfDay(zone).toInstant()),
                zone, HealthSummaryResolution.YEAR) {
                if (firstProgressMs == null) firstProgressMs = (System.nanoTime() - openStart) / 1e6
            }
            assertFalse(opened.limited)
            results += buildJsonObject {
                put("reading", "cold-summary-year")
                put("elapsedMs", (System.nanoTime() - openStart) / 1e6)
                put("firstProgressMs", firstProgressMs?.let(::JsonPrimitive) ?: JsonNull)
                put("queries", trace.queries)
                put("rawChunkQueries", trace.rawQueries)
                put("heapBeforeBytes", heapBeforeOpen)
                put("heapAfterBytes", Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() })
                put("buckets", opened.buckets.size)
                put("descriptors", opened.descriptors.size)
            }
            fun counted(metric: String) = opened.buckets.filter { it.series.metric == metric }.sumOf { it.count }
            assertEquals(resting.toLong(), counted("resting_heart_rate"))
            assertEquals(weight.toLong(), counted("weight"))
            assertEquals(steps.toLong(), counted("steps"))
            assertEquals(oxygen.toLong(), counted("oxygen"))
            assertEquals(sleep.toLong(), counted("sleep_window"))
            assertEquals(hrv.toLong(), counted("hrv_rmssd"))
            assertEquals(0L, counted("heart_rate"))
            assertEquals(setOf("bpm"), opened.buckets.filter { it.series.metric == "resting_heart_rate" }.map { it.latest.unit }.toSet())
            assertEquals(setOf("kg"), opened.buckets.filter { it.series.metric == "weight" }.map { it.latest.unit }.toSet())
            assertEquals(setOf("count"), opened.buckets.filter { it.series.metric == "steps" }.map { it.latest.unit }.toSet())
            assertTrue(opened.buckets.none { it.series.metric == "heart_rate" })
            val coldQueries = trace.queries

            time("navigate-heart-year") {
                val yearHeart = readHealthHistory2027(data, heartKey, from, through, HistoryResolution.YEAR, zone) as HistoryRead.Ready
                assertEquals(heart0.toLong(), yearHeart.buckets.filter { it.series == heartKey }.sumOf { it.count })
                assertEquals(heart0.toLong() + heart1, yearHeart.buckets.sumOf { it.count })
                assertEquals(2, yearHeart.buckets.map { it.series.sourceKey }.distinct().size)
            }
            time("navigate-heart-2024-month") {
                val month = readHealthHistory2027(data, heartKey, LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31),
                    HistoryResolution.MONTH, zone) as HistoryRead.Ready
                val inYear = month.buckets.filter { it.series == heartKey }.sumOf { it.count }
                assertEquals(ChronoUnit.DAYS.between(LocalDate.of(2024, 1, 1), LocalDate.of(2025, 1, 1)) * 8, inYear)
            }
            time("navigate-heart-january-day") {
                val daily = readHealthHistory2027(data, heartKey, LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 31),
                    HistoryResolution.DAY, zone) as HistoryRead.Ready
                assertEquals(31 * 8L, daily.buckets.filter { it.series == heartKey }.sumOf { it.count })
                assertEquals(0, daily.buckets.filter { it.series == heartKey }.minOf { it.min }.compareTo(BigDecimal("58")))
            }
            time("return-summary-year") {
                val returned = readHealthSummary(data, opened.range, zone, HealthSummaryResolution.YEAR)
                assertFalse(returned.limited)
                assertEquals(counted("weight"), returned.buckets.filter { it.series.metric == "weight" }.sumOf { it.count })
            }
            val returnQueries = results.last { it["reading"]?.jsonPrimitive?.content == "return-summary-year" }.getValue("queries").jsonPrimitive.long
            assertTrue("A return must not rescan the cold open ($returnQueries vs $coldQueries)", returnQueries < coldQueries)

            time("filter-poids") {
                val filtered = readHealthSummary(data, opened.range, zone, HealthSummaryResolution.YEAR, query = "poids")
                assertFalse(filtered.limited)
                assertTrue(filtered.buckets.isNotEmpty())
                assertTrue(filtered.buckets.all { it.series.metric == "weight" })
                assertTrue(filtered.descriptors.none { it.metric == "heart_rate" })
                assertEquals(weight.toLong(), filtered.buckets.sumOf { it.count })
            }

            val cardio = HealthReading2027.familySeriesDoors(data, HealthFamily.CARDIO, from, through, zone)!!
            val heartDoors = cardio.filter { it.key.metric == "heart_rate" }
            assertEquals(2, heartDoors.size)
            assertTrue(heartDoors.all { it.scalarCount == null && it.latestValue == null })
            assertEquals(resting.toLong(), cardio.single { it.key.metric == "resting_heart_rate" }.scalarCount)
            assertEquals(oxygen.toLong(), cardio.single { it.key.metric == "oxygen" }.scalarCount)
            assertEquals(setOf("resting_heart_rate", "oxygen", "heart_rate"), cardio.map { it.key.metric }.toSet())
            assertEquals(weight.toLong(), HealthReading2027.familySeriesDoors(data, HealthFamily.BODY, from, through, zone)!!.single().scalarCount)
            assertEquals(steps.toLong(), HealthReading2027.familySeriesDoors(data, HealthFamily.ACTIVITY, from, through, zone)!!.single().scalarCount)
            assertEquals(sleep.toLong(), HealthReading2027.familySeriesDoors(data, HealthFamily.SLEEP, from, through, zone)!!.single().scalarCount)
            assertEquals(hrv.toLong(), HealthReading2027.familySeriesDoors(data, HealthFamily.RECOVERY, from, through, zone)!!.single().scalarCount)
            assertTrue(HealthReading2027.familySeriesDoors(data, HealthFamily.NUTRITION, from, through, zone)!!.isEmpty())

            val june = readHealthHistory2027(data, stepsKey, LocalDate.of(2023, 6, 1), LocalDate.of(2023, 6, 30),
                HistoryResolution.DAY, zone) as HistoryRead.Ready
            assertTrue(june.buckets.none { it.from == missing })
            val covered = LocalDate.of(2024, 6, 1)
            val coveredDay = (readHealthHistory2027(data, stepsKey, covered, covered, HistoryResolution.DAY, zone) as HistoryRead.Ready).buckets.single()
            assertEquals(0, coveredDay.verifiedTotal!!.compareTo(BigDecimal(stepsOn.getValue(covered))))
            val dst = LocalDate.of(2025, 10, 26)
            val dstDay = (readHealthHistory2027(data, stepsKey, dst, dst, HistoryResolution.DAY, zone) as HistoryRead.Ready).buckets.single()
            assertEquals(0, dstDay.verifiedTotal!!.compareTo(BigDecimal(stepsOn.getValue(dst))))

            val storedRest = data.current(Instant.parse(restingOriginal.time.start),
                Instant.parse(restingOriginal.time.start).plusSeconds(60)).records.single { it.raw.key == restingOriginal.key }
            data.correct(HealthCorrection.exclude(HealthEpisodes.points(storedRest).single()))
            val afterCorrection = readHealthHistory2027(data, restingKey, from, through, HistoryResolution.YEAR, zone) as HistoryRead.Ready
            assertEquals(resting.toLong() - 1, afterCorrection.buckets.filter { it.series == restingKey }.sumOf { it.count })
            val stillThere = data.current(Instant.parse(restingOriginal.time.start),
                Instant.parse(restingOriginal.time.start).plusSeconds(60)).records.single { it.raw.key == restingOriginal.key }.raw
            assertEquals(restingOriginal, stillThere)

            db.close()
            db = open(name)
            data = HealthDataStore(db.writableDatabase)
            val reopenedWindow = data.current(Instant.parse(weightOriginal.time.start), Instant.parse(weightOriginal.time.start).plusSeconds(60))
            val reopened = reopenedWindow.records.single { it.raw.key == weightOriginal.key }.raw
            assertEquals(weightOriginal.key, reopened.key)
            assertEquals(weightOriginal.time, reopened.time)
            assertEquals(weightOriginal.provenance, reopened.provenance)
            assertEquals(weightOriginal.importedAt, reopened.importedAt)
            assertEquals(weightOriginal.fields.keys, reopened.fields.keys)
            val writtenWeight = weightOriginal.fields.getValue("weight") as JsonObject
            val storedWeight = reopened.fields.getValue("weight") as JsonObject
            assertEquals(0, BigDecimal(writtenWeight.getValue("value").jsonPrimitive.content)
                .compareTo(BigDecimal(storedWeight.getValue("value").jsonPrimitive.content)))
            assertEquals(writtenWeight.getValue("unit").jsonPrimitive.content, storedWeight.getValue("unit").jsonPrimitive.content)
            assertEquals("synthetic.producer.0", reopened.provenance.application)
            assertEquals("kg", HealthDashboard.values(reopenedWindow.records.single { it.raw.key == weightOriginal.key }).single().unit)

            File("build/reports/experience-2027-native/long-archive-families.json").also { it.parentFile.mkdirs() }.writeText(buildJsonObject {
                put("runtime", "SDK34 Robolectric native Framework SQLite, NOT SQLCipher/ART/Galaxy")
                put("calendarYears", 5)
                put("families", "cardio (heart samples, resting, oxygen), body (weight), activity (steps), sleep (window), recovery (hrv)")
                put("days", days)
                put("missingDay", missing.toString())
                put("heartSamplesPrimary", heart0)
                put("heartSamplesSecondary", heart1)
                put("resting", resting)
                put("weight", weight)
                put("steps", steps)
                put("oxygen", oxygen)
                put("sleepWindows", sleep)
                put("hrv", hrv)
                put("method", "cold YEAR summary, then heart YEAR/MONTH/DAY, cached YEAR return, query filter, family doors, missing day, correction, reopen. Heap endpoints are not peak. Readers do not write the journal or a backup.")
                put("readings", JsonArray(results))
                put("coldReopenOriginalExact", "key, time, provenance, importedAt and weight number; field JSON may be the store canonical form")
                put("correctionKeepsOriginal", true)
            }.toString())
        } finally {
            db.close()
            ApplicationProvider.getApplicationContext<android.content.Context>().deleteDatabase(name)
        }
    }
}
