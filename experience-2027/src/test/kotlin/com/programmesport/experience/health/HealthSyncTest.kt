package com.programmesport.experience.health

import com.programmesport.HealthAutoStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Synchronisation lisible : DÉMONSTRATION sur des faits synthétiques, horloge fixée. Réconcilié le 18 octobre 2026 :
 * tests de Claude (L-CL-15, L-CL-19) et de Work (`15a15423`), adaptés aux décisions CV-SANTE-4, 6 et 7.
 */
class HealthSyncTest {
    private val zone = ZoneId.of("Europe/Paris")
    private fun at(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()
    private val now = at("2026-10-11T10:00:00")
    private val cats = listOf(SyncCategory("Pas quotidiens", true, true), SyncCategory("Sommeil quotidien", true, true), SyncCategory("Poids", false, false))
    private fun facts(
        status: HealthAutoStatus = HealthAutoStatus.READY, enabled: Boolean = true, pending: Int = 0, categories: List<SyncCategory> = cats,
        lastSuccess: Long? = at("2026-10-10T23:04:00"), lastAttempt: Long? = lastSuccess,
        availability: SyncAvailability = SyncAvailability.AVAILABLE, manual: Boolean = false,
        confirmedAt: Long? = null,
    ) = SyncFacts(availability, categories, enabled, status, backgroundWanted = true, backgroundAvailable = true, backgroundGranted = false,
        lastAttempt = lastAttempt, lastSuccess = lastSuccess, pending = pending, manualReview = manual, readingNow = false,
        nextWindow = at("2026-10-11T15:00:00"), error = null, now = now, zone = zone, confirmedAt = confirmedAt)

    /** Tous les textes d'une scène, pour vérifier qu'un mot n'y est jamais. */
    private fun texts(s: SyncScene) = listOfNotNull(s.headlineFr, s.detailFr, s.primaryFr, s.glance.titleFr) +
        s.steps.map { it.factFr } + s.neverFr + s.glance.facts.map { it.labelFr + " " + it.valueFr } + s.facts.map { it.first + " " + it.second }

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
        val journal = s.steps.last()
        assertEquals(SyncStepState.UNSTATED, journal.state)
        assertEquals("non indiqué", journal.state.wordFr())
        assertTrue(journal.factFr.contains("n’a confirmé aucun import"))
        assertFalse(journal.factFr.contains("Confirmation enregistrée"))
        assertTrue(s.facts.contains("En arrière-plan" to "autorisation Android manquante"))
        assertEquals(SyncAction.READ_NOW, s.primary)
    }

    @Test fun pendingItemsWaitForYouNeverForAnAutomaticConfirmation() {
        val s = HealthSync.scene(facts(status = HealthAutoStatus.NEEDS_REVIEW, pending = 12))
        assertEquals(SyncStage.AWAITING_YOU, s.stage)
        assertEquals("12 éléments attendent votre confirmation.", s.headlineFr)
        assertEquals(SyncStepState.CURRENT, s.steps.single { it.key == "confirm" }.state)
        assertEquals("demandée à chaque aperçu", s.steps.single { it.key == "confirm" }.factFr)
        assertEquals(SyncStepState.WAITING, s.steps.single { it.key == "journal" }.state)
        assertEquals("en attente", s.steps.single { it.key == "journal" }.state.wordFr())
        assertFalse(s.steps.single { it.key == "journal" }.factFr.contains("Confirmation enregistrée"))
        assertEquals(SyncAction.REVIEW, s.primary)
        assertEquals(HealthSync.GUARANTEE_FR, s.neverFr.first())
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
        // Toutes les autorisations Health Connect retirées : le canal est nommé, Samsung Health direct peut lire.
        val all = HealthSync.scene(facts(categories = cats.map { it.copy(granted = false) }))
        assertEquals(SyncStage.PERMISSION_LOST, all.stage)
        assertEquals("Autorisations Health Connect retirées : plus rien n’en est lu.", all.headlineFr)
    }

    /** Bêta 0.46 (Galaxy) : « À jour · dernière lecture complète lundi 5 octobre » lu un 14 octobre (L-CL-15, CV-SANTE-6). */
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
        // CV-SANTE-6 : la carte dit la phrase de la page et propose elle-même « Relire maintenant ».
        assertEquals("Aucune lecture réussie depuis 9 jours", g.titleFr)
        assertEquals(SyncAction.READ_NOW, g.primary)
        assertEquals("Relire maintenant", g.primaryFr)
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
        // Jamais réussie, mais tentée : pas d'« À jour. » sans date.
        val never = HealthSync.scene(f.copy(lastSuccess = null))
        assertEquals(SyncStage.STALE, never.stage)
        assertEquals("Aucune lecture n’a encore abouti.", never.headlineFr)
        assertEquals("aucune", never.glance.facts.first().valueFr)
        // Une lecture récente : ni problème, ni action sur la carte.
        val fresh = HealthSync.scene(facts())
        assertNull(fresh.glance.primary)
        assertEquals(SyncTone.OK, fresh.glance.tone)
    }

    @Test fun theGlanceAlwaysSaysTheSameFourFactsInTheSameOrder() {
        val ok = HealthSync.scene(facts()).glance
        assertEquals(SyncTone.OK, ok.tone)
        assertEquals("Lecture aboutie", ok.titleFr)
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

    /** Work : une lecture ancienne n'est ni une confirmation, ni « à jour » ; des réglages juste enregistrés se disent tels. */
    @Test fun anEarlierReadIsNotPresentedAsAFreshConfirmation() {
        val stale = HealthSync.scene(facts(lastSuccess = at("2026-10-05T09:12:00"), lastAttempt = null))
        assertEquals("six jours sans réussite, lectures actives : STALE (CV-SANTE-6)", SyncStage.STALE, stale.stage)
        assertEquals("Aucune lecture réussie depuis 6 jours.", stale.headlineFr)
        assertTrue(texts(stale).none { it.contains("À jour") })
        assertEquals("il y a 6 jours (lundi 5 octobre)", stale.glance.facts.single { it.key == "success" }.valueFr)
        assertEquals("aucune", stale.glance.facts.single { it.key == "attempt" }.valueFr)
        assertEquals(SyncStepState.UNSTATED, stale.steps.single { it.key == "journal" }.state)
        assertFalse(stale.steps.single { it.key == "journal" }.factFr.contains("Confirmation enregistrée"))
        // Une lecture de moins de 36 h, sans tentative depuis l'enregistrement des réglages : Work dit « Réglages enregistrés ».
        val saved = HealthSync.scene(facts(lastAttempt = null))
        assertEquals(SyncStage.UP_TO_DATE, saved.stage)
        assertEquals("Réglages enregistrés. Aucune lecture n’a abouti depuis. Dernière lecture aboutie antérieure : hier à 23:04. Ce n’est pas une confirmation.", saved.headlineFr)
        assertEquals("Réglages enregistrés", saved.glance.titleFr)
        val later = HealthSync.scene(facts(lastSuccess = at("2026-10-05T09:12:00"), lastAttempt = at("2026-10-11T08:00:00")))
        assertEquals(SyncStage.STALE, later.stage)
        assertEquals("aujourd’hui à 08:00 · non aboutie", later.glance.facts.single { it.key == "attempt" }.valueFr)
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

    @Test fun noKnownConfirmationStaysNeutralAndDoesNotCallTheJournalEmptyOrDone() {
        val s = HealthSync.scene(facts(lastSuccess = null, lastAttempt = null, confirmedAt = null))
        assertEquals("ni tentative ni réussite depuis les réglages : pas encore un problème", SyncStage.UP_TO_DATE, s.stage)
        val journal = s.steps.single { it.key == "journal" }
        assertEquals(SyncStepState.UNSTATED, journal.state)
        assertEquals("non indiqué", journal.state.wordFr())
        assertEquals("Aucune confirmation n’est indiquée ici. L’état du journal n’est pas connu.", journal.factFr)
        assertFalse(journal.factFr.contains("vide"))
        assertNotEquals("fait", journal.state.wordFr())
    }

    @Test fun aRecordedConfirmationIsTheOnlyReasonToCallTheJournalDone() {
        val at = at("2026-10-10T18:40:00")
        val s = HealthSync.scene(facts(confirmedAt = at))
        val journal = s.steps.single { it.key == "journal" }
        assertEquals(SyncStepState.DONE, journal.state)
        assertEquals("fait", journal.state.wordFr())
        assertEquals("Confirmation enregistrée hier à 18:40. Cette lecture n’en ajoute pas.", journal.factFr)
        assertEquals(SyncStepState.DONE, s.steps.single { it.key == "read" }.state)
    }

    @Test fun aSuccessfulAutomaticReadWithoutAnImportIsNotAConfirmation() {
        val s = HealthSync.scene(facts(status = HealthAutoStatus.NO_CHANGES, confirmedAt = null))
        assertEquals(SyncStage.UP_TO_DATE, s.stage)
        assertEquals(SyncStepState.DONE, s.steps.single { it.key == "read" }.state)
        assertEquals("aboutie hier à 23:04, sans confirmer l’import", s.steps.single { it.key == "read" }.factFr)
        val journal = s.steps.single { it.key == "journal" }
        assertEquals(SyncStepState.UNSTATED, journal.state)
        assertEquals("Cette lecture n’a confirmé aucun import. Aucune confirmation n’est indiquée ici.", journal.factFr)
        assertNotEquals("fait", journal.state.wordFr())
    }

    @Test fun aPendingPreviewDoesNotFinishTheJournalEvenWhenOlderHistoryIsRecorded() {
        val recorded = at("2026-10-05T09:12:00")
        val waiting = HealthSync.scene(facts(status = HealthAutoStatus.NEEDS_REVIEW, pending = 3, confirmedAt = recorded))
        val journal = waiting.steps.single { it.key == "journal" }
        assertEquals(SyncStage.AWAITING_YOU, waiting.stage)
        assertEquals(SyncStepState.WAITING, journal.state)
        assertEquals("en attente", journal.state.wordFr())
        assertEquals(
            "Confirmation enregistrée lundi 5 octobre à 09:12. Rien de nouveau n’y entre avant votre confirmation.",
            journal.factFr,
        )
        assertNotEquals(SyncStepState.DONE, journal.state)
        val unknown = HealthSync.scene(facts(manual = true, confirmedAt = null))
        assertEquals(SyncStepState.WAITING, unknown.steps.single { it.key == "journal" }.state)
        assertTrue(unknown.steps.single { it.key == "journal" }.factFr.contains("Aucune confirmation antérieure n’est indiquée"))
    }

    @Test fun olderRecordedHistoryStaysDistinctFromALaterRead() {
        val recorded = at("2026-10-05T09:12:00")
        val s = HealthSync.scene(facts(
            lastSuccess = recorded,
            lastAttempt = at("2026-10-11T08:00:00"),
            confirmedAt = recorded,
        ))
        val journal = s.steps.single { it.key == "journal" }
        assertEquals(SyncStepState.DONE, journal.state)
        assertEquals("Confirmation enregistrée lundi 5 octobre à 09:12. Cette lecture n’en ajoute pas.", journal.factFr)
        // Lecture, tentative et confirmation : trois faits, trois dates.
        assertEquals("il y a 6 jours (lundi 5 octobre)", s.glance.facts.single { it.key == "success" }.valueFr)
        assertEquals("aujourd’hui à 08:00 · non aboutie", s.glance.facts.single { it.key == "attempt" }.valueFr)
        assertEquals("lundi 5 octobre à 09:12", s.glance.facts.single { it.key == "confirmed" }.valueFr)
        assertFalse(journal.factFr.contains("vide"))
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
        assertEquals(SyncStepState.UNSTATED, s.steps.single { it.key == "journal" }.state)
        assertEquals(SyncAction.READ_NOW, s.primary)
        val recorded = HealthSync.scene(f.copy(confirmedAt = at("2026-10-05T01:19:00")))
        assertEquals(SyncStepState.DONE, recorded.steps.single { it.key == "journal" }.state)
        // Toutes les autorisations retirées : c'est alors le vrai problème.
        assertEquals(SyncStage.PERMISSION_LOST, HealthSync.scene(f.copy(categories = beta.map { it.copy(granted = false) })).stage)
        // Une lecture récente et une catégorie retirée : l'autorisation est dite, sigles intacts.
        val recent = HealthSync.scene(f.copy(lastSuccess = at("2026-10-14T08:00:00")))
        assertEquals(SyncStage.PERMISSION_LOST, recent.stage)
        assertEquals("VFC / HRV RMSSD : autorisation retirée, plus lu.", recent.headlineFr)
        assertEquals("pas quotidiens", HealthSync.inSentence("Pas quotidiens"))
        assertEquals("VFC / HRV RMSSD", HealthSync.inSentence("VFC / HRV RMSSD"))
    }

    /**
     * Photo réelle de la bêta (14 oct., 16:48) : « 49 éléments attendent votre confirmation » avec l'étape Lecture verte
     * et « tentée aujourd'hui à 16:46, pas encore aboutie ». La lecture a abouti (elle a produit l'aperçu) ; c'est la
     * confirmation qui manque, et tant qu'elle manque le lecteur automatique ne relit rien (L-CL-19).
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
        assertEquals("49 éléments à vérifier", g.titleFr)
        assertEquals("aucune", g.facts.single { it.key == "success" }.valueFr)
        assertEquals("il y a 14 min · attend votre vérification", g.facts.single { it.key == "attempt" }.valueFr)
        assertFalse(g.facts.single { it.key == "attempt" }.alert)
        assertEquals("suspendues jusqu’à votre vérification", g.facts.single { it.key == "auto" }.valueFr)
        assertFalse(g.facts.any { it.key == "confirmed" })
        val dated = HealthSync.scene(facts(confirmedAt = at("2026-10-09T08:00:00")))
        assertEquals("vendredi 9 octobre à 08:00", dated.glance.facts.single { it.key == "confirmed" }.valueFr)
    }

    @Test fun permissionIsNamedOnlyWhenSyncFactsShowItWasLost() {
        val lost = facts(categories = cats.map { if (it.titleFr == "Poids") it.copy(wanted = true, granted = false) else it })
        assertEquals(listOf(SourceRead("Health Connect", SourceReadKind.PERMISSION)), HealthSync.permissionReads(lost))
        val required = facts(status = HealthAutoStatus.PERMISSION_REQUIRED, categories = cats.map { it.copy(granted = false) }, lastSuccess = null)
        assertEquals(SourceReadKind.PERMISSION, HealthSync.permissionReads(required).single().kind)
        val never = facts(categories = cats.map { it.copy(granted = false) }, lastSuccess = null, enabled = false, status = HealthAutoStatus.DISABLED)
        assertTrue(HealthSync.permissionReads(never).isEmpty())
        val unknown = facts(status = HealthAutoStatus.INTERRUPTED).let { it.copy(error = "cause inconnue") }
        assertTrue(HealthSync.permissionReads(unknown).isEmpty())
        assertFalse(HealthSync.scene(unknown).glance.facts.any { it.key == "confirmed" })
    }

    // ---------------------------------------------------------------- CV-SANTE-4 : la garantie, dite vraie

    @Test fun theGuaranteeIsSaidTrueAndNeverPromisesAnAlwaysManualConfirmation() {
        val plain = HealthSync.scene(facts())
        assertEquals("Rien n’entre dans votre journal sans votre accord : un aperçu à confirmer, ou la synchronisation à l’ouverture " +
            "autorisée pour une sélection précise. Une lecture incomplète attend toujours votre vérification.", plain.neverFr.first())
        assertEquals("demandée à chaque aperçu", plain.steps.single { it.key == "confirm" }.factFr)
        // Une synchronisation à l'ouverture autorisée : l'exception est dite là où la confirmation est décrite.
        val opening = HealthSync.scene(facts().copy(openingSync = setOf(BackfillChannel.SAMSUNG_DIRECT)))
        assertEquals("demandée à chaque aperçu, sauf pour la synchronisation à l’ouverture que vous avez autorisée",
            opening.steps.single { it.key == "confirm" }.factFr)
        listOf(plain, opening, HealthSync.scene(facts(status = HealthAutoStatus.NEEDS_REVIEW, pending = 3))).forEach { s ->
            texts(s).forEach { t ->
                assertFalse(t, t.contains("jamais automatique"))
                assertFalse(t, t.contains("confirmé à votre place"))
            }
        }
        // Les mots que Work reporte sur les cases, les boutons du centre et les onglets.
        assertEquals("Après cette confirmation, lire à chaque ouverture de cet écran (au plus toutes les 15 min) ces familles, " +
            "du 1 janvier 2024 jusqu’à aujourd’hui, et les conserver sans nouvel aperçu. Une lecture incomplète attendra votre vérification.",
            HealthSync.openingSyncConsentFr(LocalDate.of(2024, 1, 1)))
        assertEquals("Samsung Health direct · synchronisation à l’ouverture activée", HealthSync.channelEntryFr(BackfillChannel.SAMSUNG_DIRECT, true))
        assertEquals("Health Connect · imports et synchronisation à l’ouverture", HealthSync.channelEntryFr(BackfillChannel.HEALTH_CONNECT, true))
        assertEquals("Samsung Health direct", HealthSync.channelEntryFr(BackfillChannel.SAMSUNG_DIRECT, false))
        assertEquals("Health Connect · archive multi-sources", HealthSync.channelEntryFr(BackfillChannel.HEALTH_CONNECT, false))
        assertEquals("Vos données conservées. À l’ouverture, la synchronisation que vous avez autorisée lit les derniers jours " +
            "(dernière lecture : aujourd’hui à 09:12).", HealthSync.myDataFr(true, at("2026-10-11T09:12:00"), now, zone))
        assertFalse("« ne relance aucun import » n'est dit que sans synchronisation à l'ouverture",
            HealthSync.myDataFr(true, null, now, zone).contains("ne relance aucun import"))
        assertEquals("Lecture locale de vos données conservées. Cette vue ne relance aucun import.", HealthSync.myDataFr(false, null, now, zone))
        assertEquals("Entre dans votre journal sans nouvel aperçu, comme la synchronisation que vous avez autorisée.", HealthSync.CATCH_UP_NOTE_FR)
    }

    // ---------------------------------------------------------------- CV-SANTE-6 : STALE reporté, canal nommé

    @Test fun staleHoldsWithOrWithoutARemovedCategoryAndBeforeAnInterruption() {
        val nine = facts(lastSuccess = at("2026-10-02T09:12:00"), lastAttempt = at("2026-10-11T08:00:00"))
        assertEquals("aucune catégorie retirée : Work ne disait STALE qu'avec une catégorie retirée", SyncStage.STALE, HealthSync.scene(nine).stage)
        val failed = HealthSync.scene(nine.copy(autoStatus = HealthAutoStatus.RETRY, error = "réseau interrompu"))
        assertEquals(SyncStage.STALE, failed.stage)
        assertEquals("Aucune lecture réussie depuis 9 jours.", failed.headlineFr)
        assertEquals("Les lectures automatiques sont activées, mais n’aboutissent pas. réseau interrompu", failed.detailFr)
        assertEquals("aujourd’hui à 08:00 · échouée", failed.glance.facts.single { it.key == "attempt" }.valueFr)
        assertFalse(failed.glance.facts.any { it.key == "confirmed" })
        // En pause, l'ancienneté n'est pas un problème : rien n'est censé lire.
        assertEquals(SyncStage.PAUSED, HealthSync.scene(nine.copy(autoEnabled = false)).stage)
        // Moins de 36 h : la lecture aboutie de Work reste dite.
        assertEquals("Lecture aboutie", HealthSync.scene(facts(lastSuccess = at("2026-10-10T00:30:00"))).glance.titleFr)
        assertEquals(SyncStage.STALE, HealthSync.scene(facts(lastSuccess = at("2026-10-09T21:59:00"))).stage)
    }

    @Test fun healthConnectIsNamedAndItsCardLeavesTheHomeWhenSamsungDirectIsActive() {
        val none = facts(categories = cats.map { it.copy(granted = false) }, lastSuccess = null, enabled = false)
        val s = HealthSync.scene(none)
        assertEquals(SyncStage.NOT_CONNECTED, s.stage)
        assertEquals("Health Connect non connecté", s.glance.titleFr)
        assertEquals("Rien n’est lu depuis Health Connect : aucune donnée n’y est autorisée.", s.headlineFr)
        assertTrue(texts(s).none { it.contains("Santé non connectée") })
        assertTrue("sans Samsung Health direct, la carte reste sur l'accueil", s.glance.onHome)
        assertFalse(HealthSync.scene(none.copy(samsungDirectActive = true)).glance.onHome)
        assertFalse(HealthSync.scene(none.copy(openingSync = setOf(BackfillChannel.SAMSUNG_DIRECT))).glance.onHome)
        assertTrue("seule la synchronisation Samsung retire la carte", HealthSync.scene(none.copy(openingSync = setOf(BackfillChannel.HEALTH_CONNECT))).glance.onHome)
        // Un problème de Health Connect reste dit, même quand Samsung Health direct lit.
        val stale = facts(lastSuccess = at("2026-10-02T09:12:00")).copy(samsungDirectActive = true)
        assertTrue(HealthSync.scene(stale).glance.onHome)
    }

    // ---------------------------------------------------------------- Rattrapage : règles de Work (`15a15423`)

    @Test fun catchUpFromOctober5ReachesOctober15WithoutInventingALaterDay() {
        val today = LocalDate.parse("2026-10-15")
        val october5 = LocalDate.parse("2026-10-05")
        val anchor = Instant.parse("2026-10-05T07:12:00Z")
        assertEquals(october5, HealthSync.catchUpFrom(today, anchor, october5, zone))
        assertEquals(october5, HealthSync.catchUpFrom(today, null, october5, zone))
        assertEquals(LocalDate.parse("2026-10-13"), HealthSync.catchUpFrom(today, null, null, zone))
        assertEquals(LocalDate.parse("2026-09-18"), HealthSync.catchUpFrom(today, null, LocalDate.parse("2024-01-01"), zone))
        assertEquals(today.plusDays(1), HealthSync.catchUpUntil(today))
        val recentOnly = today.minusDays(2)
        assertTrue(october5.plusDays(1).isBefore(recentOnly))
        assertFalse(october5.isAfter(LocalDate.parse("2026-10-10")))
        assertTrue(recentOnly.isAfter(LocalDate.parse("2026-10-10")))
        assertEquals(LocalDate.parse("2026-03-01"), HealthSync.automaticChangesFrom(LocalDate.parse("2026-03-01"), null, october5))
        assertEquals(october5, HealthSync.automaticChangesFrom(LocalDate.parse("2026-10-14"), null, october5))
        assertFalse(HealthSync.automaticCatchUpAllowed(pending = true, quiet = false))
        assertFalse(HealthSync.automaticCatchUpAllowed(pending = false, quiet = true))
        assertTrue(HealthSync.automaticCatchUpAllowed(pending = false, quiet = false))
        assertFalse(HealthSync.automaticConfirmationAllowed(partial = true))
        assertTrue(HealthSync.automaticConfirmationAllowed(partial = false))
        assertTrue(HealthSync.sourceWasReadEmpty(october5, today.plusDays(1), october5, today, true))
        assertFalse("fenêtre de trois jours : le trou n’est pas lu", HealthSync.sourceWasReadEmpty(recentOnly, today.plusDays(1), october5, today, true))
        assertFalse(HealthSync.sourceWasReadEmpty(october5, LocalDate.parse("2026-10-06"), october5, today, true))
        assertFalse(HealthSync.sourceWasReadEmpty(october5, today.plusDays(1), today, today, true))
        assertFalse(HealthSync.sourceWasReadEmpty(october5, today.plusDays(1), october5, today, false))
    }

    @Test fun twentyDaysAreRereadFromTheArchivedDayAndAFailedAttemptIsNotAConfirmedSync() {
        val today = LocalDate.parse("2026-10-25")
        val october5 = LocalDate.parse("2026-10-05")
        assertEquals(20, java.time.temporal.ChronoUnit.DAYS.between(october5, today))
        assertEquals(october5, HealthSync.catchUpFrom(today, Instant.parse("2026-10-05T07:12:00Z"), october5, zone))
        assertEquals(october5, HealthSync.catchUpFrom(today, null, october5, zone))
        assertEquals(today.plusDays(1), HealthSync.catchUpUntil(today))
        val samsung = LocalDate.parse("2026-10-08")
        val connect = LocalDate.parse("2026-10-05")
        assertEquals(samsung, HealthSync.catchUpFrom(today, null, samsung, zone))
        assertEquals(connect, HealthSync.catchUpFrom(today, null, connect, zone))
        assertNotEquals(samsung, connect)
        val failed = HealthSync.scene(facts(
            status = HealthAutoStatus.RETRY,
            lastSuccess = at("2026-10-05T09:12:00"),
            lastAttempt = at("2026-10-11T08:00:00"),
        ).copy(error = "réseau interrompu", now = at("2026-10-25T10:00:00")))
        // Vingt jours sans réussite : l'ancienneté passe avant l'interruption (L-CL-15, CV-SANTE-6).
        assertEquals(SyncStage.STALE, failed.stage)
        assertTrue(failed.glance.facts.single { it.key == "attempt" }.valueFr.contains("échouée"))
        assertFalse(failed.glance.facts.single { it.key == "attempt" }.valueFr.contains("réussie"))
        assertFalse(failed.glance.facts.any { it.key == "confirmed" })
        assertFalse(failed.headlineFr.contains("confirm"))
        val empty = HealthSync.scene(facts(status = HealthAutoStatus.NO_CHANGES, pending = 0))
        assertEquals(SyncStage.UP_TO_DATE, empty.stage)
        assertTrue(empty.headlineFr.contains("Aucun nouvel élément n’a été confirmé"))
        assertFalse(HealthSync.sourceWasReadEmpty(october5, today, october5, today, true))
        assertTrue(HealthSync.sourceWasReadEmpty(october5, today.plusDays(1), october5, today, true))
    }

    private fun day(value: String) = LocalDate.parse(value)

    private fun plan(
        today: String,
        horizon: String,
        archive: String? = horizon,
        cursor: BackfillCursor = BackfillCursor(),
        historyAuthorized: Boolean = true,
        floor: String? = null,
        anchor: Instant? = null,
    ) = HealthSync.planBackfill(
        day(today), anchor, archive?.let(::day), zone, cursor, day(horizon), historyAuthorized, floor?.let(::day),
    )

    private fun confirm(cursor: BackfillCursor, window: BackfillWindow) =
        HealthSync.confirmBackfillPending(cursor, window.from, window.untilExclusive)

    private fun overlaps(left: BackfillWindow, from: LocalDate, until: LocalDate) =
        left.from.isBefore(until) && from.isBefore(left.untilExclusive)

    @Test fun twentyDayHoleStaysInsideTheExistingFreshnessWindow() {
        val today = day("2026-10-25")
        val october5 = day("2026-10-05")
        assertEquals(20, java.time.temporal.ChronoUnit.DAYS.between(october5, today))
        val first = plan("2026-10-25", "2026-10-05")
        assertEquals(BackfillKind.FRESHNESS, first.kind)
        assertEquals(october5, first.request!!.from)
        assertEquals(today.plusDays(1), first.request.untilExclusive)
        assertTrue(java.time.temporal.ChronoUnit.DAYS.between(first.request.from, first.request.untilExclusive) <= 28)
        val read = confirm(HealthSync.markBackfillPending(first.cursor, first.request.from, first.request.untilExclusive), first.request)
        val done = plan("2026-10-25", "2026-10-05", cursor = read)
        assertEquals(BackfillKind.DONE, done.kind)
        assertNull(done.request)
        assertEquals(october5, done.treatedFrom)
        assertEquals(today, done.treatedUntilInclusive)
        assertNull(done.remainingFrom)
        // CV-SANTE-1 et 7 : la fin est dite ; « peut être vide » ne se dit qu'après une lecture vide.
        assertEquals("Historique choisi rattrapé. Les derniers jours sont relus à chaque ouverture. " +
            "Lu et conservé : du 5 au 24 octobre 2026, et aujourd’hui en partie.", done.phraseFr)
        assertFalse(done.phraseFr.contains("vide"))
        assertFalse(done.phraseFr.contains("nouveau"))
    }

    @Test fun ninetyDayHoleAdvancesOneConfirmedSliceAtATime() {
        val today = day("2026-10-15")
        val horizon = day("2026-07-17")
        assertEquals(90, java.time.temporal.ChronoUnit.DAYS.between(horizon, today))
        val expected = listOf(
            "2026-09-18" to "2026-10-16",
            "2026-08-21" to "2026-09-18",
            "2026-07-24" to "2026-08-21",
            "2026-07-17" to "2026-07-24",
        )
        var cursor = BackfillCursor()
        expected.forEachIndexed { index, (from, until) ->
            val next = plan("2026-10-15", "2026-07-17", cursor = cursor)
            val request = requireNotNull(next.request)
            assertEquals(if (index == 0) BackfillKind.FRESHNESS else BackfillKind.OLDER, next.kind)
            assertEquals(day(from), request.from)
            assertEquals(day(until), request.untilExclusive)
            assertTrue(java.time.temporal.ChronoUnit.DAYS.between(request.from, request.untilExclusive) <= 28)
            assertNotEquals(horizon to today.plusDays(1), request.from to request.untilExclusive)
            cursor = confirm(HealthSync.markBackfillPending(next.cursor, request.from, request.untilExclusive), request)
        }
        val done = plan("2026-10-15", "2026-07-17", cursor = cursor)
        assertEquals(BackfillKind.DONE, done.kind)
        assertNull(done.request)
        assertEquals(horizon, done.treatedFrom)
        assertEquals(today, done.treatedUntilInclusive)
        assertNull(done.remainingFrom)
    }

    @Test fun fortyFiveDayHoleNeedsOneOlderWindowAfterTheFreshnessSlice() {
        val today = day("2026-10-15")
        val horizon = day("2026-08-31")
        assertEquals(45, java.time.temporal.ChronoUnit.DAYS.between(horizon, today))
        val fresh = plan("2026-10-15", "2026-08-31")
        val freshWindow = requireNotNull(fresh.request)
        assertEquals(day("2026-09-18"), freshWindow.from)
        var cursor = confirm(HealthSync.markBackfillPending(fresh.cursor, freshWindow.from, freshWindow.untilExclusive), freshWindow)
        val older = plan("2026-10-15", "2026-08-31", cursor = cursor)
        assertEquals(BackfillKind.OLDER, older.kind)
        assertEquals(horizon, older.request!!.from)
        assertEquals(freshWindow.from, older.request.untilExclusive)
        assertEquals(day("2026-09-18"), older.treatedFrom)
        assertEquals(day("2026-08-31"), older.remainingFrom)
        assertEquals(day("2026-09-17"), older.remainingUntilInclusive)
        cursor = confirm(HealthSync.markBackfillPending(older.cursor, older.request.from, older.request.untilExclusive), older.request)
        assertEquals(BackfillKind.DONE, plan("2026-10-15", "2026-08-31", cursor = cursor).kind)
    }

    @Test fun anUnconfirmedWindowIsRetriedAndAConfirmedOneOpensTheOlderSlice() {
        val first = plan("2026-10-15", "2026-07-17")
        val window = requireNotNull(first.request)
        val pending = HealthSync.markBackfillPending(first.cursor, window.from, window.untilExclusive)
        assertNull(pending.confirmedFrom)
        val retry = plan("2026-10-15", "2026-07-17", cursor = pending)
        assertEquals(BackfillKind.RETRY, retry.kind)
        assertEquals(window, retry.request)
        assertNull(retry.cursor.confirmedFrom)
        assertTrue(retry.phraseFr, retry.phraseFr.startsWith("À reprendre : du 18 septembre au 15 octobre 2026, pas encore conservé."))
        val wrong = HealthSync.confirmBackfillPending(pending, window.from.minusDays(28), window.from)
        assertEquals(pending, wrong)
        val confirmed = confirm(pending, window)
        assertNull(confirmed.pendingFrom)
        assertEquals(window.from, confirmed.confirmedFrom)
        val older = plan("2026-10-15", "2026-07-17", cursor = confirmed)
        assertEquals(BackfillKind.OLDER, older.kind)
        assertEquals(window.from, older.request!!.untilExclusive)
        assertFalse(overlaps(older.request, confirmed.confirmedFrom!!, confirmed.confirmedUntilExclusive!!))
    }

    @Test fun missingHealthHistoryPermissionRefusesTheOlderDaysWithoutInventingARead() {
        val now = LocalDate.parse("2026-10-15").atTime(10, 0).atZone(zone).toInstant()
        val floor = HealthSync.historyPermissionFloor(now, zone)
        assertEquals(day("2026-09-16"), floor)
        val first = plan("2026-10-15", "2026-07-17", historyAuthorized = false, floor = "2026-09-16")
        assertEquals(BackfillKind.FRESHNESS, first.kind)
        assertEquals(day("2026-09-18"), first.request!!.from)
        assertEquals(HealthSync.REFUSAL_HISTORY_PERMISSION, first.cursor.refusal)
        assertEquals("avant le 16 septembre 2026, sans l’autorisation d’historique Health Connect", first.refusalFr)
        assertTrue(first.phraseFr, first.phraseFr.endsWith("Non lisible : avant le 16 septembre 2026, sans l’autorisation d’historique Health Connect."))
        assertFalse(first.treatedFrom == day("2026-07-17"))
        val read = confirm(HealthSync.markBackfillPending(first.cursor, first.request.from, first.request.untilExclusive), first.request)
        val clipped = plan("2026-10-15", "2026-07-17", cursor = read, historyAuthorized = false, floor = "2026-09-16")
        assertEquals(day("2026-09-16"), clipped.request!!.from)
        assertEquals(day("2026-09-18"), clipped.request.untilExclusive)
        assertTrue(clipped.request.from.isAfter(day("2026-08-21")))
        val covered = confirm(HealthSync.markBackfillPending(clipped.cursor, clipped.request.from, clipped.request.untilExclusive), clipped.request)
        val blocked = plan("2026-10-15", "2026-07-17", cursor = covered, historyAuthorized = false, floor = "2026-09-16")
        assertEquals(BackfillKind.BLOCKED, blocked.kind)
        assertNull(blocked.request)
        assertEquals(day("2026-09-16"), blocked.treatedFrom)
        assertTrue(blocked.treatedFrom!!.isAfter(day("2026-07-17")))
        val granted = plan("2026-10-15", "2026-07-17", cursor = covered, historyAuthorized = true, floor = null)
        assertNull(granted.cursor.refusal)
        assertEquals(BackfillKind.OLDER, granted.kind)
        assertEquals(day("2026-08-19"), granted.request!!.from)
    }

    @Test fun samsungAndHealthConnectKeepSeparateConfirmationDates() {
        assertEquals("auto_backfill", HealthSync.backfillSetting(BackfillChannel.SAMSUNG_DIRECT))
        assertEquals("hc_auto_backfill", HealthSync.backfillSetting(BackfillChannel.HEALTH_CONNECT))
        val samsung = BackfillCursor(
            horizon = day("2026-07-17"), historyAuthorized = true,
            confirmedFrom = day("2026-08-21"), confirmedUntilExclusive = day("2026-10-16"),
        )
        val connect = BackfillCursor(
            horizon = day("2026-07-17"), historyAuthorized = true,
            confirmedFrom = day("2026-09-18"), confirmedUntilExclusive = day("2026-10-16"),
        )
        val samsungPlan = plan("2026-10-15", "2026-07-17", cursor = samsung)
        val connectPlan = plan("2026-10-15", "2026-07-17", cursor = connect)
        assertEquals(day("2026-07-24"), samsungPlan.request!!.from)
        assertEquals(day("2026-08-21"), connectPlan.request!!.from)
        assertNotEquals(samsungPlan.request, connectPlan.request)
        assertNotEquals(HealthSync.encodeBackfill(samsung), HealthSync.encodeBackfill(connect))
    }

    @Test fun anEmptyConfirmedWindowIsReadAndAddsNoMeasurementClaim() {
        val first = plan("2026-10-25", "2026-10-05")
        val window = requireNotNull(first.request)
        val cursor = confirm(HealthSync.markBackfillPending(first.cursor, window.from, window.untilExclusive), window)
        val done = plan("2026-10-25", "2026-10-05", cursor = cursor)
        assertEquals(window.from, done.treatedFrom)
        assertEquals(window.untilExclusive.minusDays(1), done.treatedUntilInclusive)
        assertNull(done.remainingFrom)
        assertFalse(done.phraseFr.contains("mesure reçue"))
        // La période était vide : le bloc le dit pour elle seulement, sans valeur nulle.
        val scene = HealthSync.catchUp(CatchUpFacts(BackfillChannel.SAMSUNG_DIRECT, done, day("2026-10-25"), zone,
            lastResult = CatchUpResult(day("2026-10-05"), day("2026-10-25"), 0, 0, 0)))
        assertTrue(scene.noteFr!!, scene.noteFr!!.startsWith("Du 5 au 25 octobre 2026 : lu, aucune mesure dans Samsung Health pour cette période."))
    }

    @Test fun resumeIsIdempotentAndACorruptCursorConfirmsNothing() {
        val cursor = BackfillCursor(
            horizon = day("2026-07-17"), historyAuthorized = false,
            confirmedFrom = day("2026-09-18"), confirmedUntilExclusive = day("2026-10-16"),
            pendingFrom = day("2026-08-21"), pendingUntilExclusive = day("2026-09-18"),
            refusal = HealthSync.REFUSAL_HISTORY_PERMISSION,
        )
        assertEquals(cursor, HealthSync.decodeBackfill(HealthSync.encodeBackfill(cursor)))
        assertEquals(BackfillCursor(), HealthSync.decodeBackfill(null))
        assertEquals(BackfillCursor(), HealthSync.decodeBackfill(" "))
        assertEquals(BackfillCursor(), HealthSync.decodeBackfill("garbage"))
        assertEquals(BackfillCursor(), HealthSync.decodeBackfill("1||0|2026-09-18||||"))
        val pending = HealthSync.markBackfillPending(BackfillCursor(), day("2026-09-18"), day("2026-10-16"))
        val once = HealthSync.confirmBackfillPending(pending, day("2026-09-18"), day("2026-10-16"))
        assertEquals(once, HealthSync.confirmBackfillPending(once, day("2026-09-18"), day("2026-10-16")))
        val tooLong = HealthSync.confirmBackfillPending(pending, day("2026-07-17"), day("2026-10-16"))
        assertEquals(pending, tooLong)
        assertNull(tooLong.confirmedFrom)
        val gapped = HealthSync.markBackfillPending(
            once, day("2026-07-17"), day("2026-08-14"),
        )
        assertEquals(gapped, HealthSync.confirmBackfillPending(gapped, day("2026-07-17"), day("2026-08-14")))
        assertEquals(once.confirmedFrom, gapped.confirmedFrom)
    }

    @Test fun aProviderLimitDoesNotMoveTheCursorAndANetworkFailureIsNotThatLimit() {
        val fresh = plan("2026-10-15", "2026-07-17")
        val window = requireNotNull(fresh.request)
        val confirmed = confirm(HealthSync.markBackfillPending(fresh.cursor, window.from, window.untilExclusive), window)
        val older = plan("2026-10-15", "2026-07-17", cursor = confirmed)
        val interrupted = HealthSync.markBackfillPending(older.cursor, older.request!!.from, older.request.untilExclusive)
        assertNull(interrupted.refusal)
        assertEquals(confirmed.confirmedFrom, interrupted.confirmedFrom)
        val retry = plan("2026-10-15", "2026-07-17", cursor = interrupted)
        assertEquals(BackfillKind.RETRY, retry.kind)
        assertEquals(older.request, retry.request)
        val limited = HealthSync.noteProviderLimit(interrupted)
        val blocked = plan("2026-10-15", "2026-07-17", cursor = limited)
        assertEquals(BackfillKind.BLOCKED, blocked.kind)
        assertNull(blocked.request)
        assertEquals(confirmed.confirmedFrom, blocked.cursor.confirmedFrom)
        assertEquals(confirmed.confirmedUntilExclusive, blocked.cursor.confirmedUntilExclusive)
        assertNull(blocked.cursor.pendingFrom)
        assertTrue(blocked.phraseFr, blocked.phraseFr.endsWith("Non lisible : avant le 18 septembre 2026, limite de la source."))
        assertFalse(blocked.phraseFr.contains("Reste à relire : du 17 juillet"))
        val cleared = plan("2026-10-15", "2026-07-17", cursor = HealthSync.clearBackfillRefusal(blocked.cursor))
        assertEquals(older.request, cleared.request)
    }

    @Test fun aLongAbsenceCanConfirmTheRecentSliceWithoutClaimingTheGap() {
        val old = BackfillCursor(confirmedFrom = day("2026-01-01"), confirmedUntilExclusive = day("2026-02-01"))
        val fresh = plan("2026-10-17", "2026-01-01", cursor = old)
        assertNull(fresh.cursor.confirmedFrom)
        val window = requireNotNull(fresh.request)
        val confirmed = confirm(HealthSync.markBackfillPending(fresh.cursor, window.from, window.untilExclusive), window)
        assertEquals(window.from, confirmed.confirmedFrom)
        assertEquals(window.untilExclusive, confirmed.confirmedUntilExclusive)
        val next = plan("2026-10-17", "2026-01-01", cursor = confirmed)
        assertEquals(BackfillKind.OLDER, next.kind)
        assertEquals(window.from, next.request?.untilExclusive)
        assertEquals(day("2026-01-01"), next.remainingFrom)
    }

    // ---------------------------------------------------------------- Rattrapage : les mots (CV-SANTE-1, CV-SANTE-7)

    private val today18 = day("2026-10-18")
    private fun readAt(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant()
    /** Samsung Health direct, choisi depuis le 24 juillet 2026 ; lu et conservé depuis le 21 août, jusqu'à aujourd'hui. */
    private val samsung = BackfillCursor(horizon = day("2026-07-24"), historyAuthorized = true,
        confirmedFrom = day("2026-08-21"), confirmedUntilExclusive = day("2026-10-19"))
    private fun catchUp(cursor: BackfillCursor, horizon: String = "2026-07-24", readAt: Instant? = readAt("2026-10-18T09:12:00"),
                        failures: Int = 0, result: CatchUpResult? = null, selection: String? = null, channel: BackfillChannel = BackfillChannel.SAMSUNG_DIRECT,
                        historyAuthorized: Boolean = true, floor: String? = null) =
        HealthSync.catchUp(CatchUpFacts(channel, plan("2026-10-18", horizon, cursor = cursor, historyAuthorized = historyAuthorized, floor = floor),
            today18, zone, readAt, failures, result, selection))

    @Test fun theCatchUpBlockSaysWhatIsReadKeptAndLeftAndNeverCountsTodayBeyondTheReadTime() {
        val s = catchUp(samsung)
        assertEquals("Rattrapage de l’historique · Samsung Health direct", s.titleFr)
        assertEquals(listOf("Lu et conservé", "Reste à relire"), s.facts.map { it.labelFr })
        assertEquals("Lu et conservé : du 21 août au 17 octobre 2026, et aujourd’hui jusqu’à 09:12.", HealthSync.lineFr(s.facts[0]))
        assertEquals("Reste à relire : du 24 juillet au 20 août 2026.", HealthSync.lineFr(s.facts[1]))
        assertEquals(CatchUpAction.READ_OLDER, s.primary)
        assertEquals("Rattraper du 24 juillet au 20 août 2026", s.primaryFr)
        assertEquals(HealthSync.CATCH_UP_NOTE_FR, s.primaryNoteFr)
        assertNull(s.secondary)
        assertNull(s.noteFr)
        // Sans heure de lecture d'aujourd'hui (inconnue, ou d'hier), aujourd'hui n'est dit lu qu'en partie.
        assertEquals("du 21 août au 17 octobre 2026, et aujourd’hui en partie", catchUp(samsung, readAt = null).facts[0].valueFr)
        assertEquals("du 21 août au 17 octobre 2026, et aujourd’hui en partie", catchUp(samsung, readAt = readAt("2026-10-17T22:00:00")).facts[0].valueFr)
        assertEquals("aucune période pour l’instant", catchUp(BackfillCursor()).facts[0].valueFr)
    }

    @Test fun theButtonFollowsThePlan() {
        assertEquals("Lire les derniers jours", catchUp(BackfillCursor()).primaryFr)
        val older = samsung.copy(confirmedFrom = day("2026-09-18"))
        assertEquals("Rattraper du 21 août au 17 septembre 2026", catchUp(older).primaryFr)
        val resume = older.copy(pendingFrom = day("2026-08-21"), pendingUntilExclusive = day("2026-09-18"))
        assertEquals(CatchUpAction.RESUME, catchUp(resume).primary)
        assertEquals("Reprendre du 21 août au 17 septembre 2026", catchUp(resume).primaryFr)
        assertEquals("un seul échec : on reprend, sans arrêt", "Reprendre du 21 août au 17 septembre 2026", catchUp(resume, failures = 1).primaryFr)
    }

    @Test fun twoFailuresInARowStopTheCatchUpAndNeverMarkThePeriodRead() {
        val failing = samsung.copy(pendingFrom = day("2026-07-24"), pendingUntilExclusive = day("2026-08-21"))
        val s = catchUp(failing, failures = 2)
        assertEquals("Le rattrapage s’est arrêté au 21 août 2026 : Samsung Health n’a pas renvoyé la période du 24 juillet au 20 août " +
            "(deux essais). Vos données récentes continuent d’être lues.", s.noteFr)
        assertEquals(CatchUpAction.RETRY_PERIOD, s.primary)
        assertEquals("Réessayer cette période", s.primaryFr)
        assertEquals(CatchUpAction.STOP_HERE, s.secondary)
        assertEquals("Arrêter le rattrapage au 21 août", s.secondaryFr)
        // La période qui a échoué reste à relire : elle n'est jamais dite lue.
        assertEquals("du 21 août au 17 octobre 2026, et aujourd’hui jusqu’à 09:12", s.facts[0].valueFr)
        assertEquals("du 24 juillet au 20 août 2026", s.facts[1].valueFr)
    }

    @Test fun theEndTheResultANewSelectionAndAnEmptyPeriodAreEachSaidOnce() {
        val done = catchUp(samsung.copy(confirmedFrom = day("2026-07-24")))
        assertEquals("Historique choisi rattrapé. Les derniers jours sont relus à chaque ouverture.", done.noteFr)
        assertEquals("rien", done.facts[1].valueFr)
        assertNull(done.primary)
        val result = catchUp(samsung, result = CatchUpResult(day("2026-08-21"), day("2026-09-17"), 3, 0, 412))
        assertEquals("Du 21 août au 17 septembre 2026 : 3 nouveaux, 0 mise à jour, 412 déjà connus. Reste à relire : du 24 juillet au 20 août.", result.noteFr)
        assertEquals("Du 21 août au 17 septembre 2026 : 1 nouveau, 2 mises à jour, 1 déjà connu. Reste à relire : du 24 juillet au 20 août.",
            catchUp(samsung, result = CatchUpResult(day("2026-08-21"), day("2026-09-17"), 1, 2, 1)).noteFr)
        assertEquals("Du 24 juillet au 20 août 2026 : lu, aucune mesure dans Samsung Health pour cette période.",
            catchUp(samsung.copy(confirmedFrom = day("2026-08-21")), result = CatchUpResult(day("2026-07-24"), day("2026-08-20"), 0, 0, 0)).noteFr)
        assertEquals("Nouvelle sélection (pas, sommeil, poids) : rien n’est encore relu pour elle.",
            catchUp(BackfillCursor(), selection = "pas, sommeil, poids").noteFr)
    }

    @Test fun whatCannotBeReadIsSaidAsNotReadableWithoutInternalWords() {
        val hc = catchUp(BackfillCursor(), horizon = "2026-07-17", channel = BackfillChannel.HEALTH_CONNECT, historyAuthorized = false, floor = "2026-09-18")
        assertEquals("Rattrapage de l’historique · Health Connect", hc.titleFr)
        assertEquals(GlanceFact("unreadable", "Non lisible", "avant le 18 septembre 2026, sans l’autorisation d’historique Health Connect"), hc.facts.last())
        val limited = catchUp(HealthSync.noteProviderLimit(samsung))
        assertEquals("avant le 21 août 2026, limite de Samsung Health", limited.facts.last().valueFr)
        // Jamais « curseur », « tranche », « Rattrapage refusé », « fournisseur » ; « peut être vide » seulement après une lecture vide.
        val plans = listOf(BackfillCursor(), samsung, samsung.copy(confirmedFrom = day("2026-09-18")),
            samsung.copy(pendingFrom = day("2026-07-24"), pendingUntilExclusive = day("2026-08-21")), HealthSync.noteProviderLimit(samsung),
            samsung.copy(refusal = "AUTRE"))
        val scenes = plans.map { catchUp(it) } + hc + plans.map { catchUp(it, failures = 2) }
        val words = scenes.flatMap { s -> listOfNotNull(s.titleFr, s.primaryFr, s.secondaryFr, s.noteFr) + s.facts.map(HealthSync::lineFr) } +
            plans.map { plan("2026-10-18", "2026-07-24", cursor = it).phraseFr } +
            plan("2026-10-15", "2026-07-17", historyAuthorized = false, floor = "2026-09-16").phraseFr
        words.forEach { w ->
            listOf("curseur", "tranche", "Rattrapage refusé", "fournisseur", "peut être vide", "simulée").forEach { banned ->
                assertFalse("« $banned » dans « $w »", w.contains(banned, ignoreCase = true))
            }
        }
        assertEquals("une partie de la période choisie, limite enregistrée", catchUp(samsung.copy(refusal = "AUTRE")).facts.last().valueFr)
    }

    @Test fun myDataSaysOneLineWhileAPeriodIsLeftAndTheHistoryGetsTypedSpans() {
        val left = plan("2026-10-18", "2026-07-15", cursor = BackfillCursor(horizon = day("2026-07-15"), historyAuthorized = true,
            confirmedFrom = day("2026-09-21"), confirmedUntilExclusive = day("2026-10-19")))
        assertEquals("Rattrapage en cours : du 15 juillet au 20 septembre 2026 reste à relire › Sources et imports", HealthSync.myDataCatchUpFr(left))
        assertNull(HealthSync.myDataCatchUpFr(plan("2026-10-18", "2026-07-24", cursor = samsung.copy(confirmedFrom = day("2026-07-24")))))
        assertEquals(listOf(UnreadSpan(BackfillChannel.SAMSUNG_DIRECT, day("2026-07-15"), day("2026-09-20"), UnreadKind.PENDING)),
            HealthSync.unreadSpans(BackfillChannel.SAMSUNG_DIRECT, left))
        val hc = plan("2026-10-18", "2026-07-17", historyAuthorized = false, floor = "2026-09-18")
        assertEquals(listOf(
            UnreadSpan(BackfillChannel.HEALTH_CONNECT, day("2026-07-17"), day("2026-09-17"), UnreadKind.NOT_AUTHORIZED),
            UnreadSpan(BackfillChannel.HEALTH_CONNECT, day("2026-09-18"), day("2026-10-18"), UnreadKind.PENDING),
        ), HealthSync.unreadSpans(BackfillChannel.HEALTH_CONNECT, hc))
        assertTrue("une limite de la source n'est pas une période en attente",
            HealthSync.unreadSpans(BackfillChannel.SAMSUNG_DIRECT, plan("2026-10-18", "2026-07-24", cursor = HealthSync.noteProviderLimit(samsung))).isEmpty())
    }

    /** Le coup d'œil de l'accueil ne parle pas du rattrapage (CV-SANTE-7) : ses champs ont quitté `SyncFacts`. */
    @Test fun theGlanceNeverSpeaksOfTheCatchUp() {
        val scenes = listOf(facts(), facts(status = HealthAutoStatus.NEEDS_REVIEW, pending = 2), facts(lastSuccess = at("2026-10-02T09:12:00")))
            .map { HealthSync.scene(it.copy(openingSync = setOf(BackfillChannel.SAMSUNG_DIRECT, BackfillChannel.HEALTH_CONNECT))) }
        scenes.forEach { s ->
            assertFalse(s.glance.facts.any { it.key.startsWith("backfill") })
            (listOf(s.glance.titleFr) + s.glance.facts.map { it.labelFr + " " + it.valueFr }).forEach { t ->
                assertFalse(t, t.contains("attrap") || t.contains("Reste à") || t.contains("Lu et conservé"))
            }
        }
    }

    // ---------------------------------------------------------------- CV-SANTE-8, 9, 10

    @Test fun moreThanThreePeriodsLeftOffersToReadTheWholeRestWithOnePreview() {
        val long = BackfillCursor(horizon = day("2024-01-01"), historyAuthorized = true, confirmedFrom = day("2026-08-21"), confirmedUntilExclusive = day("2026-10-19"))
        val s = catchUp(long, horizon = "2024-01-01")
        assertTrue(HealthSync.remainingPeriods(plan("2026-10-18", "2024-01-01", cursor = long)) > 3)
        assertEquals("Lire toute la période restante (du 1 janvier 2024 au 20 août 2026)", s.readAllFr)
        assertEquals("une période seule reste lue période par période", null, catchUp(samsung).readAllFr)
    }

    @Test fun theHealthConnectHistoryLimitIsSaidWithItsWayOutWhenItExists() {
        val hc = BackfillCursor(horizon = day("2026-07-24"), confirmedFrom = day("2026-09-18"), confirmedUntilExclusive = day("2026-10-19"))
        fun scene(p: HistoryPermission2027?) = HealthSync.catchUp(CatchUpFacts(BackfillChannel.HEALTH_CONNECT,
            plan("2026-10-18", "2026-07-24", cursor = hc, historyAuthorized = false, floor = "2026-09-18"), today18, zone, historyPermission = p))
        val can = scene(HistoryPermission2027.AVAILABLE)
        assertEquals("Non lisible : avant le 18 septembre 2026. Health Connect ne donne l’historique ancien qu’avec une autorisation distincte.", can.historyFr)
        assertEquals("Autoriser l’historique ancien", can.historyActionFr)
        val cannot = scene(HistoryPermission2027.UNSUPPORTED)
        assertEquals("Cette version de Health Connect ne permet pas de lire avant le 18 septembre 2026.", cannot.historyFr)
        assertNull("sans moyen, pas de bouton", cannot.historyActionFr)
        assertNull(catchUp(samsung).historyFr)
    }

    @Test fun aPartialImportWaitingOnThePersonSaysWhoMustActAndWhatEachChoiceDoes() {
        val older = samsung.copy(confirmedFrom = day("2026-09-18"))
        val s = HealthSync.catchUp(CatchUpFacts(BackfillChannel.SAMSUNG_DIRECT, plan("2026-10-18", "2026-07-24", cursor = older), today18, zone, pendingPartial = true))
        assertEquals("Du 21 août au 17 septembre 2026 : lu en partie, en attente de votre vérification ci-dessus. " +
            "Confirmer conserve ce qui a été lu ; la période sera relue en entier ensuite. Annuler la relit à la prochaine ouverture.", s.noteFr)
        assertNull("pendant l'attente, pas de lecture d'un coup", s.readAllFr)
    }
}
