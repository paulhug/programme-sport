package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class AssistantAppInventoryTest {
    @Test fun readsCurrentProgramsIncludingPausedWithoutProposingWrites() {
        val world = AssistantTestProfile.world().copy(programs = listOf(
            GoalProgram("fixture", "Préparation montagne", status = GoalProgramStatus.PAUSED, created = 1, modified = 1)))
        for (question in listOf("Quels sont mes programmes ?", "Montre-moi mes programmes enregistrés")) {
            val result = AssistantTurnPlanner.plan(question, world)
            assertTrue(result.facts.any { it.contains("Préparation montagne · en pause") })
            assertTrue(result.proposal.intents.isEmpty())
            assertTrue(result.actions.isEmpty())
        }
        val deleted = AssistantTurnPlanner.plan("Liste mes programmes", world.copy(programs = emptyList()))
        assertTrue(deleted.facts.contains("Programmes enregistrés : 0."))
        assertFalse(deleted.facts.any { it.contains("Préparation montagne") })
    }

    @Test fun inventoryDoesNotInterceptCreationOrMedicalQuestions() {
        val world = AssistantTestProfile.world()
        for (question in listOf("Crée un programme", "Quels objectifs me conseilles-tu ?", "J’ai mal à la poitrine")) {
            assertNull(AssistantAppInventory.read(question, world))
        }
        val goals = AssistantAppInventory.read("Quels sont mes objectifs ?", world)!!
        assertTrue(goals.first().contains(world.goals.size.toString()))
        world.goals.take(20).forEach { goal -> assertTrue(goals.any { it.contains(goal.name) }) }
    }
}
