package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class SessionVoicePolicyTest {
    private val clock = BenchmarkClock(1_000_000, 1000, "boot")
    private val step = Step("step", "squat", Block.MAIN, 2, reps = 8, rest = 60,
        instruction = "Geste contrôlé", purpose = "Test")
    private val session = SessionReducer.start("s", Plan("p", "Séance", "strength", listOf(step)), clock.wall, clock)
    private val names: (String) -> String = { "Squat" }

    @Test fun automaticSpeechIsShortWhileExplicitReplayIncludesTechniqueTempoAndReserve() {
        val prescribed=step.copy(perSide=true,load=Load(LoadKind.PAIR,8.5),tempo="2 / 1 / 2",rir=3,
            instruction="Consigne détaillée demandée seulement à la relecture.")
        val s=session.copy(plan=session.plan.copy(steps=listOf(prescribed)))
        val brief=SessionVoicePolicy().update(s,clock,names,explicit=true,detailed=false).text!!
        assertTrue(brief.contains("8 répétitions de chaque côté"))
        assertTrue(brief.contains("8,5 kilogrammes par main"))
        assertFalse(brief.contains("Consigne détaillée"))
        assertFalse(brief.contains("Tempo"))
        val replay=SessionVoicePolicy().update(s,clock,names,explicit=true).text!!
        assertTrue(replay.contains("Consigne détaillée"))
        assertTrue(replay.contains("répétitions en réserve"))
        assertTrue(replay.contains("Tempo"))
        assertEquals(s.actual,session.actual)
    }

    @Test fun spokenPaceAndLoadNeverConfusePerHandTotalAndMachineConventions() {
        assertTrue(SpokenPrescription.load(Load(LoadKind.BAR_TOTAL,42.5,tare=20.0)).contains("42,5 kilogrammes au total, barre comprise"))
        assertTrue(SpokenPrescription.load(Load(LoadKind.MACHINE,30.0)).contains("affichés sur la machine"))
        assertEquals("au poids du corps",SpokenPrescription.load(Load(LoadKind.BODYWEIGHT)))
        val run=step.copy(reps=null,seconds=300,paceLow=360,paceHigh=390)
        val text=SpokenPrescription.short(run)
        assertTrue(text.contains("6 minutes à 6 minutes et 30 secondes par kilomètre"))
        assertTrue(text.contains("Repos prévu : 1 minute"))
        assertFalse(text.contains("/km"))
    }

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

    @Test fun explicitReplayDuringPauseSaysTheSessionIsPausedAndDoesNotReadTheExercise() {
        val p = SessionVoicePolicy()
        p.update(session, clock, names, explicit = true)
        val paused = session.copy(stage = Stage.PAUSED)
        assertNull("la pause elle-même n'est pas annoncée toute seule", p.update(paused, clock, names).text)
        val spoken = p.update(paused, clock, names, explicit = true).text!!
        assertTrue(spoken.contains("pause"))
        assertFalse(spoken.contains("Squat"))
        assertFalse(spoken.contains("répétition"))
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
