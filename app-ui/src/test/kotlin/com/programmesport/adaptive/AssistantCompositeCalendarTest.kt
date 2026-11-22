package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.programme.ProgramSheet
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class AssistantCompositeCalendarTest {
    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    private val text = "Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; 25 tractions (actuellement 6) ; échéance le 20/03/2027"
    private fun goal() = Goal("composite", text, null, "free", null, "", 1.0, null, GoalStatus.ACTIVE, now - 1, now - 1)
    private fun world(goal: Goal, programs: List<GoalProgram> = emptyList()): AssistantWorld {
        val settings = Settings(timeZoneId = zone.id)
        val effective = GoalPrograms.trainingGoals(programs, listOf(goal))
        return AssistantWorld(pack, Input(emptyList(), effective, emptyList(), pack.equipment, settings), listOf(goal),
            programs = programs, settings = settings, now = now, zone = zone)
    }
    private fun resolve(goal: Goal, world: AssistantWorld) = requireNotNull(
        AssistantCompositeTarget.resolve("Modifie ma cible développé couché à 150 kg", goal, 150.0, world))

    @Test fun explicitlyAbsentCanonicalDeadlineNeverRevivesTheHistoricalDateInThePhrase() {
        val raw = goal().copy(inheritProgramDeadline = false)
        val result = resolve(raw, world(raw))
        val intent = result.intent as AssistantExecutableIntent.CompositeTarget
        assertEquals(raw, intent.expected)
        assertNull(intent.expected.deadline)
        assertEquals(ProgramSheet.read(raw, today, pack.exercises, zone).goals.single { it.exercise == "bench" }, intent.selection.goal)
        assertTrue(result.facts.any { it.startsWith("Aucune échéance effective") })
        assertTrue(result.facts.any { it.contains("2027-03-20") }) // cited history remains visible, never operative
    }

    @Test fun selectionUsesInheritedCalendarAndPriorityButCasRetainsTheExactRawGoal() {
        val parent = GoalProgram("parent", "Programme", defaultPriority = 1.5,
            defaultDeadline = LocalDate.of(2027, 12, 1).atStartOfDay(zone).toInstant().toEpochMilli(), created = now, modified = now)
        val raw = goal().copy(programId = parent.id, inheritProgramDeadline = true, inheritProgramPriority = true)
        val w = world(raw, listOf(parent))
        val result = resolve(raw, w)
        val intent = result.intent as AssistantExecutableIntent.CompositeTarget
        assertEquals(raw, intent.expected)
        assertEquals(1.0, intent.expected.priority, 0.0)
        assertNull(intent.expected.deadline)
        assertEquals(1.5, w.input.goals.single().priority, 0.0)
        assertEquals(ProgramSheet.read(w.input.goals.single(), today, pack.exercises, zone).goals.single { it.exercise == "bench" }, intent.selection.goal)
        assertTrue(result.facts.any { it.contains("héritée du programme") })
    }

    @Test fun pausedParentCannotBeBypassedByTheRawGoalOrACoherentLookingInputCopy() {
        val parent = GoalProgram("parent", "Programme", status = GoalProgramStatus.PAUSED, created = now, modified = now)
        val raw = goal().copy(programId = parent.id)
        val w = world(raw, listOf(parent))
        assertTrue(w.input.goals.isEmpty())
        assertNull(resolve(raw, w).intent)
        assertNull(resolve(raw, w.copy(input = w.input.copy(goals = listOf(raw)))).intent)
    }

    @Test fun missingOrStaleEffectiveInputRequiresCanonicalRereadingRatherThanRawFallback() {
        val raw = goal()
        val w = world(raw)
        assertNull(resolve(raw, w.copy(input = w.input.copy(goals = emptyList()))).intent)
        assertNull(resolve(raw, w.copy(input = w.input.copy(goals = listOf(raw.copy(priority = 1.5))))).intent)
    }
}
