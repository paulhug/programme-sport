package com.programmesport.healtharchive

import androidx.health.connect.client.records.*
import androidx.health.connect.client.records.metadata.*
import androidx.health.connect.client.units.*
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** All inputs are SYNTHETIC fixtures. No Samsung or Galaxy measurement is used. */
class ArchiveMappingTest {
    private val start = Instant.parse("2020-10-25T00:30:00.123456789Z")
    private val end = start.plusSeconds(3600)
    // Only tests synthesize provider-filled metadata through the actual SDK constructor.
    private fun metadata(): Metadata = Metadata::class.java.declaredConstructors
        .single { it.parameterCount == 7 }.apply { isAccessible = true }
        .newInstance(2,"TEST-RECORD",DataOrigin("test.synthetic.samsung"),start,"TEST-CLIENT",2L,
            Device(1,"TEST","TEST-WATCH")) as Metadata
    private fun map(r: Record) = HealthConnectArchiveMapping.map(r,end)
    @Test fun unitsAndNanosecondsAndProvenanceSurvive() {
        val r=map(WeightRecord(start,ZoneOffset.ofHours(2),Mass.grams(72500.0),metadata()))
        assertEquals(72.5,r.fields["weight"]!!.jsonObject["value"]!!.jsonPrimitive.double,0.0)
        assertEquals(start.toString(),r.time.start);assertEquals(7200,r.time.startOffsetSeconds)
        assertEquals("TEST-RECORD",r.key.externalId);assertEquals("TEST-CLIENT",r.provenance.clientRecordId)
        assertEquals(2L,r.provenance.clientRecordVersion);assertEquals("TEST-WATCH",r.provenance.model)
    }
    @Test fun offsetsAreNotInvented() {
        assertNull(map(WeightRecord(start,null,Mass.kilograms(70.0),metadata())).time.startOffsetSeconds)
    }
    @Test fun allHeartRateSamplesSurvive() {
        val samples=(0 until 7200).map { HeartRateRecord.Sample(start.plusMillis(it*400L),100L+it%60) }
        val r=map(HeartRateRecord(start,null,end,null,samples,metadata()))
        assertEquals(7200,r.fields["samples"]!!.jsonArray.size)
        assertFalse(r.fields.containsKey("average"))
    }
    @Test fun sleepStagesSurviveDaylightSavingChange() {
        val stages=listOf(SleepSessionRecord.Stage(start,start.plusSeconds(1000),SleepSessionRecord.STAGE_TYPE_DEEP))
        val r=map(SleepSessionRecord(start,ZoneOffset.ofHours(2),end,ZoneOffset.ofHours(1),metadata(),stages=stages))
        assertEquals(7200,r.time.startOffsetSeconds);assertEquals(3600,r.time.endOffsetSeconds)
        assertEquals(1,r.fields["stages"]!!.jsonArray.size)
    }
    @Test fun speedPowerAndCadenceAreSeries() {
        val speed=map(SpeedRecord(start,null,end,null,listOf(SpeedRecord.Sample(start,Velocity.kilometersPerHour(12.0))),metadata()))
        assertEquals(12.0/3.6,speed.fields["samples"]!!.jsonArray[0].jsonObject["speed"]!!.jsonObject["value"]!!.jsonPrimitive.double,1e-9)
        val power=map(PowerRecord(start,null,end,null,listOf(PowerRecord.Sample(start,Power.watts(250.0))),metadata()))
        assertEquals(1,power.fields["samples"]!!.jsonArray.size)
        val cadence=map(StepsCadenceRecord(start,null,end,null,listOf(StepsCadenceRecord.Sample(start,170.0)),metadata()))
        assertEquals("steps/min",cadence.fields["samples"]!!.jsonArray[0].jsonObject["rate"]!!.jsonObject["unit"]!!.jsonPrimitive.content)
    }
    @Test fun vo2MaxAndMeasurementMethodArePreserved() {
        val r=map(Vo2MaxRecord(start,null,metadata(),49.0,Vo2MaxRecord.MEASUREMENT_METHOD_OTHER))
        assertEquals(49.0,r.fields["vo2MillilitersPerMinuteKilogram"]!!.jsonObject["value"]!!.jsonPrimitive.double,0.0)
        assertTrue(r.fields.containsKey("measurementMethod"))
    }
    @Test fun nutritionMissingValuesStayNullAndMicronutrientsSurvive() {
        val r=map(NutritionRecord(start,null,end,null,metadata(),caffeine=Mass.grams(0.08),vitaminC=Mass.grams(0.1)))
        assertEquals(JsonNull,r.fields["protein"])
        assertEquals(0.00008,r.fields["caffeine"]!!.jsonObject["value"]!!.jsonPrimitive.double,1e-12)
        assertTrue(r.fields.containsKey("vitaminK"))
    }
    @Test fun swimmingLapsUseActualSdkConstantsKeepMissingLengthAndNeverBecomeSkillValidation() {
        val exercise = ExerciseSessionRecord(start, null, end, null, metadata(),
            ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
            laps = listOf(ExerciseLap(start, start.plusSeconds(60), Length.meters(25.0)),
                ExerciseLap(start.plusSeconds(60), start.plusSeconds(120), null)))
        val raw = map(exercise)
        assertEquals("SWIM", EventProjection.activity(raw))
        val laps = raw.fields.getValue("laps").jsonArray
        assertEquals(2, laps.size)
        assertEquals(25.0, laps[0].jsonObject.getValue("length").jsonObject.getValue("value").jsonPrimitive.double, 0.0)
        assertEquals(JsonNull, laps[1].jsonObject["length"])
        assertEquals("TEST-WATCH", raw.provenance.model)
        assertFalse(raw.fields.containsKey("skill"))
        assertEquals("SWIM", EventProjection.activity(map(ExerciseSessionRecord(start, null, end, null,
            metadata(), ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER))))
    }

    @Test fun routeRequiresSeparateExplicitChoice() {
        val route=ExerciseRoute(listOf(ExerciseRoute.Location(start,50.0,3.0,altitude=Length.meters(12.0))))
        val exercise=ExerciseSessionRecord(start,null,end,null,metadata(),ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,exerciseRoute=route)
        assertEquals("NOT_REQUESTED_BY_APP",map(exercise).fields["route"]!!.jsonObject["status"]!!.jsonPrimitive.content)
        val rich=HealthConnectArchiveMapping.map(exercise,end,includeRoute=true)
        assertEquals(1,rich.fields["route"]!!.jsonObject["points"]!!.jsonArray.size)
        assertFalse(map(exercise).fields.toString().contains("latitude"))
    }
    @Test(expected=IllegalArgumentException::class) fun emptyProviderIdCannotBeImported() {
        map(WeightRecord(start,null,Mass.kilograms(70.0),Metadata.manualEntry()))
    }
    @Test fun rawToStringIsRedacted() {
        assertEquals("RawHealthRecord(REDACTED)",map(WeightRecord(start,null,Mass.kilograms(70.0),metadata())).toString())
    }
}
