package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.security.MessageDigest
import java.time.Instant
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

/** Synthetic aggregate results, actual SQLite transactions; no SDK/phone or raw-sum substitute. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class SamsungTestHealthConnectDailyTotalsTest {
    private val day=LocalDate.parse("2026-11-08")
    private val zone="Europe/Paris"
    private val before="2026-11-08T09:00:00Z"
    private val after="2026-11-08T10:00:00Z"
    private fun row(type:String="StepsRecord",date:LocalDate=day,area:String=zone,value:Double?=120.0,
        unit:String=when(type) {"StepsRecord"->"count";"DistanceRecord"->"m";else->"kcal"},at:String=before)=
        HealthConnectDailyTotal(type,date.toString(),area,value,unit,at)
    private fun get(data:HealthDataStore,date:LocalDate=day,area:String=zone)=
        data.healthConnectDailyTotals(date,date.plusDays(1),ZoneId.of(area))

    @Test fun aSecondReadingOfTheOpenDayReplacesItsTotalAndRepeatingItNeverAddsAgain() {
        val db=SyntheticHealthDatabase()
        try {
            val first=row(value=120.0)
            val next=row(value=190.0,at=after)
            db.data.putHealthConnectDailyTotals(listOf(first))
            db.data.putHealthConnectDailyTotals(listOf(next))
            db.data.putHealthConnectDailyTotals(listOf(next))
            assertEquals(listOf(next),get(db.data))
            // The newest provider answer is authoritative, including an actual downward revision.
            val revised=row(value=170.0,at="2026-11-08T11:00:00Z")
            db.data.putHealthConnectDailyTotals(listOf(revised))
            assertEquals(listOf(revised),get(db.data))
        } finally {db.helper.close()}
    }

    @Test fun anOlderResponseCannotReplaceTheNewerLocalDayEvenWithADifferentIsoOffset() {
        val db=SyntheticHealthDatabase()
        try {
            val current=row(value=190.0,at=after)
            db.data.putHealthConnectDailyTotals(listOf(current))
            // 11:30+02 is 09:30Z: later lexical hour, but an older actual response.
            val lateOld=row(value=100.0,at="2026-11-08T11:30:00+02:00")
            assertTrue(Instant.parse(lateOld.readAt)<Instant.parse(current.readAt))
            db.data.putHealthConnectDailyTotals(listOf(lateOld))
            assertEquals(listOf(current),get(db.data))
        } finally {db.helper.close()}
    }

    @Test fun theFourMetricUnitsRemainDistinctAndAbsenceNeverBecomesZeroOrAStaleValue() {
        val db=SyntheticHealthDatabase()
        try {
            val values=listOf(row(value=null),row("DistanceRecord",value=0.0),
                row("ActiveCaloriesBurnedRecord",value=20.0),row("TotalCaloriesBurnedRecord",value=40.0))
            db.data.putHealthConnectDailyTotals(values)
            val saved=get(db.data).associateBy {it.type}
            assertEquals(values.map {it.type}.toSet(),saved.keys)
            assertNull(saved.getValue("StepsRecord").value)
            assertEquals(0.0,saved.getValue("DistanceRecord").value!!,0.0)
            assertEquals("count",saved.getValue("StepsRecord").unit)
            assertEquals("m",saved.getValue("DistanceRecord").unit)
            assertEquals("kcal",saved.getValue("ActiveCaloriesBurnedRecord").unit)
            assertEquals("kcal",saved.getValue("TotalCaloriesBurnedRecord").unit)
            assertTrue(get(db.data,day.minusDays(1)).isEmpty())
            db.data.putHealthConnectDailyTotals(listOf(row(value=120.0,at=after)))
            val absent=row(value=null,at="2026-11-08T11:00:00Z")
            db.data.putHealthConnectDailyTotals(listOf(absent))
            assertEquals(absent,get(db.data).single {it.type=="StepsRecord"})
        } finally {db.helper.close()}
    }

    @Test fun pastDaysAndUtcAreIsolatedAcrossBothDstChangesAndSurviveDatabaseReopen() {
        val db=SyntheticHealthDatabase()
        try {
            val spring=LocalDate.parse("2026-03-29")
            val fall=LocalDate.parse("2026-10-25")
            val rows=listOf(row(date=spring,value=101.0),row(date=spring.plusDays(1),value=102.0),
                row(date=spring,area="UTC",value=201.0),row(date=fall,value=301.0),
                row(date=fall.plusDays(1),value=302.0),row(date=fall,area="UTC",value=401.0))
            db.data.putHealthConnectDailyTotals(rows)
            db.reopen()
            for (date in listOf(spring,fall)) {
                assertEquals(rows.filter {it.day==date.toString() && it.zone==zone},get(db.data,date))
                assertEquals(rows.filter {it.day==date.toString() && it.zone=="UTC"},get(db.data,date,"UTC"))
                assertEquals(rows.filter {it.zone==zone && it.day in setOf(date.toString(),date.plusDays(1).toString())}.toSet(),
                    db.data.healthConnectDailyTotals(date,date.plusDays(2),ZoneId.of(zone)).toSet())
            }
            db.data.putHealthConnectDailyTotals(listOf(row(value=999.0,at=after)))
            assertEquals(rows.filter {it.day==spring.toString() && it.zone==zone},get(db.data,spring))
        } finally {db.helper.close()}
    }

    @Test fun aRetiredTicketCannotReplaceKnownTotalsOrPublishAnyNewMetric() {
        val db=SyntheticHealthDatabase()
        try {
            val known=row()
            db.data.putHealthConnectDailyTotals(listOf(known))
            db.data.setting("hc_manual_import_job","SYNTHETIC-NEW-OWNER")
            assertThrows(IllegalStateException::class.java) {
                db.data.putHealthConnectDailyTotals(listOf(row(value=190.0,at=after),row("DistanceRecord",value=42.0)),
                    expectedTicket="SYNTHETIC-RETIRED-OWNER")
            }
            assertEquals(listOf(known),get(db.data))
            assertEquals("SYNTHETIC-NEW-OWNER",db.data.setting("hc_manual_import_job"))
        } finally {db.helper.close()}
    }

    @Test fun cancellationAfterAnActualWriteRollsBackTheWholeAggregateBatch() {
        val db=SyntheticHealthDatabase()
        try {
            var observedWrite=false
            assertThrows(CancellationException::class.java) {
                db.data.putHealthConnectDailyTotals(listOf(row(),row("DistanceRecord",value=42.0)),checkActive={
                    if(get(db.data).isNotEmpty()) {
                        observedWrite=true
                        throw CancellationException("SYNTHETIC cancelled after an uncommitted write")
                    }
                })
            }
            assertTrue("Cancellation is checked after SQLite received a row, not just before the batch",observedWrite)
            assertTrue("No portion of the cancelled daily totals may escape the transaction",get(db.data).isEmpty())
            db.reopen();assertTrue(get(db.data).isEmpty())
        } finally {db.helper.close()}
    }

    private fun rawSnapshot(db:SyntheticHealthDatabase):List<String> {
        fun digest(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {"%02x".format(it)}
        val rows=mutableListOf<String>()
        for(table in listOf("imports","pages","chunks","revisions","heads","links","pending_keys"))
            db.helper.writableDatabase.query("SELECT * FROM $table ORDER BY rowid").use {c->while(c.moveToNext()) {
                rows+=table+":"+(0 until c.columnCount).joinToString("|") {index->when(c.getType(index)) {
                    android.database.Cursor.FIELD_TYPE_NULL->"NULL"
                    android.database.Cursor.FIELD_TYPE_BLOB->digest(c.getBlob(index))
                    else->c.getString(index)
                }}
            }}
        rows+="raw_bytes="+db.data.setting("raw_bytes")
        return rows
    }

    @Test fun savingAndReplacingDailyTotalsNeverRewritesRawRecordsPagesOrSourceProvenance() {
        val db=SyntheticHealthDatabase()
        try {
            val raw=EpisodeFixtures.record(7,"StepsRecord",buildJsonObject {
                putJsonObject("count") {put("value",3);put("unit","count")}
            }).copy(key=RecordKey("health_connect","StepsRecord","SYNTHETIC-HC-RAW"))
            val run=EpisodeFixtures.put(db.data,listOf(raw,EpisodeFixtures.record(8)))
            db.data.confirm(run.id,true)
            val source=rawSnapshot(db)
            val records=db.data.current(EpisodeFixtures.t,EpisodeFixtures.t.plusSeconds(86400)).records.map {it.revision to it.raw}
            db.data.putHealthConnectDailyTotals(listOf(row(value=120.0)))
            db.data.putHealthConnectDailyTotals(listOf(row(value=190.0,at=after)))
            assertEquals(source,rawSnapshot(db))
            assertEquals(records,db.data.current(EpisodeFixtures.t,EpisodeFixtures.t.plusSeconds(86400)).records.map {it.revision to it.raw})
            assertEquals(190.0,get(db.data).single().value!!,0.0)
            assertNull(db.data.setting("auto_choice"));assertNull(db.data.setting("hc_auto_choice"))
        } finally {db.helper.close()}
    }

    @Test fun clearingTheHealthStoreInvalidatesItsPersistedDailyTotals() {
        val db=SyntheticHealthDatabase()
        try {
            db.data.putHealthConnectDailyTotals(listOf(row()))
            assertFalse(get(db.data).isEmpty())
            db.data.clear(true)
            assertTrue(get(db.data).isEmpty())
            db.reopen();assertTrue(get(db.data).isEmpty())
        } finally {db.helper.close()}
    }
    @Test fun portableRestoreExcludesDerivedTotalsAndOnlyCommittedMergeInvalidatesTheTargetCache() {
        val source=SyntheticHealthDatabase()
        val target=SyntheticHealthDatabase()
        val fresh=SyntheticHealthDatabase()
        val password=java.util.UUID.randomUUID().toString().toCharArray()
        val temporary=Files.createTempFile("synthetic-daily-total-export-",".enc").toFile()
        try {
            val raw=EpisodeFixtures.record(301,"StepsRecord",buildJsonObject {
                putJsonObject("count") {put("value",3);put("unit","count")}
            }).copy(key=RecordKey("health_connect","StepsRecord","SYNTHETIC-RESTORED-HC"))
            source.data.confirm(EpisodeFixtures.put(source.data,listOf(raw)).id,true)
            val originalCache=row(value=120.0)
            val targetCache=row(value=190.0,at=after)
            source.data.putHealthConnectDailyTotals(listOf(originalCache))
            target.data.putHealthConnectDailyTotals(listOf(targetCache))
            val bytes=ByteArrayOutputStream().also {HealthPortableStore.export(source.data,it,temporary,password)}.toByteArray()
            assertEquals(listOf(originalCache),get(source.data))
            HealthPortableStore.restore(target.data,ByteArrayInputStream(bytes),password,false)
            assertEquals("Preview is a rolled-back merge, not an invalidation",listOf(targetCache),get(target.data))
            assertTrue(target.data.current(EpisodeFixtures.t,EpisodeFixtures.t.plusSeconds(86400)).records.isEmpty())
            HealthPortableStore.restore(target.data,ByteArrayInputStream(bytes),password,true)
            target.reopen()
            assertTrue("A committed merge invalidates derived totals from the earlier target context",get(target.data).isEmpty())
            assertEquals(raw,target.data.current(EpisodeFixtures.t,EpisodeFixtures.t.plusSeconds(86400)).records.single().raw)
            HealthPortableStore.restore(fresh.data,ByteArrayInputStream(bytes),password,true)
            assertTrue("Provider-read aggregate cache is not reconstructed from exported raw tranches",get(fresh.data).isEmpty())
            assertEquals(raw,fresh.data.current(EpisodeFixtures.t,EpisodeFixtures.t.plusSeconds(86400)).records.single().raw)
            assertEquals(listOf(originalCache),get(source.data))
        } finally {
            password.fill('\u0000')
            source.helper.close();target.helper.close();fresh.helper.close()
            if(temporary.exists())temporary.delete()
        }
    }

}
