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
        confirmedAt: Long? = null,
    ) = SyncFacts(availability, categories, enabled, status, backgroundWanted = true, backgroundAvailable = true, backgroundGranted = false,
        lastAttempt = lastAttempt, lastSuccess = lastSuccess, pending = pending, manualReview = manual, readingNow = false,
        nextWindow = at("2026-10-11T15:00:00"), error = null, now = now, zone = zone, confirmedAt = confirmedAt)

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
        assertEquals("toujours demandée, jamais automatique", s.steps.single { it.key == "confirm" }.factFr)
        assertEquals(SyncStepState.WAITING, s.steps.single { it.key == "journal" }.state)
        assertEquals("en attente", s.steps.single { it.key == "journal" }.state.wordFr())
        assertFalse(s.steps.single { it.key == "journal" }.factFr.contains("Confirmation enregistrée"))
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
        assertEquals(SyncStepState.UNSTATED, stale.steps.single { it.key == "journal" }.state)
        assertFalse(stale.steps.single { it.key == "journal" }.factFr.contains("Confirmation enregistrée"))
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

    @Test fun noKnownConfirmationStaysNeutralAndDoesNotCallTheJournalEmptyOrDone() {
        val s = HealthSync.scene(facts(lastSuccess = null, lastAttempt = null, confirmedAt = null))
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
        assertTrue(s.steps.single { it.key == "read" }.factFr.contains("sans confirmer l’import"))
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
        assertTrue(s.headlineFr.contains("n’a été confirmé"))
        assertTrue(s.facts.contains("Dernière lecture aboutie" to "lundi 5 octobre à 09:12"))
        assertTrue(s.facts.contains("Dernière tentative" to "aujourd’hui à 08:00"))
        assertFalse(journal.factFr.contains("vide"))
    }

    /**
     * Cas de la bêta 0.46 : VFC retirée, le reste autorisé, dernière lecture le 5 octobre, tentative du 14 non aboutie.
     * L'âge de la lecture reste visible, les sigles ne sont pas abaissés, et le journal n'est pas dit « fait »
     * sans confirmation enregistrée. Une lecture récente avec une catégorie retirée nomme l'autorisation.
     */
    @Test fun aRemovedCategoryNeverHidesNineDaysWithoutReadingAndAcronymsKeepTheirCase() {
        val beta = listOf(
            SyncCategory("Séances sportives", true, true),
            SyncCategory("Pas quotidiens", true, true),
            SyncCategory("VFC / HRV RMSSD", true, false),
        )
        val f = facts(categories = beta, lastSuccess = at("2026-10-05T01:19:00")).copy(
            now = at("2026-10-14T13:40:00"),
            lastAttempt = at("2026-10-14T13:22:00"),
        )
        val s = HealthSync.scene(f)
        assertEquals(SyncStage.STALE, s.stage)
        assertEquals("Aucune lecture réussie depuis 9 jours.", s.headlineFr)
        assertTrue(s.detailFr!!.contains("VFC / HRV RMSSD"))
        assertTrue(s.detailFr.contains("n’est pas une confirmation"))
        assertTrue(s.facts.contains("Voulues mais non autorisées" to "VFC / HRV RMSSD"))
        assertTrue(s.facts.contains("Données autorisées" to "séances sportives, pas quotidiens"))
        assertEquals(SyncStepState.UNSTATED, s.steps.single { it.key == "journal" }.state)
        assertFalse(s.steps.single { it.key == "journal" }.factFr.contains("Confirmation enregistrée"))
        assertEquals(SyncAction.READ_NOW, s.primary)
        val recorded = HealthSync.scene(f.copy(confirmedAt = at("2026-10-05T01:19:00")))
        assertEquals(SyncStepState.DONE, recorded.steps.single { it.key == "journal" }.state)
        assertEquals(SyncStage.PERMISSION_LOST, HealthSync.scene(f.copy(categories = beta.map { it.copy(granted = false) })).stage)
        val recent = HealthSync.scene(f.copy(lastSuccess = at("2026-10-14T08:00:00")))
        assertEquals(SyncStage.PERMISSION_LOST, recent.stage)
        assertEquals("VFC / HRV RMSSD : autorisation retirée, plus lu.", recent.headlineFr)
        assertEquals("pas quotidiens", HealthSync.inSentence("Pas quotidiens"))
        assertEquals("VFC / HRV RMSSD", HealthSync.inSentence("VFC / HRV RMSSD"))
    }

    @Test fun aWaitingPreviewAsksForVerificationAndInventsNoConfirmationDate() {
        val waiting = HealthSync.scene(facts(status = HealthAutoStatus.NEEDS_REVIEW, pending = 49, lastSuccess = null, lastAttempt = at("2026-10-11T09:40:00")))
        assertEquals(SyncStage.AWAITING_YOU, waiting.stage)
        assertEquals(SyncAction.REVIEW, waiting.primary)
        assertEquals("49 éléments à vérifier", waiting.glance.titleFr)
        assertEquals(SyncTone.ACTION, waiting.glance.tone)
        assertEquals("aucune", waiting.glance.facts.single { it.key == "success" }.valueFr)
        assertTrue(waiting.glance.facts.single { it.key == "pending" }.valueFr.contains("à vérifier"))
        assertTrue(waiting.glance.facts.single { it.key == "attempt" }.valueFr.contains("attend votre vérification"))
        assertFalse(waiting.glance.facts.any { it.key == "confirmed" })
        assertFalse(waiting.glance.titleFr.contains("confirm"))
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
        assertEquals(SyncStage.INTERRUPTED, failed.stage)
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
        assertTrue(done.phraseFr.contains("peut être vide"))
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
        assertTrue(retry.phraseFr.contains("n’a pas avancé"))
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
        assertTrue(first.phraseFr.contains("n’est pas autorisé"))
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
        assertTrue(done.phraseFr.contains("aucune mesure n’est alors ajoutée"))
        assertFalse(done.phraseFr.contains("mesure reçue"))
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
        assertTrue(blocked.phraseFr.contains("limite du fournisseur"))
        assertFalse(blocked.phraseFr.contains("Reste à lire du 17 juillet"))
        val cleared = plan("2026-10-15", "2026-07-17", cursor = HealthSync.clearBackfillRefusal(blocked.cursor))
        assertEquals(older.request, cleared.request)
    }

    @Test fun glanceShowsTheBackfillPeriodWhenTheHostSuppliesIt() {
        val scene = HealthSync.scene(facts().copy(
            backfillTreatedFr = "du 18 septembre 2026 au 15 octobre 2026",
            backfillRemainingFr = "du 17 juillet 2026 au 17 septembre 2026",
            backfillRefusalFr = "historique ancien non autorisé",
        ))
        assertEquals("du 18 septembre 2026 au 15 octobre 2026", scene.glance.facts.single { it.key == "backfill-treated" }.valueFr)
        assertEquals("du 17 juillet 2026 au 17 septembre 2026", scene.glance.facts.single { it.key == "backfill-remaining" }.valueFr)
        assertTrue(scene.glance.facts.single { it.key == "backfill-refusal" }.alert)
        assertEquals(1, scene.glance.facts.count { it.key == "attempt" })
        assertFalse(HealthSync.scene(facts()).glance.facts.any { it.key.startsWith("backfill") })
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

}
