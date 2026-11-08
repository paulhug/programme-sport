package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Actual SQLite/archive readers, synthetic observations only; no physical Galaxy evidence. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class HealthLongHistoryRecipeTest {
    private val zone = ZoneId.of("UTC")
    private val last = LocalDate.of(2026, 10, 1)
    private fun record(id: Int, at: Instant) = EpisodeFixtures.record(id, "OxygenSaturationRecord", buildJsonObject {
        put("percentage", buildJsonObject { put("value", 97); put("unit", "%") })
    }).copy(time = MeasureTime(at.toString()))

    @Test fun quarterBeyondOverviewCapStreamsEveryObservationAndKeepsOriginalAccessible() = runBlocking {
        val database = SyntheticHealthDatabase(); val data = database.data
        val first = last.minusDays(89)
        val raws = (0 until 20160).map { i -> record(i, first.plusDays(i / 224L).atStartOfDay(zone).toInstant().plusSeconds(i % 224L)) }
        data.confirm(EpisodeFixtures.put(data, raws).id, true)
        try {
            val from = first.atStartOfDay(zone).toInstant(); val until = last.plusDays(1).atStartOfDay(zone).toInstant()
            assertNull(data.projectionStamp(from, until, setOf("OxygenSaturationRecord")))
            assertNotNull(data.streamingProjectionStamp(from, until, setOf("OxygenSaturationRecord")) {})
            val read = HealthReading2027.metric(data, SeriesKey("oxygen", "%", HealthMetricExplorer.sourceKey(raws.first())),
                false, HealthPeriod.QUARTER, last, first, zone)
            assertTrue(read is HealthReading2027.MetricRead.Aggregates)
            val aggregate = read as HealthReading2027.MetricRead.Aggregates
            assertFalse(aggregate.limited); assertEquals(90, aggregate.days.size)
            assertEquals(20160L, HealthMetricAggregates.statistics(aggregate.days)!!.observations)
            val at = Instant.parse(raws.last().time.start)
            assertEquals(raws.last(), data.current(at, at.plusSeconds(1)).records.single().raw)
        } finally { database.helper.close() }
    }

    @Test fun anOverBudgetScalarWindowRefusesWithoutThrowingOrRescanningItsArchive() = runBlocking {
        val database=SyntheticHealthDatabase();val data=database.data
        val first=last.minusDays(89)
        val raws=(0 until 20160).map {i->record(i,first.plusDays(i/224L).atStartOfDay(zone).toInstant().plusSeconds(i%224L))}
        data.confirm(EpisodeFixtures.put(data,raws).id,true)
        try {
            var archiveReads=0
            val measured=object:androidx.sqlite.db.SupportSQLiteDatabase by database.helper.writableDatabase {
                override fun query(query:androidx.sqlite.db.SupportSQLiteQuery):android.database.Cursor {
                    if(Regex("""\b(heads|revisions|chunks|browse_records)\b""").containsMatchIn(query.sql))archiveReads++
                    return database.helper.writableDatabase.query(query)
                }
            }
            val reopened=HealthDataStore(measured)
            val known=requireNotNull(reopened.dashboardProjection(first,last,zone))
            assertFalse("An over-budget scalar window is explicitly incomplete",known.complete)
            assertTrue(known.values.isEmpty());assertTrue(known.events.isEmpty())
            assertFalse(known.exclusions.complete);assertNull(known.exclusions.excluded);assertNull(known.exclusions.restored)
            val dashboard=readDashboard(reopened,first,last,zone)
            assertTrue(dashboard.limited);assertTrue(dashboard.values.isEmpty());assertTrue(dashboard.episodes.isEmpty())
            assertFalse(dashboard.exclusions.complete);assertNull(dashboard.exclusions.excluded)
            assertFalse(dashboard.quantityDay(first,zone).complete)
            assertEquals("A known refusal must not retry raw archive readers",0,archiveReads)
        } finally {database.helper.close()}
    }

    @Test fun twelveYearSparseHistoryHasMissingDaysRatherThanZeros() = runBlocking {
        val database = SyntheticHealthDatabase(); val data = database.data
        val first = last.minusYears(12)
        val raws = listOf(record(1, first.atStartOfDay(zone).toInstant()), record(2, last.atStartOfDay(zone).toInstant()))
        data.confirm(EpisodeFixtures.put(data, raws).id, true)
        try {
            val read = HealthReading2027.metric(data, SeriesKey("oxygen", "%", HealthMetricExplorer.sourceKey(raws.first())),
                false, HealthPeriod.ALL, last, first, zone) as HealthReading2027.MetricRead.Aggregates
            assertFalse(read.limited); assertEquals(listOf(first, last), read.days.map { it.day })
            assertEquals(2L, HealthMetricAggregates.statistics(read.days)!!.observations)
        } finally { database.helper.close() }
    }

    @Test fun correctionBetweenBatchesInvalidatesTheWholeAggregate() = runBlocking {
        val database = SyntheticHealthDatabase(); val data = database.data
        val raws = listOf(record(1, last.minusDays(1).atStartOfDay(zone).toInstant()), record(2, last.atStartOfDay(zone).toInstant()))
        data.confirm(EpisodeFixtures.put(data, raws).id, true)
        try {
            val from = Instant.parse(raws.first().time.start)
            val original = data.current(from, from.plusSeconds(1)).records.single()
            var changed = false
            val read = readHealthMetricAggregation(data, "oxygen", "%", HealthMetricExplorer.sourceKey(raws.first()),
                HealthMetricRange(from, last.plusDays(1).atStartOfDay(zone).toInstant()), zone) {
                if (!changed) { changed = true; data.correct(HealthCorrection.exclude(HealthEpisodes.points(original).single())) }
            }
            assertTrue(read.limited); assertTrue(read.days.isEmpty())
            assertEquals(raws.first(), data.current(from, from.plusSeconds(1)).records.single().raw)
        } finally { database.helper.close() }
    }
}
