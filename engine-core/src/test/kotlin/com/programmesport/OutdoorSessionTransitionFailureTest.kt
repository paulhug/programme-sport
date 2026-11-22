package com.programmesport

import com.programmesport.outing.*
import java.io.IOException
import java.time.Instant
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Failure injection before a journal append commits, not an fsync or process-death qualification. */
class OutdoorSessionTransitionFailureTest {
    private class Journal : OutingPersistence {
        val frames = linkedMapOf<String, MutableList<String>>()
        var refused: OutingMarkKind? = null
        override fun append(id: String, line: String) {
            val kind = (Json.parseToJsonElement(line).jsonObject["mark"] as? JsonObject)
                ?.get("kind")?.jsonPrimitive?.content
            if (refused != null && refused?.name == kind) throw IOException("SYNTHETIC_TRANSITION_NOT_COMMITTED")
            frames.getOrPut(id) { mutableListOf() }.add(line)
        }
        override fun lines(id: String): List<String> = frames[id]?.toList().orEmpty()
        override fun ids(): List<String> = frames.keys.toList()
        override fun delete(id: String): Boolean = frames.remove(id) != null
    }
    private val start = Instant.parse("2027-06-21T10:00:00Z")
    private fun at(seconds: Long) = start.plusSeconds(seconds)
    private inner class Fixture {
        val journal = Journal()
        val store = OutingStore(journal)
        val session = OutdoorUse.Session("synthetic-transition", OutdoorKind.WALK, null, store)
        init {
            store.create(OutingMetadata(session.id, OutdoorKind.WALK, "Synthetic transition", start.toEpochMilli()))
            session.start(start)
            session.accept(45.0, 6.0, start, 4.0, 100.0)
            session.accept(45.0001, 6.0, at(10), 4.0, 101.0)
        }
        fun marks() = store.readMarks(session.id)
    }

    @Test fun refusedResumeKeepsTheSessionPausedAndRetryDoesNotInventAnotherTransition() {
        val f = Fixture()
        f.session.pause(at(11))
        val before = f.session.summary()
        val journalBefore = f.journal.lines(f.session.id)
        f.journal.refused = OutingMarkKind.RESUME

        assertTrue(runCatching { f.session.resume(at(20)) }.exceptionOrNull() is IOException)

        assertEquals("A rejected RESUME cannot silently start the recorder", RecorderPhase.PAUSED, f.session.phase)
        assertEquals(before, f.session.summary())
        assertEquals(journalBefore, f.journal.lines(f.session.id))
        f.journal.refused = null
        f.session.resume(at(30))
        assertEquals(RecorderPhase.RECORDING, f.session.phase)
        assertEquals(1, f.marks().count { it.kind == OutingMarkKind.RESUME })
        f.session.accept(45.01, 6.0, at(31), 4.0, 100.0)
        assertEquals("An unmeasured pause must not become a long leg", before.distanceM, f.session.summary().distanceM, 0.0)
    }

    @Test fun refusedStopWhileRecordingKeepsTheSessionAcceptingPointsAndAllowsOneCommittedRetry() {
        val f = Fixture()
        val before = f.session.summary()
        val journalBefore = f.journal.lines(f.session.id)
        f.journal.refused = OutingMarkKind.STOP

        assertTrue(runCatching { f.session.stop(at(11)) }.exceptionOrNull() is IOException)

        assertEquals("A rejected STOP cannot strand a live recorder in STOPPED", RecorderPhase.RECORDING, f.session.phase)
        assertEquals(before, f.session.summary())
        assertEquals(journalBefore, f.journal.lines(f.session.id))
        f.journal.refused = null
        f.session.accept(45.0002, 6.0, at(20), 4.0, 102.0)
        val result = f.session.stop(at(21))
        assertEquals(RecorderPhase.STOPPED, f.session.phase)
        assertEquals(1, f.marks().count { it.kind == OutingMarkKind.STOP })
        assertEquals(3, f.store.readJournal(f.session.id).size)
        assertEquals(20_000L, result.movingMs)
    }

    @Test fun refusedStopDuringPauseKeepsThePauseAndCommittedRetryAddsNoResume() {
        val f = Fixture()
        f.session.pause(at(11))
        val before = f.session.summary()
        val journalBefore = f.journal.lines(f.session.id)
        f.journal.refused = OutingMarkKind.STOP

        assertTrue(runCatching { f.session.stop(at(40)) }.exceptionOrNull() is IOException)

        assertEquals(RecorderPhase.PAUSED, f.session.phase)
        assertEquals(before, f.session.summary())
        assertEquals(journalBefore, f.journal.lines(f.session.id))
        f.journal.refused = null
        f.session.stop(at(50))
        assertEquals(listOf(OutingMarkKind.START, OutingMarkKind.PAUSE, OutingMarkKind.STOP), f.marks().map { it.kind })
        assertEquals(10_000L, f.store.recover(f.session.id)!!.movingMs)
        assertEquals(50_000L, f.store.recover(f.session.id)!!.elapsedMs)
    }
}
