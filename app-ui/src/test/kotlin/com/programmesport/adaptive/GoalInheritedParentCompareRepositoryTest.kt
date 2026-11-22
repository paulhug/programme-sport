package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class GoalInheritedParentCompareRepositoryTest {
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val parent = GoalProgram("parent", "Programme source", defaultPriority = 1.5,
        defaultDeadline = Instant.parse("2030-07-14T13:14:15.123Z").toEpochMilli(), created = 10, modified = 20)
    private val source = Goal("goal", "Objectif source", null, "weight", 75.0, "kg", 0.5, null,
        GoalStatus.ACTIVE, 10, 20, baseline = 80.0, baselineAt = 11, lowerIsBetter = true,
        programId = parent.id, inheritProgramPriority = true, inheritProgramDeadline = true)
    private val other = source.copy(id = "exception", name = "Exception conservée", priority = 1.0,
        inheritProgramPriority = false, inheritProgramDeadline = false, deadline = now + 86_400_000L)
    private fun test(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
            repo.saveGoalProgram(parent, listOf(source, other), mapOf(source.id to null, other.id to null))
            block(repo)
        } finally { db.close() }
    }
    private suspend fun refuses(action: suspend () -> Unit) {
        try { action(); fail("Le contexte affiché doit être comparé dans la même transaction") }
        catch (_: IllegalArgumentException) { }
    }
    @Test fun concurrentParentChangeCannotBeSilentlyRebasedEvenWhenTheGoalHeadDidNotChange() = test { repo ->
        val fresh = parent.copy(defaultPriority = 1.0, modified = 30)
        repo.editGoalProgram(parent, fresh, listOf(source, other), emptyList())
        val before = repo.current()
        val proposal = source.copy(name = "Brouillon périmé", modified = 40)
        refuses { repo.saveGoal(source, proposal, expectedProgram = parent) }
        assertEquals(before, repo.current())
        repo.saveGoal(source, proposal, expectedProgram = fresh)
        val state = Snapshot(repo.current(), true)
        assertEquals(proposal, state.goals.single { it.id == source.id })
        assertEquals(fresh, state.goalPrograms.single())
        assertEquals(other, state.goals.single { it.id == other.id })
    }
    @Test fun explicitRemovalOfAnInheritedDateWithRawNullChangesOnlyTheFlagAndHasRealUndo() = test { repo ->
        val draft = GoalInheritedMetadataDraft(source, parent, ZoneOffset.UTC)
        draft.clearDeadline()
        val value = draft.apply(source.copy(modified = 30))
        assertNull(source.deadline)
        assertNull(value.deadline)
        assertFalse(value.inheritProgramDeadline)
        val beforeParent = repo.current().single { it.kind == "goal_program" }
        val undo = repo.saveGoal(source, value, expectedProgram = parent)
        assertEquals(beforeParent, repo.current().single { it.kind == "goal_program" })
        assertEquals(other, Snapshot(repo.current(), true).goals.single { it.id == other.id })
        assertEquals(source.copy(inheritProgramDeadline = false, modified = 30), Snapshot(repo.current(), true).goals.single { it.id == source.id })
        repo.undoJournalChange(undo)
        assertEquals(source, Snapshot(repo.current(), true).goals.single { it.id == source.id })
        assertEquals(other, Snapshot(repo.current(), true).goals.single { it.id == other.id })
    }
    @Test fun parentGuardDoesNotReplaceTheExistingRawGoalGuard() = test { repo ->
        val current = source.copy(baseline = 79.0, modified = 30)
        repo.saveGoal(source, current, expectedProgram = parent)
        val before = repo.current()
        refuses { repo.saveGoal(source, source.copy(name = "Ancienne source", modified = 40), expectedProgram = parent) }
        assertEquals(before, repo.current())
        assertEquals(current, Snapshot(before, true).goals.single { it.id == source.id })
    }
    @Test fun inheritedRawNullExtensionUsesP4AndParentRacesCannotBeQuietlyRebased() = test { repo ->
        val metadata = GoalInheritedMetadataDraft(source, parent, ZoneOffset.UTC)
        metadata.editDeadline("15/07/2030")
        val deadline = requireNotNull(metadata.apply(source).deadline)
        val review = repo.prepareGoalDeadlineExtension(source.id, deadline, expectedGoal = source,
            expectedProgram = parent, guardExpectedProgram = true)
        assertEquals(2, review.changes(ZoneOffset.UTC).size)
        val changedParent = parent.copy(defaultPriority = 1.0, modified = 30)
        repo.editGoalProgram(parent, changedParent, listOf(source, other), emptyList())
        val before = repo.current()
        val oldGateway = AssistantGateway()
        refuses { repo.confirmAction(review, oldGateway, oldGateway.approveReviewed(review.request, false)) }
        refuses { repo.prepareGoalDeadlineExtension(source.id, deadline, expectedGoal = source,
            expectedProgram = parent, guardExpectedProgram = true) }
        assertEquals(before, repo.current())
        val fresh = repo.prepareGoalDeadlineExtension(source.id, deadline, expectedGoal = source,
            expectedProgram = changedParent, guardExpectedProgram = true)
        assertEquals(before, repo.current())
        val gateway = AssistantGateway()
        repo.confirmAction(fresh, gateway, gateway.approveReviewed(fresh.request, false))
        val state = Snapshot(repo.current(), true)
        val saved = state.goals.single { it.id == source.id }
        assertEquals(source.copy(deadline = deadline, inheritProgramDeadline = false, modified = saved.modified), saved)
        assertTrue(saved.inheritProgramPriority)
        assertEquals(changedParent, state.goalPrograms.single())
        assertEquals(other, state.goals.single { it.id == other.id })
    }
    @Test fun invalidPriorityIsRefusedWithoutNormalisingOrWritingAnything() = test { repo ->
        val before = repo.current()
        refuses { repo.saveGoal(source, source.copy(priority = 2.0, modified = 30), expectedProgram = parent) }
        assertEquals(before, repo.current())
        assertEquals(source, Snapshot(before, true).goals.single { it.id == source.id })
    }
}
