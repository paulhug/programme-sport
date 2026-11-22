package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/** Le vrai démarrage, ses actions et ses durées ; aucune étape n'est faite par sélection ou horloge. */
class SessionStartPrerequisitesTest {
    private val clock = BenchmarkClock(1_800_000_000_000, 1_000, "SYNTHETIC-boot")
    private fun plan(steps: List<Step>) = Plan("SYNTHETIC-start-plan", "Démarrage synthétique", "strength", steps)
    private fun step(id: String, block: Block, dependsOn: Set<String> = emptySet()) =
        Step(id, "squat", block, 1, reps = 8, rest = 0, dependsOn = dependsOn,
            instruction = "Consigne synthétique", purpose = "Démarrage synthétique")
    private fun action(session: Session, kind: ActionKind, mono: Long, result: SetResult? = null) =
        SessionReducer.apply(session, Action("SYNTHETIC-${session.actions.size}", session.id, kind,
            clock.wall - 3_600_000 + mono, mono, clock.boot, result))
    private fun result(s: Session, mono: Long): SetResult {
        val target = s.plan.steps.single { it.id == s.current }
        return SetResult("SYNTHETIC-set-${s.actual.size}", target.id, target.exercise, target.block,
            1, clock.wall - 3_600_000 + mono, target.load, reps = 8)
    }

    @Test fun everyInitialBlockUsesItsActualStageWithoutStartingATimerOrCompletingWork() {
        for (block in Block.entries) {
            val target = step("SYNTHETIC-$block", block)
            val prescribed = plan(listOf(target))
            val session = SessionReducer.start("SYNTHETIC-$block", prescribed, clock.wall, clock)
            val expected = when (block) {
                Block.WARMUP -> Stage.WARMUP
                Block.COOLDOWN -> Stage.COOLDOWN
                else -> Stage.WORK
            }
            assertEquals(expected, session.stage)
            assertEquals(target.id, session.current)
            assertEquals(prescribed, session.initialPlan)
            assertEquals(clock, session.timing!!.anchor)
            assertTrue(session.actual.isEmpty())
            assertTrue(session.done.isEmpty())
            assertTrue(session.actions.isEmpty())
            assertNull(session.timer)
            assertNull(session.workTimer)
            assertNull(session.finished)
        }
    }

    @Test fun anUnsortedPlanStartsAtThePrerequisiteAndOnlyExplicitValidationUnlocksItsDependent() {
        val warm = step("SYNTHETIC-warm", Block.WARMUP)
        val main = step("SYNTHETIC-main", Block.MAIN, setOf(warm.id))
        val cool = step("SYNTHETIC-cool", Block.COOLDOWN, setOf(main.id))
        val prescribed = plan(listOf(main, cool, warm))
        var session = SessionReducer.start("SYNTHETIC-chain", prescribed, clock.wall, clock)
        assertEquals(warm.id, session.current)
        assertEquals(Stage.WARMUP, session.stage)
        assertEquals(30_000L, SessionTime.reading(session, clock.copy(mono = 31_000)).byStageMillis[Stage.WARMUP])
        assertTrue(session.done.isEmpty())
        session = action(session, ActionKind.VALIDATE, 31_000, result(session, 31_000))
        val warmResult = session.actual.single()
        assertEquals(setOf(warm.id), session.done)
        assertEquals(Stage.TRANSITION, session.stage)
        session = action(session, ActionKind.READY, 31_250)
        assertEquals(main.id, session.current)
        assertEquals(Stage.WORK, session.stage)
        assertEquals(listOf(warmResult), session.actual)
        session = action(session, ActionKind.VALIDATE, 41_250, result(session, 41_250))
        session = action(session, ActionKind.READY, 41_500)
        assertEquals(cool.id, session.current)
        assertEquals(Stage.COOLDOWN, session.stage)
        assertEquals(warmResult, session.actual.first())
        assertFalse(cool.id in session.done)
        val measured = SessionTime.reading(session, clock.copy(mono = 46_500, wall = 1))
        assertEquals(30_000L, measured.byStageMillis[Stage.WARMUP])
        assertEquals(10_000L, measured.byStageMillis[Stage.WORK])
        assertEquals(5_000L, measured.byStageMillis[Stage.COOLDOWN])
        assertEquals(500L, measured.byStageMillis[Stage.TRANSITION])
        assertEquals(prescribed, session.plan)
    }

    @Test fun workWithoutWarmupIsMeasuredAsWorkThroughPauseAndAWallClockRollback() {
        val session = SessionReducer.start("SYNTHETIC-direct", plan(listOf(step("SYNTHETIC-work", Block.CORE))), clock.wall, clock)
        val paused = action(session, ActionKind.PAUSE, 11_250)
        val resumed = action(paused, ActionKind.RESUME, 21_750)
        val measured = SessionTime.reading(resumed, clock.copy(mono = 31_000, wall = 1))
        assertEquals(19_500L, measured.byStageMillis[Stage.WORK])
        assertEquals(10_500L, measured.byStageMillis[Stage.PAUSED])
        assertFalse(Stage.WARMUP in measured.byStageMillis)
        assertEquals(30_000L, measured.exactMillis)
        assertEquals(Stage.WORK, resumed.stage)
        assertTrue(resumed.actual.isEmpty())
        assertEquals(session.plan, resumed.plan)
    }

    @Test fun unavailableAndCyclicPrerequisitesNeverExposeAWorkStepOrFabricateCompletion() {
        val unavailable = listOf(step("SYNTHETIC-blocked", Block.MAIN, setOf("SYNTHETIC-missing")))
        val cyclic = listOf(step("SYNTHETIC-a", Block.MAIN, setOf("SYNTHETIC-b")),
            step("SYNTHETIC-b", Block.WARMUP, setOf("SYNTHETIC-a")))
        for (steps in listOf(unavailable, cyclic, emptyList())) {
            val session = SessionReducer.start("SYNTHETIC-blocked", plan(steps), clock.wall, clock)
            assertNull(session.current)
            assertEquals(Stage.TRANSITION, session.stage)
            val ready = action(session, ActionKind.READY, 2_000)
            assertNull(ready.current)
            assertTrue(ready.actual.isEmpty())
            assertTrue(ready.done.isEmpty())
            assertNull(ready.finished)
            assertNull(ready.workTimer)
            assertThrows(IllegalArgumentException::class.java) { action(ready, ActionKind.START_TIMER, 3_000) }
        }
    }

    @Test fun anExplicitRestartKeepsTheNewInitialStageForResumeAndDoesNotCountThePausedIntervalAsWork() {
        val target = step("SYNTHETIC-direct-work", Block.MAIN)
        val original = SessionReducer.start("SYNTHETIC-restart", plan(listOf(target)), clock.wall, clock)
        val recorded = action(original, ActionKind.VALIDATE, 11_000, result(original, 11_000))
        val restarted = action(recorded, ActionKind.RESET_SESSION, 12_000)
        assertEquals(Stage.PAUSED, restarted.stage)
        assertEquals(Stage.WORK, restarted.previous)
        assertEquals(target.id, restarted.current)
        assertTrue(restarted.actual.isEmpty())
        assertTrue(restarted.done.isEmpty())
        assertEquals(ActionKind.RESET_SESSION.name, restarted.corrections.last().kind)
        val resumed = action(restarted, ActionKind.RESUME, 22_000)
        assertEquals(Stage.WORK, resumed.stage)
        val measured = SessionTime.reading(resumed, clock.copy(mono = 32_000))
        assertEquals(10_000L, measured.byStageMillis[Stage.PAUSED])
        assertEquals(10_000L, measured.byStageMillis[Stage.WORK])
        assertFalse(Stage.WARMUP in measured.byStageMillis)
        assertEquals(20_000L, measured.exactMillis)
        assertTrue(resumed.actual.isEmpty())
        assertEquals(1, recorded.actual.size)
    }
}
