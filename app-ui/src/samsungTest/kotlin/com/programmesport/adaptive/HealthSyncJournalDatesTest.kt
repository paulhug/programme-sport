package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.Instant
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthSyncJournalDatesTest {
    @Test fun metadataDatesExcludeStagingAndDeletedHeadsAndKeepEachProviderAndFamilySeparate() {
        HealthFactDatabase().use { db ->
            val old = Instant.parse("2026-11-02T10:00:00Z")
            val recent = Instant.parse("2026-11-05T08:00:00Z")
            val samsung = HealthFactFixture.record(id = "SYNTHETIC-samsung", a = old, b = old.plusSeconds(60), type = "HeartRateType")
                .let { it.copy(key = it.key.copy(provider = "samsung_direct")) }
            val hc = HealthFactFixture.record(id = "SYNTHETIC-hc", a = recent, b = recent.plusSeconds(60), type = "WeightRecord")
            val spec = buildJsonObject { put("legacyArchive", "SYNTHETIC") }
            fun stage(records: List<RawHealthRecord>, deleted: List<RawDeletion> = emptyList()): HealthImportRun {
                val run = db.data.begin(spec, listOf(HealthImportTask("dates", spec)))
                val before = ArchiveCursor("SYNTHETIC-dates", run.id, null)
                db.data.append(run.id, "dates", ArchiveBatch(before, before.copy(page = 1, complete = true), records,
                    deleted, mode = ImportMode.ORDERED_CHANGES, requestContext = spec))
                return requireNotNull(db.data.run(run.id))
            }
            val pending = stage(listOf(samsung, hc))
            assertTrue(db.data.latestJournalMeasurements().isEmpty())
            db.data.confirm(pending.id, true)
            db.reset()
            assertEquals(mapOf(("samsung_direct" to "HeartRateType") to old.plusSeconds(60),
                ("health_connect" to "WeightRecord") to recent.plusSeconds(60)), db.data.latestJournalMeasurements())
            assertEquals("Only metadata; no chunk decode", 0, db.rawReads)
            assertEquals(1, db.queries)
            stage(listOf(hc.copy(key = hc.key.copy(externalId = "SYNTHETIC-still-pending"),
                time = MeasureTime(recent.plusSeconds(86_400).toString()))))
            assertEquals(recent.plusSeconds(60), db.data.latestJournalMeasurements()["health_connect" to "WeightRecord"])
            val deletionAt = "2026-11-06T08:00:00Z"
            val deletion = stage(emptyList(), listOf(RawDeletion(hc.key, deletionAt, deletionAt)))
            db.data.confirm(deletion.id, true)
            assertEquals(mapOf(("samsung_direct" to "HeartRateType") to old.plusSeconds(60)), db.data.latestJournalMeasurements())
        }
    }
}
