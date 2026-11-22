package com.programmesport.adaptive

import com.programmesport.HealthAutoStatus
import com.programmesport.HealthCategory
import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Both tickets are produced by the real engines; the global card must retain failures. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthMixedSourceStatusRegressionTest {
    private data class Work(val token:String,val step:Int,val due:Instant)

    @Test fun anEarlierSamsungSuccessCannotLabelTheGlobalCardCurrentAfterTheSelectedHcJobFails()=runBlocking {
        val db=SyntheticHealthDatabase()
        var clock=Instant.parse("2026-10-02T12:00:00Z")
        val samsungQueue=mutableListOf<Work>()
        val hcQueue=mutableListOf<Work>()
        try {
            val samsung=SamsungDurableImport(db.data,SyntheticSamsungTransport(),
                enqueue={token,step,delay->samsungQueue+=Work(token,step,clock.plusMillis(delay))},
                importerFactory={data,transport->SamsungDataImport(data,transport) {task,_->
                    object:ArchiveGateway {
                        override suspend fun canRead(stream:String)=true
                        override suspend fun page(cursor:ArchiveCursor)=ArchiveBatch(cursor,
                            cursor.copy(page=cursor.page+1,complete=true),emptyList(),requestContext=task.spec)
                    } to "SYNTHETIC"
                }},now={clock})
            samsung.startManual(SamsungImportChoice("2026-10-01","2026-10-02","UTC",listOf("RECORD:EXERCISE")))
            var turns=0
            while(samsungQueue.isNotEmpty()) {
                check(++turns<=8)
                val work=samsungQueue.removeAt(0);clock=maxOf(clock,work.due)
                samsung.execute(work.token,work.step)
            }
            assertEquals(SamsungManualImportPhase.SUCCEEDED, SamsungManualImports.latest(db.data)?.phase)
            clock=clock.plusSeconds(1)
            val known=EpisodeFixtures.record(700,"WeightRecord",buildJsonObject {
                putJsonObject("weight") {put("value",70);put("unit","kg")}
            }).copy(key=RecordKey("health_connect","WeightRecord","SYNTHETIC-KNOWN-WEIGHT"),
                time=MeasureTime("2026-10-01T10:00:00Z"))
            val transport=object:HealthConnectArchiveTransport {
                override suspend fun allowed(type:String)=true
                override suspend fun reserve(type:String)="SYNTHETIC_RESERVED_$type"
                override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
                    if(type=="DistanceRecord")throw IOException("SYNTHETIC_TRANSIENT_FAILURE")
                    return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,complete=true),listOf(known))
                }
                override suspend fun changes(type:String,token:String)=HealthConnectSourceChanges(emptyList(),"SYNTHETIC_NEXT_$type",false,false)
            }
            val hc=HealthConnectDurableImport(db.data,transport,{_->HealthManualAccess.AVAILABLE},
                enqueue={token,step,delay->hcQueue+=Work(token,step,clock.plusMillis(delay))},now={clock})
            hc.startManual(HealthConnectImportChoice("2026-10-01","2026-10-02","UTC",listOf("WeightRecord","DistanceRecord")))
            turns=0
            while(hcQueue.isNotEmpty()) {
                check(++turns<=8)
                val work=hcQueue.removeAt(0);clock=maxOf(clock,work.due)
                hc.execute(work.token,work.step)
            }
            val failed=requireNotNull(HealthConnectDurableImport.latestManual(db.data))
            assertEquals(HealthManualImportPhase.FAILED,failed.phase)
            assertEquals(setOf("DistanceRecord"),failed.failedTypes)
            assertEquals(listOf(known.key),db.data.current(Instant.EPOCH,clock).records.map {it.raw.key})
            val facts=SyncFacts(SyncAvailability.AVAILABLE,
                HealthCategory.entries.map {SyncCategory(it.title,true,true)},false,HealthAutoStatus.DISABLED,
                false,false,false,null,null,0,false,false,null,null,clock.toEpochMilli(),ZoneId.of("UTC"))
            val enriched=healthSyncResultFacts(db.data,Snapshot(),facts)
            assertTrue(requireNotNull(enriched.result).sourceFr.contains("Samsung Health"))
            assertTrue(requireNotNull(enriched.result).sourceFr.contains("Health Connect"))
            val result=HealthSync.result(enriched)
            assertEquals(SyncResultState.LATE,result.state)
            assertTrue(result.families.any {it.first.key=="health_connect:DistanceRecord" && !it.first.complete})
            // This is the GLOBAL card, not SamsungHealthEntry's correct per-source success.
            assertFalse("Global visible text must retain the selected job's failure: ${result.cardLines}",
                result.cardLines.any {it.startsWith("À jour")})
            // A restored/legacy run can retain its admitted family and failure without a scheduler ticket.
            // This must not let the other source's successful ticket override the global state.
            val beforeRun=requireNotNull(db.data.pendingImports(HealthImportSource.HEALTH_CONNECT).single().run)
            db.data.setting(HealthConnectDurableImport.SETTING,null)
            val legacy=HealthSync.result(healthSyncResultFacts(db.data,Snapshot(),facts))
            assertEquals(SyncResultState.LATE,legacy.state)
            assertFalse("Legacy incomplete source must not borrow another source's success: ${legacy.cardLines}",
                legacy.cardLines.any {it.startsWith("À jour")})
            assertEquals(beforeRun,db.data.run(beforeRun.id))
            assertEquals(listOf(known.key),db.data.current(Instant.EPOCH,clock).records.map {it.raw.key})
        } finally {db.helper.close()}
    }
}
