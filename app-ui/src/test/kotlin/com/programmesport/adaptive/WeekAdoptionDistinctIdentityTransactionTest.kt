package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Vraie proposition/P4/Room : la provenance d'une semaine ne fusionne pas ses intentions distinctes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class WeekAdoptionDistinctIdentityTransactionTest {
    @Test fun aWholeWeekKeepsEveryIdentityAndSourceAcrossRepositoryReopeningAndAtomicUndo() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(app, LocalDatabase::class.java).build()
        try {
            val at = Instant.parse("2026-10-28T09:00:00Z").toEpochMilli()
            val zone = ZoneId.of("Europe/Paris")
            val clock = Clock.fixed(Instant.ofEpochMilli(at), zone)
            val repo = Repository(db, clock)
            val pack = ContentPack.load()
            val settings = Settings(easyPace = 390, coachMaxMinutes = 45, timeZoneId = zone.id,
                windows = listOf("15:00", "23:00"), weeklyMinutes = (1..7).associateWith { 45 })
            repo.put("settings", "preferences", Codec.json.encodeToString(settings), at)
            pack.equipment.forEach { repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), at) }
            for ((index, metric) in listOf("run_5k_seconds", "run_10k_seconds").withIndex()) {
                val goal = Goal("SYNTHETIC-run-$index", "Course synthétique $index", "run", metric, null, "s", 1.0,
                    at + (60L + index * 30) * 86_400_000, GoalStatus.ACTIVE, at, at)
                repo.put("goal", goal.id, Codec.json.encodeToString(goal), at)
            }
            val before = repo.current()
            val proposed = CapabilityUi.invoke(CapabilityRequest.AdoptWeek, Snapshot(before, true), pack, at)
            assertTrue(proposed.message, proposed.succeeded)
            val week = (proposed.value as CapabilityValue.WeekPlan).proposal
            assertTrue("Fixture : au moins deux vrais créneaux du planificateur", week.activities.size >= 2)
            assertEquals(week.activities.size, week.activities.map { it.id }.distinct().size)
            val draft = repo.prepareAction(requireNotNull(proposed.value), pack = pack)
            assertEquals(before, repo.current())
            val gateway = AssistantGateway(clock)
            val receipt = repo.confirmAction(draft, gateway, gateway.approveReviewed(draft.request, false))
            val reopened = Repository(db, clock)
            val current = reopened.current()
            val after = Snapshot(current, true)
            assertEquals(week.activities.sortedBy { it.id }, after.activities.sortedBy { it.id })
            assertTrue(after.activities.all { it.state == ActivityState.PLANNED && it.sets.isEmpty() })
            assertTrue(after.sessions.isEmpty())
            assertTrue(after.input(pack).activities.isEmpty())
            val heads = current.filter { it.kind == "activity" }
            assertEquals(week.activities.size, heads.size)
            assertEquals(heads.size, heads.map { it.sourceId }.distinct().size)
            assertTrue(heads.all { it.source == "manual" && it.sourceId == "week:${week.from}:${it.entity}" })
            for (expected in week.activities) {
                val actual = after.activities.single { it.id == expected.id }
                assertEquals(expected.sources, actual.sources)
                assertEquals(expected.targets, actual.targets)
                assertEquals(expected.targets.map { it.load }, actual.targets.map { it.load })
                assertEquals(expected.planned, actual.planned)
                assertEquals(expected.zone, actual.zone)
            }
            var refused = false
            try { reopened.confirmAction(draft, gateway, gateway.approveReviewed(draft.request, false)) }
            catch (_: IllegalArgumentException) { refused = true }
            assertTrue("Une deuxième confirmation du même aperçu doit être refusée", refused)
            assertEquals(current, reopened.current())
            reopened.undoJournalChange(receipt.undo)
            val undone = Repository(db, clock).current()
            assertEquals(before.map { it.kind to it.payload }.sortedBy { it.first + it.second },
                undone.map { it.kind to it.payload }.sortedBy { it.first + it.second })
            assertTrue(Snapshot(undone, true).activities.isEmpty())
            assertTrue(Snapshot(undone, true).sessions.isEmpty())
            assertTrue(Snapshot(undone, true).input(pack).activities.isEmpty())
        } finally { db.close() }
    }
}
