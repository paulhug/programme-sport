package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class SamsungTestProvidedHealthFamiliesTest {
    private val from=LocalDate.parse("2026-10-01")
    private val zone=ZoneId.of("UTC")
    private fun provided(db:SyntheticHealthDatabase)=db.data.samsungProvidedHealthConnectTypes(from,from.plusDays(1),zone)
    private fun body(i:Int,fields:JsonObject)=EpisodeFixtures.record(i,"BodyCompositionType",fields)
    private fun quantity(value:Double,unit:String)=buildJsonObject {put("value",value);put("unit",unit)}

    @Test fun emptyOrStagedOrForeignDataDoesNotProveSamsungProvidesAFamily() {
        val db=SyntheticHealthDatabase()
        try {
            assertEquals(emptySet<String>(),provided(db))
            val raw=body(1,buildJsonObject {put("WEIGHT",quantity(80.0,"kg"))})
            val pending=EpisodeFixtures.put(db.data,listOf(raw))
            assertEquals(emptySet<String>(),provided(db))
            db.data.confirm(pending.id,true)
            assertEquals(setOf("WeightRecord"),provided(db))
            assertEquals(emptySet<String>(),db.data.samsungProvidedHealthConnectTypes(from.plusDays(1),from.plusDays(2),zone))
            db.data.clear(true)
            db.data.confirm(EpisodeFixtures.put(db.data,listOf(raw.copy(key=raw.key.copy(provider="health_connect")))).id,true)
            assertEquals(emptySet<String>(),provided(db))
        } finally {db.helper.close()}
    }
    @Test fun weightDoesNotHideMissingFatAndLitresDoNotInventWaterMass() {
        val db=SyntheticHealthDatabase()
        try {
            val raw=body(2,buildJsonObject {
                put("WEIGHT",quantity(80.0,"kg"));put("BODY_FAT",JsonNull)
                put("TOTAL_BODY_WATER",quantity(40.0,"L"));put("HEIGHT",quantity(180.0,"cm"))
            })
            db.data.confirm(EpisodeFixtures.put(db.data,listOf(raw)).id,true)
            assertEquals(setOf("WeightRecord","HeightRecord"),provided(db))
            val fat=body(3,buildJsonObject {
                put("BODY_FAT",quantity(20.0,"%"));put("FAT_FREE_MASS",quantity(64.0,"kg"))
                put("BASAL_METABOLIC_RATE",quantity(1600.0,"kcal/day"))
            })
            db.data.confirm(EpisodeFixtures.put(db.data,listOf(fat)).id,true)
            assertEquals(setOf("WeightRecord","HeightRecord","BodyFatRecord","LeanBodyMassRecord","BasalMetabolicRateRecord"),provided(db))
            db.reopen();assertTrue(provided(db)!!.contains("BodyFatRecord"))
        } finally {db.helper.close()}
    }
    @Test fun heartRatePresenceUsesMetadataAndNeverOpensItsRawSamplePage() {
        val db=SyntheticHealthDatabase()
        try {
            val run=EpisodeFixtures.put(db.data,listOf(EpisodeFixtures.record(4)))
            db.data.confirm(run.id,true)
            // A metadata-only existence query can still classify this type. Any raw-page
            // decoding would fail digest validation instead of returning its actual family.
            db.helper.writableDatabase.execSQL("DELETE FROM chunks")
            assertEquals(setOf("HeartRateRecord"),provided(db))
        } finally {db.helper.close()}
    }
    @Test fun unreadableBodyCompositionIsUnknownInsteadOfFalselyAbsent() {
        val db=SyntheticHealthDatabase()
        try {
            val raw=body(5,buildJsonObject {put("WEIGHT",quantity(80.0,"kg"))})
            db.data.confirm(EpisodeFixtures.put(db.data,listOf(raw)).id,true)
            db.helper.writableDatabase.execSQL("DELETE FROM chunks")
            assertNull(provided(db))
        } finally {db.helper.close()}
    }
    @Test fun aRealZeroDailyTotalProvidesItsFamilyButNullAndForeignTotalsDoNot() {
        val db=SyntheticHealthDatabase()
        try {
            val owner=buildJsonObject {
                put("version",1);put("source","SAMSUNG_DIRECT");put("token","b".repeat(32));put("phase","RUNNING")
                putJsonObject("choice") {
                    put("automatic",false);put("zone",zone.id);put("from",from.toString());put("until",from.plusDays(1).toString())
                    putJsonArray("families") {add("TOTAL:STEPS_TOTAL");add("TOTAL:ACTIVITY_SUMMARY_TOTAL_DISTANCE")}
                }
            }.toString()
            db.data.setting("samsung_manual_import_job",owner)
            val steps=HealthProviderDailyTotal("samsung_direct","StepsRecord",from.toString(),zone.id,0.0,"count","2026-10-01T09:00:00Z")
            db.data.putHealthProviderDailyTotals(listOf(steps,steps.copy(type="DistanceRecord",unit="m",value=null)),owner)
            db.data.putHealthConnectDailyTotals(listOf(HealthConnectDailyTotal("DistanceRecord",from.toString(),zone.id,5.0,"m",steps.readAt)))
            assertEquals(setOf("StepsRecord"),provided(db))
        } finally {db.helper.close()}
    }
}
