package com.programmesport.experience.health

import com.programmesport.HealthAutoStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

/** Synchronisation lisible : DÉMONSTRATION sur des faits synthétiques, horloge fixée. */
class HealthSyncTest {
    private val zone = ZoneId.of("Europe/Paris")
    private fun at(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()
    private val now = at("2026-10-11T10:00:00")
    private val cats = listOf(SyncCategory("Pas quotidiens", true, true), SyncCategory("Sommeil quotidien", true, true), SyncCategory("Poids", false, false))
    private fun facts(
        status: HealthAutoStatus = HealthAutoStatus.READY, enabled: Boolean = true, pending: Int = 0, categories: List<SyncCategory> = cats,
        lastSuccess: Long? = at("2026-10-10T23:04:00"), availability: SyncAvailability = SyncAvailability.AVAILABLE, manual: Boolean = false,
    ) = SyncFacts(availability, categories, enabled, status, backgroundWanted = true, backgroundAvailable = true, backgroundGranted = false,
        lastAttempt = lastSuccess, lastSuccess = lastSuccess, pending = pending, manualReview = manual, readingNow = false,
        nextWindow = at("2026-10-11T15:00:00"), error = null, now = now, zone = zone)

    @Test fun upToDateSaysWhenAndWhatComesNext() {
        val s = HealthSync.scene(facts())
        assertEquals(SyncStage.UP_TO_DATE, s.stage)
        assertEquals("À jour · dernière lecture complète hier à 23:04.", s.headlineFr)
        assertEquals("Prochaine lecture souhaitée aujourd’hui à 15:00 ; Android peut la retarder pour la batterie.", s.detailFr)
        assertEquals(listOf("Lecture", "Aperçu", "Votre confirmation", "Journal"), s.steps.map { it.titleFr })
        assertEquals(SyncStepState.DONE, s.steps.last().state)
        assertTrue(s.facts.contains("En arrière-plan" to "autorisation Android manquante"))
        assertEquals(SyncAction.READ_NOW, s.primary)
    }

    @Test fun pendingItemsWaitForYouNeverForAnAutomaticConfirmation() {
        val s = HealthSync.scene(facts(status = HealthAutoStatus.NEEDS_REVIEW, pending = 12))
        assertEquals(SyncStage.AWAITING_YOU, s.stage)
        assertEquals("12 éléments attendent votre confirmation.", s.headlineFr)
        assertEquals(SyncStepState.CURRENT, s.steps.single { it.key == "confirm" }.state)
        assertEquals("toujours demandée, jamais automatique", s.steps.single { it.key == "confirm" }.factFr)
        assertEquals(SyncAction.REVIEW, s.primary)
        assertTrue(s.neverFr.first().startsWith("Aucun import n’est confirmé à votre place"))
        assertEquals("Un aperçu attend votre confirmation.", HealthSync.scene(facts(manual = true)).headlineFr)
    }

    @Test fun pauseDisconnectAndEraseAreThreeDifferentThings() {
        val s = HealthSync.scene(facts())
        val (pause, disconnect, erase) = s.stops
        assertEquals(listOf(StopKind.PAUSE, StopKind.DISCONNECT, StopKind.ERASE), s.stops.map { it.kind })
        // Mettre en pause garde les autorisations ; déconnecter les retire ; effacer ne touche ni l'une ni la source.
        assertTrue(pause.consequences.single { it.whatFr == "Autorisations Health Connect" }.kept)
        assertFalse(disconnect.consequences.single { it.whatFr == "Autorisations Health Connect" }.kept)
        assertTrue(disconnect.consequences.single { it.whatFr == "Journal déjà confirmé" }.kept)
        // Comme `HealthImporter.disconnect` : l'aperçu non confirmé est abandonné ; la pause, elle, le garde.
        assertFalse(disconnect.consequences.single { it.whatFr == "Aperçu en attente" }.kept)
        assertTrue(pause.consequences.single { it.whatFr == "Aperçu en attente" }.kept)
        assertTrue(erase.consequences.single { it.whatFr == "Autorisations Health Connect" }.kept)
        assertFalse(erase.consequences.first().kept)
        assertTrue("l'effacement dit qu'il ne vise pas que la santé", erase.summaryFr.contains("pas seulement la santé"))
        assertNull("effacer se fait dans Réglages, avec sa confirmation", erase.actionFr)
        s.stops.forEach { stop -> assertTrue(stop.consequences.single { it.whatFr.startsWith("Health Connect et l’application source") }.kept) }
        assertFalse("rien à mettre en pause quand c'est déjà en pause", HealthSync.scene(facts(enabled = false)).stops.first().available)
    }

    @Test fun lostPermissionsPausesAndUnavailabilityAreNamed() {
        val lost = HealthSync.scene(facts(categories = listOf(SyncCategory("Pas quotidiens", true, true), SyncCategory("Sommeil quotidien", true, false))))
        assertEquals(SyncStage.PERMISSION_LOST, lost.stage)
        assertEquals("Sommeil quotidien : autorisation retirée, plus lu.", lost.headlineFr)
        assertEquals("Les données déjà importées restent dans votre journal.", lost.detailFr)
        val paused = HealthSync.scene(facts(enabled = false))
        assertEquals("Lectures automatiques en pause : rien n’est relu sans vous.", paused.headlineFr)
        assertEquals(SyncAction.RESUME, paused.primary)
        val none = HealthSync.scene(facts(categories = cats.map { it.copy(granted = false) }, lastSuccess = null, enabled = false))
        assertEquals(SyncStage.NOT_CONNECTED, none.stage)
        assertEquals("jamais", none.steps.first().factFr)
        assertFalse("rien à déconnecter", none.stops[1].available)
        val update = HealthSync.scene(facts(availability = SyncAvailability.UPDATE_REQUIRED))
        assertEquals("Health Connect demande une mise à jour avant toute lecture.", update.headlineFr)
        val interrupted = HealthSync.scene(facts(status = HealthAutoStatus.RETRY))
        assertEquals("Dernière lecture interrompue ; nouvel essai prévu aujourd’hui à 15:00.", interrupted.headlineFr)
    }
}
