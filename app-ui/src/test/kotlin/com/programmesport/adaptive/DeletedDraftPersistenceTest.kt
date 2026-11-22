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

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=TestSportApplication::class)
class DeletedDraftPersistenceTest {
    @Test fun staleEditorsCannotResurrectDeletedProgramOrWorkoutAfterReopen() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        fun open() = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        var db = open()
        try {
            val program = GoalProgram("fixture-program", "Programme", created=1, modified=1)
            val activity = Activity("fixture-activity", "running", 1000, "UTC", duration=600, sources=emptyList())
            Repository(db).apply {
                saveGoalProgram(program, emptyList()); saveActivity(activity)
                deleteGoalProgram(program.id); deleteWorkout(activity.id)
            }
            db.close(); db = open()
            val fresh = Repository(db)
            assertTrue(runCatching { fresh.saveGoalProgram(program, emptyList()) }.isFailure)
            assertTrue(runCatching { fresh.saveActivity(activity) }.isFailure)
            assertTrue(runCatching { fresh.put("goal_program", program.id, Codec.json.encodeToString(program)) }.isFailure)
            assertTrue(runCatching { fresh.put("activity", activity.id, Codec.json.encodeToString(activity)) }.isFailure)
            val snapshot = Snapshot(fresh.current(), true)
            assertTrue(snapshot.goalPrograms.isEmpty()); assertTrue(snapshot.activities.isEmpty())
            // Creating a different identity remains possible; deletion isn't a category lock.
            fresh.saveGoalProgram(program.copy(id="new-program"), emptyList())
            assertEquals("new-program", Snapshot(fresh.current(), true).goalPrograms.single().id)
        } finally { db.close(); context.deleteDatabase(name) }
    }
}
