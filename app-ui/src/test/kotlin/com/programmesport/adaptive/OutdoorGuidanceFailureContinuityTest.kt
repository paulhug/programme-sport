package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.nav.CourseCues
import com.programmesport.outing.*
import java.io.File
import java.nio.file.Files
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Real recording and guidance with a failed checkpoint; no provider, TTS or physical-device claim. */
class OutdoorGuidanceFailureContinuityTest {
    private class Journal:OutingPersistence {
        val entries=linkedMapOf<String,MutableList<String>>()
        override fun append(id:String,line:String) {entries.getOrPut(id){mutableListOf()}+=line}
        override fun lines(id:String)=entries[id]?.toList().orEmpty()
        override fun ids()=entries.keys.toList()
        override fun delete(id:String)=entries.remove(id)!=null
    }
    private class QueuedOutput:GuidanceOutput {
        val generation=GuidanceOutputGeneration()
        val queued=mutableListOf<()->Unit>()
        val heard=mutableListOf<String>()
        override fun speak(cue:CourseCues.Cue) {
            val ticket=generation.capture()
            queued+={generation.deliver(ticket,{}) {heard+=cue.textFr}}
        }
        override fun haptic(pattern:CourseCues.Haptic) {
            val ticket=generation.capture()
            queued+={generation.deliver(ticket,{}) {heard+="pulse:$pattern"}}
        }
        override fun pause() {generation.invalidate(false)}
        override fun silence() {generation.invalidate(true)}
        fun drain() {queued.toList().forEach {it()};queued.clear()}
    }
    @Test fun aRealCheckpointFailureRetiresQueuedCuesWithoutDiscardingTheRecordedFixOrCompletingAProgramme()=runBlocking {
        val root=Files.createTempDirectory("outdoor-failure").toFile()
        val resume=File(root,"guidance")
        var now=Instant.parse("2026-11-13T10:00:00Z")
        val output=QueuedOutput()
        val guidance=OutdoorGuidanceRuntime(resume,{now}).also {it.output=output}
        val store=OutingStore(Journal())
        val recording=OutdoorRecordingRuntime(store){now}.also {it.guidance=guidance}
        val origin=GeoPoint(45.0,6.0)
        val route=RunningRoute("synthetic","Synthetic route",origin,listOf(origin,GeoPoint(45.01,6.0)),1112.0,
            null,null,mode=RunMode.EASY,computedAt=1)
        recording.start(OutdoorKind.RUN,"Synthetic outing",null,route.id,true,true)
        val id=recording.state.value.metadata!!.id
        assertTrue(guidance.open(route,OutdoorKind.RUN))
        guidance.startProgramPace(Plan("plan","Course","run",listOf(Step("run","run",Block.MAIN,1,
            seconds=60,rest=0,instruction="Course contrôlée",purpose="Course"))),id)
        assertTrue(output.queued.isNotEmpty())
        // Block the actual atomic checkpoint writer with a directory at its temporary-file path.
        assertTrue(File(resume,"resume.json.tmp").mkdir())
        File(resume,"resume.json.tmp/blocker").writeText("synthetic checkpoint failure")
        now=now.plusSeconds(11)
        recording.accept(origin.lat,origin.lon,now,4.0,null)
        assertEquals(OutdoorGuidanceRuntime.GUIDANCE_FAILED,guidance.state.value.message)
        assertTrue(output.queued.isNotEmpty())
        output.drain()
        assertTrue("Cues queued before the guidance error must not escape afterwards",output.heard.isEmpty())
        assertEquals(OutdoorRecordingPhase.RECORDING,recording.state.value.phase)
        assertEquals(1,recording.state.value.samples)
        assertEquals(1,store.loadRecording(id)!!.samples.size)
        assertFalse(guidance.programPace.state.value.finished)
        assertEquals(0L,guidance.programPace.state.value.elapsedMs)
    }
}
