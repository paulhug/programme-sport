package com.programmesport

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class AssistantEntityChoicePresentationTest {
    private val at = Instant.parse("2026-11-13T23:30:00Z").toEpochMilli()
    private val zone = ZoneId.of("Europe/Paris")
    private fun goal(id: String, target: Double) = Goal(id, "Mon cap", "strength", "reps", target,
        "répétitions", 1.0, at, GoalStatus.ACTIVE, at, at)
    private fun option(g: Goal) = AssistantEntityClarification.Option(AssistantEntityClarification.Kind.GOAL, g.id, g.name)
    private fun world(goals: List<Goal>, programs: List<GoalProgram> = emptyList(), health: Boolean = false): AssistantWorld {
        val settings = Settings(assistantHealthAccess = health)
        return AssistantWorld(ContentPack.load(), Input(emptyList(), goals, emptyList(), emptyList(), settings),
            goals, programs, settings = settings, now = at, zone = zone)
    }

    @Test fun sameNamedChoicesShowTheirOwnTargetAndCivilDateWithoutExposingIds() {
        val a = goal("private-id-a", 10.0)
        val b = goal("private-id-b", 20.0).copy(status = GoalStatus.PAUSED)
        val state = world(listOf(a, b))
        val first = AssistantEntityChoicePresentation.read(option(a), state, true)!!
        val second = AssistantEntityChoicePresentation.read(option(b), state, true)!!
        assertEquals(first.titleFr, second.titleFr)
        assertTrue(first.detailFr.contains("Cible : 10 répétitions"))
        assertTrue(second.detailFr.contains("Cible : 20 répétitions"))
        assertTrue(second.detailFr.contains("En pause"))
        assertTrue(first.detailFr.contains("Échéance : 14/11/2026"))
        assertFalse((first.toString() + second).contains("private-id"))
    }

    @Test fun staleRenamedMissingAndHealthExcludedChoicesNeverBorrowAnotherEntity() {
        val a = goal("a", 10.0)
        assertNull(AssistantEntityChoicePresentation.read(option(a), world(listOf(a)), false))
        assertNull(AssistantEntityChoicePresentation.read(option(a), world(listOf(a.copy(name = "Renommé"))), true))
        assertNull(AssistantEntityChoicePresentation.read(option(a), world(listOf(a.copy(id = "homonym"))), true))
        val body = a.copy(metric = "weight", unit = "kg", target = 75.0)
        assertNull(AssistantEntityChoicePresentation.read(option(body), world(listOf(body)), true))
        assertNotNull(AssistantEntityChoicePresentation.read(option(body), world(listOf(body), health = true), true))
    }

    @Test fun aCompositeNeverTurnsItsTechnicalScalarIntoAVisibleTarget() {
        val parent = GoalProgram("parent-id", "Préparation", defaultDeadline = at, created = at, modified = at)
        val ambition = goal("ambition-id", 1.0).copy(metric = "free", unit = "", programId = parent.id,
            inheritProgramDeadline = true, deadline = null)
        val label = AssistantEntityChoicePresentation.read(option(ambition), world(listOf(ambition), listOf(parent)), true)!!
        assertTrue(label.detailFr.startsWith("Ambition"))
        assertFalse(label.detailFr.contains("Cible :"))
        assertTrue(label.detailFr.contains("Échéance commune : 14/11/2026"))
        assertTrue(label.detailFr.contains("Programme : Préparation"))
    }

    @Test fun programmesKeepTheirOwnLifecycleAndPrivateChildrenRemainExcluded() {
        val program = GoalProgram("internal-program-id", "Mon programme", status = GoalProgramStatus.ARCHIVED,
            created = at, modified = at)
        val option = AssistantEntityClarification.Option(AssistantEntityClarification.Kind.PROGRAM, program.id, program.title)
        val label = AssistantEntityChoicePresentation.read(option, world(emptyList(), listOf(program)), true)!!
        assertTrue(label.detailFr.contains("Archivé"))
        assertFalse(label.toString().contains(program.id))
        val body = goal("body", 75.0).copy(metric = "weight", unit = "kg", programId = program.id)
        assertNull(AssistantEntityChoicePresentation.read(option, world(listOf(body), listOf(program)), true))
    }
}
