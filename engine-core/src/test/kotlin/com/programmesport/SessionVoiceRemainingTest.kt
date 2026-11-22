package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/** Real reducer/time readings; spoken rest is never a replacement timer or a performed dose. */
class SessionVoiceRemainingTest {
    private val at = BenchmarkClock(1_800_000_000_000L, 1000, "SYNTHETIC-boot")
    private val step = Step("step", "wall_pushup", Block.MAIN, 2, reps = 8, rest = 60,
        instruction = "Consigne synthétique", purpose = "Repos synthétique")
    private val source = SessionReducer.start("s", Plan("p", "Séance", "strength", listOf(step)), at.wall, at)
        .copy(stage = Stage.REST, timer = Timer(at.wall, at.mono, at.boot, 60))
    private fun read(s: Session, clock: BenchmarkClock) = SessionVoicePolicy().update(s, clock, { "Pompes" }, explicit = true).text!!

    @Test fun resumedRestSpeaksKnownRemainingInsteadOfFullPrescription() {
        val pausedAt = at.copy(wall = at.wall + 15_000, mono = at.mono + 15_000)
        val paused = SessionReducer.apply(source, Action("pause", source.id, ActionKind.PAUSE, pausedAt.wall, pausedAt.mono, pausedAt.boot))
        val resumedAt = pausedAt.copy(wall = pausedAt.wall + 30_000, mono = pausedAt.mono + 30_000)
        val resumed = SessionReducer.apply(paused, Action("resume", source.id, ActionKind.RESUME, resumedAt.wall, resumedAt.mono, resumedAt.boot))
        assertEquals(45_000L, SessionTime.remaining(resumed.timer!!, resumedAt).millis)
        val words = read(resumed, resumedAt)
        assertTrue(words, words.contains("45 secondes"))
        assertFalse(words, words.contains("1 minute"))
        assertTrue(resumed.actual.isEmpty())
    }

    @Test fun rebootRestSaysUnknownRatherThanFullOrElapsed() {
        val words = read(source, at.copy(boot = "new-boot"))
        assertTrue(words, words.contains("inconnu"))
        assertFalse(words, words.contains("1 minute"))
        assertFalse(words, words.contains("écoulé"))
        assertEquals(60, source.timer!!.seconds)
    }

    @Test fun replayOfExpiredRestSaysElapsedInsteadOfRestartingSixtySeconds() {
        val words = read(source, at.copy(mono = at.mono + 60_000))
        assertTrue(words, words.contains("écoulé"))
        assertFalse(words, words.contains("1 minute"))
        assertTrue(source.actual.isEmpty())
    }

    @Test fun backwardWallKeepsMonotonicRemainingAndMissingTimerRemainsUnknown() {
        val words = read(source, at.copy(wall = at.wall - 3_600_000, mono = at.mono + 15_000))
        assertTrue(words, words.contains("45 secondes"))
        assertTrue(read(source.copy(timer = null), at).contains("inconnu"))
    }
}
