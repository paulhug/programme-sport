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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class PlannedSessionStartTransactionTest {
    private val at = 1_800_000_000_000L
    private val zone = ZoneId.of("Europe/Paris")
    private val local = Instant.ofEpochMilli(at).atZone(zone)
    private val occurrence = local.toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
    private val pack = ContentPack.load()
    private val step = pack.templates.single { it.id == "foundation" }.steps.single { it.exercise == "wall_pushup" }
    private fun planned(id: String) = Activity(id, "strength", at, "Europe/Paris", duration = 1800,
        sources = listOf(Source(Origin.MANUAL, "Programme synthétique", recordId = "planner:SYNTHETIC", at = at - 1000)),
        targets = listOf(step), planned = mapOf(step.exercise to step.sets), notes = "Consigne adoptée synthétique",
        state = ActivityState.PLANNED, course = ActivityCourseRef("SYNTHETIC-course", occurrence))
    private fun test(block: suspend (Repository, LocalDatabase) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db, Clock.fixed(Instant.ofEpochMilli(at), zone))
            repo.saveSportEngagement(SportEngagement("SYNTHETIC-course", "Cours synthétique", "strength",
                SportEngagement.Recurrence.ONE_OFF, dayAt = occurrence, startMinute = local.hour * 60 + local.minute,
                minutes = 30, zoneId = zone.id))
            block(repo, db)
        }
        finally { db.close() }
    }

    @Test fun consumingTheIntentionIsAtomicAndDoesNotConsumeAnotherIdentityWithTheSameDateAndPrescription() = test { repo, db ->
        val source = planned("SYNTHETIC-primary")
        val twin = source.copy(id = "SYNTHETIC-twin")
        repo.put("activity", source.id, Codec.json.encodeToString(source), at, source = "manual", sourceId = "week:SYNTHETIC-primary")
        repo.put("activity", twin.id, Codec.json.encodeToString(twin), at)
        val plan = WeekActions.adoptedPlan(source)
        val session = SessionReducer.start(source.id, plan, at, BenchmarkClock(at, 1000, "SYNTHETIC-boot"))
        val decision = Decision("SYNTHETIC-start", at, plan.id, plan.reasons)
        val before = repo.current()
        val sourceHead = before.single { it.kind == "activity" && it.entity == source.id }
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER fail_started BEFORE INSERT ON journal WHEN NEW.kind='activity' AND NEW.entity='SYNTHETIC-primary' BEGIN SELECT RAISE(ABORT,'SYNTHETIC'); END")
        var failed = false
        try { repo.start(session, decision, before.map { it.id }.toSet(), source) }
        catch (_: Exception) { failed = true }
        assertTrue("Le départ ne doit pas survivre sans consommation de son intention", failed)
        assertEquals(before, repo.current())
        assertNull(repo.activeSession())
        db.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_started")
        repo.start(session, decision, before.map { it.id }.toSet(), source)
        val started = Snapshot(repo.current(), true)
        assertEquals(source.copy(state = ActivityState.STARTED), started.activities.single { it.id == source.id })
        assertEquals(twin, started.activities.single { it.id == twin.id })
        assertEquals(source.id, started.live!!.id)
        assertEquals(source.targets, started.live!!.plan.steps)
        assertTrue(started.live!!.actual.isEmpty())
        assertFalse(ActivityFacts.isIntent(started.activities.single { it.id == source.id }))
        assertFalse(ActivityFacts.isTrainingInput(started.activities.single { it.id == source.id }))
        val startedHead = repo.current().single { it.kind == "activity" && it.entity == source.id }
        assertEquals(sourceHead.source, startedHead.source)
        assertEquals(sourceHead.sourceId, startedHead.sourceId)
        val reopened = Repository(db, Clock.fixed(Instant.ofEpochMilli(at), ZoneId.of("Europe/Paris")))
        assertEquals(started.activities.sortedBy { it.id }, Snapshot(reopened.current(), true).activities.sortedBy { it.id })
        assertEquals(source.targets, reopened.activeSession()!!.plan.steps)
        assertTrue(reopened.activeSession()!!.actual.isEmpty())
        assertTrue(Snapshot(reopened.current(), true).input(pack).activities.isEmpty())
        val after = repo.current()
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repo.start(session, decision, expectedPlannedActivity = source) }
        }
        assertEquals(after, repo.current())
    }

    @Test fun anExplicitAbortWithoutSetsClosesTheSameStartedIdentityAndPreservesItsProgramSource() = test { repo, db ->
        val source = planned("SYNTHETIC-abort")
        repo.put("activity", source.id, Codec.json.encodeToString(source), at)
        val plan = WeekActions.adoptedPlan(source)
        val clock = BenchmarkClock(at, 1000, "SYNTHETIC-boot")
        val session = SessionReducer.start(source.id, plan, at, clock)
        repo.start(session, Decision("SYNTHETIC-start", at, plan.id, plan.reasons), expectedPlannedActivity = source)
        assertEquals(ActivityState.STARTED, repo.activity(source.id)!!.state)
        assertEquals(SessionCommit.APPLIED, repo.act(Action("SYNTHETIC-abort-action", session.id, ActionKind.ABORT,
            at + 1000, 2000, clock.boot)))
        val finished = Snapshot(repo.current(), true)
        assertNull(finished.live)
        assertEquals(1, finished.sessions.size)
        assertEquals(1, finished.activities.size)
        val activity = finished.activities.single()
        assertEquals(source.id, activity.id)
        assertEquals(ActivityState.ABANDONED, activity.state)
        assertTrue(activity.sets.isEmpty())
        assertTrue(activity.sources.containsAll(source.sources))
        assertEquals(source.course, activity.course)
        assertEquals(source.planned, activity.planned)
        assertTrue(activity.notes!!.contains(source.notes!!))
        assertFalse(ActivityFacts.isTrainingInput(activity))
        assertFalse(ActivityFacts.isIntent(activity))
        assertNotEquals(ActivityState.CANCELLED, activity.state)
        assertEquals(1L, activity.duration)
        assertNotEquals(source.duration, activity.duration)
        val reopened = Repository(db, Clock.fixed(Instant.ofEpochMilli(at + 1000), ZoneId.of("Europe/Paris")))
        assertEquals(activity, reopened.activity(source.id))
        assertEquals(activity.targets.map { it.load }, source.targets.map { it.load })
        assertTrue(Snapshot(reopened.current(), true).input(pack).activities.isEmpty())
    }
}
