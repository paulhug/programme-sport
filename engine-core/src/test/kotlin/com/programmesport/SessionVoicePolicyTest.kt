package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class SessionVoicePolicyTest {
    private val clock = BenchmarkClock(1_000_000, 1000, "boot")
    private val step = Step("step", "squat", Block.MAIN, 2, reps = 8, rest = 60,
        instruction = "Geste contrôlé", purpose = "Test")
    private val session = SessionReducer.start("s", Plan("p", "Séance", "strength", listOf(step)), clock.wall, clock)
    private val names: (String) -> String = { "Squat" }

    @Test fun recreationIsSilentWhileExplicitReadingUsesTheCurrentPrescription() {
        val p = SessionVoicePolicy()
        assertNull(p.update(session, clock, names).text)
        assertNull(p.update(session, clock, names).text)
        assertTrue(p.update(session, clock, names, explicit = true).text!!.contains("8 répétitions"))
        assertNull(SessionVoicePolicy().update(session, clock, names).text)
    }

    @Test fun pauseAndCorrectionInvalidateWithoutReplayingAndResumeReadsCurrentState() {
        val p = SessionVoicePolicy()
        p.update(session, clock, names, explicit = true)
        val paused = session.copy(stage = Stage.PAUSED)
        assertEquals(SessionVoicePolicy.Update(true), p.update(paused, clock, names))
        val resumed = session.copy(plan = session.plan.copy(steps = listOf(step.copy(reps = 6))))
        assertTrue(p.update(resumed, clock, names).text!!.contains("6 répétitions"))
        val corrected = resumed.copy(timelineActions = listOf(SessionActionStamp("edit", ActionKind.EDIT_RESULT, clock.wall, step.id)))
        assertEquals(SessionVoicePolicy.Update(true), p.update(corrected, clock, names))
    }

    @Test fun transitionNamesTheNextEligibleExerciseAndNeverRepeatsACompletedPrescription() {
        val next = step.copy(id = "next", exercise = "other", reps = 6, dependsOn = setOf(step.id))
        val transition = session.copy(plan = session.plan.copy(steps = listOf(step, next)),
            stage = Stage.TRANSITION, done = setOf(step.id))
        val policy = SessionVoicePolicy()
        val text = policy.update(transition, clock, { if (it == "other") "Mouvement suivant" else "Squat" }, explicit = true).text!!
        assertTrue(text.contains("Mouvement suivant"))
        assertFalse(text.contains("Squat"))
        assertFalse(text.contains("8 répétitions"))
        val ended = transition.copy(done = setOf(step.id, next.id))
        assertTrue(policy.update(ended, clock, names, explicit = true).text!!.contains("terminer"))
        assertEquals(session.actual, ended.actual)
    }

    @Test fun deadlineUsesMonotonicOriginIsAnnouncedOnceAndLateOrUnknownDeadlinesAreSilent() {
        val timer = Timer(clock.wall, clock.mono, clock.boot, 60)
        val resting = session.copy(stage = Stage.REST, timer = timer)
        val p = SessionVoicePolicy()
        p.update(resting, clock, names, explicit = true)
        val end = clock.copy(mono = clock.mono + 60_000)
        assertTrue(p.update(resting, end, names).text!!.contains("repos"))
        assertNull(p.update(resting, end, names).text)
        val corrected = resting.copy(timelineActions = listOf(SessionActionStamp("edit", ActionKind.EDIT_RESULT, end.wall, step.id)))
        assertNull(p.update(corrected, end, names).text)
        assertNull(p.update(corrected, end, names).text)
        val late = SessionVoicePolicy()
        late.update(resting, clock, names, explicit = true)
        assertNull(late.update(resting, end.copy(mono = end.mono + 6000), names).text)
        val reboot = SessionVoicePolicy()
        reboot.update(resting, clock, names, explicit = true)
        assertNull(reboot.update(resting, end.copy(boot = "another"), names).text)
        assertEquals(session.actual, resting.actual)
    }
}
