package com.programmesport.healtharchive.samsung

import com.programmesport.healtharchive.*
import com.samsung.android.sdk.health.data.data.entries.*
import com.samsung.android.sdk.health.data.request.DataType
import java.time.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** SYNTHETIC real SDK objects, no Samsung service call or Galaxy validation. */
class SamsungSdkMappingTest {
    private val at=SamsungFixtures.at
    private fun session()=ExerciseSession.builder().setStartTime(at).setEndTime(at.plusSeconds(7200))
        .setDuration(Duration.ofHours(2)).setCalories(123f)
        .setExerciseType(DataType.ExerciseType.PredefinedExerciseType.RUNNING)
        .setLog((0 until 7200).map { ExerciseLog.of(at.plusSeconds(it.toLong()),140f,170f,null,250f,3f) })
        .setMeanHeartRate(145f).setVo2Max(48f).build()
    @Test fun sourceIdentityMetadataAndOffsetsSurvive() {
        val p=SamsungFixtures.point();val r=SamsungRecordMapping.map(SamsungRecordType.HEART_RATE,p,at)
        assertEquals("TEST-UID",r.key.externalId);assertEquals("samsung_direct",r.key.provider)
        assertEquals("test.synthetic.app",r.provenance.application);assertEquals("TEST-WATCH",r.provenance.deviceId)
        assertEquals("TEST-CLIENT",r.provenance.clientRecordId);assertEquals(2L,r.provenance.clientRecordVersion)
        assertEquals(7200,r.time.startOffsetSeconds);assertEquals(at.toString(),r.time.start)
        assertEquals(at.plusSeconds(5).toString(),r.provenance.modifiedAt)
    }
    @Test fun musclePercentAndWaterLitresAreNotChangedToKilograms() {
        val p=SamsungFixtures.point { addFieldData(DataType.BodyCompositionType.MUSCLE_MASS,40f)
            addFieldData(DataType.BodyCompositionType.SKELETAL_MUSCLE_MASS,30f)
            addFieldData(DataType.BodyCompositionType.TOTAL_BODY_WATER,42f) }
        val f=SamsungRecordMapping.map(SamsungRecordType.BODY_COMPOSITION,p,at).fields
        assertEquals("%",f.getValue("MUSCLE_MASS").jsonObject.getValue("unit").jsonPrimitive.content)
        assertEquals("kg",f.getValue("SKELETAL_MUSCLE_MASS").jsonObject.getValue("unit").jsonPrimitive.content)
        assertEquals("L",f.getValue("TOTAL_BODY_WATER").jsonObject.getValue("unit").jsonPrimitive.content)
        assertEquals(JsonNull,f["WEIGHT"])
    }
    @Test fun twoHoursOfFineExerciseSamplesSurviveWithSeparateProviderMean() {
        val p=SamsungFixtures.point { addFieldData(DataType.ExerciseType.SESSIONS,listOf(session())) }
        val r=SamsungRecordMapping.map(SamsungRecordType.EXERCISE,p,at)
        val s=r.fields.getValue("SESSIONS").jsonArray.single().jsonObject
        assertEquals(7200,s.getValue("log").jsonArray.size)
        assertEquals(145f,s.getValue("meanHeartRate").jsonObject.getValue("value").jsonPrimitive.float,0f)
        assertEquals(140f,s.getValue("log").jsonArray.last().jsonObject.getValue("heartRate").jsonObject.getValue("value").jsonPrimitive.float,0f)
        val c=ArchiveCursor("test.samsung","TEST",null)
        val b=ArchiveBatch(c,c.copy(page=1,complete=true),listOf(r))
        assertEquals(b,ArchiveCodec.decode(ArchiveCodec.encode(b)))
    }
    @Test fun routeCannotLeakThroughDefaultProjection() {
        val route=ExerciseLocation.of(at,2.3f,50.6f,10f,3f)
        assertThrows(IllegalStateException::class.java){SamsungValues.encode(route,"route")}
        val p=SamsungValues.encode(route,"route",true).jsonObject
        assertEquals(3f,p.getValue("accuracy").jsonObject.getValue("value").jsonPrimitive.float,0f)
    }
    @Test fun sleepStagesRetainTimesAcrossAutumnOffsetChange() {
        val stages=listOf(SleepSession.SleepStage.of(at,at.plusSeconds(3600),DataType.SleepType.StageType.LIGHT))
        val sdk=SleepSession.of(at,at.plusSeconds(3600),Duration.ofHours(1),stages)
        val f=SamsungValues.encode(sdk,"sleep").jsonObject
        assertEquals(at.plusSeconds(3600).toString(),f.getValue("stages").jsonArray.single().jsonObject.getValue("endTime").jsonPrimitive.content)
        assertEquals("PT1H",f.getValue("duration").jsonObject.getValue("iso8601").jsonPrimitive.content)
    }
    @Test fun zeroEnergyScoreIsNotMissing() {
        val p=SamsungFixtures.point { addFieldData(DataType.EnergyScoreType.ENERGY_SCORE,0f) }
        val f=SamsungRecordMapping.map(SamsungRecordType.ENERGY_SCORE,p,at).fields
        assertEquals(0f,f.getValue("ENERGY_SCORE").jsonObject.getValue("value").jsonPrimitive.float,0f)
    }
    @Test fun nutritionDoesNotFillMissingNutrientsWithZero() {
        val p=SamsungFixtures.point { addFieldData(DataType.NutritionType.PROTEIN,23f) }
        val f=SamsungRecordMapping.map(SamsungRecordType.NUTRITION,p,at).fields
        assertEquals(JsonNull,f["VITAMIN_A"]);assertTrue(f["PROTEIN"] is JsonObject)
    }
    @Test fun absoluteTemperaturesKeepCelsiusWithoutBecomingDeltas() {
        val p=SamsungFixtures.point { addFieldData(DataType.BodyTemperatureType.BODY_TEMPERATURE,37f)
            addFieldData(DataType.SkinTemperatureType.SKIN_TEMPERATURE,33f) }
        for ((type,field) in listOf(SamsungRecordType.BODY_TEMPERATURE to "BODY_TEMPERATURE",
            SamsungRecordType.SKIN_TEMPERATURE to "SKIN_TEMPERATURE")) {
            assertEquals("degC",SamsungRecordMapping.map(type,p,at).fields.getValue(field).jsonObject.getValue("unit").jsonPrimitive.content)
        }
    }
    @Test fun providerGoalsAndDailyTotalsRetainDocumentedUnits() {
        assertEquals("mL",SamsungAggregateKind.WATER_INTAKE_TOTAL.unit)
        assertEquals("mL",SamsungAggregateKind.WATER_INTAKE_GOAL_LAST.unit)
        assertEquals("m",SamsungAggregateKind.ACTIVITY_SUMMARY_TOTAL_DISTANCE.unit)
        assertEquals("kcal",SamsungAggregateKind.ACTIVITY_SUMMARY_TOTAL_ACTIVE_CALORIES_BURNED.unit)
        assertEquals("step",SamsungAggregateKind.STEPS_GOAL_LAST.unit)
        assertEquals("floor",SamsungAggregateKind.FLOORS_CLIMBED_TOTAL.unit)
    }
    @Test fun continuousGlucoseIsKeptAsSeries() {
        val p=SamsungFixtures.point { addFieldData(DataType.BloodGlucoseType.SERIES_DATA,listOf(BloodGlucose.of(5f,at),BloodGlucose.of(6f,at.plusSeconds(60)))) }
        val f=SamsungRecordMapping.map(SamsungRecordType.BLOOD_GLUCOSE,p,at).fields
        assertEquals(2,f.getValue("SERIES_DATA").jsonArray.size);assertEquals(JsonNull,f["GLUCOSE_LEVEL"])
    }
    @Test fun unknownRuntimeFieldIsRejected() { assertThrows(IllegalStateException::class.java){SamsungValues.encode(Any(),"?")} }
    @Test fun nonFiniteSourceValueIsPreservedAsFlagNeverEstimated() {
        val v=SamsungValues.encode(Float.NaN,"kg").jsonObject
        assertEquals(JsonNull,v["value"]);assertEquals("NaN",v.getValue("sourceNonFinite").jsonPrimitive.content)
    }
    @Test fun missingUidFailsClosed() { assertThrows(IllegalArgumentException::class.java){SamsungRecordMapping.map(SamsungRecordType.HEART_RATE, SamsungFixtures.point(""),at)} }
    @Test fun everyDeclaredRecordFamilyHasAProjection() {
        assertEquals(15,SamsungRecordType.entries.size)
        SamsungRecordType.entries.forEach { assertTrue(SamsungRecordMapping.map(it, SamsungFixtures.point(),at).fields.size>1) }
    }
    @Test fun unknownVo2UnitCannotBecomeAnImplicitConversion() {
        val f=SamsungValues.encode(session(),"session").jsonObject
        assertEquals("UNVERIFIED_SOURCE_UNIT",f.getValue("vo2Max").jsonObject.getValue("unit").jsonPrimitive.content)
        assertTrue(f.containsKey("autoDetected"))
    }
    @Test fun changeNotificationIsAuditContextNotDifferentRawMeasurement() {
        val r=SamsungRecordMapping.map(SamsungRecordType.HEART_RATE, SamsungFixtures.point(),at)
        assertEquals(ArchiveCodec.sourceFingerprint(r),ArchiveCodec.sourceFingerprint(r.copy(sourceChangedAt=at.plusSeconds(60).toString())))
    }
    @Test fun sourceDeletionTimeRoundTripsSeparatelyFromDetection() {
        val c=ArchiveCursor("test.samsung","TEST",null)
        val d=RawDeletion(RecordKey("samsung_direct","SleepType","TEST-UID"),at.plusSeconds(300).toString(),at.toString())
        val b=ArchiveBatch(c,c.copy(page=1,complete=true),emptyList(),listOf(d),ImportMode.ORDERED_CHANGES)
        assertEquals(d,ArchiveCodec.decode(ArchiveCodec.encode(b)).deletions.single())
    }
}
