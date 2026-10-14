package com.programmesport.experience.health

import com.programmesport.HealthAutoStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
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
        lastSuccess: Long? = at("2026-10-10T23:04:00"), lastAttempt: Long? = lastSuccess,
        availability: SyncAvailability = SyncAvailability.AVAILABLE, manual: Boolean = false,
    ) = SyncFacts(availability, categories, enabled, status, backgroundWanted = true, backgroundAvailable = true, backgroundGranted = false,
        lastAttempt = lastAttempt, lastSuccess = lastSuccess, pending = pending, manualReview = manual, readingNow = false,
        nextWindow = at("2026-10-11T15:00:00"), error = null, now = now, zone = zone)

    @Test fun upToDateSaysWhenAndWhatComesNext() {
        val s = HealthSync.scene(facts())
        assertEquals(SyncStage.UP_TO_DATE, s.stage)
        assertEquals(
            "Lecture aboutie · hier à 23:04. Aucun nouvel élément n’a été confirmé dans le journal par cette lecture.",
            s.headlineFr,
        )
        assertEquals(
            "Prochaine lecture souhaitée aujourd’hui à 15:00 ; Android peut la retarder pour la batterie. Cette date est celle de la lecture automatique Health Connect. Elle ne date ni Samsung Health direct, ni une confirmation d’archive.",
            s.detailFr,
        )
        assertEquals(listOf("Lecture", "Aperçu", "Votre confirmation", "Journal"), s.steps.map { it.titleFr })
        assertEquals(SyncStepState.DONE, s.steps.last().state)
        assertTrue(s.steps.last().factFr.contains("n’en ajoute pas"))
        assertFalse(s.steps.last().factFr.contains("vide"))
        assertTrue(s.facts.contains("En arrière-plan" to "autorisation Android manquante"))
        assertEquals(SyncAction.READ_NOW, s.primary)
    }

    @Test fun pendingItemsWaitForYouNeverForAnAutomaticConfirmation() {
        val s = HealthSync.scene(facts(status = HealthAutoStatus.NEEDS_REVIEW, pending = 12))
        assertEquals(SyncStage.AWAITING_YOU, s.stage)
        assertEquals("12 éléments attendent votre confirmation.", s.headlineFr)
        assertEquals(SyncStepState.CURRENT, s.steps.single { it.key == "confirm" }.state)
        assertEquals("toujours demandée, jamais automatique", s.steps.single { it.key == "confirm" }.factFr)
        assertEquals(SyncStepState.WAITING, s.steps.single { it.key == "journal" }.state)
        assertTrue(s.steps.single { it.key == "journal" }.factFr.contains("antérieures restent"))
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

    @Test fun anEarlierReadIsNotPresentedAsAFreshConfirmation() {
        val stale = HealthSync.scene(facts(lastSuccess = at("2026-10-05T09:12:00"), lastAttempt = null))
        assertTrue(stale.headlineFr.contains("lundi 5 octobre à 09:12"))
        assertTrue(stale.headlineFr.contains("Ce n’est pas une confirmation"))
        assertFalse(stale.headlineFr.contains("À jour"))
        assertEquals(SyncStepState.DONE, stale.steps.single { it.key == "journal" }.state)
        assertTrue(stale.steps.single { it.key == "journal" }.factFr.contains("conservées"))
        assertTrue(stale.facts.contains("Dernière lecture aboutie" to "lundi 5 octobre à 09:12"))
        assertTrue(stale.facts.contains("Dernière tentative" to "aucune depuis l’enregistrement de ces réglages"))
        val later = HealthSync.scene(facts(lastSuccess = at("2026-10-05T09:12:00"), lastAttempt = at("2026-10-11T08:00:00")))
        assertTrue(later.headlineFr.contains("lundi 5 octobre à 09:12"))
        assertTrue(later.headlineFr.contains("n’a été confirmé"))
        assertTrue(later.facts.contains("Dernière tentative" to "aujourd’hui à 08:00"))
        val moments = HealthSync.closureMoments(
            "2026-10-05T07:12:00Z",
            "2026-10-14T08:00:00Z",
            "2026-10-14T08:05:00Z",
            at("2026-10-14T10:00:00"),
            zone,
        )
        assertEquals(
            listOf(
                "Fin des pages de la dernière lecture confirmée : aujourd’hui à 10:00. Ce n’est pas l’heure du geste de confirmation.",
                "Cette lecture a commencé lundi 5 octobre à 09:12.",
                "Repère automatique ancien aujourd’hui à 10:05 : heure de lecture, pas de confirmation.",
            ),
            moments,
        )
        val marked = HealthSync.closureMoments(
            "2026-10-05T07:12:00Z",
            "2026-10-14T08:00:00Z",
            "confirmed:2026-10-14T08:05:00Z",
            at("2026-10-14T10:00:00"),
            zone,
        )
        assertTrue(marked.last().startsWith("Dernière confirmation automatique enregistrée"))
        val now = Instant.parse("2026-10-14T10:00:00Z")
        assertTrue(HealthSync.automaticQuietPeriodActive("2026-10-14T09:50:00Z", now))
        assertFalse(HealthSync.automaticQuietPeriodActive("2026-10-05T07:12:00Z", now))
        assertTrue(HealthSync.automaticQuietPeriodActive("confirmed:2026-10-14T09:50:00Z", now))
        assertFalse(HealthSync.automaticQuietPeriodActive("confirmed:2026-10-14T09:45:00Z", now))
        assertFalse(HealthSync.automaticAnchor("2026-10-05T07:12:00Z").confirmation)
        assertTrue(HealthSync.automaticAnchor(HealthSync.confirmedAnchor(now)).confirmation)
        assertFalse(HealthSync.automaticQuietPeriodActive("pas-une-date", now))
    }
}
