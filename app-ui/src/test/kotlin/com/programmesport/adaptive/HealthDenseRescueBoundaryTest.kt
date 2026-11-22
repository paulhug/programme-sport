package com.programmesport.adaptive

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.*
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthDenseRescueBoundaryTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val through = LocalDate.of(2026, 9, 30)
    private val from = through.minusDays(189)

    private fun append(data: HealthDataStore, records: List<RawHealthRecord>) {
        val spec = buildJsonObject { put("legacyArchive", "SYNTHETIC rescue boundary") }
        var run = data.begin(spec, listOf(HealthImportTask("synthetic", spec)))
        val pages = records.chunked(200)
        pages.forEachIndexed { index, page ->
            val cursor = run.tasks.single().cursor ?: ArchiveCursor("synthetic", run.id, null)
            val last = index == pages.lastIndex
            run = data.append(run.id, "synthetic", ArchiveBatch(cursor, cursor.copy(page = cursor.page + 1,
                token = if (last) null else "SYNTHETIC-${index + 1}", complete = last), page, requestContext = spec))
        }
        data.confirm(run.id, true)
    }

    private suspend fun withRescue(block: suspend (HealthDataStore, SupportSQLiteDatabase, List<RawHealthRecord>) -> Unit) {
        @Suppress("UNCHECKED_CAST")
        val records = HealthDenseFirstOpenTest::class.java.getDeclaredMethod("fixture").apply { isAccessible = true }
            .invoke(HealthDenseFirstOpenTest()) as List<RawHealthRecord>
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
            append(data, records)
            withContext(Dispatchers.IO) {
                data.prepareDashboardIndex()
                while (data.indexBrowsePage(from.atStartOfDay(zone).toInstant(), through.plusDays(1).atStartOfDay(zone).toInstant())) { }
            }
            assertTrue(readDashboard(data, from, through, zone).limited)
            assertNotNull(HealthDenseRescueMemory.take(data))
            block(data, raw, records)
        } finally { helper.close() }
    }

    @Test fun emptyIntradayRangeDoesNotInheritDescriptorsFromTheWholeDay() = runBlocking {
        withRescue { data, raw, _ ->
            val range = HealthMetricRange(through.atStartOfDay(zone).toInstant(), through.atTime(6, 0).atZone(zone).toInstant())
            val actual = readHealthSummary(data, range, zone, HealthSummaryResolution.DAY)
            val expected = readHealthSummary(HealthDataStore(raw), range, zone, HealthSummaryResolution.DAY)
            assertFalse(actual.limited); assertFalse(expected.limited)
            assertTrue(expected.descriptors.isEmpty())
            assertEquals("Descriptors outside the requested instants are not received observations", expected.descriptors, actual.descriptors)
            assertEquals(expected.metricTypes, actual.metricTypes)
            assertEquals(expected.recordsScanned, actual.recordsScanned)
            assertEquals(expected.buckets, actual.buckets)
        }
    }

    @Test fun archiveWriteInProgressCallbackDiscardsTheRescueBeforePublication() = runBlocking {
        withRescue { data, raw, records ->
            val range = HealthMetricRange(through.minusDays(29).atStartOfDay(zone).toInstant(), through.plusDays(1).atStartOfDay(zone).toInstant())
            val original = records.last { it.key.type == "SleepSessionRecord" }
            val newRecord = original.copy(key = original.key.copy(externalId = "SYNTHETIC-progress-new-record"),
                provenance = original.provenance.copy(clientRecordId = "SYNTHETIC-progress-new-record", modifiedAt = "2026-10-03T00:00:00Z"))
            // Pin the normal request receipt in its memo. Its single progress notification
            // precedes the rescue publication callback, which is the second notification.
            assertNotNull(data.streamingProjectionStamp(range.from, range.until, HealthBrowseProjection.dashboardTypes, checkActive = {}))
            var callbacks = 0
            var changed = false
            val actual = readHealthSummary(data, range, zone, HealthSummaryResolution.DAY, progress = {
                if (++callbacks == 2) { changed = true; append(data, listOf(newRecord)) }
            })
            assertTrue(changed)
            assertTrue("A callback write must invalidate facts before the result is published", actual.limited)
            assertTrue(actual.retryRequired)
            assertTrue(actual.buckets.isEmpty())
            val retried = readHealthSummary(data, range, zone, HealthSummaryResolution.DAY)
            val expected = readHealthSummary(HealthDataStore(raw), range, zone, HealthSummaryResolution.DAY)
            assertFalse(retried.limited); assertFalse(expected.limited)
            assertEquals(expected.buckets.sortedBy { "${it.series}:${it.from}" }, retried.buckets.sortedBy { "${it.series}:${it.from}" })
        }
    }
}
