package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.nav.CourseCues
import com.programmesport.outing.*
import java.nio.file.Files
import java.time.Instant
import java.util.ArrayDeque
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real session, journal and guidance; queued snapshot delivery and synthetic GPS, no native qualification. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class OutdoorProgrammeEvidenceJourneyTest {
    private class Queue:CoroutineDispatcher() {
        private val work=ArrayDeque<Runnable>()
        override fun dispatch(context:CoroutineContext,block:Runnable) {work.addLast(block)}
        fun drain() {while(work.isNotEmpty())work.removeFirst().run()}
    }
    private class Journal:OutingPersistence {
        private val rows=linkedMapOf<String,MutableList<String>>()
        override fun append(id:String,line:String) {rows.getOrPut(id){mutableListOf()}+=line}
        override fun lines(id:String)=rows[id]?.toList().orEmpty()
        override fun ids()=rows.keys.toList()
        override fun delete(id:String)=rows.remove(id)!=null
    }
    private class Heard:GuidanceOutput {
        val programme=mutableListOf<CourseCues.Cue>()
        var paused=0
        override fun speak(cue:CourseCues.Cue) {}
        override fun speakProgram(cue:CourseCues.Cue) {programme+=cue}
        override fun haptic(pattern:CourseCues.Haptic) {}
        override fun silence() {}
        override fun pauseProgram() {paused++}
    }
    private val run=Step("run","run",Block.MAIN,1,seconds=10,rest=0,paceLow=300,paceHigh=310,
        instruction="Allure prévue",purpose="Course")
    private val plan=Plan("programme","Course liée","run",listOf(run,run.copy(id="next",seconds=20)))
    private val started=1_800_000_000_000L
    private fun snapshot(session:Session)=Snapshot(listOf(Entry("head",session.id,"session",started,started,"UTC",
        Codec.json.encodeToString(session))),true)
    private fun guidance(heard:Heard)=OutdoorGuidanceRuntime(Files.createTempDirectory("programme-evidence").toFile()).also{it.output=heard}

    @Test fun sourceRemovalBeforeObserverDeliveryBlocksTheThresholdCueAndKeepsTheExactRecordingEvidence()=runBlocking {
        var now=Instant.ofEpochMilli(started)
        val session=SessionReducer.start("source",plan,started)
        val snapshots=MutableStateFlow(snapshot(session))
        val queue=Queue();val scope=CoroutineScope(SupervisorJob()+queue)
        val heard=Heard();val g=guidance(heard)
        val runtime=OutdoorRecordingRuntime(OutingStore(Journal())){now}.also{it.guidance=g}
        bindOutdoorProgramRevisions(scope,runtime,snapshots);queue.drain()
        try {
            runtime.start(OutdoorKind.RUN,"Synthetic",null,null,true,true);queue.drain()
            val id=runtime.state.value.metadata!!.id
            g.startProgramPace(OutdoorProgramSessions.plan(session)!!,id,session.id,g.programPace.state.value.revision)
            queue.drain()
            runtime.accept(45.0,6.0,now,5.0,null)
            now=now.plusSeconds(5);runtime.accept(45.00005,6.0,now,5.0,null)
            val cues=heard.programme.size
            val before=g.programPace.state.value
            snapshots.value=Snapshot(emptyList(),true) // observer deliberately not dispatched
            now=now.plusSeconds(5);runtime.accept(45.0001,6.0,now,5.0,null)
            assertEquals(before.index,g.programPace.state.value.index)
            assertEquals(before.elapsedMs,g.programPace.state.value.elapsedMs)
            assertEquals(cues,heard.programme.size)
            assertEquals(session.id,g.programPace.state.value.sourceSessionId)
            assertEquals(id,g.programPace.state.value.recordingId)
            assertFalse(g.programPace.state.value.pendingRevision!!.canApply)
            assertTrue(heard.paused>0)
            assertEquals(3,runtime.store.loadRecording(id)!!.samples.size)
            assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase)
            runtime.finish()
            val outcome=g.programPace.lastReading.value!!
            assertEquals(5_000L,outcome.elapsedMs)
            assertFalse(outcome.finished)
            assertNotNull(outcome.pendingRevision)
            assertEquals(session.id,outcome.sourceSessionId)
            assertEquals(id,outcome.recordingId)
        } finally {scope.cancel();queue.drain()}
    }

    @Test fun manualCallbackCannotSkipARetiredSourceStepBeforeTheObserverRuns()=runBlocking {
        val manual=Step("mobility","hip90",Block.MOBILITY,1,seconds=30,rest=0,
            instruction="Mobilité",purpose="Mobilité")
        val original=SessionReducer.start("source",plan.copy(steps=listOf(run,manual,run.copy(id="last"))),started)
        val snapshots=MutableStateFlow(snapshot(original))
        val queue=Queue();val scope=CoroutineScope(SupervisorJob()+queue)
        val heard=Heard();val g=guidance(heard)
        val runtime=OutdoorRecordingRuntime(OutingStore(Journal()))
        runtime.guidance=g
        bindOutdoorProgramRevisions(scope,runtime,snapshots);queue.drain()
        try {
            g.startProgramPace(OutdoorProgramSessions.plan(original)!!,"outing",original.id,g.programPace.state.value.revision)
            queue.drain()
            g.onFix(45.0,6.0,started,5.0,0.0,SampleUse.ACCEPTED,"outing")
            g.onFix(45.0001,6.0,started+10_000,5.0,10.0,SampleUse.ACCEPTED,"outing")
            val shown=g.programPace.state.value
            assertTrue(shown.current!!.manual)
            val count=heard.programme.size
            snapshots.value=snapshot(original.copy(retired=original.retired+manual.id))
            g.continueProgramPace("outing",shown.revision,shown.current!!.id)
            assertEquals(shown.index,g.programPace.state.value.index)
            assertEquals(count,heard.programme.size)
            assertFalse(g.programPace.state.value.pendingRevision!!.canApply)
            assertEquals(original.actual,snapshots.value.live!!.actual)
        } finally {scope.cancel();queue.drain()}
    }

    @Test fun openingARouteDoesNotResumeAProgrammeAndUnknownJournalAdmissionCannotSupplyTime()=runBlocking {
        val heard=Heard();val g=guidance(heard)
        val runtime=OutdoorRecordingRuntime(OutingStore(Journal())){Instant.ofEpochMilli(started)}.also{it.guidance=g}
        runtime.start(OutdoorKind.RUN,"Synthetic",null,null,true,true)
        val id=runtime.state.value.metadata!!.id
        g.startProgramPace(plan,id)
        g.onFix(45.0,6.0,started,5.0,0.0,SampleUse.ACCEPTED,id)
        g.onFix(45.0,6.0,started+5_000,5.0,0.0,SampleUse.STILL,id)
        g.pauseGuidance()
        val route=RunningRoute("route","Synthetic",GeoPoint(45.0,6.0),
            listOf(GeoPoint(45.0,6.0),GeoPoint(45.01,6.0)),1112.0,null,null,mode=RunMode.EASY,computedAt=started)
        assertTrue(g.open(route,OutdoorKind.RUN))
        assertTrue(g.state.value.pausedByUser)
        val count=heard.programme.size
        g.onFix(45.0,6.0,started+10_000,5.0,0.0,SampleUse.STILL,id)
        assertEquals(5_000L,g.programPace.state.value.elapsedMs)
        assertEquals(count,heard.programme.size)
        g.resumeGuidance()
        g.onFix(45.0,6.0,started+15_000,5.0,0.0,SampleUse.ACCEPTED,id)
        g.onFix(45.0,6.0,started+20_000,500.0,9999.0,null,id)
        assertEquals(5_000L,g.programPace.state.value.elapsedMs)
        assertEquals(0,g.programPace.state.value.index)
        assertTrue(g.programPace.state.value.message!!.contains("non confirmée"))
        g.onFix(45.0,6.0,started+25_000,5.0,0.0,SampleUse.ACCEPTED,id)
        assertEquals(5_000L,g.programPace.state.value.elapsedMs)
        g.onFix(45.0,6.0,started+30_000,5.0,0.0,SampleUse.STILL,id)
        assertEquals(1,g.programPace.state.value.index)
        runtime.finish()
    }
    @Test fun temporarilyUnreadableSourceWithdrawsTargetsWithoutAddingAResultOrThresholdCue() {
        val session=SessionReducer.start("source",plan,started)
        val originalActual=session.actual
        val heard=Heard();val g=guidance(heard)
        var unavailable=false
        g.installProgramSource(Any()) { source ->
            require(source==session.id)
            if(unavailable)throw IllegalStateException("synthetic source read failure")
            OutdoorProgramSessions.plan(session)
        }
        g.startProgramPace(plan,"outing",session.id,g.programPace.state.value.revision)
        g.onFix(45.0,6.0,started,5.0,0.0,SampleUse.ACCEPTED,"outing")
        g.onFix(45.0,6.0,started+5_000,5.0,0.0,SampleUse.STILL,"outing")
        val count=heard.programme.size
        unavailable=true
        g.onFix(45.0,6.0,started+10_000,5.0,0.0,SampleUse.STILL,"outing")
        assertEquals(5_000L,g.programPace.state.value.elapsedMs)
        assertEquals(0,g.programPace.state.value.index)
        assertFalse(g.programPace.state.value.pendingRevision!!.canApply)
        assertEquals(count,heard.programme.size)
        assertEquals(originalActual,session.actual)
        assertEquals(session.id,g.programPace.state.value.sourceSessionId)
    }

}
