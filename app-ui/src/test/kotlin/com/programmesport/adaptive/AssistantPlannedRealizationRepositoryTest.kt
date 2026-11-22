package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real strict repository transition and undo. No native/Health provider is involved. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class AssistantPlannedRealizationRepositoryTest {
    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Europe/Paris")
    private val day = LocalDate.of(2026, 11, 13)
    private val now = day.atTime(18, 35).atZone(zone).toInstant().toEpochMilli()
    private fun database(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try { block(Repository(db, Clock.fixed(Instant.ofEpochMilli(now), zone))) } finally { db.close() }
    }
    private fun planned(id: String = "planned") = Activity(id, "run", now + 3600000, zone.id, duration = 3600, distanceM = 10000.0,
        rpe = 8.0, sources = listOf(Source(Origin.MANUAL, "Prescription", at = now)), state = ActivityState.PLANNED,
        notes = "Plan prescrit", activeDuration = 3300, effortContinuity = EffortContinuity.CONTINUOUS)
    private suspend fun savePlanned(repo: Repository, value: Activity) { repo.put("activity", value.id, Codec.json.encodeToString(value), value.at) }
    private fun entered(source: Activity): Activity {
        val manual = Source(Origin.MANUAL, "réalisation saisie", at = now)
        return PlannedActivityRealization.prepare(source, now).initial.copy(duration = 900, distanceM = 2500.0, rpe = 4.0,
            sources = source.sources + manual, fieldSources = mapOf("duration" to manual, "distanceM" to manual, "rpe" to manual))
    }

    @Test fun preparationWritesNothingAndOnlyExplicitEnteredValuesReplaceTheRawPlanThenUndoRestoresIt() = database { repo ->
        val source = planned(); savePlanned(repo, source)
        val before = repo.current()
        val draft = PlannedActivityRealization.prepare(source, now)
        assertEquals(before, repo.current()); assertNull(draft.initial.duration); assertNull(draft.initial.distanceM)
        val value = entered(source)
        val receipt = repo.saveActivity(draft.source, value, pack)
        val saved = Snapshot(repo.current(), true).activities.single()
        assertEquals(value, saved); assertEquals(ActivityState.COMPLETED, saved.state)
        assertEquals(900L, saved.duration); assertEquals(2500.0, saved.distanceM!!, 0.0)
        assertNull(saved.activeDuration); assertTrue(saved.sets.isEmpty()); assertFalse(saved.corrected)
        assertEquals(now, repo.current().single { it.kind == "activity" }.at)
        repo.undoJournalChange(receipt)
        assertEquals(source, Snapshot(repo.current(), true).activities.single())
        assertEquals(source.at, repo.current().single { it.kind == "activity" }.at)
    }

    @Test fun aStaleMovedOrDeletedRawPlanCannotBeCompletedAndTheSourceIsNeverTheCompletedDisplayCopy() = database { repo ->
        val source = planned(); savePlanned(repo, source)
        val draft = PlannedActivityRealization.prepare(source, now)
        val moved = source.copy(at = source.at + 86400000, duration = 7200)
        repo.saveActivity(source, moved, pack)
        val before = repo.current()
        assertTrue(runCatching { repo.saveActivity(draft.source, entered(source), pack) }.isFailure)
        assertEquals(before, repo.current())
        assertTrue(runCatching { repo.saveActivity(draft.initial, entered(source), pack) }.isFailure)
        assertEquals(before, repo.current())
        repo.deleteWorkout(source.id)
        val deleted = repo.current()
        assertTrue(runCatching { repo.saveActivity(moved, entered(moved), pack) }.isFailure)
        assertEquals(deleted, repo.current()); assertTrue(Snapshot(repo.current(), true).activities.isEmpty())
    }

    @Test fun explicitCompletionKeepsThePlannedIdentityAndNeverFusesAnotherNearbyRealization() = database { repo ->
        val source = planned(); savePlanned(repo, source)
        val nearby = entered(source).copy(id = "separate-realization", at = now - 1000)
        repo.put("activity", nearby.id, Codec.json.encodeToString(nearby), nearby.at)
        repo.saveActivity(source, entered(source), pack)
        val activities = Snapshot(repo.current(), true).activities
        assertEquals(setOf(source.id, nearby.id), activities.map { it.id }.toSet())
        assertEquals(nearby, activities.single { it.id == nearby.id })
        assertEquals(entered(source), activities.single { it.id == source.id })
    }

    @Test fun anUnchangedCourseStillRequiresACurrentCalendarAndCannotBeRealizedTwice() = database { repo ->
        val midnight = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val course = SportEngagement("club", "Natation déclarée", "swim", SportEngagement.Recurrence.ONE_OFF,
            dayAt = midnight, startMinute = 1110, minutes = 60, zoneId = zone.id)
        repo.saveSportEngagement(course)
        val ref = ActivityCourseRef(course.id, midnight)
        val first = planned("first-course-plan").copy(sport = "swim", at = now - 300000, course = ref)
        val second = first.copy(id = "second-course-plan")
        savePlanned(repo, first); savePlanned(repo, second)
        val firstValue = PlannedActivityRealization.prepare(first, now).initial
        repo.saveActivity(first, firstValue, pack)
        val before = repo.current()
        assertTrue(runCatching { repo.saveActivity(second, PlannedActivityRealization.prepare(second, now).initial, pack) }.isFailure)
        assertEquals(before, repo.current())
        assertEquals(ActivityState.PLANNED, Snapshot(repo.current(), true).activities.single { it.id == second.id }.state)
        val otherCourse = course.copy(id = "cancelled-club")
        repo.saveSportEngagement(otherCourse)
        val waiting = first.copy(id = "cancelled-course-plan", course = ActivityCourseRef(otherCourse.id, midnight))
        savePlanned(repo, waiting)
        val prepared = PlannedActivityRealization.prepare(waiting, now)
        repo.saveSportEngagement(otherCourse.copy(status = SportEngagement.Status.SUSPENDED))
        val suspended = repo.current()
        assertTrue(runCatching { repo.saveActivity(prepared.source, prepared.initial, pack) }.isFailure)
        assertEquals(suspended, repo.current())
    }
}
