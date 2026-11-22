package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class ProgramCreationImportedSourceRepositoryTest {
    private val clock = Clock.fixed(Instant.parse("2026-11-13T12:00:00Z"), ZoneOffset.UTC)
    private val goal = Goal("imported-goal", "Objectif importé exact", null, "weight", 75.0, "kg", 1.0, null,
        GoalStatus.ACTIVE, 10, 20, baseline = 80.0, baselineAt = 11, lowerIsBetter = true)
    private val program = GoalProgram("new-program", "Programme confirmé", defaultPriority = 1.0,
        created = 30, modified = 30, goalOrder = listOf(goal.id))
    private suspend fun seed(repo: Repository) {
        repo.put("goal", goal.id, Codec.json.encodeToString(goal), goal.modified,
            source = "import", sourceId = "SYNTHETIC-goal-import-record-42")
        val observation = Observation("SYNTHETIC-existing-measurement", "weight", 80.0, "kg", 11, "UTC",
            Source(Origin.IMPORTED, "SYNTHETIC source", "measurement-7", 11))
        repo.put("observation", observation.id, Codec.json.encodeToString(observation), observation.at,
            source = "import", sourceId = "SYNTHETIC-observation-import-7")
    }
    @Test fun importedAttachmentPreservesExactProvenanceAfterClosingAndReopeningRoomWithoutSportWrites() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "pcp.db"
        context.deleteDatabase(name)
        var database = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        try {
            var repo = Repository(database, clock)
            seed(repo)
            val original = repo.current().single { it.kind == "goal" }
            val sports = repo.current().filter { it.kind !in setOf("goal", "goal_program") }
            val attached = goal.copy(programId = program.id, modified = 30)
            repo.saveGoalProgram(program, listOf(attached), mapOf(goal.id to goal))
            database.close()
            database = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
            repo = Repository(database, clock)
            val current = repo.current()
            val stored = current.single { it.kind == "goal" }
            assertNotEquals(original.id, stored.id)
            assertEquals(original.source, stored.source)
            assertEquals(original.sourceId, stored.sourceId)
            assertEquals(attached, Codec.json.decodeFromString<Goal>(stored.payload))
            assertEquals(program, Snapshot(current, true).goalPrograms.single())
            assertEquals(sports, current.filter { it.kind !in setOf("goal", "goal_program") })
            assertTrue(Snapshot(current, true).activities.isEmpty())
            assertTrue(Snapshot(current, true).sessions.isEmpty())
            assertTrue(Snapshot(current, true).tests.isEmpty())
        } finally { database.close(); context.deleteDatabase(name) }
    }
    @Test fun concurrentlyChangedImportedGoalRejectsTheWholeCreationWithoutPhantomProgrammeOrPartialChild() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(database, clock)
            seed(repo)
            val fresh = goal.copy(baseline = 79.0) // Same id/modified; full payload comparison is required.
            repo.saveGoal(goal, fresh)
            val before = repo.current()
            val additional = goal.copy(id = "new-child", name = "Nouveau dans le brouillon", created = 30, modified = 30, programId = program.id)
            try {
                repo.saveGoalProgram(program.copy(goalOrder = listOf(goal.id, additional.id)),
                    listOf(goal.copy(programId = program.id, modified = 30), additional),
                    mapOf(goal.id to goal, additional.id to null))
                fail("A stale imported source cannot produce any part of a programme")
            } catch (_: IllegalArgumentException) { }
            val after = repo.current()
            assertEquals(before, after)
            val snapshot = Snapshot(after, true)
            assertTrue(snapshot.goalPrograms.isEmpty())
            assertEquals(listOf(fresh), snapshot.goals)
            val head = after.single { it.kind == "goal" }
            assertEquals("import", head.source)
            assertEquals("SYNTHETIC-goal-import-record-42", head.sourceId)
            assertEquals(before.filter { it.kind != "goal" }, after.filter { it.kind != "goal" })
        } finally { database.close() }
    }
}
