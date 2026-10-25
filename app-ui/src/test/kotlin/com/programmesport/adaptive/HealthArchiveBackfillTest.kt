package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import com.programmesport.experience.health.*
import java.time.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real SQLite/checkpoints with a synthetic provider. No Health Connect IPC or Galaxy claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthArchiveBackfillTest {
    private class Source: HealthConnectArchiveTransport {
        var permitted=true
        var failSecondPage=false
        var revokeAfterRead=false
        val reads=mutableListOf<Triple<Instant,Instant,Long>>()
        override suspend fun allowed(type:String)=permitted
        override suspend fun reserve(type:String)="test-reserved"
        override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
            reads+=Triple(from,until,cursor.page)
            if(failSecondPage && cursor.page==1L)throw java.io.IOException("synthetic interruption")
            if(revokeAfterRead)permitted=false
            return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,token=if(failSecondPage && cursor.page==0L) "page-1" else null,complete=!failSecondPage || cursor.page>0),emptyList())
        }
        override suspend fun changes(type:String,token:String)=HealthConnectSourceChanges(emptyList(),"test-next",false,false)
    }
    private fun choice()=HealthConnectImportChoice(LocalDate.now(ZoneOffset.UTC).minusMonths(14).toString(),
        LocalDate.now(ZoneOffset.UTC).plusDays(1).toString(),"UTC",listOf("DistanceRecord"),automatic=true)
    private fun coordinator(data:HealthDataStore,source:Source,queue:MutableList<Pair<String,String>>,allowed:suspend()->Boolean={true})=
        HealthArchiveBackfill(data,HealthConnectDataImport(data,source),allowed,{true},{token,gen->if(queue.none {it.first==token})queue+=token to gen})

    @Test fun fourteenMonthsFinishAsUniqueConfirmedSlicesWithoutAnyScreen()=runBlocking {
        HealthFactDatabase().use { fixture ->
            val d=fixture.data;d.setting("hc_auto_choice",choice().json().toString())
            val source=Source();val queue=mutableListOf<Pair<String,String>>()
            assertTrue(coordinator(d,source,queue).start("generation"))
            var count=0
            while(count<queue.size) {
                check(count<30)
                val (token,gen)=queue[count++]
                // New coordinator/store wrapper models each independent WorkManager execution.
                assertTrue(coordinator(HealthDataStore(fixture.db),source,queue).execute(token,gen))
                assertTrue(coordinator(d,source,queue).execute(token,gen)) // replay cannot read the slice twice
            }
            assertTrue(count>10);assertEquals(queue.size,queue.map {it.first}.distinct().size)
            assertEquals(source.reads.size,source.reads.distinct().size)
            assertTrue(d.pendingImports(HealthImportSource.HEALTH_CONNECT).isEmpty())
            assertTrue(d.runs().all {it.status==HealthImportStatus.CONFIRMED && it.tasks.all {t->t.cursor?.complete==true}})
            assertEquals("DONE",HealthArchiveBackfill.ticket(d)!!.state)
            val ledger=HealthSync.decodeBackfill(d.setting("hc_auto_backfill"))
            assertEquals(LocalDate.parse(choice().from),ledger.confirmedFrom)
        }
    }
    @Test fun interruptedPageResumesItsPersistedCursorInsteadOfRepeatingThePeriod()=runBlocking {
        HealthFactDatabase().use { fixture ->
            val d=fixture.data;d.setting("hc_auto_choice",choice().json().toString())
            val source=Source().apply {failSecondPage=true};val queue=mutableListOf<Pair<String,String>>()
            coordinator(d,source,queue).start("generation")
            val (token,gen)=queue.single()
            assertFalse(coordinator(d,source,queue).execute(token,gen))
            val runId=HealthArchiveBackfill.ticket(d)!!.runId!!
            assertEquals(1,d.run(runId)!!.pages);assertEquals(HealthImportStatus.PAUSED,d.run(runId)!!.status)
            source.failSecondPage=false
            assertTrue(coordinator(HealthDataStore(fixture.db),source,queue).execute(token,gen))
            assertEquals(1,source.reads.count {it.third==0L});assertEquals(HealthImportStatus.CONFIRMED,d.run(runId)!!.status)
            assertEquals(2,queue.size)
        }
    }
    @Test fun repeatedFailureStaysPausedUntilExplicitResume()=runBlocking {
        HealthFactDatabase().use { fixture ->
            val d=fixture.data;d.setting("hc_auto_choice",choice().json().toString())
            d.setting("hc_auto_last",HealthSync.confirmedAnchor()) // isolate an older history slice
            val source=Source().apply {failSecondPage=true};val queue=mutableListOf<Pair<String,String>>()
            coordinator(d,source,queue).start("generation")
            val (token,gen)=queue.single()
            repeat(2) { assertFalse(coordinator(d,source,queue).execute(token,gen)) }
            assertTrue(coordinator(d,source,queue).execute(token,gen))
            assertEquals("PAUSED",HealthArchiveBackfill.ticket(d)!!.state)
            assertEquals(1,queue.size)
            val id=HealthArchiveBackfill.ticket(d)!!.runId!!
            source.failSecondPage=false
            assertTrue(coordinator(d,source,queue).start(gen))
            assertTrue(coordinator(d,source,queue).execute(token,gen))
            assertEquals(HealthImportStatus.CONFIRMED,d.run(id)!!.status)
            assertEquals(1,source.reads.count {it.third==0L})
        }
    }
    @Test fun missingBackgroundConsentNeverSchedulesAndRevocationNeverConfirms()=runBlocking {
        HealthFactDatabase().use { fixture ->
            val d=fixture.data;d.setting("hc_auto_choice",choice().json().toString())
            val source=Source();val queue=mutableListOf<Pair<String,String>>()
            assertFalse(coordinator(d,source,queue,{false}).start("generation"));assertTrue(queue.isEmpty());assertTrue(source.reads.isEmpty())
            coordinator(d,source,queue).start("generation");source.revokeAfterRead=true
            val (token,gen)=queue.single()
            assertFalse(coordinator(d,source,queue).execute(token,gen))
            val run=d.run(HealthArchiveBackfill.ticket(d)!!.runId!!)!!
            assertEquals(0,run.pages);assertNotEquals(HealthImportStatus.CONFIRMED,run.status);assertEquals(1,queue.size)
        }
    }
    @Test fun aManualPendingImportCannotBeSilentlyConfirmedByTheWorker()=runBlocking {
        HealthFactDatabase().use { fixture ->
            val d=fixture.data;val source=Source();d.setting("hc_auto_choice",choice().json().toString())
            val manual=HealthConnectDataImport(d,source).begin(choice().copy(automatic=false))
            val queue=mutableListOf<Pair<String,String>>();coordinator(d,source,queue).start("generation")
            val (token,gen)=queue.single();assertTrue(coordinator(d,source,queue).execute(token,gen))
            assertTrue(source.reads.isEmpty());assertNotEquals(HealthImportStatus.CONFIRMED,d.run(manual.id)!!.status)
            assertEquals("PAUSED",HealthArchiveBackfill.ticket(d)!!.state)
        }
    }
}
