package com.programmesport.experience.journal

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** CV-JOURNAL-1, 5, 6 et 7 : fiche « Sortie et sources », statut d'une sortie non retenue, suppression selon l'état. */
class ActivitySheetTest {
    private val paris = ZoneId.of("Europe/Paris")
    private val at = Instant.parse("2026-10-18T05:42:00Z").toEpochMilli() // dim. 18 oct., 07:42 à Paris

    private fun outing(
        status: JournalStatusInput2027 = JournalStatusInput2027(outdoor = true),
        trace: TraceState2027 = TraceState2027.PRESENT,
        distanceM: Double? = 8432.7,
        distanceDeclared: Boolean = false,
    ) = ActivitySheetInput2027(
        sportId = "walk", startUtcMillis = at, zone = paris, outdoor = true,
        distanceM = distanceM, distanceDeclared = distanceDeclared, elapsedS = 4320, activeS = 3900,
        durationCase = ActivityDurations.Case.PAUSES_MEASURED,
        provenance = listOf(
            FieldProvenance2027(SheetField2027.DISTANCE, SourceKind2027.GPS_TRACE),
            FieldProvenance2027(SheetField2027.SPORT, SourceKind2027.USER_CHOICE),
            FieldProvenance2027(SheetField2027.TOTAL_DURATION, SourceKind2027.GPS_TRACE),
        ),
        status = status, trace = trace,
    )

    private fun allText(s: ActivitySheetScene2027): List<String> = listOfNotNull(
        s.titleFr, s.sportFr, s.dateFr, s.correctedFr, s.status.labelFr, s.status.sentenceFr, s.status.actionFr,
        s.distanceLabelFr, s.distanceFr, s.durations.totalLabelFr, s.durations.totalFr, s.durations.totalNoteFr,
        s.durations.activeFr, s.durations.activeNoteFr, s.trace?.labelFr, s.trace?.noteFr, s.trace?.actionFr,
        s.correctFr, s.removeFr, s.removeNoteFr, s.removeConfirm?.titleFr, s.removeConfirm?.bodyFr,
        s.removeConfirm?.confirmFr, s.removeConfirm?.cancelFr, s.removedReceiptFr,
    ) + s.provenanceFr

    @Test fun anOutingOpensOnSortieEtSourcesWithDecidedOrderAndWords() {
        val s = ActivitySheet.scene(outing())
        assertEquals("Sortie et sources", s.titleFr)
        assertEquals("Marche", s.sportFr)
        assertEquals("dim. 18 oct., 07:42", s.dateFr)
        assertEquals(listOf("Type · votre choix", "Distance · trace GPS", "Durée totale · trace GPS"), s.provenanceFr)
        assertEquals("Distance mesurée", s.distanceLabelFr)
        assertEquals("8,4 km", s.distanceFr)
        assertEquals("Durée totale", s.durations.totalLabelFr)
        assertEquals("1 h 12", s.durations.totalFr)
        assertEquals("du départ à l'arrêt, pauses comprises", s.durations.totalNoteFr)
        assertEquals("Consulter la trace GPS", s.trace!!.actionFr)
        assertEquals(SheetIntent2027.OpenTrace, s.trace!!.intent)
        assertEquals("Corriger les informations", s.correctFr)
        assertEquals("Retirer du journal sportif", s.removeFr)
        assertEquals("La trace GPS reste sur l'appareil.", s.removeNoteFr)
        assertEquals("Retirer cette sortie du journal sportif ?", s.removeConfirm!!.titleFr)
        assertEquals("Retirer", s.removeConfirm!!.confirmFr)
        assertEquals("Sortie retirée du journal sportif. La trace GPS est conservée.", s.removedReceiptFr)
        assertNull("une sortie retenue ne porte aucune pastille", s.status.labelFr)
    }

    @Test fun aZoneIsNamedOnlyOutsideTheCurrentOneAndNeverAsAnIdentifier() {
        val s = ActivitySheet.scene(outing().copy(zone = paris, zoneContextFr = "heure de Paris"))
        assertEquals("dim. 18 oct., 07:42 · heure de Paris", s.dateFr)
        assertFalse(allText(ActivitySheet.scene(outing())).any { "Europe/" in it || "UTC" in it })
    }

    @Test fun anAbsentTraceIsNotSaidDeletedAndOffersARestore() {
        val s = ActivitySheet.scene(outing(trace = TraceState2027.ABSENT))
        assertEquals("Trace GPS absente de cet appareil", s.trace!!.labelFr)
        assertEquals("Supprimée, ou pas encore restaurée depuis son fichier de sauvegarde. L'activité reste dans votre journal.", s.trace!!.noteFr)
        assertEquals("Restaurer une trace", s.trace!!.actionFr)
        assertEquals(SheetIntent2027.RestoreTrace, s.trace!!.intent)
        assertEquals("Trace illisible sur cet appareil : rien n'a été modifié.", ActivitySheet.scene(outing(trace = TraceState2027.UNREADABLE)).trace!!.labelFr)
        // Sans trace, aucune phrase ne promet qu'elle « reste sur l'appareil ».
        assertFalse(allText(s).any { "reste sur l'appareil" in it || "est conservée" in it })
        assertTrue(allText(ActivitySheet.scene(outing(trace = TraceState2027.ABSENT))).none { "supprimée de cet appareil" in it })
    }

    @Test fun aDeclaredOrMissingDistanceIsNeverCalledMeasured() {
        assertEquals("Distance", ActivitySheet.scene(outing(distanceDeclared = true)).distanceLabelFr)
        val none = ActivitySheet.scene(outing(distanceM = null))
        assertEquals("Distance mesurée", none.distanceLabelFr)
        assertEquals("Non mesurée", none.distanceFr)
        assertEquals("850 m", ActivitySheet.scene(outing(distanceM = 850.0)).distanceFr)
    }

    @Test fun aSessionKeepsItsTitleAndHasNoTraceNorOutdoorRemoval() {
        val s = ActivitySheet.scene(ActivitySheetInput2027("strength", at, paris, outdoor = false, distanceM = null, elapsedS = 3000,
            activeS = null, durationCase = ActivityDurations.Case.UNDOCUMENTED))
        assertEquals("Séance et sources", s.titleFr)
        assertEquals("Musculation", s.sportFr)
        assertNull(s.trace); assertNull(s.removeFr); assertNull(s.removeConfirm)
        assertEquals("Distance", s.distanceLabelFr); assertEquals("Non renseignée", s.distanceFr)
    }

    @Test fun anUnknownSportIsNeverShownAsItsIdentifier() {
        assertEquals("Activité sportive", ActivitySheet.scene(outing().copy(sportId = "kitesurf")).sportFr)
        assertEquals("Randonnée", ActivitySheet.scene(outing().copy(sportId = "hike")).sportFr)
    }

    @Test fun sourcesAreSaidInPlainWords() {
        assertEquals("Trace GPS", ActivitySheet.sourceFr(SourceKind2027.GPS_TRACE))
        assertEquals("Samsung Santé via Health Connect", ActivitySheet.sourceFr(SourceKind2027.HEALTH_CONNECT, "Samsung Santé"))
        assertEquals("Saisie manuelle", ActivitySheet.sourceFr(SourceKind2027.MANUAL))
        assertEquals("Durée active · Samsung Santé", ActivitySheet.chipFr(FieldProvenance2027(SheetField2027.ACTIVE_DURATION, SourceKind2027.HEALTH_CONNECT, "Samsung Santé")))
    }

    // CV-JOURNAL-6

    @Test fun aNotRetainedOutingSaysWhyAndIsNeverAnAlert() {
        val gaps = JournalStatus.of(JournalStatusInput2027(true, setOf(NotRetainedReason2027.DATA_GAPS, NotRetainedReason2027.ACCURACY_UNKNOWN)))
        assertEquals("Trace incomplète · hors comparaison", gaps.labelFr)
        assertEquals("Données interrompues : cette sortie ne sert pas de référence.", gaps.sentenceFr)
        assertFalse(gaps.alert); assertFalse(gaps.countsAsReference); assertNull(gaps.actionFr)
        val gps = JournalStatus.of(JournalStatusInput2027(true, setOf(NotRetainedReason2027.DISTANCE_NOT_MEASURED)))
        assertEquals("Mesure GPS insuffisante · hors comparaison", gps.labelFr)
        assertEquals("Positions trop imprécises pour mesurer la distance : la sortie reste dans votre journal, sans servir de repère.", gps.sentenceFr)
        assertEquals(gps, JournalStatus.of(JournalStatusInput2027(true, setOf(NotRetainedReason2027.ACCURACY_UNKNOWN))))
        assertFalse(gps.alert)
    }

    @Test fun anUnknownCauseIsNeverGuessed() {
        val s = JournalStatus.of(JournalStatusInput2027(true, setOf(NotRetainedReason2027.UNSPECIFIED)))
        assertEquals("Hors comparaison", s.labelFr)
        assertEquals("Consultable dans le journal ; ne sert ni de repère de progression ni de référence pour le Coach.", s.sentenceFr)
        assertEquals(s.labelFr, JournalStatus.of(JournalStatusInput2027(true, setOf(NotRetainedReason2027.DURATION_NOT_RECORDED))).labelFr)
    }

    @Test fun aRelireIsReservedToConflictsWhichAloneCountAsAlerts() {
        val conflict = JournalStatus.of(JournalStatusInput2027(true, setOf(NotRetainedReason2027.DATA_GAPS), conflicted = true))
        assertEquals("À relire", conflict.labelFr)
        assertEquals("Choisissez la mesure à conserver", conflict.actionFr)
        assertTrue(conflict.alert)
        listOf(NotRetainedReason2027.entries.map { setOf(it) }, listOf(emptySet())).flatten().forEach {
            assertTrue(JournalStatus.of(JournalStatusInput2027(true, it)).labelFr != "À relire")
        }
        val list = listOf(
            JournalStatusInput2027(true, setOf(NotRetainedReason2027.DATA_GAPS)),
            JournalStatusInput2027(true, setOf(NotRetainedReason2027.ACCURACY_UNKNOWN)),
            JournalStatusInput2027(false, conflicted = true),
            JournalStatusInput2027(true),
        )
        assertEquals(1, JournalStatus.alertCount(list))
        // Hors Outdoor, des raisons de sortie ne s'appliquent pas.
        assertEquals(JournalStatusKind2027.RETAINED, JournalStatus.of(JournalStatusInput2027(false, setOf(NotRetainedReason2027.DATA_GAPS))).kind)
    }

    @Test fun renamingTheShownSourceRequalifiesNoOuting() {
        val input = outing(status = JournalStatusInput2027(true, setOf(NotRetainedReason2027.DATA_GAPS)))
        val renamed = input.copy(provenance = input.provenance.map { it.copy(source = SourceKind2027.HEALTH_CONNECT, appFr = "Outdoor GPS · trace incomplète ou non qualifiée") })
        assertEquals(ActivitySheet.scene(input).status, ActivitySheet.scene(renamed).status)
        val qualified = outing()
        val renamedQualified = qualified.copy(provenance = qualified.provenance.map { it.copy(appFr = "Outdoor GPS · trace incomplète ou non qualifiée") })
        assertEquals(JournalStatusKind2027.RETAINED, ActivitySheet.scene(renamedQualified).status.kind)
    }

    @Test fun theCoachLineAppearsOnlyWithIncompleteOutings() {
        assertNull(JournalStatus.coachLineFr(0))
        assertEquals("Sorties Outdoor incomplètes : visibles dans votre journal, non comptées par le Coach.", JournalStatus.coachLineFr(2))
    }

    // CV-JOURNAL-1

    @Test fun deletionFollowsTheJournalState() {
        val out = TraceDeletion.of(JournalLink2027.NOT_IN_JOURNAL)
        assertEquals("Supprimer la sortie", out.buttonFr)
        assertEquals("Supprimer cette sortie ?", out.titleFr)
        assertTrue(out.bodyFr.startsWith("Elle n'est pas dans votre journal sportif : distance, durée et trace GPS seront effacées"))
        assertEquals("Ajouter d'abord au journal sportif", out.addFirstFr)
        val inJournal = TraceDeletion.of(JournalLink2027.IN_JOURNAL)
        assertEquals("Supprimer la trace GPS", inJournal.buttonFr)
        assertEquals("L'activité reste dans votre journal.", inJournal.noteFr)
        assertEquals("Seuls les points GPS sont effacés de ce téléphone. Votre activité reste au journal ; sa fiche dira « Trace GPS absente de cet appareil ».", inJournal.bodyFr)
        assertEquals("Supprimer la trace", inJournal.confirmFr)
        val removed = TraceDeletion.of(JournalLink2027.REMOVED)
        assertEquals("Cette sortie n'est plus dans votre journal : supprimer la trace efface tout ce qu'il en reste sur ce téléphone.", removed.bodyFr)
        assertNull("pas de résurrection après un retrait", removed.addFirstFr)
        JournalLink2027.entries.forEach { assertEquals("Annuler", TraceDeletion.of(it).cancelFr) }
    }

    @Test fun neverDefinitivelyNorAnIdentifier() {
        val texts = TraceDeletion.let { d -> JournalLink2027.entries.map(d::of).flatMap { listOfNotNull(it.buttonFr, it.noteFr, it.titleFr, it.bodyFr, it.confirmFr, it.addFirstFr) } } +
            TraceState2027.entries.flatMap { allText(ActivitySheet.scene(outing(trace = it, status = JournalStatusInput2027(true, setOf(NotRetainedReason2027.DATA_GAPS))))) }
        texts.forEach { t ->
            assertFalse("« $t »", "définitivement" in t.lowercase())
            assertFalse("« $t »", Regex("[A-Z]{3,}_[A-Z]+|outdoor:|\\d{4}-\\d{2}-\\d{2}T|secondes").containsMatchIn(t))
        }
    }
}
