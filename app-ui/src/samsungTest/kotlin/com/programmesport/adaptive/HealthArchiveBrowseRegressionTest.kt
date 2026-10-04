package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthArchiveBrowseRegressionTest {
    private val march=Instant.parse("2026-03-12T08:00:00Z")
    private val received=Instant.parse("2026-10-04T10:00:00Z")
    private fun exercise(id:Int,samples:Int=1800)=RawHealthRecord(
        RecordKey("samsung_direct","ExerciseType","SYNTHETIC-BROWSE-$id"),
        MeasureTime(march.plusSeconds(id*86400L).toString(),march.plusSeconds(id*86400L+3600).toString()),
        Provenance("SYNTHETIC",modifiedAt=received.toString(),sdkVersion="SYNTHETIC"),received.toString(),buildJsonObject {
            put("EXERCISE_TYPE","BIKING")
            putJsonArray("SESSIONS") { add(buildJsonObject {
                put("startTime",march.plusSeconds(id*86400L).toString());put("endTime",march.plusSeconds(id*86400L+3600).toString())
                put("exerciseType","BIKING")
                put("distance",buildJsonObject { put("value",20000);put("unit","m") })
                putJsonArray("log") { repeat(samples) { n->add(buildJsonObject {
                    put("timestamp",march.plusSeconds(id*86400L+n*2).toString())
                    put("heartRate",buildJsonObject { put("value",120+n%20);put("unit","bpm") })
                }) } }
            }) }
        })
    @Test fun overviewDoesNotRetainEmbeddedExerciseSamplesAndDetailStillHasEveryPoint()=runBlocking {
        val db=SyntheticHealthDatabase();val d=db.data
        val original=exercise(0)
        val run=EpisodeFixtures.put(d,listOf(original));d.confirm(run.id,true)
        // Run50's overview path: current(full exercise records) -> HealthEpisodes.build.
        // Its cost was hidden by the old volume fixture (HC events without embedded samples).
        val legacy=HealthEpisodes.build(d.current(march.minusSeconds(1),march.plusSeconds(86400),
            types=HealthBrowseProjection.overviewTypes).records,zone=ZoneOffset.UTC)
        assertEquals(1800,legacy.single { it.kind==HealthEpisodeKind.BIKE }.attachments.count { !it.point.isSummary })
        val episodes=HealthDataWorkspace.overview(d,march.minusSeconds(1),march.plusSeconds(86400),ZoneOffset.UTC)
        val bike=episodes.single { it.kind==HealthEpisodeKind.BIKE }
        assertTrue("Overview must never materialize fine exercise points",bike.attachments.none { !it.point.isSummary })
        assertFalse("Overview must release embedded raw sample arrays",bike.seeds.single().raw.fields.toString().contains("timestamp"))
        val detail=HealthDataWorkspace.detail(d,bike,ZoneOffset.UTC)
        assertEquals(1800,HealthEpisodes.series(detail).single { it.metric=="heart_rate" }.points.size)
        assertEquals(original,d.source(detail.seeds.single().revision)!!.raw)
        db.helper.close()
    }
    @Test fun marchActivityReceivedAndModifiedInOctoberStaysInMarchAfterReopen()=runBlocking {
        val db=SyntheticHealthDatabase();var d=db.data
        val run=EpisodeFixtures.put(d,listOf(exercise(0,2)));d.confirm(run.id,true)
        db.reopen();d=db.data
        val marchEpisodes=HealthDataWorkspace.overview(d,march.minusSeconds(1),march.plusSeconds(86400),ZoneOffset.UTC)
        assertEquals(march,marchEpisodes.single { it.kind==HealthEpisodeKind.BIKE }.start)
        assertTrue(HealthDataWorkspace.overview(d,received.minusSeconds(3600),received.plusSeconds(86400),ZoneOffset.UTC).isEmpty())
        val raw=d.current(march.minusSeconds(1),march.plusSeconds(86400)).records.single().raw
        assertEquals(received.toString(),raw.importedAt);assertEquals(received.toString(),raw.provenance.modifiedAt)
        db.helper.close()
    }
    @Test fun warmIndexDoesNotDecodePagesAndLaterWindowsBackfillIndependently()=runBlocking {
        val db=SyntheticHealthDatabase();val d=db.data
        val run=EpisodeFixtures.put(d,listOf(exercise(0),exercise(50)));d.confirm(run.id,true)
        val first=HealthDataWorkspace.overview(d,march,march.plusSeconds(86400),ZoneOffset.UTC)
        assertEquals(1,first.size)
        // Deliberate synthetic corruption proves that the warm list no longer reads raw chunks.
        db.helper.writableDatabase.execSQL("UPDATE chunks SET body=x'00'")
        db.reopen()
        assertEquals(first,HealthDataWorkspace.overview(db.data,march,march.plusSeconds(86400),ZoneOffset.UTC))
        // Both records were on the same page; atomic projection cached the entire source page.
        assertEquals(march.plusSeconds(50*86400L),HealthDataWorkspace.overview(db.data,
            march.plusSeconds(50*86400L),march.plusSeconds(51*86400L),ZoneOffset.UTC).single().start)
        db.helper.close()
    }
    @Test fun detailWindowsKeepExactSourcePathsAndEveryBoundaryPointOnce()=runBlocking {
        val db=SyntheticHealthDatabase();val d=db.data;val original=exercise(0)
        val run=EpisodeFixtures.put(d,listOf(original));d.confirm(run.id,true)
        val episode=HealthDataWorkspace.overview(d,march,march.plusSeconds(86400),ZoneOffset.UTC).single()
        val parts=(0..3).map { n->HealthDataWorkspace.detail(d,episode,ZoneOffset.UTC,
            march.plusSeconds(n*900L),march.plusSeconds((n+1)*900L)) }
        val points=parts.flatMap { HealthEpisodes.series(it).single().points }
        assertEquals(1800,points.size);assertEquals(1800,points.map { it.id }.distinct().size)
        assertTrue(points[450].path.contains("log[450]"))
        assertEquals(march.plusSeconds(900),points[450].start)
        assertEquals(original,d.source(episode.seeds.single().revision)!!.raw)
        assertTrue(parts.all { it.sourceTimeIssues.isEmpty() })
        db.helper.close()
    }
    @Test fun limitedOverviewCannotClaimAnEmptyOrCompletePeriod()=runBlocking {
        val db=SyntheticHealthDatabase();val d=db.data
        val run=EpisodeFixtures.put(d,(0..2).map { exercise(it,0) });d.confirm(run.id,true)
        while(d.indexBrowsePage()) { }
        val window=d.overviewRecords(march,march.plusSeconds(10*86400L),limit=2)
        assertTrue(window.limited);assertEquals(2,window.records.size)
        assertEquals(march,d.bounds()!!.first)
        db.reopen();assertFalse(db.data.indexBrowsePage())
        assertEquals(3,db.data.overviewRecords(march,march.plusSeconds(10*86400L)).records.size)
        db.helper.close()
    }

}
