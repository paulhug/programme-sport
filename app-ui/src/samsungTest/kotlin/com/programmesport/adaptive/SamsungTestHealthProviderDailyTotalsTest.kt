package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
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
class SamsungTestHealthProviderDailyTotalsTest {
    private val day=LocalDate.parse("2026-11-08")
    private val zone=ZoneId.of("Europe/Paris")
    private fun row(value:Double?=12.0,source:String="samsung_direct",at:String="2026-11-08T09:00:00Z",type:String="StepsRecord")=
        HealthProviderDailyTotal(source,type,day.toString(),zone.id,value,if(type=="StepsRecord")"count" else "m",at)
    private fun ticket(db:SyntheticHealthDatabase,families:List<String> = listOf("TOTAL:STEPS_TOTAL","TOTAL:ACTIVITY_SUMMARY_TOTAL_DISTANCE")):String {
        val value=buildJsonObject {
            put("version",1);put("source","SAMSUNG_DIRECT");put("token","a".repeat(32));put("phase","RUNNING")
            putJsonObject("choice") {
                put("automatic",false);put("zone",zone.id);put("from",day.toString());put("until",day.plusDays(1).toString())
                putJsonArray("families") {families.forEach {add(it)}}
            }
        }.toString()
        db.data.setting("samsung_manual_import_job",value)
        return value
    }
    private fun get(db:SyntheticHealthDatabase)=db.data.healthProviderDailyTotals(day,day.plusDays(1),zone)

    @Test fun bothProvidersSurviveReopenWithoutOverwritingOrAddingAcrossSources() {
        val db=SyntheticHealthDatabase()
        try {
            val samsung=row(value=10.0)
            val hc=row(value=20.0,source="health_connect",at="2026-11-08T10:00:00Z")
            db.data.putHealthProviderDailyTotals(listOf(samsung),ticket(db))
            db.data.putHealthProviderDailyTotals(listOf(hc))
            db.reopen()
            assertEquals(setOf(samsung,hc),get(db).toSet())
            assertEquals(20.0,db.data.healthConnectDailyTotals(day,day.plusDays(1),zone).single().value!!,0.0)
            assertTrue(db.data.current(EpisodeFixtures.t,EpisodeFixtures.t.plusSeconds(86400)).records.isEmpty())
        } finally {db.helper.close()}
    }
    @Test fun samsungOwnershipCannotBeReplacedByAHealthConnectTicketOrOmitted() {
        val db=SyntheticHealthDatabase()
        try {
            val owner=ticket(db)
            db.data.setting("hc_manual_import_job",owner)
            assertThrows(IllegalStateException::class.java) {db.data.putHealthProviderDailyTotals(listOf(row()))}
            db.data.setting("samsung_manual_import_job","retired")
            assertThrows(IllegalStateException::class.java) {db.data.putHealthProviderDailyTotals(listOf(row()),owner)}
            assertTrue(get(db).isEmpty())
        } finally {db.helper.close()}
    }
    @Test fun samsungScopeChecksRejectUnselectedFamiliesAndDaysAndForeignZonesAtomically() {
        val db=SyntheticHealthDatabase()
        try {
            val owner=ticket(db,listOf("TOTAL:STEPS_TOTAL"))
            for(invalid in listOf(row(type="DistanceRecord"),row().copy(day=day.plusDays(1).toString()),row().copy(zone="UTC"))) {
                assertThrows(IllegalStateException::class.java) {db.data.putHealthProviderDailyTotals(listOf(row(),invalid),owner)}
                assertTrue(get(db).isEmpty())
            }
        } finally {db.helper.close()}
    }
    @Test fun cancellationAfterAnActualSamsungWriteRollsBackBothMetrics() {
        val db=SyntheticHealthDatabase()
        try {
            val owner=ticket(db)
            var observed=false
            assertThrows(CancellationException::class.java) {
                db.data.putHealthProviderDailyTotals(listOf(row(),row(type="DistanceRecord")),owner) {
                    if(get(db).isNotEmpty()) {observed=true;throw CancellationException("synthetic")}
                }
            }
            assertTrue(observed);assertTrue(get(db).isEmpty())
            db.reopen();assertTrue(get(db).isEmpty())
        } finally {db.helper.close()}
    }
    @Test fun samsungRereadReplacesItsOwnValueIncludingAbsenceAndIgnoresLateOlderResults() {
        val db=SyntheticHealthDatabase()
        try {
            val owner=ticket(db)
            db.data.putHealthProviderDailyTotals(listOf(row()),owner)
            val absent=row(value=null,at="2026-11-08T10:00:00Z")
            db.data.putHealthProviderDailyTotals(listOf(absent),owner)
            db.data.putHealthProviderDailyTotals(listOf(row(value=999.0)),owner)
            assertEquals(listOf(absent),get(db))
            db.data.clear(true);db.reopen();assertTrue(get(db).isEmpty())
        } finally {db.helper.close()}
    }
}
