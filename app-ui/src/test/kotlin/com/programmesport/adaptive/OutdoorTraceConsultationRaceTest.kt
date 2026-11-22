package com.programmesport.adaptive

import com.programmesport.outing.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.coroutines.CoroutineContext

/** Real runtime/store/IO; only the return dispatcher is gated to reproduce a late navigation callback. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class OutdoorTraceConsultationRaceTest {
    private class Queue:CoroutineDispatcher() {
        private val work=LinkedBlockingQueue<Runnable>()
        override fun dispatch(context:CoroutineContext,block:Runnable) {work.add(block)}
        // 30 s: the IO hop can stall behind parallel Robolectric forks on a loaded CI runner.
        fun next():Runnable=requireNotNull(work.poll(30,TimeUnit.SECONDS)) {"Synthetic caller continuation was not dispatched"}
        /** The caller continuation after the IO hop, or null when the IO finished before the caller suspended: kotlinx
         *  then returns the value in place (no dispatch), so the late-callback scenario did not happen this time. */
        fun held(job:Job):Runnable? {
            val deadline=System.nanoTime()+30_000_000_000
            while(System.nanoTime()<deadline) {
                work.poll(50,TimeUnit.MILLISECONDS)?.let {return it}
                if(job.isCompleted && work.isEmpty())return null
            }
            error("Synthetic caller continuation was not dispatched")
        }
    }
    /** Replays a late-callback scenario with fresh state until the platform really delivers a late callback. */
    private suspend fun untilHeld(scenario: suspend () -> Boolean) {
        repeat(8) {if(scenario())return}
        fail("The IO hop never left a caller continuation to hold in 8 fresh attempts")
    }
    private class Journal:OutingPersistence {
        private val entries=linkedMapOf<String,MutableList<String>>()
        var appended=0
        override fun append(id:String,line:String) {entries.getOrPut(id){mutableListOf()}+=line;appended++}
        override fun lines(id:String)=entries[id]?.toList().orEmpty()
        override fun ids()=entries.keys.toList()
        override fun delete(id:String)=entries.remove(id)!=null
    }
    private class Fixture {
        var now=Instant.parse("2026-11-13T10:00:00Z")
        val journal=Journal()
        val runtime=OutdoorRecordingRuntime(OutingStore(journal)){now}
        suspend fun start(title:String):OutingMetadata {
            now=now.plusSeconds(10)
            runtime.start(OutdoorKind.RUN,title,null,null,true,true)
            return runtime.state.value.metadata!!
        }
        suspend fun finished(title:String):OutingMetadata {
            val metadata=start(title)
            // A real walk (about 10 m every 5 s for 40 s): the recorder only counts movement it can prove.
            for(i in 0..8) {runtime.accept(45.0+i*0.00009,6.0,now,5.0,null);now=now.plusSeconds(5)}
            runtime.finish()
            // The consultation only opens an outing present in the published history: wait for that exact entry
            // so a slow runner cannot make `open` return early without ever dispatching its continuation.
            // The screen always opens an entry of the published history: use that exact entry (as read back from the
            // store), never the in-memory metadata of the live recording, which may differ once persisted.
            return withTimeout(30_000) {runtime.history.first {history->history.any {it.id==metadata.id}}}.first {it.id==metadata.id}
        }
    }

    @Test fun aNewRecordingStartedAfterHistoryIoBeforeItsMainCallbackCannotBeReplacedByThatHistorySelection()=runBlocking {untilHeld {
        val f=Fixture();val historical=f.finished("A");f.finished("B")
        val queue=Queue();val scope=CoroutineScope(SupervisorJob()+queue)
        val consultation=OutdoorTraceConsultation();val opened=mutableListOf<String>()
        try {
            val job=scope.launch {consultation.open(f.runtime,historical,{true},{opened+=it})}
            queue.next().run() // run caller until inspect IO suspends
            val completedHistoryIo=queue.held(job) ?: return@untilHeld false // IO published A; hold its caller continuation
            assertEquals(historical.id,f.runtime.state.value.metadata!!.id)
            val current=f.start("New recording")
            val before=f.runtime.state.value
            completedHistoryIo.run()
            assertTrue(opened.isEmpty())
            assertSame(before,f.runtime.state.value)
            assertEquals(current.id,f.runtime.state.value.metadata!!.id)
            assertEquals(OutdoorRecordingPhase.RECORDING,f.runtime.state.value.phase)
            assertNotEquals(historical.id,current.id)
            true
        } finally {scope.cancel()}
    }}

    @Test fun reverseHistoryCallbacksPublishOnlyTheLatestExactInspection()=runBlocking {untilHeld {
        val f=Fixture();val a=f.finished("A");val b=f.finished("B");f.finished("C")
        val queue=Queue();val scope=CoroutineScope(SupervisorJob()+queue)
        val consultation=OutdoorTraceConsultation();val opened=mutableListOf<String>()
        try {
            val aJob=scope.launch {consultation.open(f.runtime,a,{true},{opened+=it})}
            queue.next().run();val aCompleted=queue.held(aJob) ?: return@untilHeld false
            val bJob=scope.launch {consultation.open(f.runtime,b,{true},{opened+=it})}
            queue.next().run();val bCompleted=queue.held(bJob) ?: return@untilHeld false
            bCompleted.run();aCompleted.run()
            assertEquals(listOf(b.id),opened)
            assertEquals(b.id,f.runtime.state.value.metadata!!.id)
            assertEquals(OutdoorRecordingPhase.FINISHED,f.runtime.state.value.phase)
            true
        } finally {scope.cancel()}
    }}

    @Test fun aRemovedScreenCannotReopenTheCompletedHistoricalRead()=runBlocking {untilHeld {
        val f=Fixture();val a=f.finished("A");f.finished("B")
        val queue=Queue();val scope=CoroutineScope(SupervisorJob()+queue)
        val consultation=OutdoorTraceConsultation();val opened=mutableListOf<String>();var visible=true
        try {
            val job=scope.launch {consultation.open(f.runtime,a,{visible},{opened+=it})}
            queue.next().run();val completed=queue.held(job) ?: return@untilHeld false
            visible=false;consultation.retire();completed.run()
            assertTrue(opened.isEmpty())
            assertEquals(a.id,f.runtime.state.value.metadata!!.id) // read completed; no implicit command or resume
            assertEquals(OutdoorRecordingPhase.FINISHED,f.runtime.state.value.phase)
            true
        } finally {scope.cancel()}
    }}

    @Test fun theSameRecordingIdInPausedOrResumedPhaseRefusesAStaleHistoryInspectionWithoutAppendingOrRetiringItsSession()=runBlocking {
        val f=Fixture();val a=f.start("A")
        f.runtime.accept(45.0,6.0,f.now,5.0,null)
        f.runtime.pause()
        val paused=f.runtime.state.value
        val ticket=f.runtime.commandTicket()!!
        val writes=f.journal.appended
        assertNull(f.runtime.inspectIfCurrent(a.id,paused,ticket))
        assertSame(paused,f.runtime.state.value)
        assertEquals(writes,f.journal.appended)
        f.runtime.resume(true,true)
        val resumed=f.runtime.state.value
        assertNull(f.runtime.inspectIfCurrent(a.id,paused,ticket))
        assertSame(resumed,f.runtime.state.value)
        assertEquals(OutdoorRecordingPhase.RECORDING,resumed.phase)
        assertEquals(a.id,resumed.metadata!!.id)
    }

    @Test fun aHistoryGestureRenderedBeforeAnotherRecapCannotReplaceThatNewerRecapEvenIfBothAreFinished()=runBlocking {
        val f=Fixture();val a=f.finished("A")
        val rendered=f.runtime.state.value;val ticket=f.runtime.commandTicket()!!
        val b=f.finished("B");val current=f.runtime.state.value
        val opened=mutableListOf<String>();val writes=f.journal.appended
        val accepted=OutdoorTraceConsultation().open(f.runtime,a,{true},{opened+=it},expected=rendered,ticket=ticket)
        assertFalse(accepted);assertTrue(opened.isEmpty())
        assertSame(current,f.runtime.state.value)
        assertEquals(b.id,current.metadata!!.id)
        assertEquals(writes,f.journal.appended)
    }
}
