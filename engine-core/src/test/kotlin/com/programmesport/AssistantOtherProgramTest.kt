package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/** V1.1 lot 1 : une demande de programme hors course n'obtient plus « quelle distance, en combien de temps ? ». */
class AssistantOtherProgramTest {
    private val world = AssistantTestProfile.world(goals = emptyList(), pain = emptyList())

    @Test fun strengthAndWeightLossProgramsOpenTheAmbitionWorkshop() {
        for (text in listOf("Fais-moi un programme de musculation", "Prépare-moi un programme pour perdre du poids",
                "Je veux un plan pour faire 140 kg au développé couché")) {
            val plan = AssistantTurnPlanner.plan(text, world, emptyList())
            assertFalse(text, plan.fallback.contains("quelle distance"))
            assertEquals(text, AssistantActions.OPEN_AMBITION, plan.actions.singleOrNull()?.kind)
            assertEquals(text, text, plan.actions.single().target)
        }
    }

    @Test fun runningPlanWithoutGoalStillAsksDistanceAndTime() {
        val plan = AssistantTurnPlanner.plan("Fais-moi un plan pour courir un 10 km", world, emptyList())
        assertTrue(plan.actions.none { it.kind == AssistantActions.OPEN_AMBITION })
    }
}
