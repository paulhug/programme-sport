package com.programmesport.adaptive

import android.app.Application
import com.programmesport.*
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Synthetic sessions straddle the real adapter's 28-day window boundary. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],manifest=Config.NONE,application=Application::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AssistantHealthEpisodeWindowTest {
    private val boundary=Instant.parse("2026-10-29T00:00:00Z")
    private val start=boundary.minusSeconds(1800)
    private fun exercise(id:String,producer:String,end:Instant)=HealthFactFixture.record(
        id=id,a=start,b=end,type="ExerciseSessionRecord",producer=producer,
        fields=buildJsonObject { put("exerciseType",56) })

    @Test fun sameDerivedIdKeepsCompleteSourceDrilldownInsteadOfLastDayFragment()=runBlocking {
        HealthFactDatabase().use {db ->
            val garmin=exercise("SYNTHETIC-garmin","com.garmin.android.apps.connectmobile",boundary.plusSeconds(5))
            val samsung=(0..1024).asSequence().map {
                exercise("SYNTHETIC-samsung-$it","com.sec.android.app.shealth",boundary.minusSeconds(5))
            }.first {HealthEpisodes.stableId(it.key)>HealthEpisodes.stableId(garmin.key)}
            HealthFactFixture.put(db.data,listOf(samsung,garmin))
            val universe=HealthReading2027.universe(db.data,LocalDate.of(2026,10,28),LocalDate.of(2026,10,29),ZoneOffset.UTC)
            assertFalse(universe.limited)
            assertEquals(1,universe.activities.size)
            assertEquals(2,universe.activities.single().observations)
        }
    }

    @Test fun sameGarminObservationInTwoWindowsDoesNotDoubleDistanceOrActivity()=runBlocking {
        HealthFactDatabase().use { db ->
            val garmin=exercise("SYNTHETIC-garmin","com.garmin.android.apps.connectmobile",boundary.plusSeconds(5))
            // The merged view must have another derived ID than the later Garmin-only
            // window. This is exactly the old map-by-event-id double-count trigger.
            val samsung=(0..1024).asSequence().map {
                exercise("SYNTHETIC-samsung-$it","com.sec.android.app.shealth",boundary.minusSeconds(5))
            }.first { HealthEpisodes.stableId(it.key)<HealthEpisodes.stableId(garmin.key) }
            val distance=HealthFactFixture.record(id="SYNTHETIC-distance",a=start,b=boundary.plusSeconds(5),
                type="DistanceRecord",producer="com.garmin.android.apps.connectmobile",fields=buildJsonObject {
                    put("distance",buildJsonObject { put("value",5000);put("unit","m") })
                })
            HealthFactFixture.put(db.data,listOf(garmin,samsung,distance))
            val scope=AssistantHealthScope(AssistantHealthNeed.RUN_DISTANCE,
                Instant.parse("2026-10-01T00:00:00Z"),Instant.parse("2026-11-26T00:00:00Z"),ZoneOffset.UTC,explicitPeriod=true)
            val answer=AssistantHealthArchive(open={db.data}).read(scope)
            assertTrue(answer.text,answer.text.contains("5 km"))
            assertTrue(answer.text,answer.text.contains("1 activité(s)"))
            assertFalse(answer.text,answer.text.contains("10 km"))
            // Navigation still opens all three immutable imported records.
            val original=db.data.overviewRecords(start.minusSeconds(1),boundary.plusSeconds(10),
                types=setOf("ExerciseSessionRecord","DistanceRecord")).records
            assertEquals(setOf(garmin.key,samsung.key,distance.key),original.map { it.raw.key }.toSet())
            val dashboard=readDashboard(db.data,LocalDate.of(2026,10,28),LocalDate.of(2026,10,29),ZoneOffset.UTC)
            assertFalse(dashboard.limited)
            assertEquals(1,dashboard.episodes.size)
            assertEquals(setOf(garmin.key,samsung.key),dashboard.episodes.single().seeds.map {it.raw.key}.toSet())
        }
    }
}
