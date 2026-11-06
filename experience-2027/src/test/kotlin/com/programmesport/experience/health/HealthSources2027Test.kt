package com.programmesport.experience.health

import com.programmesport.HealthAutoStatus
import com.programmesport.healtharchive.HealthImportStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** « Données et sources » : DÉMONSTRATION sur des faits synthétiques, horloge fixée. */
class HealthSources2027Test {
    private val zone = ZoneId.of("Europe/Paris")
    private fun ms(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()
    private fun inst(s: String) = Instant.ofEpochMilli(ms(s))
    private val now = ms("2026-10-11T10:00:00")
    private val none = listOf(SyncCategory("Pas quotidiens", false, false), SyncCategory("Sommeil quotidien", false, false))

    private fun sync(categories: List<SyncCategory> = none, enabled: Boolean = false, lastSuccess: Long? = null, lastAttempt: Long? = lastSuccess,
        availability: SyncAvailability = SyncAvailability.AVAILABLE, error: String? = null) =
        SyncFacts(availability, categories, enabled, HealthAutoStatus.READY, false, true, false, lastAttempt, lastSuccess, 0, false, false,
            null, error, now, zone)

    private fun confirmed(at: String, partial: Boolean = false) = ArchiveAttempt(inst(at), inst(at), HealthImportStatus.CONFIRMED, partial, 120)
    private fun cancelled(at: String) = ArchiveAttempt(inst(at), null, HealthImportStatus.CANCELLED, false, 0)

    private fun hub(sync: SyncFacts = sync(), samsung: ArchiveChannelFacts? = null, hc: ArchiveChannelFacts? = null,
        read: ArchiveRead = ArchiveRead.READY, inBuild: Boolean = true, files: Int = 0) =
        HealthSources2027.of(SourcesFacts(sync, HealthSync.scene(sync), read, samsung ?: ArchiveChannelFacts(null, null, null, 0),
            hc ?: ArchiveChannelFacts(null, null, null, 0), inBuild, files))

    private fun row(h: SourcesHub, key: SourceKey) = h.sources.first { it.key == key }

    @Test fun aRecentCancelledAttemptNeverHidesTheOlderConfirmedRead() {
        val old = confirmed("2026-10-05T09:12:00")
        val h = hub(samsung = ArchiveChannelFacts(cancelled("2026-10-11T08:00:00"), old, null, 0))
        assertEquals("Samsung Health · il y a 6 jours (lundi 5 octobre) · lecture confirmée", h.lastSuccessFr)
        assertEquals("Samsung Health · aujourd’hui à 08:00 · annulé", h.lastAttemptFr)
        assertTrue(h.attemptAlert)
        val samsung = row(h, SourceKey.SAMSUNG_DIRECT)
        assertEquals("Données confirmées", samsung.stateFr)
        assertEquals(listOf(
            "Dernière lecture confirmée : il y a 6 jours (lundi 5 octobre)",
            "Dernier essai : aujourd’hui à 08:00 · annulé ; la lecture confirmée reste conservée",
        ), samsung.lines.map { it.textFr })
    }

    @Test fun aPermissionIsNotASuccessfulRead() {
        val granted = listOf(SyncCategory("Pas quotidiens", false, true), SyncCategory("Sommeil quotidien", false, true))
        val h = hub(sync(granted))
        assertNull(h.lastSuccessFr)
        val hc = row(h, SourceKey.HEALTH_CONNECT)
        assertEquals("Autorisé, jamais lu", hc.stateFr)
        assertEquals("2 catégories autorisées sur 2", hc.lines.first().textFr)
        assertFalse(hc.lines.any { "réussie" in it.textFr })
    }

    @Test fun importedFilesAreNeverPresentedAsASynchronisedSource() {
        val files = row(hub(files = 3), SourceKey.FILES)
        assertEquals("3 activités importées", files.stateFr)
        assertEquals(SyncTone.OFF, files.tone)
        assertTrue("TCX : une activité réalisée" in files.spokenFr && "GPX : un parcours" in files.spokenFr)
        assertTrue("fichier importé n’est pas une source synchronisée" in HealthSources2027.RULES_FR)
    }

    @Test fun whatWaitsForYouIsTheOneMainAction() {
        val pending = ArchiveChannelFacts(ArchiveAttempt(inst("2026-10-11T09:00:00"), null, HealthImportStatus.REVIEW, false, 40), null, ArchivePending.REVIEW, 1)
        val h = hub(sync(enabled = true, lastSuccess = ms("2026-10-11T07:00:00"),
            categories = listOf(SyncCategory("Pas quotidiens", true, true))), hc = pending)
        assertEquals("Un import Health Connect attend votre confirmation.", h.headlineFr)
        assertEquals(HubAction.OPEN_HEALTH_CONNECT_ARCHIVE, h.action)
        assertEquals("Confirmation attendue", row(h, SourceKey.HEALTH_CONNECT).stateFr)
    }

    @Test fun automaticReadsInUseKeepTheSceneHeadlineAndAction() {
        val s = sync(enabled = true, lastSuccess = ms("2026-10-10T23:04:00"), categories = listOf(SyncCategory("Pas quotidiens", true, true)))
        val h = hub(s)
        val scene = HealthSync.scene(s)
        assertEquals(scene.headlineFr, h.headlineFr)
        assertEquals(HubAction.SYNC, h.action)
        assertEquals(scene.primary, h.syncAction)
        assertEquals("Health Connect · hier à 23:04 · lecture automatique", h.lastSuccessFr)
    }

    @Test fun samsungAbsentFromTheBuildIsSaidAndNeverOffered() {
        val h = hub(inBuild = false)
        assertEquals("Absent de cette version", row(h, SourceKey.SAMSUNG_DIRECT).stateFr)
        assertTrue(h.action != HubAction.OPEN_SAMSUNG)
    }

    @Test fun unreadArchivesDeduceNoAbsence() {
        val h = hub(read = ArchiveRead.FAILED)
        assertEquals("État local indisponible", row(h, SourceKey.SAMSUNG_DIRECT).stateFr)
        assertNull(h.lastSuccessFr)
        assertEquals("L’état local des archives n’a pas pu être relu.", h.headlineFr)
        assertEquals(ArchiveRead.FAILED, h.archiveRead)
        val loading = hub(read = ArchiveRead.LOADING)
        assertEquals(ArchiveRead.LOADING, loading.archiveRead)
        assertNull(loading.lastSuccessFr)
    }

    @Test fun healthConnectAbsentFromTheDevice() {
        val h = hub(sync(availability = SyncAvailability.UNAVAILABLE))
        assertEquals("Absent de cet appareil", row(h, SourceKey.HEALTH_CONNECT).stateFr)
    }
}
