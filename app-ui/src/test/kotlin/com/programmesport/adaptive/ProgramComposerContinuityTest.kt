package com.programmesport.adaptive

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class ProgramComposerContinuityTest {
    private val goal = Goal("g", "Repère exact", null, "weight", 75.0, "kg", 1.0, null,
        GoalStatus.ACTIVE, 10, 20, baseline = 80.0, baselineAt = 11, lowerIsBetter = true,
        notes = "Source à conserver")
    private fun program(draft: ProgramComposerContinuity) = GoalProgram(draft.id, "Programme relu",
        created = draft.created, modified = draft.created, goalOrder = draft.rows.map { it.value.id })

    @Test fun doubleEditorAcceptanceAndOldDismissCannotReplaceTheNextObjective() {
        val draft = ProgramComposerContinuity()
        val first = requireNotNull(draft.open(null))
        assertTrue(draft.accept(first, goal, true))
        assertFalse(draft.accept(first, goal.copy(id = "duplicate"), true))
        val second = requireNotNull(draft.open(null))
        assertFalse(draft.cancel(first))
        assertEquals(second, draft.editor)
        assertTrue(draft.accept(second, goal.copy(id = "next"), true))
        assertEquals(listOf("g", "next"), draft.rows.map { it.value.id })
    }

    @Test fun editingKeepsExactAttachmentSourceAndCannotOverwriteAnotherDraftRevision() {
        val draft = ProgramComposerContinuity()
        assertTrue(draft.attach(goal))
        val displayed = draft.rows.single().value
        val lease = requireNotNull(draft.open(displayed))
        draft.replace(listOf(displayed.copy(notes = "Autre modification du brouillon")))
        assertFalse(draft.accept(lease, displayed.copy(target = 70.0), false))
        assertEquals("Autre modification du brouillon", draft.rows.single().value.notes)
        assertEquals(goal, draft.rows.single().source)
        assertTrue(draft.cancel(lease))
    }

    @Test fun oneFrozenSubmissionAndOneIdentitySurviveFailureAndLateCallbacks() {
        val draft = ProgramComposerContinuity()
        draft.attach(goal)
        val first = requireNotNull(draft.begin(program(draft), listOf(goal)))
        assertNull(draft.begin(program(draft), listOf(goal)))
        draft.replace(emptyList())
        assertEquals(first.goals, draft.rows.map { it.value })
        assertNull(draft.open(null))
        draft.fail(first, "Hors ligne")
        val retry = requireNotNull(draft.begin(program(draft), listOf(goal)))
        assertEquals(first.program.id, retry.program.id)
        assertEquals(first.program.created, retry.program.created)
        draft.complete(first)
        draft.fail(first, "Erreur tardive")
        assertNull(draft.committed)
        assertEquals(retry, draft.pending)
        draft.complete(retry)
        draft.complete(retry)
        assertEquals(retry, draft.committed)
        assertNull(draft.begin(program(draft), listOf(goal)))
        assertEquals(goal, retry.expected[goal.id])
    }

    @Test fun sourceUpdateWithSameTimestampOrDeletionBlocksWholeProgramWithoutDroppingRows() {
        val draft = ProgramComposerContinuity()
        draft.attach(goal)
        val before = draft.rows
        assertNull(draft.begin(program(draft), listOf(goal.copy(baseline = 79.0))))
        assertNull(draft.begin(program(draft), emptyList()))
        assertEquals(before, draft.rows)
        assertNotNull(draft.error)
        draft.replace(emptyList()) // Explicitly remove then reattach, preserving the new complete source.
        val current = goal.copy(baseline = 79.0)
        assertTrue(draft.attach(current))
        val ticket = requireNotNull(draft.begin(program(draft), listOf(current)))
        assertEquals(current, ticket.expected[goal.id])
        assertEquals(79.0, ticket.goals.single().baseline!!, 0.0)
    }

    @Test fun attachingACompositeKeepsOneIdentityAllProtocolChoicesAndProvenance() {
        val composite = goal.copy(id = "ambition-12345678-1234-1234-1234-123456789abc",
            name = "25 tractions, améliorer mon grip et passer de 5:55/km à 5:05/km",
            metric = "free", target = null,
            ambitionConfiguration = AmbitionConfiguration(
                "25 tractions, améliorer mon grip et passer de 5:55/km à 5:05/km", "test", "a".repeat(64),
                listOf(AmbitionProtocolChoice("a0/muscle.grip_endurance", "hang_max", "1",
                    mapOf("grip" to "pronation", "load" to "bodyweight")))))
        val draft = ProgramComposerContinuity()
        assertTrue(draft.attach(composite))
        assertFalse(draft.attach(composite))
        assertFalse(draft.attach(goal.copy(programId = "another-program")))
        val ticket = requireNotNull(draft.begin(program(draft), listOf(composite)))
        assertEquals(listOf(composite.id), ticket.program.goalOrder)
        assertEquals(composite, ticket.expected[composite.id])
        val attached = ticket.goals.single()
        assertEquals(composite.copy(programId = draft.id, modified = attached.modified), attached)
        assertEquals(composite.ambitionConfiguration, attached.ambitionConfiguration)
    }
}
