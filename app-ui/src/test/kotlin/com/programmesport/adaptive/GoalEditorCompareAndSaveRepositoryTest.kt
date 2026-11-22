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
class GoalEditorCompareAndSaveRepositoryTest {
    private val goal = Goal("editing-goal", "Objectif existant", null, "weight", 75.0, "kg", 1.0,
        null, GoalStatus.ACTIVE, 10, 20, baseline = 80.0, baselineAt = 11, lowerIsBetter = true)
    private fun test(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try { block(Repository(db, java.time.Clock.fixed(java.time.Instant.parse("2026-11-13T12:00:00Z"), java.time.ZoneOffset.UTC))) } finally { db.close() }
    }
    private suspend fun refuses(block: suspend () -> Unit) {
        try { block(); fail("Une source périmée ne doit jamais être enregistrée") }
        catch (_: IllegalArgumentException) { }
    }
    @Test fun twoEditorsOfTheSameHeadCanCommitOnlyOneActualChange() = test { repo ->
        repo.saveGoal(null, goal)
        val results = coroutineScope {
            listOf(goal.copy(name = "Premier", modified = 30), goal.copy(name = "Second", modified = 40)).map { next ->
                async { runCatching { repo.saveGoal(goal, next) } }
            }.map { it.await() }
        }
        assertEquals(1, results.count { it.isSuccess })
        val stored = Snapshot(repo.current(), true).goals.single()
        assertTrue(stored.name in setOf("Premier", "Second"))
        assertEquals(goal.baseline, stored.baseline)
        assertEquals(goal.created, stored.created)
    }
    @Test fun sameTimestampDifferentPayloadIsNotTheOriginalSourceAndRefusalAddsNoEvent() = test { repo ->
        repo.saveGoal(null, goal)
        val fresh = goal.copy(baseline = 78.5) // SAME modified, id, target.
        repo.saveGoal(goal, fresh)
        val before = repo.current()
        refuses { repo.saveGoal(goal, goal.copy(name = "Ancien brouillon", modified = 50)) }
        assertEquals(before, repo.current())
        assertEquals(fresh, Snapshot(repo.current(), true).goals.single())
    }
    @Test fun doubleCreationAndDeletedParentNeverRecreateAnIdentity() = test { repo ->
        repo.saveGoal(null, goal)
        var before = repo.current()
        refuses { repo.saveGoal(null, goal.copy(modified = 30)) }
        assertEquals(before, repo.current())
        repo.deleteGoal(goal.id)
        before = repo.current()
        refuses { repo.saveGoal(goal, goal.copy(name = "Édition après suppression", modified = 40)) }
        refuses { repo.saveGoal(null, goal.copy(modified = 50)) }
        assertEquals(before, repo.current())
        assertTrue(Snapshot(before, true).goals.isEmpty())
    }
    @Test fun editingCannotChangeIdentityOrCreationTime() = test { repo ->
        repo.saveGoal(null, goal)
        val before = repo.current()
        refuses { repo.saveGoal(goal, goal.copy(id = "replacement-id", modified = 30)) }
        refuses { repo.saveGoal(goal, goal.copy(created = 9, modified = 30)) }
        assertEquals(before, repo.current())
        assertEquals(goal, Snapshot(before, true).goals.single())
    }
    @Test fun updateAndUndoKeepExactImportedProvenanceAndNoOtherGoalChanges() = test { repo ->
        repo.put("goal", goal.id, Codec.json.encodeToString(goal), goal.modified, source = "import", sourceId = "synthetic-origin")
        val other = goal.copy(id = "other", name = "Autre")
        repo.saveGoal(null, other)
        val previous = repo.current().single { it.kind == "goal" && it.entity == goal.id }
        val next = goal.copy(target = 74.0, modified = 50)
        val undo = repo.saveGoal(goal, next)
        val head = repo.current().single { it.kind == "goal" && it.entity == goal.id }
        assertEquals(previous.source, head.source)
        assertEquals(previous.sourceId, head.sourceId)
        assertEquals(next, Snapshot(repo.current(), true).goals.single { it.id == goal.id })
        repo.undoJournalChange(undo)
        assertEquals(goal, Snapshot(repo.current(), true).goals.single { it.id == goal.id })
        assertEquals(other, Snapshot(repo.current(), true).goals.single { it.id == other.id })
        val restored = repo.current().single { it.kind == "goal" && it.entity == goal.id }
        assertEquals(previous.source, restored.source)
        assertEquals(previous.sourceId, restored.sourceId)
    }
}
