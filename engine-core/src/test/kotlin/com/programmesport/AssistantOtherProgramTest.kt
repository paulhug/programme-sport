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

    @Test fun illnessFatigueAndAvailabilityGetAnActionInsteadOfNoConnection() {
        val w = AssistantTestProfile.world()
        assertEquals(AssistantActions.REST_TODAY, AssistantTurnPlanner.plan("je suis malade cette semaine", w, emptyList()).actions.first().kind)
        assertEquals(AssistantActions.REST_TODAY, AssistantTurnPlanner.plan("je suis crevé, j'ai mal dormi", w, emptyList()).actions.first().kind)
        assertEquals(AssistantActions.OPEN_WEEKLY_BUDGET, AssistantTurnPlanner.plan("je n'ai que mardi et samedi", w, emptyList()).actions.single().kind)
        for (text in listOf("j'ai la crève", "j'ai une gastro depuis hier", "je suis enrhumée", "j'ai de la fièvre"))
            assertEquals(text, AssistantActions.REST_TODAY, AssistantTurnPlanner.plan(text, w, emptyList()).actions.first().kind)
        for (text in listOf("je suis naze", "je me sens à plat", "pas en forme aujourd'hui", "je suis HS", "je suis complètement vanné"))
            assertEquals(text, AssistantActions.REST_TODAY, AssistantTurnPlanner.plan(text, w, emptyList()).actions.first().kind)
        // Une douleur dans la même phrase garde son triage.
        assertTrue(AssistantTurnPlanner.plan("je suis fatigué et j'ai mal au genou", w, emptyList()).actions.none { it.kind == AssistantActions.REST_TODAY })
    }
}
