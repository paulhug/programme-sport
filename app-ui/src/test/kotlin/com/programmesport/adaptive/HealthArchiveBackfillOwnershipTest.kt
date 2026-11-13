package com.programmesport.adaptive

import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real archive transactions, synthetic SDK only. These tests require SDK CI. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthArchiveBackfillOwnershipTest {
    private class Source:HealthConnectArchiveTransport {
        var reads=0
        var onRead:()->Unit={}
        var onPublish:()->Unit={}
        override suspend fun allowed(type:String)=true
        override suspend fun reserve(type:String)="synthetic-reservation"
        override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
            reads++;onRead()
            return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,token=null,complete=true),emptyList())
        }
        override suspend fun changes(type:String,token:String)=HealthConnectSourceChanges(emptyList(),"synthetic-next",false,false)
        override suspend fun requirePublicationAccess(types:Set<String>,from:Instant) {onPublish()}
    }
    private fun choice()=HealthConnectImportChoice(LocalDate.now(ZoneOffset.UTC).minusMonths(14).toString(),
        LocalDate.now(ZoneOffset.UTC).plusDays(1).toString(),"UTC",listOf("DistanceRecord"),automatic=true)
    private fun coordinator(data:HealthDataStore,source:Source,queue:MutableList<Pair<String,String>>,
        admission:()->Boolean={true},history:suspend()->Boolean?={true},enqueue:suspend(String,String)->Unit={a,b->queue+=a to b})=
        HealthArchiveBackfill(data,HealthConnectDataImport(data,source),{true},history,enqueue,publicationAllowed=admission)
    private fun install(data:HealthDataStore) {data.setting("hc_auto_choice",choice().json().toString())}

    @Test fun disablingWhileHistoryPermissionIsSuspendedNeverQueuesOrCreatesLedger()=runBlocking<Unit> {
        HealthFactDatabase().use {f->
            install(f.data);val queue=mutableListOf<Pair<String,String>>();val source=Source()
            val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>();var enabled=true
            val controller=coordinator(f.data,source,queue,{enabled},{entered.complete(Unit);release.await();true})
            val result=async {controller.start("old")}
            entered.await();enabled=false;release.complete(Unit)
            assertFalse(result.await());assertNull(HealthArchiveBackfill.ticket(f.data))
            assertNull(f.data.setting("hc_auto_backfill"));assertTrue(queue.isEmpty());assertEquals(0,source.reads)
        }
    }

    @Test fun replacementDuringIpcCannotPublishPageOrOverwriteNewTicket()=runBlocking<Unit> {
        HealthFactDatabase().use {f->
            install(f.data);val queue=mutableListOf<Pair<String,String>>();val source=Source()
            val controller=coordinator(f.data,source,queue);assertTrue(controller.start("old"))
            val original=HealthArchiveBackfill.ticket(f.data)!!
            val replacement=original.copy(token="new-token",generation="new",runId=null)
            val encoded=Json.encodeToString(HealthArchiveTicket.serializer(),replacement)
            source.onRead={f.data.setting(HealthArchiveBackfill.SETTING,encoded)}
            assertTrue(controller.execute(original.token,original.generation))
            assertEquals(encoded,f.data.setting(HealthArchiveBackfill.SETTING))
            assertTrue(f.data.runs().all {it.pages==0 && it.status!=HealthImportStatus.CONFIRMED})
            assertEquals(1,queue.size)
        }
    }

    @Test fun purgeDuringIpcNeverRecreatesTicketChoiceOrBackfillLedger()=runBlocking<Unit> {
        HealthFactDatabase().use {f->
            install(f.data);val queue=mutableListOf<Pair<String,String>>();val source=Source()
            val controller=coordinator(f.data,source,queue);controller.start("old")
            val item=HealthArchiveBackfill.ticket(f.data)!!
            source.onRead={f.data.clear(true)}
            assertTrue(controller.execute(item.token,item.generation))
            assertNull(f.data.setting(HealthArchiveBackfill.SETTING));assertNull(f.data.setting("hc_auto_choice"))
            assertNull(f.data.setting("hc_auto_backfill"));assertTrue(f.data.runs().isEmpty());assertEquals(1,queue.size)
        }
    }

    @Test fun revokeDuringPublicationAccessCannotConfirmOrAdvanceLedger()=runBlocking<Unit> {
        HealthFactDatabase().use {f->
            install(f.data);val queue=mutableListOf<Pair<String,String>>();val source=Source();var enabled=true
            val controller=coordinator(f.data,source,queue,{enabled});controller.start("old")
            val item=HealthArchiveBackfill.ticket(f.data)!!
            source.onPublish={if(f.data.runs().any {it.status==HealthImportStatus.REVIEW})enabled=false}
            assertTrue(controller.execute(item.token,item.generation))
            val after=HealthArchiveBackfill.ticket(f.data)!!
            assertEquals("PAUSED",after.state);assertNotNull(after.runId)
            assertNotEquals(HealthImportStatus.CONFIRMED,f.data.run(after.runId!!)!!.status)
            assertNull(HealthSync.decodeBackfill(f.data.setting("hc_auto_backfill")).confirmedFrom)
            assertEquals(1,queue.size)
        }
    }

    @Test fun successorEnqueueFailureKeepsNewTicketAndOldWorkerRecoversIt()=runBlocking<Unit> {
        HealthFactDatabase().use {f->
            install(f.data);val queue=mutableListOf<Pair<String,String>>();val source=Source();var fail=false
            val controller=coordinator(f.data,source,queue,enqueue={a,b->
                if(fail)throw java.io.IOException("synthetic failed scheduler")
                queue+=a to b
            })
            controller.start("old");val original=HealthArchiveBackfill.ticket(f.data)!!;fail=true
            assertFalse(controller.execute(original.token,original.generation))
            val successor=HealthArchiveBackfill.ticket(f.data)!!
            assertNotEquals(original.token,successor.token);assertEquals("QUEUED",successor.state)
            assertEquals(HealthImportStatus.CONFIRMED,f.data.run(original.runId ?: f.data.runs().single().id)!!.status)
            val readsBeforeRecovery=source.reads;assertTrue(readsBeforeRecovery>0)
            fail=false
            assertTrue(controller.execute(original.token,original.generation))
            assertEquals(successor,HealthArchiveBackfill.ticket(f.data));assertEquals(successor.token,queue.last().first)
            assertEquals(readsBeforeRecovery,source.reads)
        }
    }

    @Test fun providerExceptionTextNeverEntersDurableTicketOrFailureCode()=runBlocking<Unit> {
        HealthFactDatabase().use {f->
            install(f.data);val queue=mutableListOf<Pair<String,String>>();val source=Source()
            val secret="private-note bearer-secret cursor-secret /private/path"
            val controller=coordinator(f.data,source,queue);controller.start("old")
            val item=HealthArchiveBackfill.ticket(f.data)!!
            source.onRead={throw java.io.IOException(secret)}
            assertFalse(controller.execute(item.token,item.generation))
            assertFalse(f.data.setting(HealthArchiveBackfill.SETTING)!!.contains(secret))
            assertFalse(f.data.setting("hc_auto_backfill")!!.contains(secret))
            assertEquals("PAUSED",HealthArchiveBackfill.ticket(f.data)!!.state)
        }
    }

    private fun pending(data:HealthDataStore,record:RawHealthRecord):HealthImportRun {
        val spec=buildJsonObject {put("legacyArchive","SYNTHETIC")}
        val run=data.begin(spec,listOf(HealthImportTask("facts",spec)))
        val cursor=ArchiveCursor("facts",run.id,null)
        data.append(run.id,"facts",ArchiveBatch(cursor,cursor.copy(page=1,complete=true),listOf(record),requestContext=spec))
        return run
    }

    @Test fun finalTransactionGuardRollsBackCanonicalPublication() {
        HealthFactDatabase().use {f->
            val run=pending(f.data,HealthFactFixture.record());val epoch=f.data.archivePresentationEpoch();var checks=0;var committed=false
            try {
                f.data.confirm(run.id,true,epoch,{if(++checks>1)throw HealthArchiveRetired()},{committed=true})
                fail("retired publication must fail")
            } catch(expected:CancellationException) {assertTrue(checks>1)}
            assertFalse(committed);assertNotEquals(HealthImportStatus.CONFIRMED,f.data.run(run.id)!!.status)
            assertEquals(epoch,f.data.archivePresentationEpoch())
            assertTrue(HealthFactFixture.summaries(f.data).records.isEmpty())
        }
    }

    @Test fun ownProviderUpdateMayAdvanceEpochAndStillCompleteItsOwner() {
        HealthFactDatabase().use {f->
            HealthFactFixture.put(f.data,listOf(HealthFactFixture.record(version=1)))
            install(f.data)
            val owner=HealthArchiveTicketOwnership(f.data,f.data.setting("hc_auto_choice")!!,{true})
            val run=pending(f.data,HealthFactFixture.record(v=20,version=2))
            f.data.confirm(run.id,true,owner.sourceEpoch(),owner::requireAdmission,owner::committedEpoch)
            assertEquals(HealthImportStatus.CONFIRMED,f.data.run(run.id)!!.status)
            assertTrue(owner.current());assertEquals(f.data.archivePresentationEpoch(),owner.sourceEpoch())
        }
    }

    @Test fun restoredIdenticalTicketStillRetiresOldDatabaseOwner() {
        HealthFactDatabase().use {f->
            install(f.data)
            val item=HealthArchiveTicket("same","generation",f.data.setting("hc_auto_choice")!!,"2026-01-01","2026-01-02")
            val encoded=Json.encodeToString(HealthArchiveTicket.serializer(),item)
            f.data.setting(HealthArchiveBackfill.SETTING,encoded)
            val owner=HealthArchiveTicketOwnership(f.data,item.choice,{true})
            val alias=HealthDataStore(f.db)
            alias.clear(true);install(alias);alias.setting(HealthArchiveBackfill.SETTING,encoded)
            assertFalse(owner.current());assertFalse(owner.pause(item,"closed message"))
            assertEquals(encoded,alias.setting(HealthArchiveBackfill.SETTING))
        }
    }

    @Test fun oldOwnerCannotMarkReplacementPausedEvenWithSameSelection() {
        HealthFactDatabase().use {f->
            install(f.data)
            val item=HealthArchiveTicket("old","generation",f.data.setting("hc_auto_choice")!!,"2026-01-01","2026-01-02")
            f.data.setting(HealthArchiveBackfill.SETTING,Json.encodeToString(HealthArchiveTicket.serializer(),item))
            val owner=HealthArchiveTicketOwnership(f.data,item.choice,{true})
            val replacement=item.copy(token="replacement")
            val encoded=Json.encodeToString(HealthArchiveTicket.serializer(),replacement)
            f.data.setting(HealthArchiveBackfill.SETTING,encoded)
            assertFalse(owner.pause(item,"closed message"));assertEquals(encoded,f.data.setting(HealthArchiveBackfill.SETTING))
        }
    }
}
