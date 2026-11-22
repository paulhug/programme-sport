package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class PreviousSessionPerformanceTest {
    private fun set(id: String, at: Long, ordinal: Int = 1, step: String = "work", reps: Int = 8) =
        SetResult(id, step, "pushup", if (step == "warm") Block.WARMUP else Block.MAIN,
            ordinal, at, Load(LoadKind.BODYWEIGHT), reps = reps)
    private fun session(id: String, start: Long, vararg sets: SetResult) =
        Session(id, Plan("plan-$id", "Séance", "strength", emptyList()), start, null, actual = sets.toList())
    private val current = session("current", 1_000, set("current-set", 1_001, reps = 20))

    @Test fun aLaterWorkSetWinsOverTheThirdWarmupSet() {
        val warm = set("warm", 200, ordinal = 3, step = "warm", reps = 12)
        val work = set("work", 300, ordinal = 1, reps = 6)
        val past = session("past", 100, warm, work)
        val reading = PreviousSessionPerformance.of(listOf(past, current), current, 2_000).getValue("pushup")
        assertEquals(work, reading.last)
        assertEquals(listOf(warm, work), reading.sets)
        assertEquals(listOf(warm, work), past.actual)
    }

    @Test fun futureSessionsAndFutureSetsCannotBecomePreviousPerformance() {
        val actual = set("actual", 200)
        val past = session("past", 100, actual, set("future-set", 2_000, reps = 99))
        val future = session("future", 3_000, set("future", 3_001, reps = 100))
        val reading = PreviousSessionPerformance.of(listOf(current, future, past), current, 1_100).getValue("pushup")
        assertEquals(listOf(actual), reading.sets)
    }

    @Test fun returningToAnOlderSessionDoesNotUseWorkPerformedAfterItStarted() {
        val past = session("past", 100, set("before", 200), set("after", 1_500, reps = 50))
        val newer = session("newer", 2_000, set("newer-set", 2_100))
        val reading = PreviousSessionPerformance.of(listOf(past, current, newer), current, 5_000).getValue("pushup")
        assertEquals("before", reading.last.id)
        assertEquals(1, reading.sets.size)
    }

    @Test fun aFutureCurrentSessionStillUsesTheActualClockAsItsBoundary() {
        val past = session("past", 100, set("before", 200), set("not-yet", 800))
        val reading = PreviousSessionPerformance.of(listOf(past, current), current, 500).getValue("pushup")
        assertEquals("before", reading.last.id)
    }

    @Test fun timestampsOrderSetsInsteadOfStepOrdinalsOrInputOrder() {
        val latest = set("latest", 400, ordinal = 1)
        val past = session("past", 100, latest, set("earlier", 200, ordinal = 3))
        assertEquals(latest, PreviousSessionPerformance.of(listOf(past), current, 2_000).getValue("pushup").last)
    }

    @Test fun equalTimestampsKeepTheCanonicalJournalOrder() {
        val warm = set("warm", 200, ordinal = 3, step = "warm")
        val work = set("work", 200, ordinal = 1)
        val past = session("past", 100, warm, work)
        assertEquals(work, PreviousSessionPerformance.of(listOf(past), current, 2_000).getValue("pushup").last)
    }

    @Test fun aResumedOlderSessionCanContainTheMostRecentRecordedSet() {
        val recentSet = set("recent", 800, reps = 9)
        val resumed = session("resumed", 100, set("first", 200), recentSet)
        val laterStarted = session("later-start", 300, set("older-work", 400))
        val reading = PreviousSessionPerformance.of(listOf(resumed, laterStarted), current, 2_000).getValue("pushup")
        assertEquals(recentSet, reading.last)
        assertEquals(2, reading.sets.size)
    }

    @Test fun aSetPredatingItsSessionAndTheCurrentSessionDoNotProvideHistory() {
        val malformed = session("malformed", 100, set("predates", 99))
        assertTrue(PreviousSessionPerformance.of(listOf(malformed, current), current, 2_000).isEmpty())
    }
}
