package com.programmesport.adaptive

import com.programmesport.adaptive.bench.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import com.programmesport.Codec
import org.junit.Assert.*
import org.junit.Test

class FixturePhasesTest {
    @Test fun interruptedOperationKeepsItsLastPhaseAndCannotBeDeclaredComplete() {
        var now=0L
        val snapshots=mutableListOf<PhaseSnapshot>()
        val journal=FixturePhases({now},snapshots::add)
        val token=journal.enter(FixturePhase.INGEST_PAGE)
        now=17_000_000
        assertFalse(snapshots.last().complete)
        assertEquals("running",snapshots.last().phases.single().status)
        assertThrows(IllegalStateException::class.java) {journal.finish()}
        journal.leave(token,false)
        assertEquals(17L,snapshots.last().phases.single().durationMs)
        assertThrows(IllegalStateException::class.java) {journal.finish()}
    }
    @Test fun originalFailureAndCancellationRemainFailuresWithoutTheirMessageInMetadata()=runBlocking {
        for(failure in listOf(IllegalArgumentException("PRIVATE_PAYLOAD"),kotlinx.coroutines.CancellationException("PRIVATE_PAYLOAD"))) {
            val snapshots=mutableListOf<PhaseSnapshot>()
            val journal=FixturePhases({0L},snapshots::add)
            val caught=runCatching {journal.span(FixturePhase.READ_AND_AGGREGATE) {throw failure}}.exceptionOrNull()
            assertSame(failure,caught)
            assertEquals("failed",snapshots.last().phases.single().status)
            assertFalse(Codec.json.encodeToString(snapshots.last()).contains("PRIVATE_PAYLOAD"))
        }
    }
    @Test fun completedPageCostsHaveIndependentOrdinalsAndImmutableSnapshots()=runBlocking {
        var now=0L
        val snapshots=mutableListOf<PhaseSnapshot>()
        val journal=FixturePhases({now},snapshots::add)
        repeat(2) {journal.span(FixturePhase.INGEST_PAGE) {now+=10_000_000}}
        journal.finish()
        assertEquals(listOf(0,1),snapshots.last().phases.map {it.ordinal})
        assertEquals(listOf(10L,10L),snapshots.last().phases.map {it.durationMs})
        assertTrue(snapshots.last().complete)
        assertEquals("running",snapshots.first().phases.single().status)
    }
    @Test fun metadataWriteFailureCannotReplaceTheOriginalNativeFailure()=runBlocking {
        var writes=0
        val journal=FixturePhases({0L}) {if(++writes>1)error("METADATA_WRITE_FAILED")}
        val original=IllegalStateException("ORIGINAL_NATIVE_FAILURE")
        val caught=runCatching {journal.span(FixturePhase.INGEST_PAGE) {throw original}}.exceptionOrNull()
        assertSame(original,caught)
        assertEquals(1,original.suppressed.size)
    }
}
