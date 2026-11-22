package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class ProgramLifecycleSourceRepositoryTest {
    private val parent = GoalProgram("parent", "SYNTHETIC programme", status = GoalProgramStatus.PAUSED,
        defaultPriority = 1.5, defaultDeadline = null, created = 10, modified = 20)
    private val child = Goal("active", "SYNTHETIC actif", null, "weight", 70.0, "kg", 0.5, 1_000,
        GoalStatus.ACTIVE, 10, 20, programId = parent.id, inheritProgramPriority = true, inheritProgramDeadline = true)
    private val children = listOf(child, child.copy(id = "paused", status = GoalStatus.PAUSED),
        child.copy(id = "complete", status = GoalStatus.COMPLETE), child.copy(id = "archived", status = GoalStatus.ARCHIVED))
    private fun test(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try { block(Repository(db)) } finally { db.close() }
    }
    private suspend fun seed(repo: Repository) {
        repo.put("goal_program", parent.id, Codec.json.encodeToString(parent), parent.created,
            source = "import", sourceId = "SYNTHETIC-programme-source")
        children.forEach { repo.put("goal", it.id, Codec.json.encodeToString(it), it.created,
            source = "import", sourceId = "SYNTHETIC-${it.id}") }
    }
    @Test fun resumeChangesOnlyTheExactParentAndUndoDoesNotRewriteChildStatesOrInventCurrentLevels() = test { repo ->
        seed(repo)
        val before = repo.current()
        val receipt = repo.setGoalProgramStatus(parent, GoalProgramStatus.ACTIVE)
        val after = repo.current(); val state = Snapshot(after, true)
        assertEquals(before.filter { it.kind == "goal" }, after.filter { it.kind == "goal" })
        assertEquals(children.toSet(), state.goals.toSet())
        assertEquals(setOf(child.id), Coach.focusedGoals(state.input(ContentPack.load())).map { it.id }.toSet())
        assertTrue(state.activities.isEmpty()); assertTrue(state.tests.isEmpty()); assertTrue(state.sessions.isEmpty())
        val parentHead = after.single { it.kind == "goal_program" }
        assertEquals("import", parentHead.source); assertEquals("SYNTHETIC-programme-source", parentHead.sourceId)
        assertNull(GoalListMetadata.read(state.goals, state.goalPrograms).first().deadline)
        repo.undoJournalChange(receipt)
        val restored = Snapshot(repo.current(), true)
        assertEquals(parent, restored.goalPrograms.single()); assertEquals(children.toSet(), restored.goals.toSet())
        assertTrue(Coach.focusedGoals(restored.input(ContentPack.load())).isEmpty())
    }
    @Test fun changedParentCannotReceiveAnOldPauseAndAnExplicitResumeNeverResurrectsADeletedParent() = test { repo ->
        seed(repo)
        val renamed = parent.copy(title = "SYNTHETIC titre actuel", modified = 30)
        repo.editGoalProgram(parent, renamed, children, emptyList())
        val current = repo.current()
        try { repo.setGoalProgramStatus(parent, GoalProgramStatus.ACTIVE); fail("Old parent source must refuse") }
        catch (_: IllegalArgumentException) { }
        assertEquals(current, repo.current())
        repo.deleteGoalProgram(parent.id)
        val deleted = repo.current()
        try { repo.setGoalProgramStatus(renamed, GoalProgramStatus.ACTIVE); fail("A removed parent must stay absent") }
        catch (_: IllegalArgumentException) { }
        assertEquals(deleted, repo.current())
        assertTrue(Snapshot(deleted, true).goalPrograms.isEmpty())
    }
    @Test fun parentEffectNeverClaimsToResumeTheOwnPausedCompleteOrArchivedChildren() {
        assertTrue(ProgramLifecyclePresentation.participation(parent, child).contains("Propositions suspendues"))
        assertTrue(ProgramLifecyclePresentation.participation(parent.copy(status = GoalProgramStatus.ACTIVE), children[1]).contains("ne le réactive pas"))
        assertTrue(ProgramLifecyclePresentation.participation(parent, children[2]).contains("marqué atteint"))
        assertTrue(ProgramLifecyclePresentation.participation(parent, children[3]).contains("archivé"))
        assertEquals(1, ProgramLifecyclePresentation.eligibleChildren(parent, children))
        assertTrue(ProgramLifecyclePresentation.programEffect(parent, children).contains("1 objectif"))
    }
    @Test fun lateGenerationFencesRollBackStatusAndDeletionAndTheRealDeleteUndoRestoresExactSources() = test { repo ->
        seed(repo)
        val before = repo.current()
        var statusChecks = 0
        try {
            repo.setGoalProgramStatus(parent, GoalProgramStatus.ACTIVE) {
                if (++statusChecks == 2) throw IllegalArgumentException("SYNTHETIC generation changed")
            }
            fail("Late status fence must refuse")
        } catch (_: IllegalArgumentException) { }
        assertEquals(before, repo.current())
        var deleteChecks = 0
        try {
            repo.deleteGoalProgram(parent) {
                if (++deleteChecks == 2) throw IllegalArgumentException("SYNTHETIC generation changed")
            }
            fail("Late delete fence must refuse")
        } catch (_: IllegalArgumentException) { }
        assertEquals(before, repo.current())
        val undo = repo.deleteGoalProgram(parent)
        val removed = repo.current(); val state = Snapshot(removed, true)
        assertTrue(state.goalPrograms.isEmpty())
        assertEquals(children.map { it.id }.toSet(), state.goals.map { it.id }.toSet())
        assertTrue(state.goals.all { it.programId == null })
        children.forEach { child ->
            assertEquals(child.status, state.goals.single { it.id == child.id }.status)
            val original = before.single { it.kind == "goal" && it.entity == child.id }
            val current = removed.single { it.kind == "goal" && it.entity == child.id }
            assertEquals(original.source, current.source); assertEquals(original.sourceId, current.sourceId)
        }
        repo.undoJournalChange(undo)
        val restored = Snapshot(repo.current(), true)
        assertEquals(parent, restored.goalPrograms.single()); assertEquals(children.toSet(), restored.goals.toSet())
        assertTrue(restored.activities.isEmpty()); assertTrue(restored.tests.isEmpty())
        before.forEach { original ->
            val current = repo.current().single { it.kind == original.kind && it.entity == original.entity }
            assertEquals(original.payload, current.payload); assertEquals(original.source, current.source); assertEquals(original.sourceId, current.sourceId)
        }
    }

}
