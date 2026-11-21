package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Passes 5 et 6 du S21+ : un import en échec dont le run est resté en attente sans être publiable ne doit jamais bloquer
 * un import neuf, que l'on appuie sur « Importer » (autre période) ou sur « Reprendre » (même période). Vraie base Santé.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class HealthManualStaleRunTest {
    private val now = Instant.parse("2026-11-21T12:00:00Z")
    private val transport = object : HealthConnectArchiveTransport {
        override suspend fun allowed(type: String) = true
        override suspend fun reserve(type: String) = "SYNTHETIC-token"
        override suspend fun snapshot(type: String, from: Instant, until: Instant, cursor: ArchiveCursor): ArchiveBatch = error("not read in this test")
        override suspend fun changes(type: String, token: String): HealthConnectSourceChanges = error("not read in this test")
    }
    private fun choice(from: String) = HealthConnectImportChoice(from, "2026-11-22", "UTC", listOf("ExerciseSessionRecord"))

    private fun seedStaleFailure(data: HealthDataStore, status: HealthImportStatus): String {
        val old = choice("2026-10-24")
        val run = data.begin(buildJsonObject { put("hcChoice", old.json()) }, listOf(HealthImportTask("hc.ExerciseSessionRecord.snapshot",
            buildJsonObject { put("channel", "health_connect"); put("type", "ExerciseSessionRecord"); put("mode", "snapshot")
                put("from", "2026-10-24T00:00:00Z"); put("until", "2026-11-22T00:00:00Z") })), now.minusSeconds(3 * 86_400),
            source = HealthImportSource.HEALTH_CONNECT)
        if (status == HealthImportStatus.PAUSED) data.pause(run.id, "SYNTHETIC")
        val ticket = buildJsonObject {
            put("token", "0123456789abcdef0123456789abcdef"); put("choice", old.json()); put("phase", "FAILED")
            put("runId", run.id); putJsonArray("failedTypes") { add("ExerciseSessionRecord") }; put("faultCode", "X:java.lang.IllegalStateException")
        }.toString()
        assertTrue(data.compareManualImportTicket(data.setting(HealthConnectDurableImport.SETTING), ticket))
        return run.id
    }

    private fun importer(data: HealthDataStore, scheduled: MutableList<String>) =
        HealthConnectDurableImport(data, transport, { HealthManualAccess.AVAILABLE }, { token, _, _ -> scheduled += token }, { now })

    @Test fun importingAnotherPeriodAbandonsAStuckReadingRunAndStartsFresh() = runBlocking {
        val db = SyntheticHealthDatabase()
        try {
            val stale = seedStaleFailure(db.data, HealthImportStatus.READING)
            val scheduled = mutableListOf<String>()
            val token = importer(db.data, scheduled).startManual(choice("2026-08-23"))
            assertEquals(HealthImportStatus.CANCELLED, db.data.run(stale)!!.status)
            val state = HealthConnectDurableImport.latestManual(db.data)!!
            assertEquals(HealthManualImportPhase.RUNNING, state.phase)
            assertNotEquals("un run neuf, pas l'ancien", stale, state.runId)
            assertEquals(listOf(token), scheduled)
        } finally { db.helper.close() }
    }

    @Test fun resumingTheSamePeriodOfAStuckRunAlsoStartsFresh() = runBlocking {
        val db = SyntheticHealthDatabase()
        try {
            val stale = seedStaleFailure(db.data, HealthImportStatus.READING)
            importer(db.data, mutableListOf()).startManual(choice("2026-10-24"))
            assertEquals(HealthImportStatus.CANCELLED, db.data.run(stale)!!.status)
            assertNotEquals(stale, HealthConnectDurableImport.latestManual(db.data)!!.runId)
        } finally { db.helper.close() }
    }
}
