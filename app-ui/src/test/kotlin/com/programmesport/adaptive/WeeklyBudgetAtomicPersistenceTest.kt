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
import org.robolectric.annotation.SQLiteMode
import java.util.UUID

/** Données synthétiques ; vraies transactions Room, aucun AppModel ni attente arbitraire. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class WeeklyBudgetAtomicPersistenceTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private suspend fun fixture(block: suspend (Repository, LocalDatabase, String) -> Unit) {
        val name = "weekly-atomic-${UUID.randomUUID()}.db"
        val db = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        try { block(Repository(db), db, name) } finally { db.close(); context.deleteDatabase(name) }
    }
    private suspend fun settingsCount(repo: Repository) = repo.backup().entries.count { it.kind == "settings" }

    @Test fun wholeWeekWritesOnceNoOpWritesNothingInvalidMapWritesNothingAndReopenIsDurable() = runBlocking {
        fixture { repo, db, name ->
            val settings = Settings(theme = "dark", timeZoneId = "Europe/Paris", easyPace = 390)
            repo.put("settings", "preferences", Codec.json.encodeToString(settings), 1_000)
            val before = repo.weeklyBudgetState()
            val original = repo.backup().entries
            val bad = repo.replaceWeeklyBudgets(before, mapOf(2 to 45, 3 to 9))
            assertFalse(bad.accepted)
            assertEquals(original, repo.backup().entries)
            val saved = repo.replaceWeeklyBudgets(before, mapOf(2 to 45, 4 to 60, 7 to 90))
            assertTrue(saved.changed)
            assertEquals(2, settingsCount(repo))
            assertEquals(mapOf(2 to 45, 4 to 60, 7 to 90), saved.after.minutes)
            assertTrue(repo.replaceWeeklyBudgets(saved.after, saved.after.minutes).accepted)
            assertEquals(2, settingsCount(repo))
            // Fermeture puis nouveau Repository : aucune lecture de copie UI.
            db.close()
            val reopened = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
            try {
                val other = Repository(reopened)
                assertEquals(saved.after, other.weeklyBudgetState())
                val input = other.sportSnapshot(ContentPack.load()).input
                assertEquals(settings.copy(weeklyMinutes = saved.after.minutes), input.settings)
                assertTrue(input.activities.isEmpty())
            } finally { reopened.close() }
        }
    }

    @Test fun undoRestoresDurablyAndAnAbaOrUnrelatedSettingsRevisionCannotBeOverwritten() = runBlocking {
        fixture { repo, _, _ ->
            val initial = repo.weeklyBudgetState()
            val first = repo.replaceWeeklyBudgets(initial, mapOf(2 to 45))
            val undone = repo.replaceWeeklyBudgets(first.after, first.before.minutes)
            assertTrue(undone.changed)
            assertNull(repo.weeklyBudgetState().minutes)
            val again = repo.replaceWeeklyBudgets(undone.after, mapOf(2 to 45))
            assertNotEquals(first.after.revision, again.after.revision)
            val count = settingsCount(repo)
            assertFalse(repo.replaceWeeklyBudgets(first.after, null).accepted)
            assertEquals(count, settingsCount(repo))
            val settings = repo.sportSnapshot(ContentPack.load()).input.settings
            repo.put("settings", "preferences", Codec.json.encodeToString(settings.copy(haptics = false)), 2_000)
            assertFalse(repo.replaceWeeklyBudgets(again.after, null).accepted)
            assertEquals(mapOf(2 to 45), repo.weeklyBudgetState().minutes)
            assertFalse(repo.sportSnapshot(ContentPack.load()).input.settings.haptics)
        }
    }

    @Test fun twoIndependentRepositoriesUsingTheSameRevisionHaveOnlyOneWinner() = runBlocking {
        fixture { repo, db, _ ->
            val expected = repo.weeklyBudgetState()
            val other = Repository(db)
            val results = coroutineScope {
                val a = async { repo.replaceWeeklyBudgets(expected, mapOf(2 to 45)) }
                val b = async { other.replaceWeeklyBudgets(expected, mapOf(4 to 60)) }
                listOf(a.await(), b.await())
            }
            assertEquals(1, results.count { it.accepted })
            assertEquals(1, settingsCount(repo))
            assertEquals(results.single { it.accepted }.after, repo.weeklyBudgetState())
        }
    }

    @Test fun clearingTheLastBudgetWritesOnceAndEmptyThenNullAreNoOps() = runBlocking {
        fixture { repo, _, _ ->
            val first = repo.replaceWeeklyBudgets(repo.weeklyBudgetState(), mapOf(2 to 45))
            val clear = repo.replaceWeeklyBudgets(first.after, emptyMap())
            assertTrue(clear.changed)
            assertNull(clear.after.minutes)
            assertEquals(2, settingsCount(repo))
            assertFalse(repo.replaceWeeklyBudgets(clear.after, null).changed)
            assertFalse(repo.replaceWeeklyBudgets(clear.after, emptyMap()).changed)
            assertEquals(2, settingsCount(repo))
        }
    }

    @Test fun changingBudgetsPreservesExistingActivitiesCoursesAndExceptionsExactly() = runBlocking {
        fixture { repo, _, _ ->
            val activity = Activity("synthetic-run", "run", 1_800_000_000_000, "Europe/Paris", duration = 1_800,
                distanceM = 4_000.0, rpe = 3.0, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC", at = 1_800_000_000_000)))
            repo.put("activity", activity.id, Codec.json.encodeToString(activity), activity.at)
            val course = SportEngagement("synthetic-club", "SYNTHETIC", "swim", SportEngagement.Recurrence.RECURRENT,
                dayIso = 2, startMinute = 1_080, minutes = 60, zoneId = "Europe/Paris")
            repo.saveSportEngagement(course)
            val before = repo.backup().entries.filter { it.kind != "settings" }
            val saved = repo.replaceWeeklyBudgets(repo.weeklyBudgetState(), mapOf(2 to 45, 4 to 60))
            assertTrue(saved.accepted)
            assertEquals(before, repo.backup().entries.filter { it.kind != "settings" })
            val snapshot = repo.sportSnapshot(ContentPack.load())
            assertEquals(listOf(activity), snapshot.input.activities)
            assertEquals(listOf(course), snapshot.engagements)
        }
    }

    @Test fun sqliteInsertFailureRollsBackAndCannotProduceASuccessReceipt() = runBlocking {
        fixture { repo, db, _ ->
            val before = repo.backup().entries
            val state = repo.weeklyBudgetState()
            db.openHelper.writableDatabase.execSQL("CREATE TRIGGER fail_weekly BEFORE INSERT ON journal WHEN NEW.kind = 'settings' BEGIN SELECT RAISE(ABORT, 'SYNTHETIC_WRITE_FAILURE'); END")
            val result = WeeklyBudgetPersistence.confirm(state, mapOf(2 to 45), repo::replaceWeeklyBudgets, repo::weeklyBudgetState)
            assertTrue(result is WeeklyBudgetPersistence.Outcome.Refused)
            assertEquals(before, repo.backup().entries)
            assertEquals(state, repo.weeklyBudgetState())
        }
    }
}
