package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import com.programmesport.experience.health.HealthSync
import java.time.*
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real importer/DB, synthetic transport and controlled last permission await. SDK CI only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthManualAdmissionLeaseTest {
    private data class Work(val token:String,val step:Int,val wait:Long)
    private class Fixture:AutoCloseable {
        val db=SyntheticHealthDatabase()
        var retireBeforeAppend=false;var retireAtNextWrite=false
        private val base=db.helper.writableDatabase
        val data=HealthDataStore(object:androidx.sqlite.db.SupportSQLiteDatabase by base {
            override fun beginTransaction() {
                // Actual cancellation commits just BEFORE the append transaction starts.
                // No copied ticket or private serialized state is manufactured by this fixture.
                if(retireAtNextWrite) {
                    retireAtNextWrite=false
                    runBlocking {HealthConnectDurableImport.cancelManual(HealthDataStore(base))}
                }
                base.beginTransaction()
            }
        })
        var now=Instant.parse("2026-11-13T12:00:00Z")
        val until=now.atZone(ZoneOffset.UTC).toLocalDate().plusDays(1)
        val queue=ArrayDeque<Work>();var extended=true;var totals=false
        var pausePostPublication=false;var waiting=false
        val reached=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        val daily=mutableListOf<Triple<String,LocalDate,LocalDate>>()
        var rawReads=0;var accessCalls=0
        val transport=object:HealthConnectArchiveTransport {
            override val supportsDailyTotals get()=totals
            override suspend fun allowed(type:String)=true
            override suspend fun reserve(type:String)="SYNTHETIC-reserved-$type"
            override suspend fun requireHistoryAccess(from:Instant) {
                check(extended || from>=now.minus(Duration.ofDays(30))) {"HEALTH_HISTORY_PERMISSION_REQUIRED"}
            }
            override suspend fun requirePublicationAccess(types:Set<String>,from:Instant) {
                requireHistoryAccess(from)
                if(pausePostPublication) {pausePostPublication=false;waiting=true}
                if(retireBeforeAppend) {retireBeforeAppend=false;retireAtNextWrite=true}
            }
            override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
                requireHistoryAccess(from);rawReads++
                val at=from.plusSeconds(60)
                val record=RawHealthRecord(RecordKey("health_connect",type,"SYNTHETIC-$type-${from.epochSecond}"),
                    MeasureTime(at.toString(),if(type=="WeightRecord")null else at.plusSeconds(30).toString()),
                    Provenance("synthetic.provider",sdkVersion="SYNTHETIC"),now.toString(),buildJsonObject {
                        putJsonObject(when(type) {"WeightRecord"->"weight";"StepsRecord"->"count";"DistanceRecord"->"distance";else->"energy"}) {
                            put("value",1);put("unit",when(type) {"WeightRecord"->"kg";"StepsRecord"->"count";"DistanceRecord"->"m";else->"kcal"})
                        }
                    })
                return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,token=null,complete=true),listOf(record))
            }
            override suspend fun changes(type:String,token:String)=HealthConnectSourceChanges(emptyList(),"SYNTHETIC-next-$type",false,false)
            override suspend fun dailyTotals(type:String,from:LocalDate,until:LocalDate,zone:ZoneId):List<HealthConnectDailyTotal> {
                requireHistoryAccess(from.atStartOfDay(zone).toInstant())
                require(ChronoUnit.DAYS.between(from,until) in 1..28)
                daily+=Triple(type,from,until)
                return generateSequence(from) {it.plusDays(1)}.takeWhile {it<until}.map {day->
                    HealthConnectDailyTotal(type,day.toString(),zone.id,
                        if(day==this@Fixture.until.minusDays(2)) {if(type=="StepsRecord")0.0 else null} else 1.0,
                        when(type) {"StepsRecord"->"count";"DistanceRecord"->"m";else->"kcal"},now.toString())
                }.toList()
            }
        }
        fun choice(days:Long=1,types:List<String> = listOf("WeightRecord"))=HealthConnectImportChoice(until.minusDays(days).toString(),until.toString(),"UTC",types)
        fun machine()=HealthConnectDurableImport(data,transport,{
            accessCalls++
            if(waiting) {reached.complete(Unit);release.await();waiting=false}
            HealthManualAccess.AVAILABLE
        },{token,step,wait->queue.addLast(Work(token,step,wait));Unit},{now})
        suspend fun next() {val w=queue.removeFirst();now=now.plusMillis(w.wait);machine().execute(w.token,w.step)}
        suspend fun drain() {var n=0;while(queue.isNotEmpty()) {check(++n<20);next()}}
        fun state()=requireNotNull(HealthConnectDurableImport.latestManual(data))
        override fun close() {release.complete(Unit);db.helper.close()}
    }

    @Test fun cancelDuringLastSuspendedPublicationAdmissionCannotAppendTheReturnedPage()=runBlocking<Unit> {
        Fixture().use {f->
            f.machine().startManual(f.choice());f.pausePostPublication=true
            val executing=async(Dispatchers.Default) {f.next()}
            withTimeout(15_000) {f.reached.await()};HealthConnectDurableImport.cancelManual(f.data)
            val cancelled=f.data.setting(HealthConnectDurableImport.SETTING)
            f.release.complete(Unit);executing.await()
            assertEquals(cancelled,f.data.setting(HealthConnectDurableImport.SETTING))
            assertEquals(HealthManualImportPhase.CANCELLED,f.state().phase)
            assertEquals(0,f.data.run(f.state().runId!!)!!.pages)
            assertTrue(f.data.current(f.choice().bounds().first,f.choice().bounds().second).records.isEmpty())
        }
    }

    @Test fun oldWorkerCannotAppendOrPauseTheSameRunAfterANewManualOwnerAdoptsIt()=runBlocking<Unit> {
        Fixture().use {f->
            val old=f.machine().startManual(f.choice());f.pausePostPublication=true
            val executing=async(Dispatchers.Default) {f.next()}
            withTimeout(15_000) {f.reached.await()};HealthConnectDurableImport.cancelManual(f.data)
            val id=f.state().runId!!;val fresh=f.machine().startManual(f.choice())
            assertNotEquals(old,fresh);val ticket=f.data.setting(HealthConnectDurableImport.SETTING)
            f.release.complete(Unit);executing.await()
            assertEquals(ticket,f.data.setting(HealthConnectDurableImport.SETTING));assertEquals(id,f.state().runId)
            assertEquals(0,f.data.run(id)!!.pages);assertEquals(HealthImportStatus.READING,f.data.run(id)!!.status)
            assertTrue(HealthConnectDurableImport.acceptsWork(f.data,fresh));assertFalse(HealthConnectDurableImport.acceptsWork(f.data,old))
            f.drain();assertEquals(HealthManualImportPhase.SUCCEEDED,f.state().phase)
            assertEquals(id,f.state().runId);assertEquals(1,f.data.runs().size)
            assertEquals(1,f.data.current(f.choice().bounds().first,f.choice().bounds().second).records.size)
        }
    }

    @Test fun actualPurgeAndDifferentNewSelectionCannotReceiveTheOldProviderResult()=runBlocking<Unit> {
        Fixture().use {f->
            val old=f.machine().startManual(f.choice());f.pausePostPublication=true
            val executing=async(Dispatchers.Default) {f.next()}
            withTimeout(15_000) {f.reached.await()};f.data.clear(true)
            val changed=f.choice(90,listOf("DistanceRecord"));val fresh=f.machine().startManual(changed)
            val ticket=f.data.setting(HealthConnectDurableImport.SETTING)
            f.release.complete(Unit);executing.await()
            assertNotEquals(old,fresh);assertEquals(ticket,f.data.setting(HealthConnectDurableImport.SETTING))
            assertEquals(changed,f.state().choice);assertTrue(f.data.runs().isEmpty())
        }
    }

    @Test fun cancellationAfterSdkAdmissionButBeforeSqlAppendRollsBackTheOldPage()=runBlocking<Unit> {
        Fixture().use {f->
            f.machine().startManual(f.choice());f.retireBeforeAppend=true
            f.next()
            assertEquals(HealthManualImportPhase.CANCELLED,f.state().phase)
            val run=f.data.run(f.state().runId!!)!!
            assertEquals(0,run.pages);assertEquals(HealthImportStatus.READING,run.status)
            assertTrue(f.data.current(f.choice().bounds().first,f.choice().bounds().second).records.isEmpty())
            assertTrue(f.queue.isEmpty())
        }
    }

    @Test fun alreadyGrantedHistoryReadsAFullYearForAllThreeFamiliesWithoutInventingAbsentTotals()=runBlocking<Unit> {
        Fixture().use {f->
            f.totals=true
            val choice=f.choice(365,listOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord"))
            f.machine().startManual(choice);f.drain()
            val state=f.state();assertEquals(HealthManualImportPhase.SUCCEEDED,state.phase)
            assertTrue(state.dailyFaults.isEmpty());assertTrue(state.failedTypes.isEmpty())
            assertEquals(choice.types.toSet(),state.dailyUntil.keys)
            assertTrue(state.dailyUntil.values.all {it==choice.from})
            val rows=f.data.healthConnectDailyTotals(LocalDate.parse(choice.from),f.until,ZoneOffset.UTC)
            assertEquals(365*3,rows.size);assertEquals(rows.size,rows.map {Triple(it.type,it.day,it.zone)}.distinct().size)
            assertEquals(0.0,rows.single {it.type=="StepsRecord" && it.day==f.until.minusDays(2).toString()}.value!!,0.0)
            assertNull(rows.single {it.type=="DistanceRecord" && it.day==f.until.minusDays(2).toString()}.value)
            assertEquals(1,f.data.runs().size);assertEquals(HealthImportStatus.CONFIRMED,f.data.run(state.runId!!)!!.status)
            assertNull(f.data.setting("hc_auto_choice"))
        }
    }

    @Test fun missingHistoryOnNinetyDayReadKeepsVerifiedRecentDaysAndReportsAnExplicitPartial()=runBlocking<Unit> {
        Fixture().use {f->
            f.totals=true;f.extended=false
            val choice=f.choice(90,listOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord"))
            f.machine().startManual(choice);f.drain()
            val state=f.state();assertEquals(HealthManualImportPhase.FAILED,state.phase)
            assertEquals(choice.types.toSet(),state.dailyFaults.keys)
            assertTrue(state.dailyFaults.values.all {it.code==HealthImportCode.HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED})
            val floor=HealthSync.historyPermissionFloor(f.now,ZoneOffset.UTC)
            val known=f.data.healthConnectDailyTotals(LocalDate.parse(choice.from),f.until,ZoneOffset.UTC)
            assertEquals(ChronoUnit.DAYS.between(floor,f.until).toInt()*3,known.size)
            assertTrue(known.all {LocalDate.parse(it.day)>=floor});assertTrue(healthManualStatusFr(state).contains("Lecture partielle"))
            assertFalse(healthManualStatusFr(state).contains("À jour"));assertNull(f.data.setting("hc_auto_choice"))
        }
    }
}
