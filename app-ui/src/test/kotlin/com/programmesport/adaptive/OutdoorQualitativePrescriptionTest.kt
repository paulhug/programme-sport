package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.nav.CourseCues
import com.programmesport.outing.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.file.Files
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class OutdoorQualitativePrescriptionTest {
    private val instruction="Accélérer progressivement en conservant une foulée contrôlée"
    private val run=Step("run","run",Block.MAIN,1,seconds=60,rest=0,
        instruction=instruction,purpose="Accélération",hard=true)
    private val plan=Plan("source-plan","Course qualitative","run",listOf(run))
    private class Journal:OutingPersistence {
        private val rows=linkedMapOf<String,MutableList<String>>()
        override fun append(id:String,line:String) {rows.getOrPut(id){mutableListOf()}+=line}
        override fun lines(id:String)=rows[id]?.toList().orEmpty()
        override fun ids()=rows.keys.toList()
        override fun delete(id:String)=rows.remove(id)!=null
    }
    private class Heard:GuidanceOutput {
        val programme=mutableListOf<CourseCues.Cue>()
        override fun speak(cue:CourseCues.Cue) {}
        override fun speakProgram(cue:CourseCues.Cue) {programme+=cue}
        override fun haptic(pattern:CourseCues.Haptic) {}
        override fun silence() {}
    }

    @Test fun anUnknownNumericPaceDoesNotReplaceTheActualHardPrescriptionWithEasyEffort() {
        val controller=OutdoorProgramPaceController()
        val cue=controller.start(plan,"outing","session")!!
        assertTrue(cue.contains(instruction))
        assertTrue(cue.contains("Allure chiffrée non précisée"))
        assertFalse(cue.contains("À ton aisance"))
        assertNull(controller.state.value.current!!.low)
        assertNull(controller.state.value.current!!.high)
        assertEquals(0L,controller.state.value.elapsedMs)
        assertEquals(0.0,controller.state.value.measuredM,0.0)
    }

    @Test fun aQualitativeRevisionIsReviewedBeforeTheNewInstructionCanBeAnnounced() {
        val controller=OutdoorProgramPaceController()
        controller.start(plan,"outing","session")
        controller.onFix(0,0.0,SampleUse.ACCEPTED,"outing")
        controller.onFix(5000,5.0,SampleUse.ACCEPTED,"outing")
        val revised="Réduire progressivement l'effort sans viser de vitesse"
        assertTrue(controller.observe(plan.copy(steps=listOf(run.copy(instruction=revised))),"session"))
        assertEquals(instruction,controller.state.value.current!!.instructionFr)
        assertNull(controller.onFix(10_000,10.0,SampleUse.ACCEPTED,"outing"))
        assertEquals(5000L,controller.state.value.elapsedMs)
        val cue=controller.acceptRevision(controller.state.value.pendingRevision!!)!!
        assertTrue(cue.contains(revised));assertFalse(cue.contains(instruction))
        assertFalse(cue.contains("À ton aisance"))
        assertEquals(5000L,controller.state.value.elapsedMs)
        assertFalse(controller.state.value.finished)
    }

    @Test fun theExactSessionNumericThenQualitativeTargetsSurviveGpsAndStopWithoutBecomingSessionResults()=runBlocking {
        var now=Instant.parse("2026-11-13T10:00:00Z")
        val first=run.copy(id="numeric",seconds=5,paceLow=300,paceHigh=310,instruction="Conserver cette allure cible")
        val second=run.copy(id="qualitative",seconds=null,distanceM=100.0)
        val session=SessionReducer.start("exact-session",plan.copy(steps=listOf(first,second)),now.toEpochMilli())
        val heard=Heard();val journal=Journal()
        val guidance=OutdoorGuidanceRuntime(Files.createTempDirectory("qualitative-prescription").toFile(),{now}).also {it.output=heard}
        guidance.installProgramSource(Any()) {id->if(id==session.id)OutdoorProgramSessions.plan(session) else null}
        val runtime=OutdoorRecordingRuntime(OutingStore(journal)){now}.also {it.guidance=guidance}
        runtime.start(OutdoorKind.RUN,"Synthetic",null,null,true,true)
        val id=runtime.state.value.metadata!!.id
        guidance.startProgramPace(OutdoorProgramSessions.plan(session)!!,id,session.id,guidance.programPace.state.value.revision)
        assertTrue(heard.programme.single().textFr.contains("5:00 à 5:10/km"))
        runtime.accept(45.0,6.0,now,5.0,null)
        now=now.plusSeconds(5);runtime.accept(45.00005,6.0,now,5.0,null)
        val current=guidance.programPace.state.value
        assertEquals(1,current.index)
        assertEquals(0.0,current.measuredM,0.0)
        assertTrue(heard.programme.last().textFr.contains(instruction))
        assertFalse(heard.programme.last().textFr.contains("À ton aisance"))
        now=now.plusSeconds(5);runtime.accept(45.0001,6.0,now,5.0,null)
        runtime.finish()
        val outcome=guidance.programPace.lastReading.value!!
        assertEquals(id,outcome.recordingId);assertEquals(session.id,outcome.sourceSessionId)
        assertEquals(1,outcome.index);assertFalse(outcome.finished)
        assertTrue(outcome.measuredM>0 && outcome.measuredM<100)
        assertEquals(instruction,outcome.current!!.instructionFr)
        assertEquals(OutdoorRecordingPhase.FINISHED,runtime.state.value.phase)
        assertEquals(3,runtime.store.loadRecording(id)!!.samples.size)
        assertTrue(session.actual.isEmpty());assertNull(session.finished)
        assertEquals(listOf(id),journal.ids())
    }
}
