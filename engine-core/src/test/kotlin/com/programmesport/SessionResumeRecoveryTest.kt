package com.programmesport

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Recovery is a normal reducer action over real journal-valid legacy payloads. */
class SessionResumeRecoveryTest {
    private val pack = ContentPack.load()
    private val plan = pack.templates.single { it.id == "foundation" }
    private val work = plan.steps.single { it.exercise == "wall_pushup" }
    private val before = BenchmarkClock(1_800_000_000_000, 1000, "SYNTHETIC-before-boot")
    private fun paused(timer: Timer): Session {
        val actual = SetResult("SYNTHETIC-recorded", work.id, work.exercise, work.block, 1,
            before.wall, work.load, reps = 5, rpe = 7.5)
        return SessionReducer.start("SYNTHETIC-recovery", plan, before.wall, before).copy(
            current = work.id, stage = Stage.PAUSED, previous = Stage.REST, timer = timer, actual = listOf(actual),
            done = plan.steps.filter { it.block == Block.WARMUP }.map { it.id }.toSet())
    }
    private fun issues(s: Session) = Journal.validate(listOf(Entry("SYNTHETIC-entry", s.id, "session", s.started,
        before.wall + 1000, "UTC", Codec.json.encodeToString(s))))
    private fun resume(s: Session, clock: BenchmarkClock) = SessionReducer.apply(s,
        Action("SYNTHETIC-resume", s.id, ActionKind.RESUME, clock.wall, clock.mono, clock.boot))

    @Test fun legacyFrozenSecondsResumeToAValidJournalWithoutReusingTheOldFullDuration() {
        val timer = Timer(before.wall, before.mono, before.boot, 60, frozen = 45, durationMillis = 60_000)
        assertTrue(SessionTime.valid(timer))
        val source = paused(timer)
        assertTrue(issues(source).toString(), issues(source).isEmpty())
        val now = before.copy(mono = before.mono + 600_000, wall = before.wall + 600_000)
        val next = resume(source, now)
        assertTrue("A valid legacy timer must remain journal-valid after RESUME: ${issues(next)}", issues(next).isEmpty())
        assertEquals(45_000L, SessionTime.remaining(next.timer!!, now).millis)
        assertEquals(45_000L, next.timer!!.durationMillis)
        assertEquals(45, next.timer!!.seconds)
        assertEquals(source.actual, next.actual); assertEquals(source.plan, next.plan); assertEquals(source.current, next.current)
        assertNull(next.finished)
    }

    @Test fun aRunningTimerInALegacyPauseCannotBecomeAFullKnownRestAfterReboot() {
        val source = paused(Timer(before.wall, before.mono, before.boot, 60))
        assertTrue(issues(source).isEmpty())
        val now = before.copy(mono = 10, wall = before.wall + 3_600_000, boot = "SYNTHETIC-next-boot")
        assertNull(SessionTime.remaining(source.timer!!, now).millis)
        val next = resume(source, now)
        assertNull("Reboot never resets an unknown rest to its full prescription", SessionTime.remaining(next.timer!!, now).millis)
        assertEquals(SessionClockIssue.ORIGIN_CHANGED, next.timer!!.clockIssue)
        assertTrue(issues(next).isEmpty())
        assertEquals(source.actual, next.actual); assertEquals(source.timer!!.durationMillis, next.timer!!.durationMillis)
        assertNull(SessionTime.reading(next, now).exactMillis)
        assertEquals(next, resume(next, now.copy(mono = now.mono + 50_000))) // Same action ID: no second restart.
    }

    @Test fun aStillRunningLegacyTimerUsesItsMeasuredRemainderRatherThanRestartingTheFullRest() {
        val source = paused(Timer(before.wall, before.mono, before.boot, 60))
        val now = before.copy(mono = before.mono + 20_750, wall = 1)
        val next = resume(source, now)
        assertEquals(39_250L, SessionTime.remaining(next.timer!!, now).millis)
        assertEquals(39_250L, next.timer!!.durationMillis)
        assertEquals(source.actual, next.actual); assertTrue(issues(next).isEmpty())
        assertEquals(20_750L, SessionTime.reading(next, now).exactMillis)
    }

    @Test fun aPreciselyFrozenRestSurvivesBootAndUnknownRunningRestCanContinueOnlyByExplicitReady() {
        val precise = paused(Timer(before.wall, before.mono, before.boot, 60, frozen = 45,
            durationMillis = 60_000, frozenMillis = 44_500))
        val now = before.copy(mono = 10, boot = "SYNTHETIC-next-boot")
        val resumed = resume(precise, now)
        assertEquals(44_500L, SessionTime.remaining(resumed.timer!!, now).millis)
        assertNull(SessionTime.reading(resumed, now).exactMillis)
        assertEquals(precise.actual, resumed.actual)
        val unknown = resume(paused(Timer(before.wall, before.mono, before.boot, 60)), now)
        val ready = SessionReducer.apply(unknown, Action("SYNTHETIC-ready", unknown.id, ActionKind.READY, now.wall, now.mono, now.boot))
        assertNull(ready.timer); assertEquals(Stage.WORK, ready.stage)
        assertEquals(unknown.actual, ready.actual); assertNull(ready.finished)
        assertNull(SessionTime.reading(ready, now).exactMillis)
        val stopped = SessionReducer.apply(unknown, Action("SYNTHETIC-stop", unknown.id, ActionKind.ABORT, now.wall, now.mono, now.boot))
        assertEquals(ActivityState.PARTIAL, SessionReducer.activity(stopped, "UTC").state)
        assertEquals(unknown.actual, SessionReducer.activity(stopped, "UTC").sets)
        assertNull(SessionReducer.activity(stopped, "UTC").duration)
    }

    @Test fun invalidClocksAreRefusedAndAnAlreadyDurableUnknownTimerIsPreservedExactly() {
        val unknown = Timer(before.wall, before.mono, before.boot, 60, clockIssue = SessionClockIssue.ORIGIN_CHANGED)
        val now = before.copy(mono = 50, boot = "SYNTHETIC-next-boot")
        assertEquals(unknown, SessionTime.resume(unknown, now))
        assertThrows(IllegalArgumentException::class.java) { SessionTime.resume(unknown, now.copy(mono = -1)) }
        assertThrows(IllegalArgumentException::class.java) { SessionTime.resume(unknown.copy(seconds = -1), now) }
        assertNull(SessionTime.remaining(SessionTime.resume(unknown, now), before.copy(mono = 10_000)).millis)
    }
}
