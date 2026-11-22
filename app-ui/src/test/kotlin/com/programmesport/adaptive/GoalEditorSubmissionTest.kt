package com.programmesport.adaptive

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class GoalEditorSubmissionTest {
    private val goal = Goal("g", "Source exacte", null, "weight", 75.0, "kg", 1.0, null,
        GoalStatus.ACTIVE, 10, 20, baseline = 80.0, baselineAt = 11, lowerIsBetter = true)
    private val parent = GoalProgram("p", "Parent exact", created = 10, modified = 20)
    @Test fun queuedDoubleGestureCanCreateOnlyOnePendingSubmission() {
        val submissions = GoalEditorSubmission()
        val first = requireNotNull(submissions.begin(null, null, goal))
        assertNull(submissions.begin(null, null, goal))
        assertSame(first, submissions.pending)
        submissions.accept(first)
        assertSame(first, submissions.accepted)
        assertNull(submissions.begin(null, null, goal))
        assertFalse(submissions.fail(first))
    }
    @Test fun failedAttemptCanRetryTheSameGoalIdentityButOldFailureOrSuccessCannotSettleTheRetry() {
        val submissions = GoalEditorSubmission()
        val first = requireNotNull(submissions.begin(null, null, goal))
        assertTrue(submissions.fail(first))
        val retry = requireNotNull(submissions.begin(null, null, goal.copy(name = "Brouillon gardé")))
        assertEquals(first.value.id, retry.value.id)
        assertNotEquals(first.id, retry.id)
        submissions.accept(first)
        assertFalse(submissions.fail(first))
        assertSame(retry, submissions.pending)
        assertNull(submissions.accepted)
        submissions.accept(retry)
        assertSame(retry, submissions.accepted)
    }
    @Test fun editingCannotChangeItsIdentityOrCreationTimeAndKeepsTheCompleteParentSource() {
        val submissions = GoalEditorSubmission()
        val attached = goal.copy(programId = parent.id)
        assertThrows(IllegalArgumentException::class.java) { submissions.begin(attached, parent, attached.copy(id = "other")) }
        assertThrows(IllegalArgumentException::class.java) { submissions.begin(attached, parent, attached.copy(created = 11)) }
        assertNull(submissions.pending)
        val ticket = requireNotNull(submissions.begin(attached, parent, attached.copy(name = "Relu", modified = 30)))
        assertSame(attached, ticket.source)
        assertSame(parent, ticket.parent)
        assertEquals("Relu", ticket.value.name)
    }
    @Test fun rotationOrAWorldUpdateCannotReloadOrReplaceTheSourceOfAnInFlightSubmission() {
        val attached = goal.copy(programId = parent.id)
        val holder = GoalEditorContinuity(attached, parent)
        val ticket = requireNotNull(holder.submissions.begin(attached, parent, attached.copy(name = "Envoi")))
        val fresh = attached.copy(name = "Source concurrente")
        holder.observe(fresh, parent.copy(title = "Nouveau parent"))
        holder.reload(fresh, null)
        assertEquals(attached, holder.source)
        assertEquals(parent, holder.parent)
        assertFalse(holder.conflict)
        assertSame(ticket, holder.submissions.pending)
        assertTrue(holder.submissions.fail(ticket))
        holder.observe(fresh, parent)
        assertTrue(holder.conflict)
        holder.reload(fresh, parent)
        assertEquals(fresh, holder.source)
        assertNull(holder.submissions.accepted)
    }
}
