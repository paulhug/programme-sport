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
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class FirstReferenceCanonicalReadRepositoryTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val zone = ZoneOffset.UTC
    private val goal = Goal("ambition-123e4567-e89b-12d3-a456-426614174020", "Améliorer mon grip, échéance le 20/03/2027",
        null, "free", null, "", 0.5, Instant.parse("2028-02-01T00:00:00Z").toEpochMilli(), GoalStatus.ACTIVE, now - 1000, now - 1000,
        programId = "parent", inheritProgramDeadline = true, inheritProgramPriority = true)
    private val parent = GoalProgram("parent", "Programme canonique", defaultPriority = 1.5,
        defaultDeadline = Instant.parse("2030-07-14T00:00:00Z").toEpochMilli(), created = 10, modified = 20)
    private fun test(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db, Clock.fixed(Instant.ofEpochMilli(now), zone))
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id)))
            pack.equipment.forEach { repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true))) }
            repo.saveGoalProgram(parent, listOf(goal), mapOf(goal.id to null))
            block(repo)
        } finally { db.close() }
    }
    @Test fun currentParentMetadataAndItsExplicitRemovalAreUsedWithoutRewritingPhraseOrRawSource() = test { repo ->
        val before = repo.current()
        val read = FirstProgramReferenceBinding.readForGoal(repo, pack, goal, emptyList(), emptyList())
        assertEquals(before, repo.current())
        val context = requireNotNull(read.programContext)
        assertEquals(goal, read.sourceGoal)
        assertEquals(goal, context.sourceGoal)
        assertEquals(parent.defaultDeadline, context.resolved.deadline)
        assertEquals(1.5, context.resolved.priority, 0.0)
        assertEquals(LocalDate.of(2030, 7, 14), context.sheet.deadline)
        assertTrue(read.matches(Snapshot(before, true)))
        val cleared = parent.copy(defaultDeadline = null, modified = 30)
        repo.editGoalProgram(parent, cleared, listOf(goal), emptyList())
        val current = repo.current()
        assertFalse(read.matches(Snapshot(current, true))) // Same goal head; parent head changed.
        val reread = FirstProgramReferenceBinding.readForGoal(repo, pack, goal, emptyList(), emptyList())
        assertNull(reread.programContext!!.resolved.deadline)
        assertNull(reread.programContext!!.sheet.deadline)
        assertEquals(goal.deadline, reread.sourceGoal!!.deadline) // Old own date stays historical, never a fallback.
        assertEquals(goal.name, reread.sourceGoal!!.name)
        assertEquals(current, repo.current())
        assertTrue(reread.matches(Snapshot(current, true)))
        assertTrue(Snapshot(current, true).tests.isEmpty())
    }
    @Test fun aSourceChangedBeforeTheReadCannotPublishActionsForThePreviouslyDisplayedGoal() = test { repo ->
        val first = FirstProgramReferenceBinding.readForGoal(repo, pack, goal, emptyList(), emptyList())
        val changed = goal.copy(notes = "Nouvelle tête, même identité", modified = now)
        repo.saveGoal(goal, changed)
        val before = repo.current()
        assertFalse(first.matches(Snapshot(before, true)))
        val stale = FirstProgramReferenceBinding.readForGoal(repo, pack, goal, emptyList(), emptyList())
        assertFalse(stale.sourceCurrent)
        assertFalse(stale.matches(Snapshot(before, true)))
        assertTrue(stale.needs.flatMap { it.protocols }.isEmpty())
        assertEquals(before, repo.current())
        assertTrue(Snapshot(before, true).benchmarks.isEmpty())
        assertTrue(Snapshot(before, true).tests.isEmpty())
    }
}
