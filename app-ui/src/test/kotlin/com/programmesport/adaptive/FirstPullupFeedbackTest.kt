package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import org.junit.Assert.*
import org.junit.Test

/** Fixtures synthétiques ; les critères viennent du vrai BenchmarkPlanning/WorkReference. */
class FirstPullupFeedbackTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val input = Input(emptyList(), emptyList(), emptyList(), pack.equipment.map { it.copy(confirmed = true) }, Settings())
    private val plan = FirstAssessment.build(pack, input, now - 60_000,
        FirstAssessment.GripWidth(FirstAssessment.GripCategory.WIDER), FirstAssessment.DeclaredTechnique(true)).plan!!
    private val step = plan.steps.first { it.block == Block.MAIN }
    private fun session(rest: Int = 120, technique: Boolean? = true) =
        SessionReducer.start("reference", plan, now - 60_000).copy(
            finished = now, stage = Stage.COMPLETE,
            actual = (1..2).map { ordinal -> SetResult("r$ordinal", step.id, "pullup", Block.MAIN, ordinal,
                now - 1000, step.load, reps = 2, rir = 3, techniqueOk = technique, realRest = rest) })
    private fun facts(s: Session) = input.copy(activities = listOf(SessionReducer.activity(s, "UTC")))

    @Test fun completeEasyActualSetsAreRetainedByTheRealGate() {
        val s = session()
        val reading = FirstPullupFeedback.read(pack, facts(s), s, now)
        assertEquals(4, reading.repetitions)
        assertTrue(reading.retained)
        assertEquals(s.started + 7L * 86_400_000, reading.until)
        assertNotNull(BenchmarkPlanning(pack, now).reference(pack.tests.first { it.id == "pullup_max" }, facts(s)))
    }
    @Test fun prolongedRestExplainsTheExactEngineRefusalWithoutDeletingRepetitions() {
        val s = session(rest = 121)
        val reading = FirstPullupFeedback.read(pack, facts(s), s, now)
        assertFalse(reading.retained)
        assertEquals(4, reading.repetitions)
        assertTrue(reading.reasons.contains("Repos réel supérieur au repos prescrit : conditions différentes."))
        assertNull(reading.until)
    }
    @Test fun historicalUnknownTechniqueIsReadableAndNeverAssumedStrict() {
        val original = session(technique = null)
        val s = Codec.json.decodeFromString<Session>(Codec.json.encodeToString(original))
        val reading = FirstPullupFeedback.read(pack, facts(s), s, now)
        assertFalse(reading.retained)
        assertTrue(s.actual.all { it.techniqueOk == null })
        assertTrue(reading.reasons.contains("Technique maîtrisée à confirmer sur chaque série."))
        assertEquals(Origin.MANUAL, facts(s).activities.single().sources.single().origin)
    }
    @Test fun incompleteDoseAndMissingReserveAreNotAReference() {
        val s = session().let { it.copy(actual = listOf(it.actual.first().copy(reps = 1, rir = null))) }
        val reading = FirstPullupFeedback.read(pack, facts(s), s, now)
        assertFalse(reading.retained)
        assertEquals(1, reading.repetitions)
        assertTrue(reading.reasons.contains("Toutes les séries de travail prévues ne sont pas renseignées."))
        assertTrue(reading.reasons.contains("RIR réel manquant sur au moins une série."))
    }
    @Test fun reopenedUnfinishedSessionCannotCreateAnActivityOrAResult() {
        val s = SessionReducer.start("unfinished", plan, now)
        val reopened = Codec.json.decodeFromString<Session>(Codec.json.encodeToString(s))
        val reading = FirstPullupFeedback.read(pack, input, reopened, now)
        assertFalse(reading.retained)
        assertEquals(0, reading.repetitions)
        assertTrue(reopened.actual.isEmpty())
        assertNull(reopened.finished)
        assertTrue(input.activities.isEmpty())
    }
    @Test fun referenceExpiresAtSevenDaysWithoutRewritingItsProvenance() {
        val s = session()
        val facts = facts(s)
        val reading = FirstPullupFeedback.read(pack, facts, s, s.started + 7L * 86_400_000)
        assertFalse(reading.retained)
        assertTrue(reading.reasons.any { it.contains("moins de 7 jours") })
        assertEquals("séance guidée", facts.activities.single().sources.single().name)
    }
    @Test fun pullupInstructionsMustNotRequireCentimetresForOrdinaryGripDescription() {
        val hint = pack.tests.first { it.id == "pullup_max" }.guided!!.conditionsHint
        assertTrue(hint.contains("facultatifs"))
        assertFalse(hint.contains("largeur de prise en cm"))
        assertTrue(plan.steps.any { it.block == Block.WARMUP })
        assertTrue(plan.steps.any { it.block == Block.COOLDOWN })
        assertTrue(plan.steps.none { it.hard })
    }
}
