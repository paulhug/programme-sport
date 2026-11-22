package com.programmesport.adaptive

import com.programmesport.*
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

/** Le fantôme de la dernière fois : un fait du journal, jamais la séance en cours, jamais une valeur recalculée. */
class PreviousPerformanceTest {
    private val zone = ZoneOffset.UTC
    private fun at(day: Int) = LocalDate.of(2026, 10, day).atTime(18, 0).toInstant(zone).toEpochMilli()
    private fun session(id: String, day: Int, vararg sets: SetResult) =
        Session(id, Plan("plan-$id", "Séance $id", "strength", emptyList()), at(day), null, actual = sets.toList())
    private fun set(id: String, exercise: String, ordinal: Int, day: Int, kg: Double?, reps: Int) =
        SetResult(id, "step-$exercise", exercise, Block.MAIN, ordinal, at(day),
            if (kg == null) Load(LoadKind.BODYWEIGHT) else Load(LoadKind.BAR_TOTAL, kg), reps = reps)

    @Test fun theMostRecentOtherSessionGivesItsSetCountAndLastSetAsDeclared() {
        val older = session("a", 5, set("a1", "squat", 1, 5, 40.0, 8), set("a2", "squat", 2, 5, 40.0, 8), set("a3", "squat", 3, 5, 40.0, 8))
        val newer = session("b", 12, set("b1", "squat", 1, 12, 42.5, 8), set("b2", "squat", 2, 12, 42.5, 6), set("b3", "pushup", 1, 12, null, 12))
        val current = session("c", 20, set("c1", "squat", 1, 20, 45.0, 5))
        val prev = previousPerformances(listOf(older, current, newer), "c", zone, at(20))
        val squat = requireNotNull(prev["squat"])
        assertEquals("12 octobre", squat.dateFr)
        assertEquals(2, squat.setsDone)
        assertTrue(squat.lastSetFr, squat.lastSetFr.startsWith("6 rép."))
        assertTrue(squat.lastSetFr, "42,5" in squat.lastSetFr || "42.5" in squat.lastSetFr)
        assertEquals(1, prev.getValue("pushup").setsDone)
    }

    @Test fun nothingIsShownForAnExerciseNeverDoneBeforeOrOnlyInTheCurrentSession() {
        val current = session("c", 20, set("c1", "deadlift", 1, 20, 60.0, 5))
        val empty = session("e", 10)
        val prev = previousPerformances(listOf(current, empty), "c", zone, at(20))
        assertNull(prev["deadlift"])
        assertTrue(prev.isEmpty())
    }
}
