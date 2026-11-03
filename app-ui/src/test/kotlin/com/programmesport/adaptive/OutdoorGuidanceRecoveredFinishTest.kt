package com.programmesport.adaptive

import com.programmesport.GeoPoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.outing.*
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Real runtimes and resume files with a synthetic journal adapter, not a durability or process-death qualification. */
class OutdoorGuidanceRecoveredFinishTest {
    @get:Rule val files = TemporaryFolder()
    private var time = Instant.parse("2027-06-21T10:00:00Z")
    private val origin = GeoPoint(45.0, 6.0)
    private val route = RunningRoute("synthetic-recovered", "Synthetic recovery", origin,
        listOf(origin, GeoPoint(45.005, 6.0)), 556.0, null, null, mode = RunMode.EASY, computedAt = 1)

    // This liaison test observes journal events and STOP failures. Directory fsync and
    // encryption belong to their existing Android qualification, not this host adapter.
    private class SyntheticJournal(private val root: File) : OutingPersistence {
        var rejectStop = false
        private fun file(id: String) = File(root, "$id.jsonl")
        override fun append(id: String, line: String) {
            val mark = Json.parseToJsonElement(line).jsonObject["mark"] as? JsonObject
            if (rejectStop && mark?.get("kind")?.jsonPrimitive?.content == "STOP") {
                throw IOException("SYNTHETIC_STOP_NOT_COMMITTED")
            }
            root.mkdirs()
            file(id).appendText(line + "\n")
        }
        override fun lines(id: String) = file(id).takeIf { it.isFile }?.readLines().orEmpty()
        override fun ids() = root.listFiles().orEmpty().filter { it.isFile }.map { it.nameWithoutExtension }
        override fun delete(id: String) = file(id).delete()
    }

    private inner class Fixture {
        val directory = files.newFolder()
        val resume = File(directory, "guidance")
        val snapshot = File(resume, "resume.json")
        val storage = SyntheticJournal(File(directory, "recordings"))
        val store = OutingStore(storage)
        fun guidance() = OutdoorGuidanceRuntime(resume, { time }, { LocalDate.of(2027, 6, 21) })
        fun recording(guidance: OutdoorGuidanceRuntime) = OutdoorRecordingRuntime(OutingStore(storage)) { time }.also {
            it.guidance = guidance
        }
        suspend fun begin(): String {
            val guidance = guidance()
            val first = recording(guidance)
            first.start(OutdoorKind.WALK, "Synthetic outing", route.distanceM, route.id, true, true)
            assertTrue(guidance.open(route, OutdoorKind.WALK))
            first.accept(origin.lat, origin.lon, time, 5.0, null)
            time = time.plusSeconds(10)
            first.accept(45.0001, 6.0, time, 5.0, null)
            assertTrue(snapshot.isFile)
            return first.state.value.metadata!!.id
        }
    }

    @Test fun finishingRecoveredOutingWithoutReopeningGuidanceRemovesOnlyItsResumeSnapshot() = runBlocking {
        val fixture = Fixture()
        val id = fixture.begin()
        val metadata = fixture.store.metadata(id)
        val samples = fixture.store.readJournal(id)
        val guidance = fixture.guidance()
        val recovered = fixture.recording(guidance)
        recovered.refresh()
        assertEquals(OutdoorRecordingPhase.INTERRUPTED, recovered.state.value.phase)
        assertFalse(guidance.state.value.active)
        time = time.plusSeconds(60)

        recovered.finish()

        assertEquals(OutdoorRecordingPhase.FINISHED, recovered.state.value.phase)
        assertFalse("An unopened guidance runtime must also retire the finished outing's snapshot", fixture.snapshot.exists())
        assertEquals(listOf(id), fixture.store.ids())
        assertEquals(metadata, fixture.store.metadata(id))
        assertEquals(samples, fixture.store.readJournal(id))
        assertEquals(RecorderPhase.STOPPED, fixture.store.loadRecording(id)!!.phase)
        assertEquals(1, fixture.store.readMarks(id).count { it.kind == OutingMarkKind.STOP })

        recovered.start(OutdoorKind.WALK, "Next synthetic outing", route.distanceM, route.id, true, true)
        assertTrue(guidance.open(route, OutdoorKind.WALK))
        assertFalse("A new outing cannot inherit the finished outing's guidance", guidance.state.value.resumed)
        assertNull(guidance.state.value.update)
        assertNotEquals(id, recovered.state.value.metadata!!.id)
    }

    @Test fun rejectedStopKeepsTheSnapshotAndRecordingRecoverableUntilTheStopCommits() = runBlocking {
        val fixture = Fixture()
        val id = fixture.begin()
        val samples = fixture.store.readJournal(id)
        val before = fixture.snapshot.readBytes()
        val guidance = fixture.guidance()
        val recovered = fixture.recording(guidance)
        recovered.refresh()
        time = time.plusSeconds(60)
        fixture.storage.rejectStop = true

        val failure = runCatching { recovered.finish() }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertEquals("SYNTHETIC_STOP_NOT_COMMITTED", failure!!.message)
        assertArrayEquals(before, fixture.snapshot.readBytes())
        assertEquals(samples, fixture.store.readJournal(id))
        assertFalse(fixture.store.readMarks(id).any { it.kind == OutingMarkKind.STOP })
        assertEquals(OutdoorRecordingPhase.INTERRUPTED, recovered.state.value.phase)
        assertTrue(guidance.open(route, OutdoorKind.WALK))
        assertTrue(guidance.state.value.resumed)

        fixture.storage.rejectStop = false
        recovered.finish()

        assertFalse(fixture.snapshot.exists())
        assertFalse(guidance.state.value.active)
        assertEquals(RecorderPhase.STOPPED, fixture.store.loadRecording(id)!!.phase)
        assertEquals(samples, fixture.store.readJournal(id))
    }
}
