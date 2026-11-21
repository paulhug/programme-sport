package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.Instant
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * D-62 (accord du propriétaire du 21/11/2026) : une famille en échec met le run en PAUSED ; une AUTRE famille complète
 * reste publiable. Un run annulé, lui, ne l'est jamais. Vraie base Santé ; seul le contrôle de statut est visé ici.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class HealthPausedRunPublicationTest {
    private fun run(data: HealthDataStore): HealthImportRun {
        val choice = HealthConnectImportChoice("2026-10-24", "2026-11-22", "UTC", listOf("DistanceRecord"))
        return data.begin(buildJsonObject { put("hcChoice", choice.json()) }, listOf(HealthImportTask("hc.DistanceRecord.snapshot",
            buildJsonObject { put("channel", "health_connect"); put("type", "DistanceRecord"); put("mode", "snapshot")
                put("from", "2026-10-24T00:00:00Z"); put("until", "2026-11-22T00:00:00Z") })),
            Instant.parse("2026-11-21T10:00:00Z"), source = HealthImportSource.HEALTH_CONNECT)
    }
    private fun owner(data: HealthDataStore, runId: String): String {
        val choice = HealthConnectImportChoice("2026-10-24", "2026-11-22", "UTC", listOf("DistanceRecord"))
        val ticket = buildJsonObject { put("token", "0123456789abcdef0123456789abcdef"); put("choice", choice.json())
            put("phase", "RUNNING"); put("runId", runId) }.toString()
        assertTrue(data.compareManualImportTicket(data.setting(HealthConnectDurableImport.SETTING), ticket))
        return ticket
    }
    private fun failure(block: () -> Unit) = runCatching(block).exceptionOrNull()?.message

    @Test fun aPausedRunStillAdmitsTheSelectivePublicationOfAnotherFamily() {
        val db = SyntheticHealthDatabase()
        try {
            val r = run(db.data); db.data.pause(r.id, "SYNTHETIC_OTHER_FAMILY_FAILED")
            assertEquals(HealthImportStatus.PAUSED, db.data.run(r.id)!!.status)
            val message = failure { db.data.confirmHealthConnectFamily(r.id, "DistanceRecord", owner(db.data, r.id)) }
            assertNotEquals("le statut PAUSED ne bloque plus la publication sélective", "HEALTH_IMPORT_RUN_NOT_PUBLISHABLE", message)
        } finally { db.helper.close() }
    }

    @Test fun aCancelledRunIsNeverPublishable() {
        val db = SyntheticHealthDatabase()
        try {
            val r = run(db.data); val ticket = owner(db.data, r.id)
            db.data.cancel(r.id, true, HealthImportSource.HEALTH_CONNECT)
            assertNotNull(failure { db.data.confirmHealthConnectFamily(r.id, "DistanceRecord", ticket) })
        } finally { db.helper.close() }
    }
}
