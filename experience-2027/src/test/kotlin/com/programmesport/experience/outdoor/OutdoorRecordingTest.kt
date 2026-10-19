package com.programmesport.experience.outdoor

import com.programmesport.OutdoorLocationStatus
import com.programmesport.TravelMode
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Décisions CV-OUTDOOR-1, 2 et 3 (convergence du 18 octobre 2026) : une seule entrée et la feuille « Commencer la
 * sortie », la ligne d'état de la page sortie, la barre de reprise et l'avis hors d'Outdoor. Les mots sont ceux de la
 * décision ; une distance absente n'est jamais un zéro ; aucun identifiant n'atteint l'écran.
 */
class OutdoorRecordingTest {
    private val zone = ZoneId.of("Europe/Paris")
    /** Dimanche 18 octobre 2026, 11:30 à Paris. */
    private val now = Instant.parse("2026-10-18T09:30:00Z").toEpochMilli()
    /** 10:42 à Paris, le même jour. */
    private val tenFortyTwo = Instant.parse("2026-10-18T08:42:00Z").toEpochMilli()
    private val day = 24 * 3_600_000L

    private fun rec(phase: OutdoorRecordingPhase2027, m: Double? = 2_400.0, elapsedMin: Long? = 18, last: Long? = tenFortyTwo,
        location: OutdoorLocationStatus = OutdoorLocationStatus.ACTIVE, silenceS: Long? = 2) =
        OutingRecordingInput2027(phase, m, elapsedMin?.let { it * 60_000 + 25_000 }, last, location, silenceS)

    @Test fun aRouteOpensTheSheetPreselectedFromItsModeWithTheConsentAndThreeChoices() {
        val sc = OutdoorStart.scene(OutdoorStartInput2027(TravelMode.WALK, "Boucle des étangs"))
        assertEquals("Commencer la sortie", sc.titleFr)
        assertEquals("Boucle des étangs", sc.routeFr)
        assertEquals("Type de sortie", sc.kindsTitleFr)
        assertEquals(listOf("Marche", "Randonnée", "Course", "Trail", "Vélo", "VTT", "Vélo longue distance"), sc.kinds.map { it.labelFr })
        assertEquals("un parcours Marche reste une marche, jamais une randonnée", listOf(OutdoorKind2027.WALK), sc.kinds.filter { it.selected }.map { it.kind })
        assertEquals("Vos positions sont gardées dans la trace de cette sortie, chiffrée sur ce téléphone. L'enregistrement continue écran " +
            "éteint, avec une notification. Android peut l'arrêter : ce qui manque n'est jamais inventé. Pause et fin à tout moment.", sc.consentFr)
        assertEquals(listOf("Annuler", "Suivre sans enregistrer", "Enregistrer"), listOf(sc.cancelFr, sc.followFr, sc.recordFr))
        assertTrue(sc.recordEnabled); assertNull(sc.recordWhyNotFr)
        assertEquals(StartIntent2027.Record(OutdoorKind2027.WALK), OutdoorStart.record(sc))
        assertEquals(OutdoorKind2027.RUN, OutdoorStart.preselected(TravelMode.RUN))
        assertEquals(OutdoorKind2027.BIKE, OutdoorStart.preselected(TravelMode.BIKE))
        // Le type touché l'emporte sur la présélection.
        val trail = OutdoorStart.scene(OutdoorStartInput2027(TravelMode.RUN, "Crêtes", chosen = OutdoorKind2027.TRAIL))
        assertEquals(StartIntent2027.Record(OutdoorKind2027.TRAIL), OutdoorStart.record(trail))
    }

    @Test fun withoutARouteNothingIsChosenForThePersonAndFollowingIsNotOffered() {
        val sc = OutdoorStart.scene(OutdoorStartInput2027(routeTravel = null, routeName = "ignoré"))
        assertNull(sc.routeFr)
        assertNull("suivre demande un tracé", sc.followFr)
        assertTrue("aucun type par défaut caché", sc.kinds.none { it.selected })
        assertFalse(sc.recordEnabled)
        assertEquals("Choisissez le type de sortie.", sc.recordWhyNotFr)
        assertNull(OutdoorStart.record(sc))
        val hike = OutdoorStart.scene(OutdoorStartInput2027(null, chosen = OutdoorKind2027.HIKE))
        assertEquals(StartIntent2027.Record(OutdoorKind2027.HIKE), OutdoorStart.record(hike))
        // Pendant le démarrage (autorisations, service), « Enregistrer » attend.
        val starting = OutdoorStart.scene(OutdoorStartInput2027(TravelMode.BIKE, "Canal", starting = true))
        assertFalse(starting.recordEnabled); assertTrue(starting.busy); assertNull(OutdoorStart.record(starting))
    }

    @Test fun oneEntryCommencerOrDemarrerUneSortieAndBackToTheOutingWhileOneIsOpen() {
        assertEquals(StartEntry2027("Commencer", true), OutdoorStart.entry(hasRoute = true, outingOpen = false))
        assertEquals(StartEntry2027("Démarrer une sortie", true), OutdoorStart.entry(hasRoute = false, outingOpen = false))
        assertEquals(StartEntry2027("Revenir à la sortie", false), OutdoorStart.entry(hasRoute = true, outingOpen = true))
        assertEquals(StartEntry2027("Revenir à la sortie", false), OutdoorStart.entry(hasRoute = false, outingOpen = true))
        assertEquals("Télécharger", OutdoorStart.DOWNLOAD_FR)
        assertEquals("Sortie libre", OutdoorStart.FREE_TITLE_FR)
        val q = OutdoorStart.consent()
        assertEquals(OutingConfirm2027("Enregistrer cette sortie ?", OutdoorStart.CONSENT_FR, "Enregistrer", "Annuler"), q)
    }

    @Test fun theRecordingLineSaysWhatIsMeasuredAndHowLongSinceTheStart() {
        val l = OutingRecording.line(rec(OutdoorRecordingPhase2027.RECORDING), now, zone)!!
        assertEquals("Enregistrement · 2,4 km mesurés · 18 min écoulées", l.textFr)
        assertNull(l.signalFr); assertNull(l.detailFr); assertNull(l.actionFr)
        assertEquals(RecordingTone2027.LIVE, l.tone)
        assertEquals("Enregistrement, 2,4 km mesurés, 18 min écoulées.", l.accessibilityFr)
        // Au départ : rien de mesuré encore, ce n'est pas « 0 km » ; moins d'une minute ne s'affiche pas.
        val first = OutingRecording.line(rec(OutdoorRecordingPhase2027.RECORDING, m = null, elapsedMin = 0,
            location = OutdoorLocationStatus.INACTIVE, silenceS = null), now, zone)!!
        assertEquals("Enregistrement · distance pas encore mesurée", first.textFr)
        assertEquals("Recherche du signal GPS…", first.signalFr)
        assertEquals("chercher le signal au départ n'est pas une alerte", RecordingTone2027.LIVE, first.tone)
        assertFalse(first.textFr.contains("0 km") || first.textFr.contains("0 m "))
        // Accords.
        assertEquals("Enregistrement · 1,5 km mesuré · 1 min écoulée",
            OutingRecording.line(rec(OutdoorRecordingPhase2027.RECORDING, m = 1_520.0, elapsedMin = 1), now, zone)!!.textFr)
        assertEquals("Enregistrement · 850 m mesurés · 1 h 12 min écoulées",
            OutingRecording.line(rec(OutdoorRecordingPhase2027.RECORDING, m = 850.0, elapsedMin = 72), now, zone)!!.textFr)
        assertEquals("un temps inconnu n'est pas affiché", "Enregistrement · 2,4 km mesurés",
            OutingRecording.line(rec(OutdoorRecordingPhase2027.RECORDING, elapsedMin = null), now, zone)!!.textFr)
    }

    @Test fun aLostSignalOrLocationSwitchedOffIsSaidUnderTheLineWithWhatIsNotMeasured() {
        val lost = OutingRecording.line(rec(OutdoorRecordingPhase2027.RECORDING, silenceS = 75), now, zone)!!
        assertEquals("Enregistrement · 2,4 km mesurés · 18 min écoulées", lost.textFr)
        assertEquals("Signal GPS perdu · dernière position il y a 1 min", lost.signalFr)
        assertEquals("La trace aura un trou : rien n'est mesuré tant qu'il ne revient pas.", lost.detailFr)
        assertEquals(RecordingTone2027.ATTENTION, lost.tone)
        assertEquals("Signal GPS perdu · dernière position il y a 3 min",
            OutingRecording.line(rec(OutdoorRecordingPhase2027.RECORDING, silenceS = 200), now, zone)!!.signalFr)
        assertNull("sous une minute, le signal n'est pas perdu", OutingRecording.line(rec(OutdoorRecordingPhase2027.RECORDING, silenceS = 40), now, zone)!!.signalFr)
        val off = OutingRecording.line(rec(OutdoorRecordingPhase2027.RECORDING, location = OutdoorLocationStatus.DISABLED), now, zone)!!
        assertEquals("Localisation désactivée sur le téléphone : réactivez-la pour continuer.", off.signalFr)
        assertEquals("Réglages de localisation", off.actionFr)
        assertEquals(RecordingTone2027.ATTENTION, off.tone)
        assertTrue("une seule fin de phrase", ".." !in off.accessibilityFr)
    }

    @Test fun pauseAndInterruptionUseTheDecidedWordsAndTheLastMeasureClock() {
        val paused = OutingRecording.line(rec(OutdoorRecordingPhase2027.PAUSED, location = OutdoorLocationStatus.INACTIVE, silenceS = null), now, zone)!!
        assertEquals("En pause · rien n'est mesuré", paused.textFr)
        assertEquals("La position n'est plus lue. À la reprise, la trace repart d'où vous serez, sans ligne droite.", paused.detailFr)
        assertNull("en pause, la position n'est pas cherchée", paused.signalFr)
        assertEquals(RecordingTone2027.PAUSED, paused.tone)
        val cut = OutingRecording.line(rec(OutdoorRecordingPhase2027.INTERRUPTED), now, zone)!!
        assertEquals("Enregistrement interrompu · dernière mesure à 10:42", cut.textFr)
        assertEquals("Le téléphone a arrêté l'enregistrement. Ce qui a été mesuré est gardé ; la période sans mesure restera un trou.", cut.detailFr)
        assertEquals(RecordingTone2027.ATTENTION, cut.tone)
        assertEquals("dernière mesure hier à 10:42", OutingRecording.lastMeasureFr(tenFortyTwo - day, now, zone))
        assertEquals("dernière mesure le 16 oct. à 10:42", OutingRecording.lastMeasureFr(tenFortyTwo - 2 * day, now, zone))
        assertEquals("Enregistrement interrompu · aucune mesure gardée",
            OutingRecording.line(rec(OutdoorRecordingPhase2027.INTERRUPTED, m = null, last = null), now, zone)!!.textFr)
        assertNull("rien à dire sans enregistrement", OutingRecording.line(rec(OutdoorRecordingPhase2027.EMPTY), now, zone))
        assertEquals("Sortie terminée · 5,2 km mesurés", OutingRecording.line(rec(OutdoorRecordingPhase2027.FINISHED, m = 5_200.0), now, zone)!!.textFr)
    }

    @Test fun theFixedBarPausesOrResumesFirstAndItsQuestionsCarryTheVerb() {
        assertEquals(listOf("Pause" to true, "Terminer" to false), OutingRecording.commands(OutdoorRecordingPhase2027.RECORDING).map { it.labelFr to it.primary })
        listOf(OutdoorRecordingPhase2027.PAUSED, OutdoorRecordingPhase2027.INTERRUPTED).forEach { p ->
            assertEquals(listOf(OutingCommand2027.RESUME to true, OutingCommand2027.FINISH to false), OutingRecording.commands(p).map { it.command to it.primary })
            assertEquals(listOf("Reprendre", "Terminer"), OutingRecording.commands(p).map { it.labelFr })
        }
        assertTrue(OutingRecording.commands(OutdoorRecordingPhase2027.FINISHED).isEmpty())
        assertTrue(OutingRecording.commands(OutdoorRecordingPhase2027.EMPTY).isEmpty())
        assertEquals(OutingConfirm2027("Reprendre l'enregistrement ?", "Les positions seront de nouveau gardées dans la trace de cette sortie.",
            "Reprendre", "Annuler"), OutingRecording.resumeConfirm())
        assertEquals(OutingConfirm2027("Terminer la sortie ?", "Ce qui a été mesuré est gardé. Une sortie terminée ne peut plus être reprise. " +
            "Ensuite, vous pourrez l'ajouter à votre journal sportif.", "Terminer", "Continuer"), OutingRecording.finishConfirm())
    }

    @Test fun outsideOutdoorTheBarAndTheMapNoticeSayTheOpenOutingAndATouchOpensIt() {
        val live = OutingRecording.badge(rec(OutdoorRecordingPhase2027.RECORDING), now, zone)!!
        assertEquals("Sortie en cours · 2,4 km · 18 min", live.lineFr)
        assertEquals("Sortie en cours · 2,4 km", live.noticeFr)
        assertEquals("Ouvrir", live.openFr)
        assertEquals("Sortie en cours, 2,4 km, 18 min. Ouvre la page de la sortie.", live.accessibilityFr)
        assertEquals("rien de mesuré : pas de « 0 km »", "Sortie en cours · 18 min",
            OutingRecording.badge(rec(OutdoorRecordingPhase2027.RECORDING, m = null), now, zone)!!.lineFr)
        assertEquals("Sortie en pause · touchez pour reprendre", OutingRecording.badge(rec(OutdoorRecordingPhase2027.PAUSED), now, zone)!!.lineFr)
        val cut = OutingRecording.badge(rec(OutdoorRecordingPhase2027.INTERRUPTED), now, zone)!!
        assertEquals("Sortie interrompue · dernière mesure à 10:42 · reprendre ou terminer", cut.lineFr)
        assertEquals("Sortie interrompue", cut.noticeFr)
        assertNull("une sortie terminée n'est pas à reprendre", OutingRecording.badge(rec(OutdoorRecordingPhase2027.FINISHED), now, zone))
        assertNull(OutingRecording.badge(rec(OutdoorRecordingPhase2027.EMPTY), now, zone))
        val stop = OutingRecording.stoppedByPhone(tenFortyTwo, now, zone)
        assertEquals(OutingStopNotice2027("Enregistrement arrêté par le téléphone", "Dernière mesure à 10:42. Ouvrez pour reprendre ou terminer."), stop)
        assertEquals("Aucune mesure gardée. Ouvrez pour reprendre ou terminer.", OutingRecording.stoppedByPhone(null, now, zone).bodyFr)
    }

    @Test fun noScreenWordIsAnIdentifierAnInterfaceVerbOrTheOldLexicon() {
        val texts = buildList {
            val sheets = listOf(OutdoorStartInput2027(TravelMode.WALK, "Boucle"), OutdoorStartInput2027(null))
            sheets.map(OutdoorStart::scene).forEach { s -> add(s.titleFr); add(s.kindsTitleFr); addAll(s.kinds.map { it.labelFr }); add(s.consentFr)
                add(s.cancelFr); s.followFr?.let(::add); add(s.recordFr); s.recordWhyNotFr?.let(::add) }
            OutdoorRecordingPhase2027.entries.forEach { p ->
                listOf(rec(p), rec(p, m = null, last = null, location = OutdoorLocationStatus.DISABLED, silenceS = 90)).forEach { i ->
                    OutingRecording.line(i, now, zone)?.let { l -> add(l.textFr); l.signalFr?.let(::add); l.detailFr?.let(::add); l.actionFr?.let(::add) }
                    OutingRecording.badge(i, now, zone)?.let { b -> add(b.lineFr); add(b.noticeFr); add(b.openFr) }
                }
                addAll(OutingRecording.commands(p).map { it.labelFr })
            }
            listOf(OutdoorStart.consent(), OutingRecording.resumeConfirm(), OutingRecording.finishConfirm()).forEach { addAll(listOf(it.titleFr, it.bodyFr, it.confirmFr, it.cancelFr)) }
        }
        val forbidden = listOf("Confirmer", "Activité", "journal privé", "suivi", "guidage", "RECORDING", "LONG_DISTANCE", "HIKE", "hike", "null")
        texts.forEach { t -> forbidden.forEach { f -> assertFalse("« $t » contient « $f »", t.contains(f)) } }
        assertTrue(texts.none { Regex("\\b[A-Z]{2,}_[A-Z_]+\\b").containsMatchIn(it) })
    }
}
