package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class GoalProgramEditAtomicRepositoryTest {
    private val program = GoalProgram("program", "Programme source", defaultPriority = 1.0, created = 10, modified = 20,
        goalOrder = listOf("first", "second"))
    private val first = Goal("first", "Premier", null, "weight", 75.0, "kg", 0.5, null,
        GoalStatus.ACTIVE, 10, 20, baseline = 80.0, baselineAt = 11, lowerIsBetter = true,
        programId = program.id, inheritProgramPriority = true)
    private val second = first.copy(id = "second", name = "Second", priority = 1.5, inheritProgramPriority = false)
    private fun test(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db, java.time.Clock.fixed(java.time.Instant.parse("2026-11-13T12:00:00Z"), java.time.ZoneOffset.UTC))
            repo.saveGoalProgram(program, listOf(first, second), mapOf(first.id to null, second.id to null))
            block(repo)
        } finally { db.close() }
    }
    private suspend fun refuses(action: suspend () -> Unit) {
        try { action(); fail("Une partie d’un ancien brouillon ne doit pas être enregistrée") }
        catch (_: IllegalArgumentException) { }
    }
    @Test fun concurrentChildChangeRejectsProgramMetadataAndEveryOtherChildTogether() = test { repo ->
        val fresh = first.copy(baseline = 78.0) // Same id and modified timestamp.
        repo.saveGoal(first, fresh)
        val before = repo.current()
        refuses { repo.editGoalProgram(program, program.copy(title = "Titre périmé", modified = 30),
            listOf(first, second), listOf(second.copy(priority = 1.0, modified = 30))) }
        assertEquals(before, repo.current())
        val state = Snapshot(before, true)
        assertEquals(program, state.goalPrograms.single())
        assertEquals(fresh, state.goals.single { it.id == first.id })
        assertEquals(second, state.goals.single { it.id == second.id })
    }
    @Test fun aNewMemberWithoutAnyProgramRevisionInvalidatesApplyToAll() = test { repo ->
        val added = first.copy(id = "new-child", name = "Ajout concurrent")
        repo.saveGoal(null, added) // Deliberately no program write.
        val before = repo.current()
        refuses { repo.editGoalProgram(program, program.copy(defaultPriority = 1.5, modified = 30),
            listOf(first, second), listOf(first.copy(inheritProgramPriority = true, modified = 30), second.copy(inheritProgramPriority = true, modified = 30))) }
        assertEquals(before, repo.current())
        assertEquals(setOf(first.id, second.id, added.id), Snapshot(before, true).goals.map { it.id }.toSet())
    }
    @Test fun twoProgramsRacingForOneFreeGoalCanAttachItOnlyOnceWithoutChangingTheLoser() = test { repo ->
        val other = GoalProgram("other-program", "Autre programme", created = 10, modified = 20)
        repo.saveGoalProgram(other, emptyList(), emptyMap())
        val free = first.copy(id = "free", programId = null, inheritProgramPriority = false)
        repo.saveGoal(null, free)
        val attempts = coroutineScope {
            listOf(program to listOf(first, second), other to emptyList()).map { (p, children) -> async {
                runCatching { repo.editGoalProgram(p, p.copy(goalOrder = p.goalOrder + free.id, modified = 30),
                    children + free, listOf(GoalPrograms.attach(p, free, 30))) }
            } }.map { it.await() }
        }
        assertEquals(1, attempts.count { it.isSuccess })
        val state = Snapshot(repo.current(), true)
        val attached = state.goals.single { it.id == free.id }
        val winner = state.goalPrograms.single { it.id == attached.programId }
        assertTrue(free.id in winner.goalOrder)
        val loser = state.goalPrograms.single { it.id != winner.id }
        assertEquals(if (loser.id == program.id) program else other, loser)
        assertEquals(free.copy(programId = winner.id, inheritProgramPriority = true, inheritProgramDeadline = true, modified = 30), attached)
    }
    @Test fun detachmentAndUndoPreserveTheGoalItsFactsOtherMembersAndEventProvenance() = test { repo ->
        repo.put("goal_program", program.id, Codec.json.encodeToString(program), program.modified, source = "import", sourceId = "synthetic-program-origin")
        repo.put("goal", first.id, Codec.json.encodeToString(first), first.modified, source = "import", sourceId = "synthetic-goal-origin")
        val before = repo.current()
        val originalGoalHead = before.single { it.kind == "goal" && it.entity == first.id }
        val originalProgramHead = before.single { it.kind == "goal_program" && it.entity == program.id }
        val draft = GoalProgramEditDraft(program, listOf(first, second), ProgramEditKind.DETACH, setOf(first.id))
        draft.detachment(30)
        val review = requireNotNull(draft.review)
        val undo = repo.editGoalProgram(program, review.program, draft.expectedGoals, review.goals)
        val state = Snapshot(repo.current(), true)
        val detached = state.goals.single { it.id == first.id }
        assertEquals(first.copy(programId = null, inheritProgramPriority = false, inheritProgramDeadline = false, modified = 30), detached)
        assertEquals(second, state.goals.single { it.id == second.id })
        val afterHead = repo.current().single { it.kind == "goal" && it.entity == first.id }
        assertEquals(originalGoalHead.source, afterHead.source)
        assertEquals(originalGoalHead.sourceId, afterHead.sourceId)
        val programHead = repo.current().single { it.kind == "goal_program" && it.entity == program.id }
        assertEquals(originalProgramHead.source, programHead.source)
        assertEquals(originalProgramHead.sourceId, programHead.sourceId)
        repo.undoJournalChange(undo)
        val restored = Snapshot(repo.current(), true)
        assertEquals(program, restored.goalPrograms.single())
        assertEquals(setOf(first, second), restored.goals.toSet())
        assertEquals(before.filter { it.kind !in setOf("goal", "goal_program") }, repo.current().filter { it.kind !in setOf("goal", "goal_program") })
    }
    @Test fun staleStatusCannotOverwriteNewMetadataAndSuccessfulPauseNeverRewritesChildren() = test { repo ->
        val renamed = program.copy(title = "Titre actualisé", modified = 30)
        repo.editGoalProgram(program, renamed, listOf(first, second), emptyList())
        val before = repo.current()
        refuses { repo.setGoalProgramStatus(program, GoalProgramStatus.PAUSED) }
        assertEquals(before, repo.current())
        repo.setGoalProgramStatus(renamed, GoalProgramStatus.PAUSED)
        val after = repo.current()
        assertEquals(before.filter { it.kind == "goal" }, after.filter { it.kind == "goal" })
        assertEquals("Titre actualisé", Snapshot(after, true).goalPrograms.single().title)
        assertEquals(GoalProgramStatus.PAUSED, Snapshot(after, true).goalPrograms.single().status)
    }
    @Test fun unrelatedProgramFactsDoNotInvalidateAnExactLocalReview() = test { repo ->
        val outside = first.copy(id = "unrelated", programId = null)
        repo.saveGoal(null, outside)
        repo.saveGoal(outside, outside.copy(baseline = 77.0, modified = 40))
        val revised = program.copy(description = "Modification locale relue", modified = 50)
        repo.editGoalProgram(program, revised, listOf(first, second), emptyList())
        val state = Snapshot(repo.current(), true)
        assertEquals(revised, state.goalPrograms.single())
        assertEquals(listOf(first, second).toSet(), state.goals.filter { it.programId == program.id }.toSet())
        assertEquals(77.0, state.goals.single { it.id == outside.id }.baseline)
    }
}
