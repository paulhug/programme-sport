package com.programmesport.adaptive

import com.programmesport.GeoPoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.nav.CourseCues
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
        var rejectStart = false
        var rejectPause = false
        private fun file(id: String) = File(root, "$id.jsonl")
        override fun append(id: String, line: String) {
            val mark = Json.parseToJsonElement(line).jsonObject["mark"] as? JsonObject
            if (rejectPause && mark?.get("kind")?.jsonPrimitive?.content == "PAUSE") {
                throw IOException("SYNTHETIC_PAUSE_NOT_COMMITTED")
            }
            if (rejectStop && mark?.get("kind")?.jsonPrimitive?.content == "STOP") {
                throw IOException("SYNTHETIC_STOP_NOT_COMMITTED")
            }
            if (rejectStart && mark?.get("kind")?.jsonPrimitive?.content == "START") {
                throw IOException("SYNTHETIC_START_NOT_COMMITTED")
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
        fun blockCleanup(): File = File(resume, "resume.json.tmp").also {
            check(it.mkdir())
            File(it, "SYNTHETIC-retained").writeText("keep")
        }
        suspend fun finishWithoutGuidanceOwner() {
            // Inject the valid checkpoint left by an older process: STOP is canonical,
            // while the separate guidance owner never received its retirement call.
            val recovered = OutdoorRecordingRuntime(OutingStore(storage)) { time }
            recovered.refresh()
            time = time.plusSeconds(60)
            recovered.finish()
            assertTrue(snapshot.isFile)
        }
    }

    private class Output(private val failSilence: Boolean = false) : GuidanceOutput {
        var silences = 0
        override fun speak(cue: CourseCues.Cue) {}
        override fun haptic(pattern: CourseCues.Haptic) {}
        override fun silence() {
            silences++
            if (failSilence) throw IllegalStateException("SYNTHETIC_AUDIO_STOP_UNCONFIRMED")
        }
    }

    @Test fun committedPauseRemainsPausedWhenAudioCannotBePaused() = runBlocking {
        val fixture = Fixture()
        val guidance = fixture.guidance()
        val recording = fixture.recording(guidance)
        recording.start(OutdoorKind.WALK, "Synthetic outing", null, route.id, true, true)
        assertTrue(guidance.open(route, OutdoorKind.WALK))
        val id = recording.state.value.metadata!!.id
        guidance.output = object : GuidanceOutput {
            override fun speak(cue: CourseCues.Cue) {}
            override fun haptic(pattern: CourseCues.Haptic) {}
            override fun silence() {}
            override fun pause() { throw IllegalStateException("SYNTHETIC_AUDIO_PAUSE_FAILED") }
        }
        time = time.plusSeconds(10)

        val failure = runCatching { recording.pause() }.exceptionOrNull()

        assertNull("An audio failure cannot invalidate a committed PAUSE", failure)
        assertEquals(OutdoorRecordingPhase.PAUSED, recording.state.value.phase)
        assertEquals(RecorderPhase.PAUSED, fixture.store.loadRecording(id)!!.phase)
        assertEquals(1, fixture.store.readMarks(id).count { it.kind == OutingMarkKind.PAUSE })
        assertTrue(guidance.state.value.message.orEmpty().contains("confirm"))
        assertEquals(guidance.state.value.message, recording.state.value.message)
        assertEquals("Snapshot persistence must still run after an audio failure", time.toEpochMilli(),
            Json.parseToJsonElement(fixture.snapshot.readText()).jsonObject.getValue("savedAt").jsonPrimitive.long)
        guidance.output = null
        recording.resume(true, true)
        assertEquals(OutdoorRecordingPhase.RECORDING, recording.state.value.phase)
        assertEquals(1, fixture.store.readMarks(id).count { it.kind == OutingMarkKind.RESUME })
    }

    @Test fun committedPauseRemainsPausedWhenGuidanceSnapshotCannotBeSaved() = runBlocking {
        val fixture = Fixture()
        val guidance = fixture.guidance()
        val recording = fixture.recording(guidance)
        recording.start(OutdoorKind.WALK, "Synthetic outing", null, route.id, true, true)
        assertTrue(guidance.open(route, OutdoorKind.WALK))
        val id = recording.state.value.metadata!!.id
        val samples = fixture.store.readJournal(id)
        fixture.blockCleanup()
        time = time.plusSeconds(10)

        val failure = runCatching { recording.pause() }.exceptionOrNull()

        assertNull("A secondary guidance snapshot cannot invalidate a committed PAUSE", failure)
        assertEquals(OutdoorRecordingPhase.PAUSED, recording.state.value.phase)
        assertEquals(RecorderPhase.PAUSED, fixture.store.loadRecording(id)!!.phase)
        assertEquals(samples, fixture.store.readJournal(id))
        assertEquals(1, fixture.store.readMarks(id).count { it.kind == OutingMarkKind.PAUSE })
        assertTrue(guidance.state.value.message.orEmpty().contains("reprise"))
        assertEquals(guidance.state.value.message, recording.state.value.message)
    }

    @Test fun rejectedPauseIsNotPresentedAsCommittedAndDoesNotTouchGuidance() = runBlocking {
        val fixture = Fixture()
        val guidance = fixture.guidance()
        val recording = fixture.recording(guidance)
        recording.start(OutdoorKind.WALK, "Synthetic outing", null, route.id, true, true)
        assertTrue(guidance.open(route, OutdoorKind.WALK))
        val id = recording.state.value.metadata!!.id
        val before = fixture.snapshot.readBytes()
        fixture.storage.rejectPause = true
        time = time.plusSeconds(10)

        val failure = runCatching { recording.pause() }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertEquals(OutdoorRecordingPhase.RECORDING, recording.state.value.phase)
        assertFalse(fixture.store.readMarks(id).any { it.kind == OutingMarkKind.PAUSE })
        assertArrayEquals(before, fixture.snapshot.readBytes())

        fixture.storage.rejectPause = false
        recording.accept(origin.lat, origin.lon, time, 5.0, null)
        assertEquals("A refused PAUSE must not leave the recorder silently paused", 1, recording.state.value.samples)
        assertEquals(1, fixture.store.readJournal(id).size)
        time = time.plusSeconds(10)
        recording.pause()
        assertEquals(OutdoorRecordingPhase.PAUSED, recording.state.value.phase)
        assertEquals(RecorderPhase.PAUSED, fixture.store.loadRecording(id)!!.phase)
        assertEquals(1, fixture.store.readMarks(id).count { it.kind == OutingMarkKind.PAUSE })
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

    @Test fun cleanupFailureStopsGuidanceAndKeepsTheCommittedFinishVisible() = runBlocking {
        val fixture = Fixture()
        val id = fixture.begin()
        val samples = fixture.store.readJournal(id)
        val guidance = fixture.guidance()
        val recovered = fixture.recording(guidance)
        recovered.refresh()
        assertTrue(guidance.open(route, OutdoorKind.WALK))
        val output = Output().also { guidance.output = it }
        val blocked = fixture.blockCleanup()
        time = time.plusSeconds(60)

        val failure = runCatching { recovered.finish() }.exceptionOrNull()

        assertNull("A cleanup refusal cannot turn an already committed STOP into an interruption", failure)
        assertEquals(RecorderPhase.STOPPED, fixture.store.loadRecording(id)!!.phase)
        assertEquals(OutdoorRecordingPhase.FINISHED, recovered.state.value.phase)
        assertEquals(1, output.silences)
        assertFalse(guidance.state.value.active)
        assertFalse(guidance.state.value.announcing)
        assertTrue(guidance.state.value.message.orEmpty().contains("nettoyage"))
        assertEquals(guidance.state.value.message, recovered.state.value.message)
        assertEquals("keep", File(blocked, "SYNTHETIC-retained").readText())
        assertEquals(samples, fixture.store.readJournal(id))
        assertFalse("A failed retirement cannot be reopened while cleanup is still refused",
            guidance.open(route, OutdoorKind.WALK))
    }

    @Test fun aNewOutingRetiresAValidResidualCheckpointBeforeCreatingAnotherJournal() = runBlocking {
        val fixture = Fixture()
        val id = fixture.begin()
        val samples = fixture.store.readJournal(id)
        fixture.finishWithoutGuidanceOwner()
        val guidance = fixture.guidance()
        val next = fixture.recording(guidance)
        next.refresh()
        assertEquals(OutdoorRecordingPhase.FINISHED, next.state.value.phase)

        next.start(OutdoorKind.WALK, "Next outing", route.distanceM, route.id, true, true)

        assertFalse("The previous valid checkpoint must be retired before the new outing can guide", fixture.snapshot.exists())
        assertNotEquals(id, next.state.value.metadata!!.id)
        assertEquals(samples, fixture.store.readJournal(id))
        assertTrue(guidance.open(route, OutdoorKind.WALK))
        assertFalse(guidance.state.value.resumed)
    }

    @Test fun refusedCleanupCreatesNoNewOutingAndTheServiceKeepsCanonicalFinishedHistory() = runBlocking {
        val fixture = Fixture()
        val id = fixture.begin()
        fixture.finishWithoutGuidanceOwner()
        val blocked = fixture.blockCleanup()
        val guidance = fixture.guidance()
        val next = fixture.recording(guidance)
        next.refresh()
        val ticket = requireNotNull(next.commandTicket())
        assertTrue(next.attachService("synthetic-owner", ticket))

        val failure = runCatching { next.start(OutdoorKind.WALK, "Refused outing", null, route.id, true, true) }.exceptionOrNull()

        assertNotNull("A fresh recording cannot inherit a checkpoint whose retirement failed", failure)
        assertEquals(listOf(id), fixture.store.ids())
        next.failClosedFromService("synthetic-owner", ticket, "Synthetic command failed")
        assertEquals(OutdoorRecordingPhase.FINISHED, next.state.value.phase)
        assertEquals(id, next.state.value.metadata!!.id)
        assertTrue(next.state.value.message.orEmpty().contains("nettoyage"))
        assertEquals(RecorderPhase.STOPPED, fixture.store.loadRecording(id)!!.phase)
        assertTrue(File(blocked, "SYNTHETIC-retained").delete())
        assertTrue(blocked.delete())
        next.start(OutdoorKind.WALK, "Accepted next outing", null, route.id, true, true)
        assertTrue(guidance.open(route, OutdoorKind.WALK))
        assertFalse(guidance.state.value.resumed)
    }

    @Test fun anUnconfirmedAudioStopCannotKeepGuidanceActiveOrSkipSnapshotCleanup() = runBlocking {
        val fixture = Fixture()
        fixture.begin()
        val guidance = fixture.guidance()
        assertTrue(guidance.open(route, OutdoorKind.WALK))
        val output = Output(failSilence = true).also { guidance.output = it }

        val failure = runCatching { guidance.close() }.exceptionOrNull()

        assertNull(failure)
        assertEquals(1, output.silences)
        assertFalse(guidance.state.value.active)
        assertFalse(guidance.state.value.announcing)
        assertFalse(fixture.snapshot.exists())
        assertTrue(guidance.state.value.message.orEmpty().contains("annonces"))
        assertTrue(guidance.state.value.message.orEmpty().contains("confirm"))
    }

    @Test fun failureAfterCreatingNewMetadataDoesNotReuseThePreviousFinishedViewAsProof() = runBlocking {
        val fixture = Fixture()
        val previousId = fixture.begin()
        fixture.finishWithoutGuidanceOwner()
        val next = fixture.recording(fixture.guidance())
        next.refresh()
        assertEquals(OutdoorRecordingPhase.FINISHED, next.state.value.phase)
        val ticket = requireNotNull(next.commandTicket())
        assertTrue(next.attachService("synthetic-owner", ticket))
        fixture.storage.rejectStart = true

        assertTrue(runCatching { next.start(OutdoorKind.WALK, "Incomplete creation", null, route.id, true, true) }.exceptionOrNull() is IOException)
        next.failClosedFromService("synthetic-owner", ticket, "Synthetic new recording failed")

        assertEquals(2, fixture.store.ids().size)
        assertEquals(OutdoorRecordingPhase.INTERRUPTED, next.state.value.phase)
        val incompleteId = fixture.store.ids().single { it != previousId }
        assertEquals(fixture.store.metadata(incompleteId), next.state.value.metadata)
        assertEquals(0, next.state.value.samples)
        assertEquals(0.0, next.state.value.report!!.distanceM, 0.0)
    }
}
