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

class OutdoorProgramRevisionTest {
    private class Queue:CoroutineDispatcher() {
        val tasks=ArrayDeque<Runnable>()
        override fun dispatch(context:CoroutineContext,block:Runnable){tasks.addLast(block)}
        fun drain(){while(tasks.isNotEmpty())tasks.removeFirst().run()}
    }
    private class Journal:OutingPersistence {
        val rows=linkedMapOf<String,MutableList<String>>()
        override fun append(id:String,line:String){rows.getOrPut(id){mutableListOf()}+=line}
        override fun lines(id:String)=rows[id]?.toList().orEmpty()
        override fun ids()=rows.keys.toList()
        override fun delete(id:String)=rows.remove(id)!=null
    }
    private class Heard:GuidanceOutput {
        val cues=mutableListOf<CourseCues.Cue>()
        var programmePauses=0
        override fun speak(cue:CourseCues.Cue){cues+=cue}
        override fun haptic(pattern:CourseCues.Haptic){}
        override fun silence(){}
        override fun pauseProgram(){programmePauses++}
    }
    private val first=Step("current","run",Block.MAIN,1,distanceM=500.0,rest=0,paceLow=300,paceHigh=310,
        instruction="Course facile",purpose="Allure")
    private val future=Step("future","run",Block.MAIN,4,seconds=120,rest=30,paceLow=330,paceHigh=340,
        instruction="Suite facile",purpose="Allure")
    private val plan=Plan("same-plan","Course", "run",listOf(first,future))
    private fun snapshot(session:Session)=Snapshot(listOf(Entry("head-${session.id}",session.id,"session",
        session.started,session.started,"UTC",Codec.json.encodeToString(session))),true)
    private fun guidance(out:Heard)=OutdoorGuidanceRuntime(Files.createTempDirectory("programme-revision").toFile()).also{it.output=out}

    @Test fun realLiveBudgetEditsKeepIdsButRetireOldTargetsAndLatestSnapshotWinsBeforeItsCollectorRuns()=runBlocking {
        val base=BenchmarkClock(1_800_000_000_000,1_000,"SYNTHETIC-boot")
        var now=Instant.ofEpochMilli(base.wall)
        val pack=ContentPack.load()
        val input=Input(emptyList(),emptyList(),emptyList(),pack.equipment,Settings(easyPace=300))
        val original=SessionReducer.start("same-session",plan,base.wall,base).copy(current=first.id,stage=Stage.WORK)
        val snapshots=MutableStateFlow(snapshot(original))
        val queue=Queue();val scope=CoroutineScope(SupervisorJob()+queue)
        val heard=Heard();val g=guidance(heard)
        val runtime=OutdoorRecordingRuntime(OutingStore(Journal())){now}.also{it.guidance=g}
        bindOutdoorProgramRevisions(scope,runtime,snapshots);queue.drain()
        try {
            runtime.start(OutdoorKind.RUN,"Synthetic",null,null,true,true);queue.drain()
            val id=runtime.state.value.metadata!!.id
            g.startProgramPace(OutdoorProgramSessions.plan(original)!!,id,original.id,g.programPace.state.value.revision)
            queue.drain()
            runtime.accept(45.0,6.0,now,5.0,null)
            now=now.plusSeconds(10);runtime.accept(45.0001,6.0,now,5.0,null)
            val measured=g.programPace.state.value.measuredM
            val oldRevision=g.programPace.state.value.revision
            assertTrue(measured in 10.0..13.0)
            fun revised(session:Session,minutes:Int,action:String):Session {
                val delta=now.toEpochMilli()-base.wall
                val clock=base.copy(wall=now.toEpochMilli(),mono=base.mono+delta)
                val proposal=LiveBudgetAdaptation.propose(pack,input,session,minutes,LiveBudgetBasis.REMAINING,clock)
                assertNull(proposal.unavailableFr)
                val edit=requireNotNull(proposal.edit)
                assertTrue(LiveSessionEditing.review(pack,input,session,edit,clock.wall).isNotEmpty())
                return SessionReducer.apply(session,Action(action,session.id,ActionKind.EDIT_PLAN,clock.wall,clock.mono,clock.boot,edit=edit))
            }
            val firstEdit=revised(original,5,"budget-1")
            assertEquals(original.id,firstEdit.id);assertEquals(original.plan.id,firstEdit.plan.id)
            assertTrue(future.id in firstEdit.retired)
            assertTrue(firstEdit.plan.steps.any{it.id==future.id}) // audit is deliberately retained by the engine
            val cueCount=heard.cues.size
            snapshots.value=snapshot(firstEdit) // measurement arrives before the observer can run
            assertNull(g.programPace.state.value.pendingRevision)
            now=now.plusSeconds(20);runtime.accept(45.0003,6.0,now,5.0,null)
            val offered=g.programPace.state.value.pendingRevision!!
            val offeredRevision=g.programPace.state.value.revision
            assertTrue(offered.canApply)
            assertTrue(offered.segments.none{it.id.startsWith("${future.id}:")})
            assertEquals(measured,g.programPace.state.value.measuredM,.001)
            assertEquals(cueCount,heard.cues.size)
            queue.drain()
            val secondEdit=revised(firstEdit,4,"budget-2")
            snapshots.value=snapshot(secondEdit) // deliberately do not dispatch the observer yet
            g.applyProgramRevision(offered,offeredRevision)
            assertNotSame(offered,g.programPace.state.value.pendingRevision)
            assertEquals(measured,g.programPace.state.value.measuredM,.001)
            g.stopProgramPace(oldRevision)
            g.startProgramPace(plan,id,original.id,oldRevision)
            assertEquals(plan.id,g.programPace.state.value.planId)
            queue.drain()
            val latest=g.programPace.state.value.pendingRevision!!
            assertEquals(OutdoorProgramSessions.plan(secondEdit),latest.plan)
            g.applyProgramRevision(latest,g.programPace.state.value.revision)
            assertNull(g.programPace.state.value.pendingRevision)
            assertEquals(measured,g.programPace.state.value.measuredM,.001)
            assertEquals(0,g.programPace.state.value.index)
            assertEquals(original.actual,secondEdit.actual)
            assertEquals(original.actual,snapshots.value.live!!.actual)
            assertTrue(g.programPace.state.value.segments.none{it.id.startsWith("${future.id}:")})
            now=now.plusSeconds(10);runtime.accept(45.0004,6.0,now,5.0,null)
            assertEquals("First fix after confirmation anchors, never credits the review interval",measured,g.programPace.state.value.measuredM,.001)
            now=now.plusSeconds(10);runtime.accept(45.0005,6.0,now,5.0,null)
            assertTrue(g.programPace.state.value.measuredM>measured)
            assertTrue(runtime.state.value.report!!.distanceM>g.programPace.state.value.measuredM)
            assertEquals(5,runtime.store.loadRecording(id)!!.samples.size)
            assertFalse(g.programPace.state.value.finished)
        } finally {scope.cancel();queue.drain();runtime.finish()}
    }

    @Test fun sameStepPaceAndDistanceRevisionRetainsMeasurementsAndOldCallbacksCannotReplaceOrUnmuteIt() {
        val out=Heard();val g=guidance(out)
        val initial=plan.copy(steps=listOf(first))
        g.startProgramPace(initial,"outing")
        g.onFix(45.0,6.0,0,5.0,0.0,SampleUse.ACCEPTED,"outing")
        g.onFix(45.0,6.0,10_000,5.0,80.0,SampleUse.ACCEPTED,"outing")
        val before=g.programPace.state.value
        val revision=initial.copy(steps=listOf(first.copy(distanceM=700.0,paceLow=330,paceHigh=340)))
        g.observeProgramRevision(revision,null)
        val offer=g.programPace.state.value.pendingRevision!!
        assertTrue(offer.canApply)
        val expected=g.programPace.state.value.revision
        g.muteProgramAnnouncements(true,expected)
        g.muteProgramAnnouncements(false,expected) // stale button cannot undo the newer mute
        assertTrue(g.programPace.state.value.announcementsMuted)
        g.applyProgramRevision(offer,g.programPace.state.value.revision)
        assertEquals(80.0,g.programPace.state.value.measuredM,0.0)
        assertEquals(700.0,g.programPace.state.value.current!!.distanceM!!,0.0)
        assertEquals(330,g.programPace.state.value.current!!.low)
        g.stopProgramPace(before.revision)
        g.startProgramPace(initial,"outing",null,before.revision)
        assertEquals(700.0,g.programPace.state.value.current!!.distanceM!!,0.0)
        g.onFix(45.0,6.0,20_000,5.0,200.0,SampleUse.ACCEPTED,"outing")
        assertEquals(80.0,g.programPace.state.value.measuredM,0.0)
        g.onFix(45.0,6.0,30_000,5.0,225.0,SampleUse.ACCEPTED,"outing")
        assertEquals(105.0,g.programPace.state.value.measuredM,0.0)
    }

    @Test fun changingUnitsOrShorteningBelowObservedNeverConvertsDistanceOrFinishesABlock() {
        val controller=OutdoorProgramPaceController()
        val original=plan.copy(steps=listOf(first))
        controller.start(original,"outing")
        controller.onFix(0,0.0,SampleUse.ACCEPTED,"outing")
        controller.onFix(10_000,80.0,SampleUse.ACCEPTED,"outing")
        controller.observe(original.copy(steps=listOf(first.copy(distanceM=null,seconds=60))),null)
        assertFalse(controller.state.value.pendingRevision!!.canApply)
        assertNull(controller.acceptRevision(controller.state.value.pendingRevision!!))
        controller.observe(original.copy(steps=listOf(first.copy(distanceM=50.0))),null)
        assertFalse(controller.state.value.pendingRevision!!.canApply)
        controller.onFix(20_000,1000.0,SampleUse.ACCEPTED,"outing")
        assertEquals(80.0,controller.state.value.measuredM,0.0)
        assertEquals(0,controller.state.value.index)
        assertFalse(controller.state.value.finished)
        val ambiguous=original.copy(steps=listOf(first.copy(id="run",sets=2,rest=10),first.copy(id="run:rest")))
        assertTrue(controller.segments(ambiguous).isEmpty())
        controller.observe(ambiguous,null)
        assertFalse(controller.state.value.pendingRevision!!.canApply)
        assertEquals(80.0,controller.state.value.measuredM,0.0)
    }

    @Test fun currentSourceIsMatchedBySegmentIdentityWhenHistoricalPrefixDisappearsAndNeverCreditsNewPrefix() {
        val controller=OutdoorProgramPaceController()
        val warm=first.copy(id="warm",block=Block.WARMUP,distanceM=null,seconds=10)
        val original=plan.copy(steps=listOf(warm,first))
        controller.start(original,"outing")
        controller.onFix(0,0.0,SampleUse.ACCEPTED,"outing")
        controller.onFix(10_000,10.0,SampleUse.ACCEPTED,"outing")
        controller.onFix(20_000,60.0,SampleUse.ACCEPTED,"outing")
        assertEquals(1,controller.state.value.index)
        controller.observe(original.copy(steps=listOf(first.copy(paceLow=330,paceHigh=340))),null)
        val offer=controller.state.value.pendingRevision!!
        assertTrue(offer.canApply);assertEquals(0,offer.sourceIndex)
        controller.acceptRevision(offer)
        assertEquals(1,controller.state.value.index)
        assertEquals(50.0,controller.state.value.measuredM,0.0)
        assertEquals("warm:1",controller.state.value.segments.first().id)
        assertEquals("current:1",controller.state.value.current!!.id)
        controller.observe(original.copy(steps=listOf(first,warm)),null)
        assertFalse(controller.state.value.pendingRevision!!.canApply)
        assertEquals(50.0,controller.state.value.measuredM,0.0)
    }

    @Test fun lazyPresenceWaitsForRealRuntimeAndLateGuidanceAttachmentAndReleasesModelSubscriptionAfterStop()=runBlocking {
        val queue=Queue();val scope=CoroutineScope(SupervisorJob()+queue)
        val session=SessionReducer.start("source-session",plan,1_800_000_000_000)
        val snapshots=MutableStateFlow(snapshot(session))
        val presence=MutableStateFlow<OutdoorRecordingRuntime?>(null)
        bindOutdoorProgramRevisions(scope,presence,snapshots);queue.drain()
        assertEquals(0,snapshots.subscriptionCount.value)
        val runtime=OutdoorRecordingRuntime(OutingStore(Journal()))
        runtime.start(OutdoorKind.RUN,"Already open without guide",null,null,true,true)
        presence.value=runtime;queue.drain()
        assertEquals(0,snapshots.subscriptionCount.value)
        val g=guidance(Heard())
        runtime.guidance=g;queue.drain() // metadata id did not change: guide availability itself must wake the binder
        try {
            val id=runtime.state.value.metadata!!.id
            g.startProgramPace(OutdoorProgramSessions.plan(session)!!,id,session.id,g.programPace.state.value.revision)
            queue.drain()
            assertEquals(session.id,g.programPace.state.value.sourceSessionId)
            assertTrue(snapshots.subscriptionCount.value>0)
            val other=snapshot(SessionReducer.start("other-session",plan,session.started))
            snapshots.value=Snapshot(other.entries+snapshot(session).entries,true);queue.drain()
            assertEquals("Legacy first-active order must not choose a different session",session.id,g.programPace.state.value.sourceSessionId)
            assertNull(g.programPace.state.value.pendingRevision)
            assertEquals(OutdoorProgramSessions.plan(session),OutdoorProgramSessions.find(snapshots.value,session.id))
            snapshots.value=other;queue.drain()
            assertEquals(session.id,g.programPace.state.value.sourceSessionId)
            assertFalse(g.programPace.state.value.pendingRevision!!.canApply)
            snapshots.value=snapshot(session);queue.drain()
            assertTrue("Returning source still needs an explicit fresh review",g.programPace.state.value.pendingRevision!!.canApply)
            g.onFix(45.0,6.0,0,5.0,0.0,SampleUse.ACCEPTED,id)
            g.onFix(45.0,6.0,10_000,5.0,20.0,SampleUse.ACCEPTED,id)
            assertEquals(0.0,g.programPace.state.value.measuredM,0.0)
            g.stopProgramPace(g.programPace.state.value.revision);queue.drain()
            assertEquals(0,snapshots.subscriptionCount.value)
        } finally {scope.cancel();queue.drain();runtime.finish()}
    }
}
