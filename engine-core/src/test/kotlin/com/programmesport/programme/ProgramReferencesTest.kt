package com.programmesport.programme

import com.programmesport.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ProgramReferencesTest {
    private val today = LocalDate.of(2026, 11, 12)
    private val now = 1_800_000_000_000L
    private val phrase = "25 tractions (actuellement 5) ; 140 kg au développé couché (actuellement 70, pointe 100) ; " +
        "passer de 5:55/km à 5:05/km ; échéance 30/03/2027"

    @Test fun declaredLevelsAreReferencesAndABetterRecordedSetUpdatesThemAutomatically() {
        val sheet = ProgramSheet.parse(phrase, today)
        val empty = Input(emptyList(), emptyList(), emptyList(), emptyList(), Settings())
        val declared = ProgramReferences.read(sheet, empty, emptyList(), now).associateBy { it.goal.kind }
        assertEquals(5.0, declared.getValue(ProgramSheet.Kind.REPS).current)
        assertEquals(100.0, declared.getValue(ProgramSheet.Kind.LIFT).current)
        assertEquals(355.0, declared.getValue(ProgramSheet.Kind.PACE).current)

        val sets = listOf(SetResult("s1", "st", "pullup", Block.MAIN, 1, now - 1000, Load(LoadKind.BODYWEIGHT), reps = 8),
            SetResult("s2", "st", "bench", Block.MAIN, 2, now - 1000, Load(LoadKind.BAR_TOTAL, 100.0, "bar20", 20.0), reps = 3))
        val strength = Activity("a1", "strength", now - 1000, "UTC", duration = 3600, sources = emptyList(), sets = sets)
        val run = Activity("a2", "run", now - 2000, "UTC", duration = 1650, distanceM = 5000.0, sources = emptyList())
        val input = empty.copy(activities = listOf(strength, run))
        val updated = ProgramReferences.read(sheet, input, emptyList(), now).associateBy { it.goal.kind }
        assertEquals(8.0, updated.getValue(ProgramSheet.Kind.REPS).current)
        assertTrue(updated.getValue(ProgramSheet.Kind.REPS).improved)
        assertEquals(110.0, updated.getValue(ProgramSheet.Kind.LIFT).current!!, 0.01) // 100 × (1 + 3/30)
        assertEquals(330.0, updated.getValue(ProgramSheet.Kind.PACE).current!!, 0.01)
        assertTrue(ProgramReferences.lineFr(updated.getValue(ProgramSheet.Kind.REPS)).contains("mieux que ton niveau déclaré 5"))
    }

    @Test fun questionsAreFewAndSkipWhatIsAlreadyKnown() {
        val known = ProgramReferences.questions(phrase + " Je reprends après une longue pause.", ProgramSheet.parse(phrase, today))
        assertTrue(known.toString(), known.isEmpty())
        val vague = "faire 25 tractions et 140 kg au développé couché"
        val asked = ProgramReferences.questions(vague, ProgramSheet.parse(vague, today))
        assertEquals(listOf("experience", "start-bench", "start-pullup").sorted(), asked.map { it.id }.sorted())
        assertTrue(asked.size <= 4)
        assertEquals(ProgramReferences.Experience.LONG_BREAK, ProgramReferences.experience("je reprends après une longue pause"))
    }

    @Test fun theLatestWeighInIsTheWeightReference() {
        val sheet = ProgramSheet.parse("perdre du poids (84kg à 78kg)", today)
        val empty = Input(emptyList(), emptyList(), emptyList(), emptyList(), Settings())
        val obs = listOf(Observation("w1", "weight", 83.2, "kg", now - 86_400_000L, "UTC", Source(Origin.MANUAL, "balance", at = now)),
            Observation("w0", "weight", 84.5, "kg", now - 5 * 86_400_000L, "UTC", Source(Origin.MANUAL, "balance", at = now)))
        val ref = ProgramReferences.read(sheet, empty, emptyList(), now, obs).single { it.goal.kind == ProgramSheet.Kind.BODY_WEIGHT }
        assertEquals(83.2, ref.current)
        assertTrue(ref.improved)
    }
}
