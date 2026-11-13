package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.*
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Durable ticket/archive transactions, bounded synthetic windows. No provider or owner values. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthManualCancelledDailyResumeTest {
    private data class Work(val token:String,val step:Int,val wait:Long)
    private class Fixture(val types:List<String> = listOf("StepsRecord")):AutoCloseable {
        val db=SyntheticHealthDatabase()
        val zone=ZoneId.of("Europe/Paris")
        var now=Instant.parse("2026-11-01T12:00:00Z")
        val until=LocalDate.of(2026,11,2)
        val from=until.minusDays(365)
        val choice=HealthConnectImportChoice(from.toString(),until.toString(),zone.id,types)
        val queue=ArrayDeque<Work>()
        val daily=mutableListOf<Triple<String,LocalDate,LocalDate>>()
        val raw=mutableMapOf<String,Int>();val reserves=mutableMapOf<String,Int>()
        var cancelDailyAt:Int?=null
        var cancelRaw=false
        var genericDailyAt:Int?=null
        var dailyFailureBefore:LocalDate?=null
        var extended=true
        val privateMarker="SYNTHETIC_PRIVATE_NOTE_TOKEN_CURSOR_PASSWORD"
        val transport=object:HealthConnectArchiveTransport {
            override val supportsDailyTotals=true
            override suspend fun allowed(type:String)=type in types
            override suspend fun reserve(type:String):String {
                reserves[type]=(reserves[type] ?: 0)+1;return "SYNTHETIC-reserved-$type"
            }
            override suspend fun requireHistoryAccess(from:Instant) {
                check(extended || from>=now.minus(Duration.ofDays(30))) {"HEALTH_HISTORY_PERMISSION_REQUIRED"}
            }
            override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
                requireHistoryAccess(from)
                raw[type]=(raw[type] ?: 0)+1
                if(cancelRaw) {cancelRaw=false;machine().cancelManual()}
                return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,complete=true),emptyList())
            }
            override suspend fun changes(type:String,token:String)=HealthConnectSourceChanges(emptyList(),"SYNTHETIC-next-$type",false,false)
            override suspend fun dailyTotals(type:String,from:LocalDate,until:LocalDate,zone:ZoneId):List<HealthConnectDailyTotal> {
                requireHistoryAccess(from.atStartOfDay(zone).toInstant())
                require(ChronoUnit.DAYS.between(from,until) in 1..28)
                daily+=Triple(type,from,until)
                if(cancelDailyAt==daily.size)machine().cancelManual()
                if(genericDailyAt==daily.size)throw IllegalArgumentException(privateMarker)
                if(dailyFailureBefore?.let {from<it}==true)throw HealthImportFailure(HealthImportFault(
                    HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,HealthImportStage.SDK_READ,HealthFailureReason.SDK_CONNECTION))
                return generateSequence(from) {it.plusDays(1)}.takeWhile {it<until}.map {day->
                    HealthConnectDailyTotal(type,day.toString(),zone.id,
                        if(day==this@Fixture.until.minusDays(2)) {if(type=="StepsRecord")0.0 else null} else 123.0,
                        when(type) {"StepsRecord"->"count";"DistanceRecord"->"m";else->"kcal"},now.toString())
                }.toList()
            }
        }
        fun machine():HealthConnectDurableImport=HealthConnectDurableImport(db.data,transport,{HealthManualAccess.AVAILABLE},
            {token,step,wait->queue.addLast(Work(token,step,wait));Unit},{now})
        suspend fun start(selection:HealthConnectImportChoice=choice)=machine().startManual(selection)
        suspend fun next() {val work=queue.removeFirst();now=now.plusMillis(work.wait);machine().execute(work.token,work.step)}
        suspend fun drain() {var steps=0;while(queue.isNotEmpty()) {check(++steps<20);next()}}
        fun state()=requireNotNull(HealthConnectDurableImport.latestManual(db.data))
        fun rows()=db.data.healthConnectDailyTotals(from,until,zone)
        override fun close()=db.helper.close()
    }

    @Test fun cancelledYearReadReopensTheExactDailyCursorWithoutRequeryingPublishedNewestDays()=runBlocking {
        Fixture(listOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord")).use {f->
            f.cancelDailyAt=3
            val retired=f.start();f.next()
            assertEquals(HealthManualImportPhase.CANCELLED,f.state().phase)
            val run=requireNotNull(f.state().runId);val cursor=f.state().dailyUntil
            val known=f.rows();assertEquals(2,known.size)
            val oldCalls=f.daily.toList()
            f.db.reopen();f.cancelDailyAt=null
            val resumed=f.start()
            assertNotEquals(retired,resumed)
            assertEquals(run,f.state().runId);assertEquals(cursor,f.state().dailyUntil)
            // An old queued worker is inert even while its successor is active.
            f.machine().execute(retired,0);assertEquals(oldCalls,f.daily)
            f.drain()
            assertEquals(HealthManualImportPhase.SUCCEEDED,f.state().phase)
            assertEquals(run,f.state().runId);assertEquals(1,f.db.data.runs().size)
            val all=f.rows();assertEquals(365*3,all.size)
            assertEquals(all.size,all.map {Triple(it.type,it.day,it.zone)}.distinct().size)
            known.forEach {assertEquals(it,all.single {row->row.type==it.type && row.day==it.day})}
            cursor.keys.forEach {type->assertEquals(1,f.daily.count {it.first==type && it.second==f.until.minusDays(1)})}
            assertEquals(0.0,all.single {it.type=="StepsRecord" && it.day==f.until.minusDays(2).toString()}.value!!,0.0)
            assertNull(all.single {it.type=="DistanceRecord" && it.day==f.until.minusDays(2).toString()}.value)
            assertNull(f.db.data.setting("hc_auto_choice"))
        }
    }

    @Test fun cancelBeforeARetryWorkerStartsKeepsItsConfirmedRawReceiptAndDoesNotReserveOrValidateItAgain()=runBlocking {
        Fixture().use {f->
            f.dailyFailureBefore=f.until.minusDays(1);f.start();f.drain()
            assertEquals(HealthManualImportPhase.FAILED,f.state().phase)
            val runId=requireNotNull(f.state().runId);val receipt=requireNotNull(f.db.data.run(runId))
            assertEquals(HealthImportStatus.CONFIRMED,receipt.status)
            val checkpoint=f.db.data.healthConnectCheckpoint("StepsRecord")
            val raw=f.raw.toMap();val reserves=f.reserves.toMap();val known=f.rows().single()
            f.start();f.machine().cancelManual();f.queue.clear();f.db.reopen()
            assertEquals(HealthManualImportPhase.CANCELLED,f.state().phase)
            f.dailyFailureBefore=null;f.start()
            assertEquals(runId,f.state().runId)
            assertTrue(f.state().dailyFaults.isEmpty()) // A new attempt never labels its predecessor's fault as current.
            f.drain()
            assertEquals(HealthManualImportPhase.SUCCEEDED,f.state().phase)
            assertEquals(1,f.db.data.runs().size);assertEquals(receipt,f.db.data.run(runId))
            assertEquals(checkpoint,f.db.data.healthConnectCheckpoint("StepsRecord"))
            assertEquals(raw,f.raw);assertEquals(reserves,f.reserves)
            assertEquals(365,f.rows().size);assertEquals(known,f.rows().single {it.day==known.day})
            assertEquals(1,f.daily.count {it.second==f.until.minusDays(1)})
        }
    }

    @Test fun aGenericPrivateProviderFailureKeepsItsClosedDiagnosticAndResumesItsSavedWindowEvenWithoutFailedTypes()=runBlocking {
        Fixture().use {f->
            org.robolectric.shadows.ShadowLog.clear()
            f.genericDailyAt=3;f.start();f.drain()
            val failed=f.state();assertEquals(HealthManualImportPhase.FAILED,failed.phase)
            assertTrue(failed.failedTypes.isEmpty());assertTrue(failed.dailyUntil.isNotEmpty())
            assertEquals("X:java.lang.IllegalArgumentException",failed.faultCode)
            assertFalse(requireNotNull(f.db.data.setting(HealthConnectDurableImport.SETTING)).contains(f.privateMarker))
            assertFalse(healthManualStatusFr(failed).contains(f.privateMarker))
            assertTrue(org.robolectric.shadows.ShadowLog.getLogsForTag("HealthConnectImport").all {
                !it.msg.contains(f.privateMarker) && it.throwable==null
            })
            val known=f.rows();val cursor=failed.dailyUntil
            f.db.reopen();f.genericDailyAt=null;f.start()
            assertEquals(failed.runId,f.state().runId);assertEquals(cursor,f.state().dailyUntil)
            f.drain()
            assertEquals(HealthManualImportPhase.SUCCEEDED,f.state().phase)
            assertEquals(365,f.rows().size)
            known.forEach {assertEquals(it,f.rows().single {row->row.day==it.day})}
            assertEquals(1,f.daily.count {it.second==f.until.minusDays(1)})
        }
    }

    @Test fun losingHistoryAfterCancellationDoesNotRequeryCompleteDailyCoverageOrInventRawSuccess()=runBlocking {
        Fixture().use {f->
            f.cancelRaw=true;f.start();f.next()
            assertEquals(HealthManualImportPhase.CANCELLED,f.state().phase)
            assertEquals(f.from.toString(),f.state().dailyUntil["StepsRecord"])
            val daily=f.daily.toList();val known=f.rows();val run=f.state().runId
            assertEquals(365,known.size)
            f.db.reopen();f.extended=false;f.start();f.drain()
            assertEquals(HealthManualImportPhase.FAILED,f.state().phase)
            assertEquals(run,f.state().runId);assertEquals(daily,f.daily);assertEquals(known,f.rows())
            val raw=requireNotNull(f.db.data.run(requireNotNull(run)))
            assertTrue(raw.partial);assertTrue(raw.tasks.any {it.result==HealthTaskResult.MISSING_PERMISSION})
            assertNotEquals(HealthImportStatus.CONFIRMED,raw.status)
            assertNull(f.db.data.healthConnectCheckpoint("StepsRecord"))
        }
    }

    @Test fun cancelledUnfinishedRawRunCannotLendItsCursorToAnotherPeriodOrFamily()=runBlocking {
        Fixture().use {f->
            f.cancelDailyAt=2;f.start();f.next()
            val ticket=f.db.data.setting(HealthConnectDurableImport.SETTING)
            val state=f.state();assertTrue(state.dailyUntil.isNotEmpty())
            for(other in listOf(f.choice.copy(from=f.until.minusDays(7).toString()),f.choice.copy(types=listOf("DistanceRecord")))) {
                val error=assertThrows(IllegalStateException::class.java) {runBlocking {f.start(other)}}
                assertEquals("HEALTH_IMPORT_ALREADY_PENDING",error.message)
                assertEquals(ticket,f.db.data.setting(HealthConnectDurableImport.SETTING))
                assertEquals(state.dailyUntil,f.state().dailyUntil)
            }
        }
    }
}
