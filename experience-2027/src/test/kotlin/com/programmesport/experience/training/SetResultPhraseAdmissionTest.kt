package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

/** Whole utterance admission and the real result/reducer boundary, never a partial regex extraction. */
class SetResultPhraseAdmissionTest {
    private val clock = BenchmarkClock(1800000000000, 10000, "phrase-admission")
    private val step = Step("work", "bench", Block.MAIN, 2, reps = 8, rest = 90,
        load = Load(LoadKind.BAR_TOTAL, 55.125, "bar20", 20.125), instruction = "", purpose = "")
    private val draft = SetDraft.seed(step, 1, null)
    private fun record(source: Session, result: SetResult) = SessionReducer.apply(source,
        Action("validate", source.id, ActionKind.VALIDATE, clock.wall + 1000, clock.mono + 1000, clock.boot, result))

    @Test fun fractionalRepetitionsRangesNegationsTrailingNumbersAndExcessPrecisionRefuseTheEntirePhrase() {
        val source = SessionReducer.start("source", Plan("plan", "Saisie synthétique", "strength", listOf(step)), clock.wall, clock)
        val refused = listOf("7.5 répétitions", "7,5 répétitions", "7.5 à 60 kg", "7,5 à 60 kg",
            "7.5 reps à 60 kg", "8 à 50,0625 kg", "8 à 50.0625 kg", "8 à 60 kg pas 70",
            "pas 8 à 60 kg", "8 à 60 kg, pas RPE 7", "8 à 60 kg, RPE 7,5 pas 8",
            "8 à 60 kg, RPE 7 à 8", "8 à 60 kg, RIR 1-2", "8 à 60 kg, RPE 7,5, RIR 2",
            "8 à 60 kg, RIR 2, RPE 7,5", "8 à 60 kg, RPE 7,5, RPE 8",
            "8 à 60 kg, repos 1 min 30 s", "8 à 60 kg, repos 1 min, 30 s",
            "8 à 60 kg, repos 1:30", "8 à 60 kg, repos 1 min, repos 30 s",
            "8 à 60 kg, durée 30 s", "8 à 60 kg, distance 30 m", "8 à 60 livres",
            "8 à 60 kg au total", "8 à 60 kg par main", "8 à 60 kg, RIR 2.0", "8 à 60 kg, RPE -7,5",
            "8 à 60 kg, repos -30 s", "8 à 60 kg, repos 1,001 min", "8 à 60 kg, RPE 7,5, inconnu 3")
        refused.forEach { text ->
            assertNull(text, SetResultPhrase.preview(draft, text))
            assertEquals(55.125, draft.load.kg!!, 0.0); assertEquals(8, draft.reps)
            assertNull(draft.rpe); assertNull(draft.realRest)
            assertTrue(source.actual.isEmpty())
        }
        assertEquals(step, source.plan.steps.single())
    }

    @Test fun acceptedFractionsReachTheReducerExactlyAndNeverChooseAnotherPhysicalConvention() {
        for (load in listOf(step.load, Load(LoadKind.PAIR, 12.125, "pair"),
            Load(LoadKind.ADDED_UNKNOWN_TARE, 7.125, "support"), Load(LoadKind.MACHINE, 12.125, "machine"))) {
            val physical = step.copy(load = load, perSide = load.kind == LoadKind.PAIR)
            val original = SetDraft.seed(physical, 1, null)
            val next = requireNotNull(SetResultPhrase.preview(original, "7 à 60,125 kg, RPE 7,255, repos 1,5 min"))
            assertEquals(load.copy(kg = 60.125), next.load)
            assertEquals(physical.perSide, next.perSide)
            assertNull(next.seconds); assertNull(next.distanceM); assertNull(next.rir)
            assertEquals(90, next.realRest)
            val review = SetResultPhrase.reviewFr(next).joinToString("\n")
            assertTrue(review.contains("60,125 kg")); assertTrue(review.contains("7,255"))
            val result = requireNotNull(next.build("actual", clock.wall + 1000))
            val source = SessionReducer.start("source", Plan("plan", "Saisie synthétique", "strength", listOf(physical)), clock.wall, clock)
            assertTrue(source.actual.isEmpty())
            val saved = record(source, result)
            assertEquals(listOf(result), saved.actual)
            assertEquals(60.125, saved.actual.single().load.kg!!, 0.0)
            assertEquals(7.255, saved.actual.single().rpe!!, 0.0)
            assertEquals(physical.load.tare, saved.actual.single().load.tare)
            assertEquals(physical.load.kind, saved.actual.single().load.kind)
        }
        val unknown = SetDraft.seed(step.copy(load = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "bar20")), 1, null)
        assertNull(SetResultPhrase.preview(unknown, "7 à 60,125 kg"))
        assertNull(unknown.load.kg); assertNull(unknown.load.tare)
    }

    @Test fun aCompositeDurationIsNeverReadAsItsSecondsSuffixWhileExplicitDecimalMinutesConvertExactly() {
        val timed = step.copy(exercise = "run", reps = null, seconds = 180, distanceM = 1000.0, load = Load(LoadKind.BODYWEIGHT))
        val source = SetDraft.seed(timed, 1, null)
        for (text in listOf("1 min 30 s", "durée 1 min 30 s", "1min30s", "durée 1 min, 30 s",
            "durée 1 min, durée 30 s", "durée 1:30", "durée 1 min 30", "durée 1 m 30 s", "durée 30 s puis 1 min"))
            assertNull(text, SetResultPhrase.preview(source, text))
        val minutes = requireNotNull(SetResultPhrase.preview(source, "durée 1,5 min, distance 0,5 km, RPE 7,5"))
        val seconds = requireNotNull(SetResultPhrase.preview(source, "durée 90 s, distance 500 m, RPE 7,5"))
        assertEquals(minutes, seconds)
        assertEquals(90, minutes.seconds); assertEquals(500.0, minutes.distanceM!!, 0.0)
        assertNull(minutes.realRest); assertNull(minutes.rir)
        val saved = record(SessionReducer.start("timed", Plan("timed-plan", "Saisie chronométrée", "running", listOf(timed)), clock.wall, clock),
            requireNotNull(minutes.build("timed-actual", clock.wall + 1000)))
        assertEquals(90, saved.actual.single().seconds)
        assertEquals(500.0, saved.actual.single().distanceM!!, 0.0)
        assertNull(saved.actual.single().realRest)
    }

    @Test fun refusingFourDecimalPhraseDoesNotRoundItAndExplicitCorrectionKeepsTheHumanFractionAndIdentity() {
        assertNull(SetResultPhrase.preview(draft, "7 à 50,0625 kg, RPE 7,5"))
        val original = requireNotNull(draft.withReps(7).withRpe(7.5).build("actual", clock.wall + 1000))
        val saved = record(SessionReducer.start("source", Plan("plan", "Saisie synthétique", "strength", listOf(step)), clock.wall, clock), original)
        val seed = SetDraft.correcting(step, original)
        val exact = requireNotNull(SetCorrection.prepare(seed, SetCorrection.load(seed, "50,0625")))
        val corrected = SessionReducer.apply(saved, Action("correct", saved.id, ActionKind.EDIT_RESULT,
            clock.wall + 2000, clock.mono + 2000, clock.boot, exact, original.id))
        assertEquals(original.copy(load = original.load.copy(kg = 50.0625)), corrected.actual.single())
        assertEquals(original.id, exact.id); assertEquals(original.at, exact.at)
        assertEquals(20.125, exact.load.tare!!, 0.0)
        assertTrue(SetResultPhrase.reviewFr(SetDraft.correcting(step, exact)).any { it.contains("50,0625 kg") })
    }
}
