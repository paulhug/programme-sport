package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class HealthDashboardStoreTest {
    @Test fun anOldBrowseIndexRebuildsBodySummariesWithoutChangingSourceBytes() {
        val database = SyntheticHealthDatabase()
        try {
            val data = database.data
            val record = EpisodeFixtures.record(1, "BodyCompositionType", buildJsonObject {
                put("WEIGHT", buildJsonObject { put("value", "72.45"); put("unit", "kg") })
                putJsonArray("UNUSED_FINE_SERIES") { repeat(1000) { add(it) } }
            })
            val run = EpisodeFixtures.put(data, listOf(record))
            data.confirm(run.id, true)
            database.helper.writableDatabase.execSQL("INSERT OR REPLACE INTO browse_pages SELECT id,'health-browse-2' FROM pages")
            database.helper.writableDatabase.execSQL("DELETE FROM browse_pending")
            val from = EpisodeFixtures.t
            val until = from.plusSeconds(86400)
            data.prepareDashboardIndex()
            assertTrue(data.indexBrowsePage(from, until))
            assertFalse(data.indexBrowsePage(from, until))
            val summary = data.overviewRecords(from, until, types = HealthBrowseProjection.dashboardTypes)
            assertFalse(summary.limited)
            assertEquals("72.45", HealthDashboard.values(summary.records.single()).single().value.toPlainString())
            assertFalse("UNUSED_FINE_SERIES" in summary.records.single().raw.fields)
            assertEquals(record, data.source(summary.records.single().revision)!!.raw)
            data.prepareDashboardIndex()
            assertFalse(data.indexBrowsePage(from, until))
        } finally { database.helper.close() }
    }
}
