package com.programmesport

import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class AssistantOnDemandIntegrationTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val facts = OnDemandLocalFacts()
    private val world = AssistantWorld(pack, SessionOnDemandBridge.input(pack, facts), emptyList(),
        now = now, zone = ZoneId.of("UTC"))

    private fun previous(plan: AssistantTurnPlan, text: String) = listOf(AssistantTurn(
        id = "t", conversation = "c", at = now, userText = text, answer = plan.fallback,
        model = "moteur", actions = plan.actions,
    ))

    @Test fun completeRequestProducesAnEnginePrescriptionAndAnAction() {
        val result = AssistantTurnPlanner.plan("Je veux une séance de musculation de 45 minutes sans matériel", world)
        assertTrue(result.facts.any { it.contains("Séance calculée par le moteur") })
        val action = result.actions.single { it.kind == AssistantActions.OPEN_ON_DEMAND }
        val state = AssistantOnDemand.decode(action.target)!!
        assertEquals(SessionKind.STRENGTH, state.kind)
        assertEquals(45, state.minutes)
        assertEquals(false, state.fullEquipment)
        assertTrue(facts.activities.isEmpty())
    }

    @Test fun explicitChangesReplaceTheOldRequestWithoutAnotherConfirmationLoop() {
        val text = "Je veux une séance de musculation de 45 minutes en salle équipée"
        val first = AssistantTurnPlanner.plan(text, world)
        val next = AssistantTurnPlanner.plan("Finalement 20 minutes de mobilité sans matériel", world, previous(first, text))
        val state = AssistantOnDemand.decode(next.actions.single().target)!!
        assertEquals(SessionKind.MOBILITY, state.kind)
        assertEquals(20, state.minutes)
        assertEquals(false, state.fullEquipment)
        assertFalse(state.gymSetup)
        assertTrue(next.facts.any { it.contains("20 min demandées") })
    }

    @Test fun generalQuestionsAndNewPainKeepTheirExistingRoutes() {
        assertNull(AssistantOnDemand.plan("Je veux comprendre une séance de musculation", world, emptyList()))
        assertNull(AssistantOnDemand.plan("Je veux une séance mais j’ai mal à l’épaule", world, emptyList()))
        assertNull(AssistantOnDemand.plan("Quel temps fait-il ?", world, emptyList()))
    }

    @Test fun anInvalidNewDurationDoesNotReuseThePreviousFortyFiveMinutes() {
        val text = "Je veux une séance de musculation de 45 minutes"
        val first = AssistantTurnPlanner.plan(text, world)
        val next = AssistantTurnPlanner.plan("Finalement 5 minutes", world, previous(first, text))
        assertEquals(5, AssistantOnDemand.decode(next.actions.single().target)!!.minutes)
        assertFalse(next.facts.any { it.contains("Séance calculée par le moteur") })
    }
    @Test fun upperBodyDumbbellsWithoutSessionWordReachesEngine() {
        val text = "Je veux travailler le haut du corps avec des haltères pendant 45 minutes"
        val result = AssistantTurnPlanner.plan(text, world)
        val state = AssistantOnDemand.decode(result.actions.single { it.kind == AssistantActions.OPEN_ON_DEMAND }.target)!!
        assertEquals(SessionFocus.UPPER_BODY, state.focus)
        assertEquals(setOf("dumbbells"), state.sessionEquipment)
        assertEquals(45, state.minutes)
        assertTrue(result.facts.joinToString().contains("Séance calculée par le moteur"))
        assertNull(AssistantOnDemand.plan("Pourquoi travailler le haut du corps avec des haltères ?", world, emptyList()))
    }
}
