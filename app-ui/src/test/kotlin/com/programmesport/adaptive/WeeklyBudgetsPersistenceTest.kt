package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Journal Room des réglages : ancienne charge, reçus, restauration. Pas SQLCipher, pas un Galaxy. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class WeeklyBudgetsPersistenceTest {
    @get:org.junit.Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val now = 1_800_000_000_000L
    private val legacyJson =
        """{"theme":"dark","haptics":false,"easyPace":390,"coachMaxMinutes":45,"timeZoneId":"Europe/Paris"}"""

    private fun open(name: String) = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
    private fun legacy() = Settings(theme = "dark", haptics = false, easyPace = 390, coachMaxMinutes = 45, timeZoneId = "Europe/Paris")
    private fun club() = SportEngagement(
        "club", "SYNTHETIC", "swim", SportEngagement.Recurrence.RECURRENT,
        dayIso = 1, startMinute = 8 * 60, minutes = 45, zoneId = "Europe/Paris",
    )

    private suspend fun rejected(block: suspend () -> Unit) {
        try {
            block()
            throw AssertionError("REFUS_ATTENDU")
        } catch (error: AssertionError) {
            throw error
        } catch (_: Exception) {
        }
    }

    @Test fun legacySettingsSurviveReopenRestoreAndRejectedWrites() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(context)
        var db = open(name)
        try {
            var repo = Repository(db)
            val course = club()
            repo.saveSportEngagement(course)
            repo.put("settings", "preferences", legacyJson, now)
            val before = repo.backup()
            assertEquals(legacy(), repo.sportSnapshot(pack).input.settings)
            assertNull(repo.consultWeeklyBudgets().before)
            rejected { repo.put("settings", "preferences", Codec.json.encodeToString(legacy().copy(weeklyMinutes = mapOf(1 to 9))), now) }
            rejected { repo.put("settings", "preferences", Codec.json.encodeToString(legacy().copy(weeklyMinutes = mapOf(8 to 10))), now) }
            rejected { repo.restore(before.copy(entries = before.entries.map {
                if (it.kind == "settings") it.copy(payload = Codec.json.encodeToString(legacy().copy(weeklyMinutes = mapOf(1 to 181)))) else it
            })) }
            assertEquals(before.entries, repo.backup().entries)
            val low = repo.recordWeeklyBudget(1, 9)
            val high = repo.recordWeeklyBudget(7, 181)
            val badDay = repo.recordWeeklyBudget(0, 30)
            assertFalse(low.accepted || high.accepted || badDay.accepted)
            assertEquals(before.entries, repo.backup().entries)
            assertEquals(course, repo.sportSnapshot(pack).engagements.single())
            db.close()
            db = open(name)
            repo = Repository(db)
            assertEquals(legacy(), repo.sportSnapshot(pack).input.settings)
            val rewritten = Codec.json.decodeFromString<Settings>(Codec.json.encodeToString(repo.sportSnapshot(pack).input.settings))
            assertEquals(legacy(), rewritten)
            repo.reset()
            restoreOwner.attach(db)
            val receipt=repo.restore(before)
            assertEquals(0,receipt.automaticBackup.entryCount)
            restoreOwner.assertPrivateArchive(db,receipt.automaticBackup)
            assertEquals(listOf(receipt.automaticBackup),repo.automaticJournalBackups())
            assertEquals(before.entries,repo.backup().entries)
            assertEquals(legacy(), repo.sportSnapshot(pack).input.settings)
            assertEquals(course, repo.sportSnapshot(pack).engagements.single())
            assertTrue(repo.sportSnapshot(pack).input.activities.isEmpty())
        } finally {
            runCatching { db.close() }
            context.deleteDatabase(name)
        }
    }

    @Test fun recordingAndClearingBudgetsRecalculatesWithoutTouchingEngagementsOrActivities() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(context)
        var db = open(name)
        try {
            var repo = Repository(db)
            val course = club()
            repo.saveSportEngagement(course)
            repo.put("settings", "preferences", legacyJson, now)
            val goalAt = ZonedDateTime.of(LocalDate.parse("2026-11-17"), LocalTime.parse("08:00"), paris).toInstant().toEpochMilli()
            val goal = Goal("run", "run", "run", "run_5k_seconds", null, "s", 1.0, goalAt + 60L * 86_400_000, GoalStatus.ACTIVE, goalAt, goalAt)
            repo.put("goal", goal.id, Codec.json.encodeToString(goal), goalAt)
            val monday = repo.recordWeeklyBudget(1, 10)
            val sunday = repo.recordWeeklyBudget(7, 180)
            assertTrue(monday.accepted && sunday.accepted)
            assertEquals(mapOf(1 to 10, 7 to 180), sunday.after)
            assertEquals(setOf(1, 7), repo.consultWeeklyBudgets().before!!.keys)
            assertEquals("dark", repo.sportSnapshot(pack).input.settings.theme)
            assertFalse(repo.sportSnapshot(pack).input.settings.haptics)
            val tuesday = repo.recordWeeklyBudget(2, 20)
            val wednesday = repo.recordWeeklyBudget(3, 20)
            val thursday = repo.recordWeeklyBudget(4, 60)
            assertTrue(tuesday.accepted && wednesday.accepted && thursday.accepted)
            assertEquals(mapOf(1 to 10, 2 to 20, 3 to 20, 4 to 60, 7 to 180), thursday.after)
            db.close()
            db = open(name)
            repo = Repository(db)
            val saved = repo.sportSnapshot(pack)
            assertEquals(course, saved.engagements.single())
            assertTrue(course.exceptions.isEmpty())
            assertTrue(saved.input.activities.isEmpty())
            val tue = goalAt
            val moved = SportPlanningBinding.input(pack, saved, tue, paris.id).second.proposals.single()
            val local = java.time.Instant.ofEpochMilli(moved.slot.startAt).atZone(paris)
            assertEquals(LocalDate.parse("2026-11-19"), local.toLocalDate())
            assertTrue(moved.proposal.plan!!.estimatedMinutes <= 60)
            assertEquals(60, moved.declaredDayBudgetMinutes)
            val backup = repo.backup()
            repo.reset()
            restoreOwner.attach(db)
            val receipt=repo.restore(backup)
            assertEquals(0,receipt.automaticBackup.entryCount)
            restoreOwner.assertPrivateArchive(db,receipt.automaticBackup)
            assertEquals(listOf(receipt.automaticBackup),repo.automaticJournalBackups())
            assertEquals(backup.entries,repo.backup().entries)
            assertEquals(thursday.after, repo.sportSnapshot(pack).input.settings.weeklyMinutes)
            db.close()
            db = open(name)
            repo = Repository(db)
            val dropped = repo.clearWeeklyBudgetDay(4)
            assertTrue(dropped.accepted)
            assertFalse(dropped.after!!.containsKey(4))
            assertEquals(20, dropped.after!![2])
            val all = repo.clearWeeklyBudgets()
            assertTrue(all.accepted)
            assertNull(all.after)
            val cleared = repo.sportSnapshot(pack)
            assertNull(cleared.input.settings.weeklyMinutes)
            assertEquals(course, cleared.engagements.single())
            assertTrue(cleared.input.activities.isEmpty())
            assertTrue(repo.backup().entries.none { it.kind == "activity" })
            val historicSettings = legacy()
            val historic = SportDirector.overview(
                pack, cleared.input.copy(settings = historicSettings), emptyList(), tue,
                engagements = cleared.engagements, horizonDays = 14,
            ).planning!!
            val again = SportPlanningBinding.input(pack, cleared, tue, paris.id).second
            assertEquals(historic.proposals.map { it.slot to it.proposal.request }, again.proposals.map { it.slot to it.proposal.request })
            assertEquals(historic.proposals.map { it.reason }, again.proposals.map { it.reason })
        } finally {
            runCatching { db.close() }
            context.deleteDatabase(name)
        }
    }
}
