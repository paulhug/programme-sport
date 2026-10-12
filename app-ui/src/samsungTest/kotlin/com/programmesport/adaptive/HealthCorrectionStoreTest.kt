package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

internal object CorrectionFixtures {
    fun activity(id:Int,distance:Int)=EpisodeFixtures.record(id,"ExerciseType",buildJsonObject {
        put("EXERCISE_TYPE","RUNNING");put("DISTANCE",buildJsonObject { put("value",distance);put("unit","m") })
    }).let { it.copy(time=MeasureTime(EpisodeFixtures.t.toString(),EpisodeFixtures.t.plusSeconds(3600).toString()),provenance=it.provenance.copy(application="SYNTHETIC.$id")) }
    fun merge(a:RawHealthRecord,b:RawHealthRecord)=HealthCorrection(kind=HealthCorrectionKind.SAME_EVENT,anchors=listOf(HealthEpisodes.stableId(a.key),HealthEpisodes.stableId(b.key)))
    fun prefer(a:RawHealthRecord,b:RawHealthRecord)=HealthCorrection(kind=HealthCorrectionKind.METRIC_SOURCE,anchors=listOf(HealthEpisodes.stableId(a.key),HealthEpisodes.stableId(b.key)),
        target=HealthEpisodes.stableId(b.key),metric="distance",path="fields.DISTANCE")
    suspend fun view(data:HealthDataStore)=HealthDataWorkspace.overview(data,EpisodeFixtures.t,EpisodeFixtures.t.plusSeconds(86400),ZoneOffset.UTC).single { it.kind==HealthEpisodeKind.RUN }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthCorrectionStoreTest {
    @Test fun correctionsSurviveDatabaseReopenReplayAndRevisionAndUndoIsDurable()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val a=CorrectionFixtures.activity(1,5000);val b=CorrectionFixtures.activity(2,8000)
            db.data.confirm(EpisodeFixtures.put(db.data,listOf(a,b)).id,true)
            db.data.correct(CorrectionFixtures.merge(a,b));val preferred=CorrectionFixtures.prefer(a,b);db.data.correct(preferred)
            db.data.correct(preferred) // idempotent replay of the personal command
            db.reopen();assertEquals(2,db.data.corrections().history.size)
            repeat(10) { db.data.confirm(EpisodeFixtures.put(db.data,listOf(a,b)).id,true) }
            val revised=b.copy(provenance=b.provenance.copy(modifiedAt=EpisodeFixtures.t.plusSeconds(1).toString()),
                fields=CorrectionFixtures.activity(2,8100).fields)
            db.data.confirm(EpisodeFixtures.put(db.data,listOf(revised)).id,true)
            val metric=CorrectionFixtures.view(db.data).canonicalMetrics.single { it.metric=="distance" }
            assertEquals("8100",metric.canonical!!.evidence.normalizedValue!!.toPlainString())
            assertEquals(MetricConfidence.PERSONAL_CHOICE,metric.confidence)
            assertEquals(2,db.data.history(b.key).size)
            db.data.correct(HealthCorrection(kind=HealthCorrectionKind.AUTOMATIC_METRIC,anchors=preferred.anchors,metric="distance"))
            db.reopen()
            assertNull(CorrectionFixtures.view(db.data).canonicalMetrics.single { it.metric=="distance" }.canonical)
            assertEquals(3,db.data.corrections().history.size)
        } finally { db.helper.close() }
    }
    @Test fun failedCorrectionTransactionPreservesPriorDecisionsAndConfirmedRaw() {
        val db=SyntheticHealthDatabase()
        try {
            val a=CorrectionFixtures.activity(1,5000);val b=CorrectionFixtures.activity(2,8000)
            db.data.confirm(EpisodeFixtures.put(db.data,listOf(a,b)).id,true)
            val merge=CorrectionFixtures.merge(a,b);db.data.correct(merge)
            db.helper.writableDatabase.execSQL("CREATE TRIGGER fail_correction BEFORE INSERT ON settings WHEN NEW.name='personal_corrections' BEGIN SELECT RAISE(ABORT,'SYNTHETIC'); END")
            assertThrows(Exception::class.java) { db.data.correct(CorrectionFixtures.prefer(a,b)) }
            assertEquals(listOf(merge),db.data.corrections().history)
            assertEquals(2,db.data.current(EpisodeFixtures.t,EpisodeFixtures.t.plusSeconds(86400)).records.size)
            db.helper.writableDatabase.execSQL("DROP TRIGGER fail_correction")
            db.data.clear(true);assertTrue(db.data.corrections().history.isEmpty())
        } finally { db.helper.close() }
    }
    @Test fun idConflictCannotOverwritePriorPersonalDecision() {
        val db=SyntheticHealthDatabase()
        try {
            val a=CorrectionFixtures.activity(1,5000);val b=CorrectionFixtures.activity(2,8000)
            val merge=CorrectionFixtures.merge(a,b);db.data.correct(merge)
            assertThrows(IllegalArgumentException::class.java) { db.data.correct(merge.copy(kind=HealthCorrectionKind.DISTINCT_EVENTS)) }
            assertEquals(listOf(merge),db.data.corrections().history)
        } finally { db.helper.close() }
    }
}
