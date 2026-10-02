package com.programmesport.healtharchive

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

/** SYNTHETIC in-memory provider/store for fault injection only. */
class ArchiveIngestionTest {
    private val start=ArchiveCursor("health_connect.WeightRecord","test-generation",null)
    private fun record(id:String="test-id")=RawHealthRecord(RecordKey("health_connect","WeightRecord",id),
        MeasureTime("2000-01-01T00:00:00Z"),Provenance("test.source",sdkVersion="TEST"),
        "2026-10-02T00:00:00Z",buildJsonObject { put("unknownFutureMetric",42) })
    private class Store : PendingArchive {
        var head:ArchiveCursor?=null;val batches=mutableListOf<ArchiveBatch>();var fail=false
        override fun cursor(stream:String)=head
        override fun append(batch:ArchiveBatch) { if(fail) error("TEST_DISK_FULL");check(head==null||head==batch.before);batches+=batch;head=batch.after }
    }
    private class Gateway : ArchiveGateway {
        var granted=true;var reads=0;var revokeDuringRead=false;var failAt=Int.MAX_VALUE
        override suspend fun canRead(stream:String)=granted
        override suspend fun page(cursor:ArchiveCursor):ArchiveBatch {
            reads++;if(reads==failAt)error("TEST_INTERRUPTION")
            if(revokeDuringRead)granted=false
            return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,token="test-${cursor.page+1}",complete=cursor.page==2L),emptyList())
        }
    }
    @Test fun interruptionResumesAtLastCommittedPage()=runBlocking {
        val g=Gateway();g.failAt=2;val s=Store();val importer=ArchiveIngestion(g,s)
        assertThrows(IllegalStateException::class.java){runBlocking{importer.collect(start)}}
        assertEquals(1L,s.head!!.page);g.failAt=99
        assertTrue(importer.collect(start).complete);assertEquals(listOf(1L,2L,3L),s.batches.map{it.after.page})
    }
    @Test fun revocationDoesNotPersistResponse()=runBlocking {
        val g=Gateway();g.revokeDuringRead=true;val s=Store()
        assertThrows(IllegalStateException::class.java){runBlocking{ArchiveIngestion(g,s).collect(start)}}
        assertNull(s.head);assertTrue(s.batches.isEmpty())
    }
    @Test fun noPermissionDoesNotRead()=runBlocking {
        val g=Gateway();g.granted=false
        assertThrows(IllegalStateException::class.java){runBlocking{ArchiveIngestion(g,Store()).collect(start)}}
        assertEquals(0,g.reads)
    }
    @Test fun diskFailureDoesNotAdvanceCursor()=runBlocking {
        val s=Store();s.fail=true
        assertThrows(IllegalStateException::class.java){runBlocking{ArchiveIngestion(Gateway(),s).collect(start)}}
        assertNull(s.head)
    }
    @Test fun boundedSliceYieldsAndResumes()=runBlocking {
        val s=Store();val g=Gateway();val i=ArchiveIngestion(g,s)
        assertEquals(1L,i.collect(start,1).page);assertTrue(i.collect(start).complete)
    }
    @Test fun repeatedCursorRejected(): Unit=runBlocking {
        val g=object:ArchiveGateway {
            override suspend fun canRead(stream:String)=true
            override suspend fun page(cursor:ArchiveCursor)=ArchiveBatch(cursor,cursor.copy(page=cursor.page+1),emptyList())
        }
        assertThrows(IllegalArgumentException::class.java){runBlocking{ArchiveIngestion(g,Store()).collect(start)}}
    }
    @Test fun unknownMetricsAreKeptInRawRecord() { ArchiveLimits.record(record());assertTrue(record().fields.containsKey("unknownFutureMetric")) }
    @Test fun oldHistoryIsPartitionedWithoutTruncation() {
        val a=Instant.parse("2000-01-01T00:00:00Z");val b=Instant.parse("2026-10-02T00:00:00Z")
        val windows=HistoryWindows.split(a,b,null).toList();assertEquals(a,windows.first().first);assertEquals(b,windows.last().second)
        assertTrue(windows.zipWithNext().all{it.first.second==it.second.first})
    }
    @Test(expected=IllegalArgumentException::class) fun missingHistoryPermissionIsNotAnEmptyResult() {
        HistoryWindows.split(Instant.EPOCH,Instant.EPOCH.plusSeconds(100),Instant.EPOCH.plusSeconds(50))
    }
    @Test fun similarSessionsNeverAutomaticallyMerge() {
        val a=record().copy(key=record().key.copy(type="ExerciseSessionRecord"),time=MeasureTime("2026-01-01T00:00:00Z","2026-01-01T01:00:00Z"))
        val b=a.copy(key=a.key.copy(provider="samsung_direct",type="ExerciseType"))
        assertEquals(IdentityDecision.REVIEW_CANDIDATE,ArchiveIdentity.compare(a,b))
        assertEquals(IdentityDecision.SAME_SOURCE_RECORD,ArchiveIdentity.compare(a,a))
    }
    @Test fun namespacePreventsProviderCollisions() { assertNotEquals(record().key,record().key.copy(provider="samsung_direct")) }
    @Test fun staleRevisionCannotReplaceRawHead() {
        val old=record().copy(provenance=record().provenance.copy(modifiedAt="2026-02-01T00:00:00Z"))
        val next=old.copy(provenance=old.provenance.copy(modifiedAt="2026-01-01T00:00:00Z"))
        assertEquals(RevisionDecision.STALE,ArchiveRevisions.decide(old,next,false,false,ImportMode.ORDERED_CHANGES))
    }
    @Test fun timestampCollisionIsAConflictNotLastWriterWins() {
        assertEquals(RevisionDecision.CONFLICT,ArchiveRevisions.decide(record(),record(),false,false,ImportMode.ORDERED_CHANGES))
    }
    @Test fun backfillCannotResurrectTombstone() {
        assertEquals(RevisionDecision.BLOCKED_BY_TOMBSTONE,ArchiveRevisions.decide(null,record(),false,true,ImportMode.SNAPSHOT))
    }
    @Test fun unmodifiedReplayIsIdempotent() {
        assertEquals(RevisionDecision.UNCHANGED,ArchiveRevisions.decide(record(),record(),true,false,ImportMode.ORDERED_CHANGES))
    }
    @Test fun sourceChangeMustBeStrictlyNewerThanSourceTombstone() {
        val deleted="2026-01-02T00:00:00Z"
        val older=record().copy(sourceChangedAt="2026-01-01T00:00:00Z")
        assertEquals(RevisionDecision.BLOCKED_BY_TOMBSTONE,ArchiveRevisions.decide(null,older,false,true,ImportMode.ORDERED_CHANGES,deleted))
        assertEquals(RevisionDecision.BLOCKED_BY_TOMBSTONE,ArchiveRevisions.decide(null,older.copy(sourceChangedAt=deleted),false,true,ImportMode.ORDERED_CHANGES,deleted))
        assertEquals(RevisionDecision.NEWER,ArchiveRevisions.decide(null,older.copy(sourceChangedAt="2026-01-03T00:00:00Z"),false,true,ImportMode.ORDERED_CHANGES,deleted))
    }
    @Test fun transportOrderWithoutSourceTimeCannotResurrectDeletedRecord() {
        assertEquals(RevisionDecision.CONFLICT,ArchiveRevisions.decide(null,record(),false,true,ImportMode.ORDERED_CHANGES))
    }
    @Test(expected=IllegalArgumentException::class) fun mixedUpsertAndDeletionOfSameKeyMustBeSplit() {
        ArchiveLimits.batch(ArchiveBatch(start,start.copy(page=1,complete=true),listOf(record()),listOf(RawDeletion(record().key,"2026-10-02T00:00:00Z"))))
    }
}
