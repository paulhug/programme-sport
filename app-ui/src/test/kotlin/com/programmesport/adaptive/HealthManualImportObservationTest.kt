package com.programmesport.adaptive

import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import org.junit.Assert.*
import org.junit.Test

/** Durable-state fixtures only; no Health Connect or network access. */
class HealthManualImportObservationTest {
    private val running=HealthManualImportState(HealthManualImportPhase.RUNNING,emptySet(),null,runId="synthetic-A")
    private val finished=running.copy(phase=HealthManualImportPhase.SUCCEEDED,finishedAt="2026-11-13T00:00:00Z")

    @Test fun schedulingFailureStillObservesThePersistedRunningTicketAndItsCompletion()=runBlocking {
        val events=Channel<Long>()
        val published=Channel<HealthManualImportState?> (Channel.UNLIMITED)
        var state=running
        var failures=0
        val refreshed=CompletableDeferred<Unit>()
        val observer=launch {
            observeHealthManualImport(events.receiveAsFlow(),{throw IOException("Synthetic scheduling outage")},
                {state},{published.trySend(it)}, {refreshed.complete(Unit)}, {failures++})
        }
        events.send(1);assertEquals(running,withTimeout(2000) {published.receive()})
        state=finished;events.send(2)
        withTimeout(2000) {refreshed.await()}
        assertEquals(finished,published.receive());assertEquals(1,failures)
        observer.cancelAndJoin()
    }

    @Test fun failedTerminalRefreshRetriesSameRunOnNextRevisionRatherThanLeavingObserverDead()=runBlocking {
        val events=Channel<Long>()
        val attempts=Channel<Int>(Channel.UNLIMITED)
        var count=0;var failures=0
        val observer=launch {
            observeHealthManualImport(events.receiveAsFlow(),{}, {finished},{}, {
                attempts.trySend(++count)
                if(count==1)throw IllegalStateException("HEALTH_VIEW_RETIRED")
            }, {failures++})
        }
        events.send(1);assertEquals(1,withTimeout(2000) {attempts.receive()})
        events.send(2);assertEquals(2,withTimeout(2000) {attempts.receive()})
        assertEquals(1,failures)
        observer.cancelAndJoin()
    }

    @Test fun twoCompletedRunsWithNoObservedIntermediateRunningStateBothRefresh()=runBlocking {
        val events=Channel<Long>()
        val refreshed=Channel<String>(Channel.UNLIMITED)
        var state=finished
        val observer=launch {
            observeHealthManualImport(events.receiveAsFlow(),{}, {state},{}, {refreshed.trySend(requireNotNull(it.runId))}, {throw it})
        }
        events.send(1);assertEquals("synthetic-A",withTimeout(2000) {refreshed.receive()})
        state=finished.copy(runId="synthetic-B")
        events.send(2);assertEquals("synthetic-B",withTimeout(2000) {refreshed.receive()})
        observer.cancelAndJoin()
    }

    @Test fun anObsoleteReadCannotPublishAfterTheScreenStopsEvenIfItsPortIgnoresCancellation()=runBlocking {
        val events=Channel<Long>()
        val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        val published=mutableListOf<HealthManualImportState?>()
        var failures=0
        val observer=launch {
            observeHealthManualImport(events.receiveAsFlow(),{}, {
                withContext(NonCancellable) {entered.complete(Unit);release.await()}
                finished
            }, {published+=it},{}, {failures++})
        }
        events.send(1);withTimeout(2000) {entered.await()}
        observer.cancel();release.complete(Unit);observer.join()
        assertTrue(published.isEmpty());assertEquals(0,failures)
    }
}
