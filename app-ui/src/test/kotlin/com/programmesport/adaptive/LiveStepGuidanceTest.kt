package com.programmesport.adaptive

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class LiveStepGuidanceTest {
    private val exercise = Exercise("synthetic-guided", "Geste synthétique", "Synthetic", emptyList(), "strength", emptySet(),
        emptyMap(), emptyMap(), setOf("bar"), Technique(
            "Installation exacte du catalogue.", "Exécution exacte du catalogue.", "Respiration exacte du catalogue.",
            "Erreur exacte du catalogue.", "Arrêt exact du catalogue.", "Apprentissage accompagné.", "Variante du catalogue.",
            steps = listOf("Premier geste du catalogue.", "Second geste du catalogue."),
            checks = listOf("Point de contrôle du catalogue."), counting = "Une répétition compte après le retour complet."))
    private val pack = ContentPack.load().copy(exercises = listOf(exercise),
        equipment = listOf(Equipment("bar", "Barre du catalogue", LoadKind.BAR_TOTAL, tare = 20.0, confirmed = true)))
    private val warm = Step("warm", exercise.id, Block.WARMUP, 1, reps = 5, load = Load(LoadKind.BODYWEIGHT), rest = 15,
        instruction = "Préparation du plan", purpose = "Préparation")
    private val work = Step("work", exercise.id, Block.MAIN, 3, reps = 8,
        load = Load(LoadKind.BAR_TOTAL, 40.0, "bar", 20.0), rest = 120, dependsOn = setOf(warm.id),
        instruction = "Consigne du plan", purpose = "Travail du plan")
    private val plan = Plan("plan", "Séance synthétique", "strength", listOf(warm, work))
    private val session = SessionReducer.start("session", plan, 1_000)

    @Test fun catalogueTechniqueCountingCoachingAndLoadConventionRemainExact() {
        val guide = LiveStepGuidance.of(pack, session).getValue(work.id)
        assertEquals(listOf(exercise.technique.setup), guide.sheet.setup)
        assertEquals(exercise.technique.steps, guide.sheet.execution)
        assertEquals(exercise.technique.counting, guide.sheet.countingFr)
        assertEquals(exercise.technique.breathing, guide.sheet.breathingFr)
        assertNotNull(guide.sheet.coachedFr)
        assertEquals("Barre du catalogue", guide.equipmentFr)
        assertTrue(guide.prescription.loadFr.contains("40 kg au total, barre comprise"))
        assertTrue(guide.prerequisitesFr.single().contains("à terminer avant cette étape"))
        assertTrue(guide.recoveryFr.first().contains("2 min"))
        assertFalse(guide.recoveryFr.first().contains("15 s"))
        val question = requireNotNull(LiveStepGuidance.resolve(pack, session, guide.question(TrainingExplanationTopic.MOVEMENT)))
        assertEquals(AssistantContextSelection("exercise", exercise.id, reading = "technique"), question.selection)
    }

    @Test fun anUnvalidatedDraftNeverReceivesASetContextOrAnInventedLoad() {
        val unknown = session.copy(plan = plan.copy(steps = listOf(work.copy(
            load = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "bar"), dependsOn = emptySet()))))
        val guide = LiveStepGuidance.of(pack, unknown).getValue(work.id)
        assertFalse(guide.prescription.loadFr.contains("0 kg"))
        assertNull(LiveStepGuidance.resolve(pack, unknown, guide.question(TrainingExplanationTopic.RECORDED_SET, "unvalidated-draft")))
        val question = requireNotNull(LiveStepGuidance.resolve(pack, unknown, guide.question(TrainingExplanationTopic.PLANNED_LOAD)))
        assertEquals(AssistantContextSelection("session", session.id, reading = "step:${work.id}"), question.selection)
        assertFalse(question.prompt.contains("40"))
        assertFalse(question.prompt.contains("120"))
    }

    @Test fun aStoredSetUsesItsExactParentAndCannotBeBorrowedByAnotherStep() {
        val record = SetResult("record", work.id, exercise.id, Block.MAIN, 1, 1_100, work.load, reps = 7, rpe = 9.0)
        val performed = session.copy(actual = listOf(record), done = setOf(warm.id), current = work.id, stage = Stage.REST)
        val guide = LiveStepGuidance.of(pack, performed).getValue(work.id)
        val question = requireNotNull(LiveStepGuidance.resolve(pack, performed,
            guide.question(TrainingExplanationTopic.RECORDED_SET, record.id)))
        assertEquals(AssistantContextSelection("set", "${session.id}/${record.id}", reading = "set-load"), question.selection)
        val other = LiveStepGuidance.of(pack, performed).getValue(warm.id)
        assertNull(LiveStepGuidance.resolve(pack, performed, other.question(TrainingExplanationTopic.RECORDED_SET, record.id)))
        assertEquals(listOf(record), performed.actual)
    }

    @Test fun advancingOrAdaptingRetiresTheOldExplanationInsteadOfSelectingAnotherExercise() {
        val old = LiveStepGuidance.of(pack, session).getValue(warm.id).question(TrainingExplanationTopic.MOVEMENT)
        val replacedPayload = session.copy(plan = plan.copy(name = "Autre contenu sous les mêmes identités"))
        assertEquals(SessionRevision.of(session), SessionRevision.of(replacedPayload))
        assertNull(LiveStepGuidance.resolve(pack, replacedPayload, old))
        val advanced = session.copy(done = setOf(warm.id), current = work.id, stage = Stage.WORK, actions = setOf("ready"))
        assertNull(LiveStepGuidance.resolve(pack, advanced, old))
        val current = LiveStepGuidance.of(pack, advanced).getValue(work.id)
        assertTrue(current.prerequisitesFr.single().contains("réalisée"))
        val replacement = work.copy(id = "replacement", dependsOn = emptySet(), reps = 6)
        val adapted = advanced.copy(plan = plan.copy(steps = listOf(warm, work, replacement)), current = replacement.id,
            retired = setOf(work.id), actions = advanced.actions + "adaptation")
        assertNull(LiveStepGuidance.resolve(pack, adapted, current.question(TrainingExplanationTopic.PLANNED_LOAD)))
        val new = LiveStepGuidance.of(pack, adapted).getValue(replacement.id)
        assertEquals("step:${replacement.id}", LiveStepGuidance.resolve(pack, adapted,
            new.question(TrainingExplanationTopic.PLANNED_LOAD))!!.selection!!.reading)
        assertEquals(advanced.actual, adapted.actual)
    }
}
