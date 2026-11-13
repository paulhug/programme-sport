package com.programmesport.experience.health

import com.programmesport.HealthAutoStatus
import com.programmesport.HealthAutoConfig
import com.programmesport.HealthCategory
import com.programmesport.Codec
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

/** D-57: source measurement time, successful synchronization and family outcome are independent. */
class HealthSyncReadableTest {
    private val now = Instant.parse("2026-11-06T08:24:00Z").toEpochMilli()
    private val measured = Instant.parse("2026-11-02T23:40:00Z").toEpochMilli()
    private val synchronized = now - 12 * 60_000
    private val sleep = SyncFamilyResult("samsung_direct:SleepType", "Sommeil", measured, true, true)
    private fun facts(result: SyncResultFacts, enabled: Boolean = true) = SyncFacts(
        SyncAvailability.AVAILABLE, emptyList(), enabled, if (enabled) HealthAutoStatus.READY else HealthAutoStatus.DISABLED,
        false, false, false, synchronized, synchronized, 0, false, false, null, null, now, ZoneId.of("UTC"), result = result)
    private fun result(vararg rows: SyncFamilyResult) = SyncResultFacts("Samsung Health", measured, synchronized, rows.toList())

    @Test fun anUnsupportedPhoneCapabilityKeepsTheDateOfItsPreviouslyImportedMeasurement() {
        val unavailable = SyncFamilyResult("health_connect:MindfulnessSessionRecord", "Pleine conscience", measured,
            true, false, "non disponible sur ce téléphone", unsupported = true)
        val supported = sleep.copy(key = "health_connect:SleepSessionRecord")
        val state = HealthSync.result(facts(result(supported, unavailable).copy(sourceFr = "Health Connect")))
        assertEquals(SyncResultState.CURRENT, state.state)
        assertEquals("À jour · Tout est synchronisé", state.titleFr)
        val detail = state.families.single { it.first.key == unavailable.key }.second
        assertTrue(detail, detail.contains("non disponible sur ce téléphone"))
        assertTrue(detail, detail.contains("jusqu'au 2 novembre"))
        assertFalse(detail.contains("⚠"))
        assertFalse(detail.contains("✓"))
        assertEquals(measured, state.families.single { it.first.key == unavailable.key }.first.latestAt)
    }

    @Test fun currentNamesTheSourceAndShowsMeasurementDateInsteadOfTheRecentSynchronization() {
        val defaults = HealthAutoConfig()
        assertEquals(HealthCategory.entries.toSet(), defaults.categories)
        assertFalse(defaults.enabled)
        assertFalse(defaults.background)
        val optedOut = defaults.copy(categories = setOf(HealthCategory.WEIGHT))
        val restored = Codec.json.decodeFromString(HealthAutoConfig.serializer(),
            Codec.json.encodeToString(HealthAutoConfig.serializer(), optedOut))
        assertEquals(setOf(HealthCategory.WEIGHT), restored.categories)
        assertFalse(restored.enabled)
        val state = HealthSync.result(facts(result(sleep)))
        assertEquals(SyncResultState.CURRENT, state.state)
        assertEquals("À jour · Tout est synchronisé", state.titleFr)
        assertEquals("Données jusqu'au 2 novembre", state.dataFr)
        assertEquals("Samsung Health · Synchronisé il y a 12 min", state.synchronizationFr)
        assertFalse(state.dataFr.contains("aujourd'hui"))
    }

    @Test fun aBackgroundPreviewNamesWhatStillNeedsValidationAndDoesNotAdvanceTheJournalDate() {
        val state = HealthSync.result(facts(result(sleep).copy(pending = 3)))
        assertEquals(SyncResultState.REVIEW, state.state)
        assertEquals("3 nouveautés à valider", state.titleFr)
        assertEquals("Valider", state.actionFr)
        assertEquals(SyncAction.REVIEW, state.action)
        assertEquals("Données jusqu'au 2 novembre", state.dataFr)
        val withoutReliableCount = HealthSync.result(facts(result(sleep)).copy(manualReview = true))
        assertEquals(SyncResultState.REVIEW, withoutReliableCount.state)
        assertEquals("Des données à valider", withoutReliableCount.titleFr)
        assertEquals("Valider", withoutReliableCount.actionFr)
        listOf(HealthAutoStatus.PREVIEW_READY, HealthAutoStatus.NEEDS_REVIEW).forEach { status ->
            val preview = HealthSync.result(facts(result(sleep)).copy(autoStatus = status))
            assertEquals(SyncResultState.REVIEW, preview.state)
            assertEquals("Des données à valider", preview.titleFr)
        }
    }

    @Test fun incompleteSleepAndWithdrawnPermissionCanNeverBecomeAllSynchronized() {
        val failed = sleep.copy(complete = false, reasonFr = "lecture incomplète, reprise automatique")
        val state = HealthSync.result(facts(result(failed)))
        assertEquals(SyncResultState.LATE, state.state)
        assertEquals("Synchronisé, sauf : Sommeil", state.titleFr)
        assertTrue(state.synchronizationFr.contains("lecture incomplète, reprise automatique"))
        assertFalse(state.titleFr.contains("Tout est synchronisé"))
        val permission = HealthSync.result(facts(result(sleep.copy(authorized = false, complete = false, reasonFr = "autorisation retirée"))))
        assertEquals("Tout autoriser", permission.actionFr)
        assertTrue(permission.families.single().second.contains("non autorisé"))
        val unknown = HealthSync.result(facts(result().copy(latestAt = null, journalKnown = false, problemFr = "État local indisponible")))
        assertEquals("Date des données indisponible", unknown.dataFr)
        val retry = HealthSync.result(facts(result(sleep).copy(sourceFr = "Health Connect")).copy(autoStatus = HealthAutoStatus.RETRY))
        assertEquals(SyncResultState.LATE, retry.state)
        assertTrue(retry.synchronizationFr.contains("interrompue"))
        val unknownFamilyRetry = HealthSync.result(facts(result(sleep.copy(complete = false, reasonFr = null))
            .copy(sourceFr = "Health Connect")).copy(autoStatus = HealthAutoStatus.RETRY))
        assertTrue(unknownFamilyRetry.synchronizationFr.contains("interrompue"))
        val failedAttempt = HealthSync.result(facts(result(sleep)).copy(lastAttempt = now))
        assertEquals(SyncResultState.LATE, failedAttempt.state)
        assertTrue(failedAttempt.synchronizationFr.contains("n'a pas abouti"))
        val running = HealthSync.result(facts(result(sleep), enabled = false).copy(readingNow = true))
        assertEquals("Synchronisation en cours", running.titleFr)
        assertEquals(SyncTone.BUSY, running.tone)
    }

    @Test fun stoppedKeepsTheRealImportedDateAndOffersResumeWithoutClaimingNewData() {
        val state = HealthSync.result(facts(result(sleep), enabled = false))
        assertEquals(SyncResultState.STOPPED, state.state)
        assertEquals("Synchronisation arrêtée", state.titleFr)
        assertEquals("Reprendre", state.actionFr)
        assertEquals("Données jusqu'au 2 novembre", state.dataFr)
    }
}
