package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.nav.CourseCues
import com.programmesport.outing.SampleUse
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

/** Actual guidance command/feed chain with synthetic journal classifications. SDK qualification pending. */
class OutdoorProgramRuntimeTemporalTest {
    private class Heard:GuidanceOutput {
        var pauses=0
        override fun speak(cue:CourseCues.Cue) {}
        override fun haptic(pattern:CourseCues.Haptic) {}
        override fun silence() {}
        override fun pause() {pauses++}
    }
    private val plan=Plan("programme","Course","run",listOf(Step("run","run",Block.MAIN,1,seconds=60,rest=0,
        instruction="Course",purpose="Mesures de source")))
    private fun guidance(heard:Heard)=OutdoorGuidanceRuntime(Files.createTempDirectory("programme-time").toFile()).also {it.output=heard}
    private fun fix(g:OutdoorGuidanceRuntime,at:Long,id:String="outing",use:SampleUse=SampleUse.ACCEPTED)=
        g.onFix(45.0,6.0,at,5.0,at/1000.0,use,id)
    @Test fun staleRejectedReceiptDoesNotPauseTheCurrentProgrammeOrOutput() {
        val heard=Heard();val g=guidance(heard)
        g.startProgramPace(plan,"outing")
        fix(g,1000);fix(g,11000)
        val before=g.programPace.state.value;val pauses=heard.pauses
        fix(g,5000,use=SampleUse.OUT_OF_ORDER)
        assertEquals(before,g.programPace.state.value);assertEquals(pauses,heard.pauses)
        fix(g,14000)
        assertEquals(13000L,g.programPace.state.value.elapsedMs)
    }
    @Test fun aFixObservedDuringGuidancePauseCannotBeReplayedAsResumeEvidence() {
        val g=guidance(Heard());g.startProgramPace(plan,"outing")
        fix(g,1000);fix(g,11000)
        g.pauseGuidance();fix(g,21000)
        assertTrue(g.state.value.pausedByUser)
        g.resumeGuidance();fix(g,21000);fix(g,24000)
        assertEquals(10000L,g.programPace.state.value.elapsedMs)
        fix(g,27000)
        assertEquals(13000L,g.programPace.state.value.elapsedMs)
    }
    @Test fun oldOutingReceiptCannotInterruptNewSessionAndNeitherSessionGetsValidated() {
        val first=SessionReducer.start("session-a",plan,1000)
        val next=SessionReducer.start("session-b",plan,1000)
        val sessions=mapOf(first.id to first,next.id to next)
        val g=guidance(Heard())
        g.installProgramSource(Any()) {id ->sessions[id]?.let(OutdoorProgramSessions::plan)}
        g.startProgramPace(plan,"outing-a",first.id,g.programPace.state.value.revision)
        fix(g,100000,"outing-a");fix(g,110000,"outing-a")
        g.prepareNewRecording()
        g.startProgramPace(plan,"outing-b",next.id,g.programPace.state.value.revision)
        fix(g,1000,"outing-b");fix(g,4000,"outing-b")
        val before=g.programPace.state.value
        fix(g,120000,"outing-a",SampleUse.OUT_OF_ORDER)
        assertEquals(before,g.programPace.state.value)
        assertEquals(next.id,g.programPace.state.value.sourceSessionId)
        assertTrue(first.actual.isEmpty());assertTrue(next.actual.isEmpty())
        assertNull(first.finished);assertNull(next.finished)
    }
}
