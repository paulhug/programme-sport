package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class SessionGuidanceFreshCounterTest {
    private val clock = BenchmarkClock(1800000000000, 1000, "boot")
    private val step = Step("work", "wall_pushup", Block.MAIN, 2, reps = 8, rest = 60, instruction = "", purpose = "")
    private val source = SessionReducer.start("source", Plan("plan", "Source", "strength", listOf(step)), clock.wall, clock)
        .copy(stage = Stage.REST, timer = Timer(clock.wall, clock.mono, clock.boot, 60))

    @Test fun queuedCountdownCannotSpeakASecondWhichIsAlreadyDifferent() {
        val ticket = SessionGuidanceAdmission.capture(source, clock)
        assertTrue(SessionGuidanceAdmission.admits(ticket, source, clock.copy(mono = clock.mono + 999)))
        assertFalse(SessionGuidanceAdmission.admits(ticket, source, clock.copy(mono = clock.mono + 1000)))
        val fresh = clock.copy(mono = clock.mono + 1000)
        assertTrue(SessionGuidanceAdmission.admits(SessionGuidanceAdmission.capture(source, fresh), source, fresh))
        assertEquals(60, source.timer!!.seconds)
        assertTrue(source.actual.isEmpty())
    }

    @Test fun frozenAndUnknownCountersStayTruthfulWithoutRequiringAnActivity() {
        val frozen = source.copy(timer = source.timer!!.copy(frozen = 45))
        val ticket = SessionGuidanceAdmission.capture(frozen, clock)
        assertTrue(SessionGuidanceAdmission.admits(ticket, frozen, clock.copy(mono = clock.mono + 4999)))
        val unknown = source.copy(timer = source.timer!!.copy(boot = "unknown-origin"))
        val unknownTicket = SessionGuidanceAdmission.capture(unknown, clock)
        assertNull(unknownTicket.remainingMillis)
        assertTrue(SessionGuidanceAdmission.admits(unknownTicket, unknown, clock.copy(mono = clock.mono + 4999)))
        assertFalse(SessionGuidanceAdmission.admits(ticket, frozen, clock.copy(mono = clock.mono + 5001)))
    }
}
