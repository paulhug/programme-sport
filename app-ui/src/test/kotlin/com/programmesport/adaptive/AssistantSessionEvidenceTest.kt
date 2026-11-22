package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.pedagogy.EssentialGuides
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class AssistantSessionEvidenceTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T08:00:00Z").toEpochMilli()
    private val plan = pack.templates.first { it.id == "foundation" }
    private val target = plan.steps.first { it.block == Block.MAIN }
    private val corrected = SetResult("corrected-result", target.id, target.exercise, target.block, 1, now - 1_000,
        Load(LoadKind.PAIR, 12.5, equipment = "dumbbells"), reps = 9, rir = 2, rpe = 8.0,
        realRest = 97, techniqueOk = true, context = "pain")
    private val session = SessionReducer.start("session", plan, now - 10_000).copy(
        stage = Stage.ABORTED, finished = now, actual = listOf(corrected),
        corrections = listOf(SessionCorrection("correction-action", "replace_set", now, corrected.id)))
    private val reader = AssistantSessionEvidence(AssistantObjectReader { _, _ ->
        ObjectReading("Séance", "facts", emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
    })
    private fun world(health: Boolean) = AssistantWorld(pack,
        Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings(assistantHealthAccess = health), sessions = listOf(session)),
        emptyList(), settings = Settings(assistantHealthAccess = health), now = now, zone = ZoneId.of("Europe/Paris"))

    @Test fun selectedSessionUsesTheCorrectedCanonicalResultAndPreservesLoadConventionAndEffort() {
        val evidence = reader.read(AssistantContextSelection("session", session.id), world(true))!!
        val actual = evidence.facts.single { it.startsWith("Réalisé —") }
        assertTrue(actual, actual.contains("9 répétitions"))
        assertFalse(actual, actual.contains("8 répétitions"))
        assertTrue(actual, actual.contains("2 × 12,5 kg (12,5 kg/main)"))
        assertTrue(actual, actual.contains("RPE 8/10 déclaré"))
        assertTrue(actual, actual.contains("2 répétitions en réserve déclarées"))
        assertTrue(actual, actual.contains("repos réel 97 s"))
        assertTrue(evidence.text, evidence.text.contains("1 correction enregistrée"))
        assertTrue(evidence.text, evidence.text.contains(ActivityFacts.sentenceFr(SessionReducer.activity(session, "Europe/Paris").state)))
        assertTrue(evidence.entities.contains("set:${session.id}/${corrected.id}"))
        assertTrue(evidence.facts.any { it.contains("Contraintes prises en compte") && it.contains("douleur déclarée") })
    }

    @Test fun disabledHealthAccessWithholdsSetContextsWithoutHidingTheActualSportResult() {
        val evidence = reader.read(AssistantContextSelection("session", session.id), world(false))!!
        assertFalse(evidence.text, evidence.text.contains("douleur déclarée"))
        assertFalse(evidence.text, evidence.text.contains("maladie déclarée"))
        assertTrue(evidence.facts.any { it.startsWith("Réalisé —") && it.contains("9 répétitions") })
        assertTrue(evidence.limits.contains("Les contextes Santé des séries ne sont pas transmis."))
        assertNull(reader.read(AssistantContextSelection("session", "missing"), world(false)))
    }

    @Test fun retiredStepIsReadAsHistoricalAndASetSelectorResolvesItsExactParent() {
        val retired = session.copy(retired = setOf(target.id))
        val sourceWorld = world(false).copy(input = world(false).input.copy(sessions = listOf(retired)))
        val evidence = reader.read(AssistantContextSelection("session", session.id, reading = "step:${target.id}"), sourceWorld)!!
        assertTrue(evidence.text, evidence.text.contains("prescription historique retirée"))
        assertTrue(evidence.text, evidence.text.contains("ne doit pas être appliquée comme prochaine étape"))
        assertTrue(evidence.text, evidence.text.contains("Repos prévu : ${target.rest} s"))
        assertEquals(1, evidence.facts.count { it.startsWith("Réalisé —") })
        assertNull(reader.read(AssistantContextSelection("session", session.id, reading = "step:missing"), sourceWorld))
        val set = reader.read(AssistantContextSelection("set", "${session.id}/${corrected.id}"), sourceWorld)!!
        assertEquals(1, set.facts.count { it.startsWith("Réalisé —") })
        assertTrue(set.entities.contains("set:${session.id}/${corrected.id}"))
        assertNull(reader.read(AssistantContextSelection("set", "${session.id}/missing"), sourceWorld))
    }

    @Test fun techniqueComesFromTheEmbeddedGuideAndNeverFromAnUnrelatedProgressCard() {
        val exercise = pack.exercises.single { it.id == target.exercise }
        val evidence = reader.read(AssistantContextSelection("exercise", exercise.id, reading = "technique"), world(false))!!
        val expected = EssentialGuides.of(exercise.id)?.execution?.firstOrNull() ?: exercise.technique.execution
        assertTrue(evidence.text, evidence.text.contains(expected))
        assertEquals("technique", evidence.shape)
        assertTrue(evidence.figures.isEmpty())
        assertEquals(listOf("exercise:${exercise.id}"), evidence.entities)
        assertNull(reader.read(AssistantContextSelection("exercise", "missing", reading = "technique"), world(false)))
    }
}
