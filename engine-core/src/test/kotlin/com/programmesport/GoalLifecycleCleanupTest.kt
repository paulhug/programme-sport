package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * « Ne laisser aucun élément fantôme ailleurs dans l'app » : chaque endroit qui détient une
 * référence à un objectif ou à un programme a son cas ici.
 */
class GoalLifecycleCleanupTest {

    private fun goal(id: String, program: String? = null, status: GoalStatus = GoalStatus.ACTIVE) =
        Goal(id, "Objectif $id", null, "custom_progress", null, "", 1.0, null, status, 1L, 1L,
            programId = program)

    private fun program(id: String, order: List<String> = emptyList()) =
        GoalProgram(id, "Programme $id", created = 1L, modified = 1L, goalOrder = order)

    @Test fun `deleting a goal removes it from its program order`() {
        val cleanup = GoalLifecycle.deletingGoal("g2", listOf(program("p1", listOf("g1", "g2", "g3"))), null, 99L)
        val rewritten = cleanup.programs.single()
        assertEquals(listOf("g1", "g3"), rewritten.goalOrder)
        assertEquals(99L, rewritten.modified)
    }

    @Test fun `a program that never held the goal is not rewritten`() {
        val cleanup = GoalLifecycle.deletingGoal("g9", listOf(program("p1", listOf("g1"))), null, 99L)
        assertTrue(cleanup.programs.isEmpty())
    }

    @Test fun `deleting a goal drops it from the coach selection`() {
        val cleanup = GoalLifecycle.deletingGoal("g2", emptyList(), setOf("g1", "g2"), 99L)
        assertEquals(setOf("g1"), cleanup.focusedGoalIds)
    }

    @Test fun `an implicit coach selection stays implicit`() {
        // `null` veut dire « tous les objectifs actifs ». Le matérialiser figerait la
        // sélection au contenu du jour, ce que l'utilisateur n'a jamais demandé.
        assertNull(GoalLifecycle.deletingGoal("g2", emptyList(), null, 99L).focusedGoalIds)
    }

    @Test fun `deleting a program detaches its goals instead of hiding them`() {
        // Sans ce détachement, GoalPrograms.trainingGoals masque un objectif dont le
        // programme est introuvable : l'objectif existe encore mais n'apparaît plus nulle part.
        val goals = listOf(goal("g1", "p1"), goal("g2", "p1"), goal("g3"))
        val cleanup = GoalLifecycle.deletingProgram("p1", goals, 99L)
        assertEquals(listOf("g1", "g2"), cleanup.goals.map { it.id })
        cleanup.goals.forEach {
            assertNull(it.programId)
            assertFalse(it.inheritProgramPriority)
            assertFalse(it.inheritProgramDeadline)
        }
        val after = goals.map { g -> cleanup.goals.firstOrNull { it.id == g.id } ?: g }
        assertEquals(3, GoalPrograms.trainingGoals(emptyList(), after).size)
    }

    @Test fun `a detached goal becomes visible again in the training view`() {
        val goals = listOf(goal("g1", "p1"))
        // Avant nettoyage : le programme a disparu, l'objectif est introuvable.
        assertEquals(0, GoalPrograms.trainingGoals(emptyList(), goals).size)
        val cleanup = GoalLifecycle.deletingProgram("p1", goals, 99L)
        assertEquals(1, GoalPrograms.trainingGoals(emptyList(), cleanup.goals).size)
    }

    @Test fun `archiving a goal removes it from the coach selection but keeps it`() {
        val (archived, cleanup) = GoalLifecycle.archivingGoal(goal("g1"), setOf("g1", "g2"), 99L)
        assertEquals(GoalStatus.ARCHIVED, archived.status)
        assertEquals(setOf("g2"), cleanup.focusedGoalIds)
        assertEquals(GoalStatus.ACTIVE, GoalLifecycle.reactivating(archived, 100L).status)
    }

    @Test fun `archiving a program is reversible`() {
        val archived = GoalLifecycle.archivingProgram(program("p1"), 99L)
        assertEquals(GoalProgramStatus.ARCHIVED, archived.status)
        assertEquals(GoalProgramStatus.ACTIVE, GoalLifecycle.reactivating(archived, 100L).status)
    }

    @Test fun `the deletion sentence names the program a goal belongs to`() {
        val text = GoalLifecycle.deletionConsequences(goal("g1", "p1"), listOf(program("p1")))
        assertTrue(text.contains("Programme p1"))
        assertTrue(text.contains("conservé"))
        assertTrue(text.contains("ne peut pas être annulée"))
    }

    @Test fun `a program deletion sentence does not deny the undo its banner offers`() {
        val text = GoalLifecycle.deletionConsequences(program("p1"), emptyList())
        assertFalse(text.contains("ne peut pas être annulée"))
        assertTrue(text.contains("« Annuler »"))
    }

    @Test fun `the deletion sentence counts the goals a program would release`() {
        val goals = listOf(goal("g1", "p1"), goal("g2", "p1"))
        assertTrue(GoalLifecycle.deletionConsequences(program("p1"), goals).contains("2 objectifs"))
        assertTrue(GoalLifecycle.deletionConsequences(program("p1"), listOf(goal("g1", "p1"))).contains("Son objectif"))
        assertTrue(GoalLifecycle.deletionConsequences(program("p1"), emptyList()).contains("aucun objectif"))
    }
}
