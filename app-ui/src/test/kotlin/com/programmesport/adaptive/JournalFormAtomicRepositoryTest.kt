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
class JournalFormAtomicRepositoryTest {
    private val at = Instant.parse("2026-03-08T11:30:00.123Z").toEpochMilli()
    private val observation = Observation("observation", "weight", 80.125, "kg", at, "Pacific/Auckland",
        Source(Origin.IMPORTED, "SYNTHETIC provider", "record-42", at, SourceDataDomain.HEALTH), "Source originale")
    private val equipment = Equipment("machine", "SYNTHETIC machine", LoadKind.MACHINE,
        values = listOf(50.125, 60.375), confirmed = true, source = "import")
    private val pain = Pain("pain", "knee", "left", 3, at, "effort", setOf("zone"),
        medicalAdvice = "SYNTHETIC conseil déclaré", reviewAt = at + 60_001)
    private fun test(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try { block(Repository(db, Clock.fixed(Instant.parse("2026-11-13T12:00:00Z"), ZoneOffset.UTC))) }
        finally { db.close() }
    }
    private suspend fun refuses(block: suspend () -> Unit) {
        try { block(); fail("Un ancien formulaire ne doit pas remplacer sa source") } catch (_: IllegalArgumentException) { }
    }
    @Test fun observationSameIdConcurrentPayloadRefusesWithoutWritesAndAReviewedEditPreservesProvenanceAndUndo() = test { repo ->
        repo.put("observation", observation.id, Codec.json.encodeToString(observation), observation.at, source = "import", sourceId = "SYNTHETIC-import-id")
        val fresh = observation.copy(value = 79.25)
        repo.saveObservation(observation, fresh)
        val before = repo.current()
        refuses { repo.saveObservation(observation, observation.copy(value = 78.0)) }
        assertEquals(before, repo.current())
        val next = fresh.copy(context = "Contexte relu")
        val undo = repo.saveObservation(fresh, next)
        val head = repo.current().single { it.kind == "observation" }
        assertEquals("import", head.source)
        assertEquals("SYNTHETIC-import-id", head.sourceId)
        assertEquals(observation.source, Snapshot(repo.current(), true).observations.single().source)
        assertEquals(observation.at, Snapshot(repo.current(), true).observations.single().at)
        repo.undoJournalChange(undo)
        assertEquals(listOf(fresh), Snapshot(repo.current(), true).observations)
    }
    @Test fun equipmentCreationFromAbsentCanonicalHeadIsOnceOnlyAndAConcurrentRangeCannotBeOverwritten() = test { repo ->
        repo.saveEquipment(null, equipment)
        val before = repo.current()
        refuses { repo.saveEquipment(null, equipment.copy(confirmed = false)) }
        assertEquals(before, repo.current())
        val fresh = equipment.copy(values = listOf(42.125, 62.375))
        repo.saveEquipment(equipment, fresh)
        val concurrent = repo.current()
        refuses { repo.saveEquipment(equipment, equipment.copy(confirmed = false)) }
        assertEquals(concurrent, repo.current())
        assertEquals(listOf(fresh), Snapshot(repo.current(), true).equipment)
        repo.delete("equipment", equipment.id)
        val deleted = repo.current()
        refuses { repo.saveEquipment(null, equipment) }
        refuses { repo.saveEquipment(fresh, fresh) }
        assertEquals(deleted, repo.current())
    }
    @Test fun explicitlySeparateCompatibleManualActivitiesNeverMergeAndUndoRemovesOnlyTheTwoNewHeads() = test { repo ->
        fun activity(id: String) = Activity(id, "run", at, "UTC", duration = 1800, distanceM = 5000.0,
            sources = listOf(Source(Origin.MANUAL, "SYNTHETIC saisie", at = at)))
        val first = activity("first")
        val second = activity("second")
        assertTrue(ActivityFusion.compatible(RawActivityObservation("a", first, receivedAt = at), RawActivityObservation("b", second, receivedAt = at)))
        repo.saveActivity(null, first)
        val before = repo.current()
        val undo = repo.saveActivity(null, second)
        val state = Snapshot(repo.current(), true)
        assertEquals(setOf(first.id, second.id), state.activities.map { it.id }.toSet())
        assertEquals(setOf("manual:second"), state.activities.single { it.id == second.id }.rawObservationIds)
        val committed = repo.current()
        refuses { repo.saveActivity(null, second) }
        assertEquals(committed, repo.current())
        repo.undoJournalChange(undo)
        assertEquals(before.map { it.kind to it.entity }.toSet(), repo.current().map { it.kind to it.entity }.toSet())
        assertEquals(listOf(first.id), Snapshot(repo.current(), true).activities.map { it.id })
        assertEquals(before.filter { it.kind == "activity" }, repo.current().filter { it.kind == "activity" })
    }
    @Test fun painPausesTheRealSessionButUndoNeverResumesItAndALateGuardFailureRollsEverythingBack() = test { repo ->
        val plan = Plan("plan", "SYNTHETIC séance", "strength", listOf(Step("main", "pushup", Block.MAIN, 1, reps = 5, rest = 60, instruction = "SYNTHETIC instruction", purpose = "SYNTHETIC purpose")))
        val session = SessionReducer.start("session", plan, at)
        repo.put("session", session.id, Codec.json.encodeToString(session), session.started)
        val before = repo.current()
        var checks = 0
        refuses { repo.savePain(null, pain) { if (++checks == 2) throw IllegalArgumentException("SYNTHETIC owner changed") } }
        assertEquals(before, repo.current())
        assertEquals(session, Snapshot(repo.current(), true).sessions.single())
        val undo = repo.savePain(null, pain)
        assertEquals(Stage.PAUSED, Snapshot(repo.current(), true).sessions.single().stage)
        repo.undoJournalChange(undo)
        assertTrue(Snapshot(repo.current(), true).pain.isEmpty())
        assertEquals(Stage.PAUSED, Snapshot(repo.current(), true).sessions.single().stage)
    }
    @Test fun anActivityCorrectionKeepsItsMeasuredSetsSourcesAndRawIdentitiesAndRejectsAChangedHead() = test { repo ->
        val set = SetResult("set", "step", "bench", Block.MAIN, 1, at + 1000,
            Load(LoadKind.BAR_TOTAL, 50.125, "bar20", 20.0), reps = 5, rir = 2, techniqueOk = true)
        val original = Activity("recorded", "strength", at, "Pacific/Auckland", duration = 120,
            sources = listOf(Source(Origin.IMPORTED, "SYNTHETIC device", "record", at)), sets = listOf(set),
            rawObservationIds = setOf("imported-source"), activeDuration = 110, effortContinuity = EffortContinuity.DATA_GAPS)
        repo.put("activity", original.id, Codec.json.encodeToString(original), original.at, source = "import", sourceId = "SYNTHETIC-activity-import")
        val revised = original.copy(notes = "Une précision", corrected = true)
        repo.saveActivity(original, revised)
        val before = repo.current()
        refuses { repo.saveActivity(original, original.copy(notes = "Ancien formulaire")) }
        refuses { repo.saveActivity(revised, revised.copy(rawObservationIds = emptySet())) }
        assertEquals(before, repo.current())
        val stored = Snapshot(before, true).activities.single()
        assertEquals(original.sets, stored.sets)
        assertEquals(original.activeDuration, stored.activeDuration)
        assertEquals(original.effortContinuity, stored.effortContinuity)
        assertEquals(original.sources, stored.sources)
        assertEquals(original.zone, stored.zone)
        assertEquals(original.at, stored.at)
        assertEquals("SYNTHETIC-activity-import", before.single { it.kind == "activity" }.sourceId)
    }
}
