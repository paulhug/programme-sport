package com.programmesport.adaptive

import androidx.health.connect.client.records.*
import androidx.health.connect.client.records.metadata.*
import androidx.health.connect.client.units.Length
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import com.samsung.android.sdk.health.data.request.DataType
import com.samsung.android.sdk.health.data.data.entries.ExerciseSession
import java.time.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Actual official SDK record objects with explicitly SYNTHETIC metadata, no service/device call. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthSourceDatesRegressionTest {
    private val march=Instant.parse("2026-03-12T08:00:00Z")
    private val end=march.plusSeconds(3600)
    private val october=Instant.parse("2026-10-04T10:00:00Z")
    @Test fun samsungFamiliesKeepMeasurementEnvelopeAndNestedSessionApartFromOctoberAudit() {
        val session=ExerciseSession.builder().setStartTime(march).setEndTime(end)
            .setExerciseType(DataType.ExerciseType.PredefinedExerciseType.BIKING)
            .setDuration(Duration.ofHours(1)).setCalories(200f).build()
        val point=SamsungFixtures.point(measuredAt=march,modifiedAt=october) {
            addFieldData(DataType.ExerciseType.SESSIONS,listOf(session))
        }
        listOf(SamsungRecordType.EXERCISE,SamsungRecordType.SLEEP,SamsungRecordType.HEART_RATE,
            SamsungRecordType.BLOOD_OXYGEN,SamsungRecordType.BODY_COMPOSITION).forEach { type->
            val raw=SamsungRecordMapping.map(type,point,october)
            assertEquals(march.toString(),raw.time.start);assertEquals(end.toString(),raw.time.end)
            assertEquals(october.toString(),raw.importedAt);assertEquals(october.toString(),raw.provenance.modifiedAt)
            if(type==SamsungRecordType.EXERCISE || type==SamsungRecordType.SLEEP) {
                val episode=HealthEpisodes.build(listOf(VersionedHealthRecord("SYNTHETIC-$type",raw)),zone=ZoneOffset.UTC).single()
                assertEquals(march,episode.start);assertEquals(end,episode.end)
                assertTrue(episode.sourceTimeIssues.isEmpty())
            }
        }
    }
    @Test fun healthConnectActivitySleepDistanceAndHeartRateUseMarchMeasureTimes() {
        // Metadata fields are provider-assigned; reflection is test-only, as for Samsung fixtures.
        val metadata=Metadata::class.java.constructors.single { it.parameterCount==7 }.newInstance(
            Metadata.RECORDING_METHOD_MANUAL_ENTRY,"SYNTHETIC-HC-MARCH",DataOrigin("synthetic.health"),october,null,0L,null) as Metadata
        val records=listOf<Record>(
            ExerciseSessionRecord(march,null,end,null,metadata,ExerciseSessionRecord.EXERCISE_TYPE_BIKING),
            SleepSessionRecord(march,null,end,null,metadata),
            DistanceRecord(march,null,end,null,Length.meters(20000.0),metadata),
            HeartRateRecord(march,null,end,null,listOf(HeartRateRecord.Sample(march.plusSeconds(60),120)),metadata),
            RestingHeartRateRecord(march,null,55,metadata))
        records.forEach { record->
            val raw=HealthConnectArchiveMapping.map(record,october)
            assertEquals(march.toString(),raw.time.start)
            assertEquals(october.toString(),raw.importedAt);assertEquals(october.toString(),raw.provenance.modifiedAt)
            if(record is ExerciseSessionRecord || record is SleepSessionRecord) {
                val episode=HealthEpisodes.build(listOf(VersionedHealthRecord("SYNTHETIC-HC",raw)),zone=ZoneOffset.UTC).single()
                assertEquals(march,episode.start);assertEquals(end,episode.end)
            }
        }
    }
    @Test fun contradictoryNestedMarchSessionInsideOctoberEnvelopeIsFlaggedNeverGuessed() {
        val session=ExerciseSession.builder().setStartTime(march).setEndTime(end)
            .setExerciseType(DataType.ExerciseType.PredefinedExerciseType.BIKING)
            .setDuration(Duration.ofHours(1)).setCalories(200f).build()
        val point=SamsungFixtures.point(measuredAt=october,modifiedAt=october) {
            addFieldData(DataType.ExerciseType.SESSIONS,listOf(session))
        }
        val raw=SamsungRecordMapping.map(SamsungRecordType.EXERCISE,point,october)
        val audit=HealthTimeAudit.inspect(raw)
        assertTrue("SESSION_OUTSIDE_SOURCE_INTERVAL" in audit.issues)
        assertEquals(march.toString(),audit.sessionIntervals.single().first)
        val episode=HealthEpisodes.build(listOf(VersionedHealthRecord("SYNTHETIC-CONTRADICTION",raw)),zone=ZoneOffset.UTC).single { it.seeds.isNotEmpty() }
        assertEquals(october,episode.start) // no invented choice between contradictory source dates
        assertFalse(episode.sourceTimeIssues.isEmpty());assertTrue(EpisodeEvidenceQuery.points(listOf(episode)).isEmpty())
        assertEquals(raw.time,HealthBrowseProjection.compact(raw).time)
    }
}
