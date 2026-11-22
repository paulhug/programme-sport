package com.programmesport.adaptive

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Regression: equal civil dates in different zones do not prove an identical read window. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthDenseRescueZoneReceptionTest {
    @Suppress("UNCHECKED_CAST")
    private fun deliveredFixture(): List<RawHealthRecord> = HealthDenseFirstOpenTest::class.java
        .getDeclaredMethod("fixture").apply { isAccessible = true }
        .invoke(HealthDenseFirstOpenTest()) as List<RawHealthRecord>

    @Test fun changingZoneOnSameStoreMustMatchFreshScanBeyondOriginalInstantWindow() = runBlocking {
        val sourceZone = ZoneId.of("Europe/Paris")
        val requestedZone = ZoneId.of("America/Los_Angeles")
        val through = LocalDate.of(2026, 9, 30)
        val from = through.minusDays(189)
        val helper = FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration
            .builder(ApplicationProvider.getApplicationContext()).name(ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()))
            .callback(object : SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
                override fun onConfigure(db: SupportSQLiteDatabase) = HealthDataStore.configureDatabase(db)
                override fun onCreate(db: SupportSQLiteDatabase) = HealthDataStore.createSchema(db)
                override fun onUpgrade(db: SupportSQLiteDatabase, old: Int, next: Int) = HealthDataStore.upgradeSchema(db, old, next)
            }).build())
        try {
            val raw = helper.writableDatabase
            val data = HealthDataStore(raw)
            val fixture = deliveredFixture()
            val edgeAt = Instant.parse("2026-10-01T03:00:00Z")
            val original = fixture.first { it.key.type == "SleepSessionRecord" }
            val edge = original.copy(key = original.key.copy(externalId = "SYNTHETIC-zone-boundary"),
                time = MeasureTime(edgeAt.toString(), edgeAt.plusSeconds(900).toString()),
                provenance = original.provenance.copy(clientRecordId = "SYNTHETIC-zone-boundary", modifiedAt = "2026-10-02T00:00:00Z"))
            val spec = buildJsonObject { put("legacyArchive", "SYNTHETIC zone reception") }
            var run = data.begin(spec, listOf(HealthImportTask("synthetic", spec)))
            val pages = (fixture + edge).chunked(200)
            pages.forEachIndexed { index, records ->
                val before = run.tasks.single().cursor ?: ArchiveCursor("synthetic", run.id, null)
                val last = index == pages.lastIndex
                run = data.append(run.id, "synthetic", ArchiveBatch(before, before.copy(page = before.page + 1,
                    token = if (last) null else "SYNTHETIC-${index + 1}", complete = last), records, requestContext = spec))
            }
            data.confirm(run.id, true)
            val start = from.atStartOfDay(sourceZone).toInstant()
            val indexedUntil = through.plusDays(2).atStartOfDay(sourceZone).toInstant()
            withContext(Dispatchers.IO) {
                data.prepareDashboardIndex()
                while (data.indexBrowsePage(start, indexedUntil)) { }
            }
            assertTrue(readDashboard(data, from, through, sourceZone).limited)
            val rescue = requireNotNull(HealthDenseRescueMemory.take(data))
            val range = HealthMetricRange(through.minusDays(29).atStartOfDay(requestedZone).toInstant(),
                through.plusDays(1).atStartOfDay(requestedZone).toInstant())
            assertTrue(range.until > rescue.windowUntil)
            assertTrue(edgeAt >= rescue.windowUntil && range.contains(edgeAt))
            assertTrue(!range.from.atZone(requestedZone).toLocalDate().isBefore(rescue.coveredFrom))
            assertTrue(!range.until.minusNanos(1).atZone(requestedZone).toLocalDate().isAfter(rescue.through))
            val reused = readHealthSummary(data, range, requestedZone, HealthSummaryResolution.DAY)
            val oracle = readHealthSummary(HealthDataStore(raw), range, requestedZone, HealthSummaryResolution.DAY)
            assertFalse(reused.limited); assertFalse(oracle.limited)
            fun count(read: HealthSummaryRead) = read.buckets.filter { it.series.metric == "sleep_duration" }.sumOf { it.count }
            println("SYNTHETIC_ZONE_RECEPTION source=$sourceZone requested=$requestedZone sourceUntil=${rescue.windowUntil} requestedUntil=${range.until} edge=$edgeAt reusedCount=${count(reused)} oracleCount=${count(oracle)} reusedLimited=${reused.limited} oracleLimited=${oracle.limited}")
            assertEquals("A changed zone must fall back to a real scan, including the already-imported boundary record", count(oracle), count(reused))
            assertEquals(oracle.buckets.sortedBy { "${it.series}:${it.from}" }, reused.buckets.sortedBy { "${it.series}:${it.from}" })
        } finally { helper.close() }
    }
}
