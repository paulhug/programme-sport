package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class GoalProgramEditDraftContinuityTest {
    private val p = GoalProgram("p", "Destination", defaultPriority = 1.0, created = 10, modified = 20, goalOrder = listOf("g"))
    private val goal = Goal("g", "Repère", null, "weight", 75.0, "kg", 0.5, null, GoalStatus.ACTIVE, 10, 20,
        baseline = 80.0, baselineAt = 11, lowerIsBetter = true, programId = p.id)
    private fun snapshot(program: GoalProgram = p, goals: List<Goal> = listOf(goal)) = Snapshot(
        listOf(Entry("program-event", program.id, "goal_program", 20, 20, "UTC", Codec.json.encodeToString(program))) +
            goals.map { Entry("goal-event-${it.id}", it.id, "goal", 20, 20, "UTC", Codec.json.encodeToString(it)) }, true)

    @Test fun applyToAllFreezesWholeMembershipAndAChildWithSameModifiedCannotBeSilentlyRebased() {
        val draft = GoalProgramEditDraft(p, listOf(goal))
        draft.defaults(p.copy(defaultPriority = 1.5, modified = 30), true, false, 30)
        val review = requireNotNull(draft.review)
        assertTrue(draft.matches(snapshot()))
        assertFalse(draft.matches(snapshot(goals = listOf(goal.copy(baseline = 79.0)))))
        assertFalse(draft.matches(snapshot(goals = listOf(goal, goal.copy(id = "added")))))
        assertEquals(listOf(goal), draft.expectedGoals)
        assertSame(review, draft.review)
        assertEquals(goal.baseline, review.goals.single().baseline)
        assertEquals(goal.copy(inheritProgramPriority = true, modified = 30), review.goals.single())
    }
    @Test fun incompleteBatchSelectionCannotYieldAPartialReviewOrReload() {
        val draft = GoalProgramEditDraft(p, listOf(goal), ProgramEditKind.BATCH, setOf(goal.id, "missing"))
        val changed = GoalPrograms.bulkEdit(listOf(goal), draft.selected, 30, priority = 1.5, editPriority = true)
        assertThrows(IllegalArgumentException::class.java) { draft.batch(changed, 30) }
        assertNull(draft.review)
        assertNull(draft.reloaded(snapshot()))
        assertEquals(goal, draft.expectedGoals.single())
    }
    @Test fun externalAttachmentIsAnExactSourceAndReloadNeverStealsAnAlreadyAttachedGoal() {
        val free = goal.copy(id = "free", programId = null)
        val draft = GoalProgramEditDraft(p, listOf(goal), ProgramEditKind.ATTACH, external = free)
        draft.attachment(30)
        assertTrue(draft.matches(snapshot(goals = listOf(goal, free))))
        assertFalse(draft.matches(snapshot(goals = listOf(goal, free.copy(baseline = 78.0)))))
        assertNull(draft.reloaded(snapshot(goals = listOf(goal, free.copy(programId = "another-program")))))
        assertEquals(setOf(goal, free), draft.expectedGoals.toSet())
        val result = requireNotNull(draft.review).goals.single()
        assertEquals(free.copy(programId = p.id, inheritProgramPriority = true, inheritProgramDeadline = true, modified = 30), result)
        assertEquals(listOf(goal.id, free.id), draft.review!!.program.goalOrder)
    }
    @Test fun metadataOnlyReviewWritesNoChildAndExplicitReloadDoesNotChangeTheOldDraft() {
        val draft = GoalProgramEditDraft(p, listOf(goal))
        draft.defaults(p.copy(description = "Brouillon", modified = 30), false, false, 30)
        assertTrue(draft.review!!.goals.isEmpty())
        val newProgram = p.copy(description = "Nouvelle source", modified = 40)
        val changed = goal.copy(baseline = 79.0)
        val fresh = requireNotNull(draft.reloaded(snapshot(newProgram, listOf(changed))))
        assertEquals(p, draft.source)
        assertEquals("Brouillon", draft.review!!.program.description)
        assertEquals(newProgram, fresh.source)
        assertEquals(listOf(changed), fresh.expectedGoals)
        assertNull(fresh.review)
    }
}
