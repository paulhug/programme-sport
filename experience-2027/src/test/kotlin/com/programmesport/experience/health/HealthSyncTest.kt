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

    /** Bêta 0.46 (Galaxy) : « À jour · dernière lecture complète lundi 5 octobre » lu un 14 octobre. */
    @Test fun aNineDayOldReadIsNeverSaidUpToDate() {
        val now14 = at("2026-10-14T10:00:00")
        val f = facts(lastSuccess = at("2026-10-05T09:12:00")).copy(now = now14, lastAttempt = at("2026-10-14T08:00:00"), nextWindow = at("2026-10-14T15:00:00"))
        val s = HealthSync.scene(f)
        assertEquals(SyncStage.STALE, s.stage)
        assertEquals("Aucune lecture réussie depuis 9 jours.", s.headlineFr)
        assertEquals("Les lectures automatiques sont activées, mais n’aboutissent pas.", s.detailFr)
        assertEquals(SyncAction.READ_NOW, s.primary)
        assertEquals("Relire maintenant", s.primaryFr)
        assertEquals(SyncStepState.BLOCKED, s.steps.first().state)
        val g = s.glance
        assertEquals(SyncTone.PROBLEM, g.tone)
        assertEquals("Pas de lecture réussie depuis 9 jours", g.titleFr)
        assertEquals(listOf(
            GlanceFact("success", "Dernière lecture réussie", "il y a 9 jours (lundi 5 octobre)", alert = true),
            GlanceFact("attempt", "Dernière tentative", "aujourd’hui à 08:00 · non aboutie", alert = true),
            GlanceFact("pending", "En attente de vous", "rien"),
            GlanceFact("auto", "Lectures automatiques", "activées · prochaine aujourd’hui à 15:00"),
        ), g.facts)
        // Sans aucune tentative depuis : on ne l'invente pas, on dit qu'Android peut retarder.
        val quiet = HealthSync.scene(f.copy(lastAttempt = f.lastSuccess))
        assertEquals("Les lectures automatiques sont activées, mais aucune n’a été tentée depuis : Android peut les retarder en arrière-plan.", quiet.detailFr)
        assertEquals("il y a 9 jours (lundi 5 octobre) · réussie", quiet.glance.facts[1].valueFr)
        // Jamais réussie : pas d'« À jour. » sans date.
        val never = HealthSync.scene(f.copy(lastSuccess = null))
        assertEquals(SyncStage.STALE, never.stage)
        assertEquals("Aucune lecture n’a encore abouti.", never.headlineFr)
        assertEquals("aucune", never.glance.facts.first().valueFr)
    }

    @Test fun theGlanceAlwaysSaysTheSameFourFactsInTheSameOrder() {
        val ok = HealthSync.scene(facts()).glance
        assertEquals(SyncTone.OK, ok.tone)
        assertEquals("Synchronisation à jour", ok.titleFr)
        assertEquals(listOf("success", "attempt", "pending", "auto"), ok.facts.map { it.key })
        assertEquals("hier à 23:04", ok.facts[0].valueFr)
        assertEquals("hier à 23:04 · réussie", ok.facts[1].valueFr)
        assertFalse(ok.facts.any { it.alert })
        val recent = HealthSync.scene(facts(lastSuccess = at("2026-10-11T09:48:00"))).glance
        assertEquals("il y a 12 min", recent.facts[0].valueFr)
        val waiting = HealthSync.scene(facts(status = HealthAutoStatus.NEEDS_REVIEW, pending = 12)).glance
        assertEquals(SyncTone.ACTION, waiting.tone)
        assertEquals("12 éléments à vérifier", waiting.titleFr)
        assertEquals("12 éléments à vérifier", waiting.facts[2].valueFr)
        val failed = HealthSync.scene(facts(status = HealthAutoStatus.RETRY).copy(lastAttempt = at("2026-10-11T08:00:00"), error = "Health Connect n’a pas répondu.")).glance
        assertEquals(SyncTone.PROBLEM, failed.tone)
        assertEquals("aujourd’hui à 08:00 · échouée", failed.facts[1].valueFr)
        assertEquals(GlanceFact("error", "Erreur", "Health Connect n’a pas répondu.", alert = true), failed.facts.last())
        assertEquals("en pause", HealthSync.scene(facts(enabled = false)).glance.facts[3].valueFr)
        assertEquals(SyncTone.OFF, HealthSync.scene(facts(enabled = false)).glance.tone)
    }

    /**
     * Le cas exact de la bêta 0.46 (capture « Données et sources ») : VFC retirée, tout le reste autorisé, dernière
     * lecture confirmée le 5 octobre, tentative le 14 à 13:22 non aboutie. Avant : « Vfc / hrv rmssd : autorisation
     * retirée, plus lu. » — sigles écrasés, et neuf jours sans lecture cachés derrière une catégorie retirée.
     */
    @Test fun aRemovedCategoryNeverHidesNineDaysWithoutReadingAndAcronymsKeepTheirCase() {
        val beta = listOf(SyncCategory("Séances sportives", true, true), SyncCategory("Pas quotidiens", true, true),
            SyncCategory("VFC / HRV RMSSD", true, false))
        val f = facts(categories = beta, lastSuccess = at("2026-10-05T01:19:00")).copy(now = at("2026-10-14T13:40:00"),
            lastAttempt = at("2026-10-14T13:22:00"))
        val s = HealthSync.scene(f)
        assertEquals(SyncStage.STALE, s.stage)
        assertEquals("Aucune lecture réussie depuis 9 jours.", s.headlineFr)
        assertTrue(s.facts.contains("Voulues mais non autorisées" to "VFC / HRV RMSSD"))
        assertTrue(s.facts.contains("Données autorisées" to "séances sportives, pas quotidiens"))
        assertEquals(GlanceFact("lost", "Autorisation retirée", "VFC / HRV RMSSD : plus lu", alert = true), s.glance.facts.single { it.key == "lost" })
        // Toutes les autorisations retirées : c'est alors le vrai problème.
        assertEquals(SyncStage.PERMISSION_LOST, HealthSync.scene(f.copy(categories = beta.map { it.copy(granted = false) })).stage)
        // Une lecture récente et une catégorie retirée : l'autorisation est dite, sigles intacts.
        val recent = HealthSync.scene(f.copy(lastSuccess = at("2026-10-14T08:00:00")))
        assertEquals("VFC / HRV RMSSD : autorisation retirée, plus lu.", recent.headlineFr)
        assertEquals("pas quotidiens", HealthSync.inSentence("Pas quotidiens"))
    }

    /**
     * Photo réelle de la bêta (14 oct., 16:48) : « 49 éléments attendent votre confirmation » avec l'étape Lecture verte
     * et « tentée aujourd'hui à 16:46, pas encore aboutie ». La lecture a abouti (elle a produit l'aperçu) ; c'est la
     * confirmation qui manque, et tant qu'elle manque le lecteur automatique ne relit rien.
     */
    @Test fun aPendingPreviewSaysTheReadSucceededAndThatAutomaticReadsWaitForYou() {
        val f = facts(status = HealthAutoStatus.NEEDS_REVIEW, pending = 49, lastSuccess = null)
            .copy(lastAttempt = at("2026-10-11T09:46:00"))
        val s = HealthSync.scene(f)
        assertEquals(SyncStage.AWAITING_YOU, s.stage)
        assertEquals("aperçu lu aujourd’hui à 09:46", s.steps.first().factFr)
        assertEquals(SyncStepState.DONE, s.steps.first().state)
        assertEquals(SyncStepState.CURRENT, s.steps.single { it.key == "confirm" }.state)
        assertEquals(SyncStepState.WAITING, s.steps.last().state)
        assertTrue(s.detailFr!!.contains("les lectures automatiques attendent aussi"))
        val g = s.glance
        assertEquals(SyncTone.ACTION, g.tone)
        assertEquals("il y a 14 min · attend votre vérification", g.facts.single { it.key == "attempt" }.valueFr)
        assertFalse(g.facts.single { it.key == "attempt" }.alert)
        assertEquals("suspendues jusqu’à votre vérification", g.facts.single { it.key == "auto" }.valueFr)
    }
}
