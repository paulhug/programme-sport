package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.HealthImportStatus
import java.time.*
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Durable importer + archive transactions/result host. All provider rows/cursors are synthetic. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthHistoricalPartialResumeTest {
    private data class Work(val token:String,val step:Int,val wait:Long)
    private class Fixture(val types:List<String>,val year:Boolean=true):AutoCloseable {
        val db=SyntheticHealthDatabase()
        val zone=ZoneId.of("Europe/Paris")
        var now=Instant.parse("2026-11-01T12:00:00Z")
        val until=LocalDate.of(2026,11,2)
        val from=if(year)until.minusDays(365) else until.minusDays(7)
        val choice=HealthConnectImportChoice(from.toString(),until.toString(),zone.id,types)
        var extended=true
        var access=HealthManualAccess.AVAILABLE
        var failDailyBefore:LocalDate?=null
        var failRaw:HealthFailureReason?=null
        var interruptDaily:Int?=null
        var zeroAndAbsentOnly=false
        val queue=ArrayDeque<Work>()
        val dailyCalls=mutableListOf<Triple<String,LocalDate,LocalDate>>()
        val rawCalls=mutableMapOf<String,Int>()
        val reserves=mutableMapOf<String,Int>()
        val transport=object:HealthConnectArchiveTransport {
            override val supportsDailyTotals=true
            override suspend fun allowed(type:String)=type in types
            override suspend fun reserve(type:String):String {
                reserves[type]=(reserves[type] ?: 0)+1
                return "SYNTHETIC-reserved-$type"
            }
            override suspend fun requireHistoryAccess(from:Instant) {
                check(extended || !from.isBefore(now.minus(Duration.ofDays(30)))) {"HEALTH_HISTORY_PERMISSION_REQUIRED"}
            }
            override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
                requireHistoryAccess(from)
                rawCalls[type]=(rawCalls[type] ?: 0)+1
                failRaw?.let {reason->throw HealthImportFailure(HealthImportFault(HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,
                    HealthImportStage.SDK_READ,reason,HealthTaskResult.SOURCE_ERROR))}
                return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,complete=true),emptyList())
            }
            override suspend fun changes(type:String,token:String)=HealthConnectSourceChanges(emptyList(),"SYNTHETIC-next-$type",false,false)
            override suspend fun dailyTotals(type:String,from:LocalDate,until:LocalDate,zone:ZoneId):List<HealthConnectDailyTotal> {
                requireHistoryAccess(from.atStartOfDay(zone).toInstant())
                require(ChronoUnit.DAYS.between(from,until) in 1..28)
                dailyCalls+=Triple(type,from,until)
                if(interruptDaily==dailyCalls.size)throw CancellationException("SYNTHETIC process interruption")
                if(failDailyBefore?.let {from<it}==true)throw HealthImportFailure(HealthImportFault(
                    HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,HealthImportStage.SDK_READ,
                    HealthFailureReason.SDK_CONNECTION,HealthTaskResult.SOURCE_ERROR))
                return generateSequence(from) {it.plusDays(1)}.takeWhile {it<until}.map {day->
                    val value=when {
                        zeroAndAbsentOnly->if(type=="StepsRecord")0.0 else null
                        type=="DistanceRecord" && day==this@Fixture.until.minusDays(2)->null
                        type=="StepsRecord" && day==this@Fixture.until.minusDays(2)->0.0
                        type=="StepsRecord"->1234.0
                        type=="DistanceRecord"->4321.0
                        else->321.0
                    }
                    HealthConnectDailyTotal(type,day.toString(),zone.id,value,
                        when(type) {"StepsRecord"->"count";"DistanceRecord"->"m";else->"kcal"},now.toString())
                }.toList()
            }
        }
        fun machine()=HealthConnectDurableImport(db.data,transport,{access},
            {token,step,wait->queue.addLast(Work(token,step,wait));Unit},{now})
        suspend fun start()=machine().startManual(choice)
        suspend fun execute(work:Work) {now=now.plusMillis(work.wait);machine().execute(work.token,work.step)}
        suspend fun drain() {var calls=0;while(queue.isNotEmpty()) {check(calls++<30);execute(queue.removeFirst())}}
        fun state()=requireNotNull(HealthConnectDurableImport.latestManual(db.data))
        fun rows()=db.data.healthConnectDailyTotals(from,until,zone)
        fun result():SyncFacts {
            val facts=SyncFacts(SyncAvailability.AVAILABLE,HealthCategory.entries.map {
                SyncCategory(it.title,HealthPermissions.record(it).simpleName in types,true)
            },false,HealthAutoStatus.DISABLED,false,false,false,null,null,0,false,false,null,null,now.toEpochMilli(),zone)
            return healthSyncResultFacts(db.data,Snapshot(),facts)
        }
        override fun close()=db.helper.close()
    }

    @Test fun aYearInterruptedThenLimitedToThirtyDaysKeepsKnownTotalsAndResumesTheSameRunAfterHistoryIsGranted()=runBlocking {
        val selected=listOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord")
        Fixture(selected).use {f->
            f.extended=false;f.interruptDaily=3
            f.start();val first=f.queue.removeFirst()
            assertTrue(runCatching {f.execute(first)}.exceptionOrNull() is CancellationException)
            val id=requireNotNull(f.state().runId)
            val before=f.rows()
            assertEquals(2,before.size)
            f.db.reopen();f.interruptDaily=null
            f.execute(first);f.drain()
            assertEquals(HealthManualImportPhase.FAILED,f.state().phase) // Full-year read is still incomplete.
            assertEquals(id,f.state().runId)
            val floor=HealthSync.historyPermissionFloor(f.now,f.zone)
            val recent=f.rows()
            assertEquals(30*selected.size,recent.size)
            assertTrue(recent.all {LocalDate.parse(it.day)>=floor})
            before.forEach {assertEquals(it,recent.single {row->row.type==it.type && row.day==it.day})}
            assertEquals(0.0,recent.single {it.type=="StepsRecord" && it.day==f.until.minusDays(2).toString()}.value!!,0.0)
            assertNull(recent.single {it.type=="DistanceRecord" && it.day==f.until.minusDays(2).toString()}.value)
            assertTrue(healthManualStatusFr(f.state()).startsWith("Lecture partielle"))
            val facts=f.result();val rendered=HealthSync.result(facts)
            assertFalse(facts.readingNow);assertNotEquals(SyncResultState.CURRENT,rendered.state)
            selected.forEach {type->
                val row=requireNotNull(facts.result).families.single {it.key=="health_connect:$type"}
                assertEquals("$type verified synthetic totals: $row",true,row.hasData)
                assertFalse("$type must remain incomplete: $row",row.complete)
                // The compact category snapshot only carries Steps permission; an imported
                // aggregate for another family cannot invent its current authorization.
                assertEquals("$type existing permission: $row",if(type=="StepsRecord")true else null,row.authorized)
                assertTrue(row.reasonFr.orEmpty().contains("Totaux journaliers vérifiés du $floor"))
                assertTrue(row.reasonFr.orEmpty().contains("historique étendu non autorisé"))
            }
            val recentCalls=f.dailyCalls.toList()
            f.extended=true;f.db.reopen();f.start();f.drain()
            assertEquals(HealthManualImportPhase.SUCCEEDED,f.state().phase)
            assertEquals(id,f.state().runId);assertEquals(1,f.db.data.runs().size)
            val all=f.rows();assertEquals(365*selected.size,all.size)
            assertEquals(all.size,all.map {Triple(it.type,it.day,it.zone)}.distinct().size)
            recent.forEach {assertEquals(it,all.single {row->row.type==it.type && row.day==it.day})}
            val added=f.dailyCalls.drop(recentCalls.size)
            assertTrue(added.all {it.third<=floor})
            assertNull(f.db.data.setting("hc_auto_choice"))
        }
    }

    @Test fun dailyOnlyRetryAfterRawConfirmationKeepsItsRunCheckpointsAndNewestPublishedDay()=runBlocking {
        Fixture(listOf("StepsRecord")).use {f->
            f.failDailyBefore=f.until.minusDays(1)
            f.start();f.drain()
            assertEquals(HealthManualImportPhase.FAILED,f.state().phase)
            val id=requireNotNull(f.state().runId)
            val raw=requireNotNull(f.db.data.run(id));assertEquals(HealthImportStatus.CONFIRMED,raw.status)
            val latest=f.rows().single()
            val rawCalls=f.rawCalls.toMap();val reserves=f.reserves.toMap()
            val checkpoint=f.db.data.healthConnectCheckpoint("StepsRecord")
            val facts=f.result()
            assertFalse(requireNotNull(facts.result).families.single {it.key=="health_connect:StepsRecord"}.complete)
            assertNotEquals(SyncResultState.CURRENT,HealthSync.result(facts).state)
            assertTrue(requireNotNull(facts.result).families.single {it.key=="health_connect:StepsRecord"}.reasonFr.orEmpty().contains("totaux journaliers"))
            f.db.reopen();f.failDailyBefore=null;f.start();f.drain()
            assertEquals(HealthManualImportPhase.SUCCEEDED,f.state().phase)
            assertEquals(id,f.state().runId);assertEquals(1,f.db.data.runs().size)
            assertEquals(rawCalls,f.rawCalls);assertEquals(reserves,f.reserves)
            assertEquals(checkpoint,f.db.data.healthConnectCheckpoint("StepsRecord"))
            assertEquals(raw,f.db.data.run(id))
            assertEquals(365,f.rows().size)
            assertEquals(latest,f.rows().single {it.day==latest.day})
            assertEquals(1,f.dailyCalls.count {it.second==f.until.minusDays(1)})
        }
    }

    @Test fun validTotalsDoNotHideAnUncoveredRawErrorOrTheKnownInvalidIntervalDiagnostic()=runBlocking {
        for(reason in listOf(HealthFailureReason.SDK_CONNECTION,HealthFailureReason.SDK_RECORD_INVALID_INTERVAL))Fixture(listOf("StepsRecord"),year=false).use {f->
            f.failRaw=reason;f.start();f.drain()
            assertEquals(7,f.rows().size)
            if(reason==HealthFailureReason.SDK_CONNECTION)assertEquals(HealthManualImportPhase.FAILED,f.state().phase)
            else {
                assertEquals(HealthManualImportPhase.SUCCEEDED,f.state().phase) // Aggregates completed, raw source did not.
                assertTrue(f.state().rawIncomplete)
            }
            val facts=f.result();val row=requireNotNull(facts.result).families.single {it.key=="health_connect:StepsRecord"}
            assertTrue(row.hasData==true);assertFalse(row.complete)
            assertTrue(row.reasonFr.orEmpty().contains("Totaux journaliers vérifiés"))
            if(reason==HealthFailureReason.SDK_RECORD_INVALID_INTERVAL)assertTrue(row.reasonFr.orEmpty().contains("intervalle fournisseur invalide"))
            assertNotEquals(SyncResultState.CURRENT,HealthSync.result(facts).state)
            assertTrue(healthManualStatusFr(f.state()).startsWith("Lecture partielle"))
        }
    }

    @Test fun cacheOnlyResultDistinguishesAReceivedZeroFromAnAbsentTotalWithoutReadingTheProvider()=runBlocking {
        Fixture(listOf("StepsRecord","DistanceRecord"),year=false).use {f->
            f.zeroAndAbsentOnly=true;f.start();f.drain()
            val daily=f.dailyCalls.toList();val raw=f.rawCalls.toMap();val reserves=f.reserves.toMap()
            f.db.reopen()
            val result=requireNotNull(f.result().result)
            val zero=result.families.single {it.key=="health_connect:StepsRecord"}
            val absent=result.families.single {it.key=="health_connect:DistanceRecord"}
            assertTrue(zero.hasData==true);assertNotNull(zero.latestAt);assertTrue(zero.complete)
            assertTrue(absent.hasData==false);assertNull(absent.latestAt);assertTrue(absent.complete)
            assertEquals(daily,f.dailyCalls);assertEquals(raw,f.rawCalls);assertEquals(reserves,f.reserves)
            assertEquals(14,f.rows().size)
        }
    }

    @Test fun cancelledOrForegroundWaitingInitialRunIsNotAnActiveReadEvenIfItsRawStatusRemainsReading()=runBlocking {
        for(cancel in listOf(true,false))Fixture(listOf("StepsRecord"),year=false).use {f->
            f.start()
            val initial=HealthConnectDataImport(f.db.data,f.transport).begin(f.choice,deferReservation=true,
                expectedManualTicket=requireNotNull(f.db.data.setting(HealthConnectDurableImport.SETTING)))
            assertEquals(HealthImportStatus.READING,initial.status)
            if(cancel)f.machine().cancelManual() else {
                f.access=HealthManualAccess.FOREGROUND_ONLY
                f.execute(f.queue.removeFirst())
            }
            assertEquals(if(cancel)HealthManualImportPhase.CANCELLED else HealthManualImportPhase.WAITING_FOREGROUND,f.state().phase)
            assertEquals(HealthImportStatus.READING,f.db.data.run(initial.id)!!.status)
            assertFalse(f.result().readingNow)
            assertTrue(f.rawCalls.isEmpty());assertTrue(f.dailyCalls.isEmpty())
        }
    }
}
