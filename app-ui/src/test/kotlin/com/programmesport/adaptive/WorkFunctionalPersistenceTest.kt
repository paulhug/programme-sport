package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Synthetic Room fixtures only. Must be executed before claiming durable Android qualification. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class WorkFunctionalPersistenceTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val now = 1_800_000_000_000L
    private fun open(name: String) = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()

    @Test fun targetedDeletionReopensAndOldBackupCannotResurrectTrialOrEraseRealActivity() = runBlocking {
        val name = "work-qualification-${UUID.randomUUID()}.db"
        val pack = ContentPack.load()
        val run = Goal("run21", "21 km", "run", "run_21k_seconds", null, "s", 1.0,
            null, GoalStatus.ACTIVE, now, now)
        val pull = run.copy(id = "pull", name = "Tractions", quality = "pull", metric = "pullup_max", unit = "répétitions", programId = "trial")
        val real = Activity("real", "run", now - 100000, "UTC", duration = 600,
            sources = listOf(Source(Origin.MANUAL, "synthetic-real", at = now - 100000)))
        val trial = real.copy(id = "trial-activity")
        val db = open(name)
        try {
            val repo = Repository(db)
            repo.put("goal", run.id, Codec.json.encodeToString(run), now)
            repo.put("goal", pull.id, Codec.json.encodeToString(pull), now)
            repo.put("goal_program", "trial", Codec.json.encodeToString(GoalProgram("trial", "Essai", created = now, modified = now, goalOrder = listOf(pull.id))), now)
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(coachGoalIds = setOf(run.id, pull.id))), now)
            repo.put("activity", real.id, Codec.json.encodeToString(real), real.at)
            repo.put("activity", trial.id, Codec.json.encodeToString(trial), trial.at)
            val old = repo.backup()
            repo.deleteGoal(pull.id)
            repo.deleteGoalProgram("trial")
            repo.delete("activity", trial.id)
            // Restore the old journal through the real merge contract, never overwrite by hand.
            repo.restore(Journal.inspect(Codec.json.encodeToString(old)))
            repo.restore(Journal.inspect(Codec.json.encodeToString(old)))
        } finally { db.close() }
        val reopened = open(name)
        try {
            val state = Snapshot(Repository(reopened).current(), true)
            assertEquals(listOf(run), state.goals)
            assertTrue(state.goalPrograms.isEmpty())
            assertEquals(listOf(real), state.activities)
            assertEquals(listOf(run.id), Coach.focusedGoals(state.input(pack)).map { it.id })
            assertEquals(setOf(run.id), state.settings.coachGoalIds)
        } finally { reopened.close(); context.deleteDatabase(name) }
        Unit
    }
}
