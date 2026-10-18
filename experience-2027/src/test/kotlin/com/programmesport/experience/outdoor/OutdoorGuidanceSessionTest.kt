package com.programmesport.experience.outdoor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Décisions PLANNING-GUIDANCE-EXPERIENCE-20261018 §B : chaque état du tableau B.2 avec ses mots, l'arrivée toujours
 * sourcée ou expliquée, la phrase G53 telle quelle, aucune flèche sur une position imprécise, l'arrêt confirmé seulement
 * si l'enregistrement tourne, les préférences B.3 passées aux canaux G53 et à la politique D3.
 */
class OutdoorGuidanceSessionTest {
    private val s = OutdoorGuidanceSession
    private val t0 = 1_000_000L
    private fun fails(block: () -> Unit) = assertTrue(runCatching(block).isFailure)

    private val left = ManeuverInput2027(600.0, ManeuverKind2027.LEFT)
    private val fontaine = ManeuverInput2027(780.0, ManeuverKind2027.WAYPOINT, "Fontaine")
    private val speech = setOf(CueChannel2027.VISUAL, CueChannel2027.SPEECH)
    private val spoken = speech + CueChannel2027.HAPTIC

    private fun cue(kind: CueKind2027, text: String, atM: Double?, maneuver: ManeuverKind2027? = null, haptic: CueHaptic2027? = null) =
        CueInput2027("$kind:$atM", kind, CuePriority2027.NORMAL, text, null, atM, maneuver, if (haptic != null) spoken else speech, haptic)

    private fun fix(
        alongM: Double? = 480.0, state: GuidanceState2027 = GuidanceState2027.ON_ROUTE, atMs: Long = t0, next: ManeuverInput2027? = left,
        following: ManeuverInput2027? = fontaine, eta: EtaInput2027? = EtaInput2027(2_280, EtaSource2027.MEASURED), cue: CueInput2027? = null,
        offsetM: Double? = 4.0, bearing: Double? = null, alerts: List<GuidanceAlert2027> = emptyList(), returnToStart: ReturnToStartInput2027? = null,
    ) = GuidanceInput2027(atMs, 6_400.0, state, alongM, alongM?.let { 6_400.0 - it }, offsetM, next, next?.let { n -> alongM?.let { n.atM - it } },
        following, eta, if (eta == null) "Pas encore assez de mouvement mesuré (500 m et 120 s). L'arrivée reste inconnue." else null, alerts,
        returnToStart, bearing, cue, if (cue == null) "Rien de nouveau à annoncer." else null)

    private fun scene(vararg inputs: GuidanceInput2027, now: Long = inputs.lastOrNull()?.fixTimeMs ?: t0, recording: Boolean = true) =
        inputs.fold(GuidanceSession2027()) { acc, i -> acc.feed(i) }.scene(now, recording)!!

    @Test fun beforeTheFirstFixOnTheRouteItSaysJoinTheRouteAndTheProgressIsEmpty() {
        val empty = GuidanceSession2027().scene(t0, recording = true)!!
        val waiting = scene(fix(alongM = null, state = GuidanceState2027.WAITING_START, next = null, eta = null))
        listOf(empty, waiting).forEach { sc ->
            assertEquals(GuidancePhase2027.WAITING, sc.top.phase)
            assertEquals("Rejoignez le tracé pour lancer le guidage.", sc.top.lineFr)
            assertNull(sc.top.pictogram)
            assertEquals(0.0, sc.bottom!!.progress, 0.0)
            assertNull(sc.bottom!!.remainingFr)
            assertEquals("Arrivée non estimée : position sur le tracé inconnue", sc.bottom!!.arrivalFr)
            assertNull("aucune pause avant le départ", sc.pauseAction)
            assertTrue("les annonces se règlent avant le départ", sc.announcementsAvailable)
        }
    }

    @Test fun onTheRouteTheG53PhraseIsShownAsIsWithTheArrowTheDistanceAndWhatFollows() {
        val c = cue(CueKind2027.APPROACH, "Dans 120 mètres, tournez à gauche.", 600.0, ManeuverKind2027.LEFT, CueHaptic2027.TICK)
        val sc = scene(fix(alongM = 480.0, cue = c))
        assertEquals(GuidancePhase2027.MANEUVER, sc.top.phase)
        assertEquals("Dans 120 mètres, tournez à gauche.", sc.top.lineFr)
        assertEquals(ManeuverPictogram2027.LEFT, sc.top.pictogram)
        assertEquals("120 m", sc.top.distanceFr)
        assertEquals("Ensuite : étape Fontaine", sc.top.secondFr)
        assertEquals(480 / 6400.0, sc.bottom!!.progress, 1e-9)
        assertEquals("Reste 5,9 km", sc.bottom!!.remainingFr)
        assertEquals("≈ 38 min d'après votre allure", sc.bottom!!.arrivalFr)
        assertTrue(sc.bottom!!.arrivalEstimated)
        // Le fix suivant ne dit rien : la phrase reste, la distance sous la flèche suit la position.
        val later = scene(fix(alongM = 480.0, cue = c), fix(alongM = 540.0, atMs = t0 + 30_000))
        assertEquals("Dans 120 mètres, tournez à gauche.", later.top.lineFr)
        assertEquals("60 m", later.top.distanceFr)
        // « Ensuite » seulement à moins de 300 m.
        val far = scene(fix(alongM = 470.0, cue = c))
        assertNull(far.top.secondFr)
    }

    @Test fun withoutAnAnnouncementTheNearManeuverIsShownElseFollowTheRoute() {
        val near = scene(fix(alongM = 480.0))
        assertEquals("À gauche dans 120 m", near.top.lineFr)
        assertEquals(ManeuverPictogram2027.LEFT, near.top.pictogram)
        val straight = scene(fix(alongM = 100.0))
        assertEquals(GuidancePhase2027.STRAIGHT, straight.top.phase)
        assertEquals("Suivez le tracé.", straight.top.lineFr)
        assertEquals(ManeuverPictogram2027.STRAIGHT, straight.top.pictogram)
        assertNull(straight.top.distanceFr)
        // Un virage léger ne devient pas une manœuvre affichée tant que le moteur ne l'annonce pas.
        val slight = scene(fix(alongM = 480.0, next = left.copy(kind = ManeuverKind2027.SLIGHT_LEFT)))
        assertEquals("Suivez le tracé.", slight.top.lineFr)
        // Une manœuvre passée n'est plus montrée : l'annonce suit la manœuvre en cours.
        val passed = scene(fix(alongM = 480.0, cue = cue(CueKind2027.NOW, "Tournez à gauche maintenant.", 600.0, ManeuverKind2027.LEFT)),
            fix(alongM = 640.0, next = fontaine, following = null, atMs = t0 + 60_000))
        assertEquals("Étape Fontaine dans 140 m", passed.top.lineFr)
    }

    @Test fun anImprecisePositionShowsNoArrowUntilTheEngineSaysTheManeuverReliably() {
        val unsure = cue(CueKind2027.UNCERTAIN, "Position trop imprécise pour annoncer la manœuvre.", 600.0)
        val sc = scene(fix(alongM = 575.0, cue = unsure))
        assertEquals(GuidancePhase2027.IMPRECISE, sc.top.phase)
        assertEquals("Position imprécise : la manœuvre sera annoncée quand elle sera fiable.", sc.top.lineFr)
        assertNull("pas de flèche", sc.top.pictogram)
        assertNull("pas de distance", sc.top.distanceFr)
        assertNull(sc.top.secondFr)
        assertTrue(fix(cue = unsure).imprecise)
        val quiet = scene(fix(alongM = 575.0, cue = unsure), fix(alongM = 578.0, atMs = t0 + 2_000))
        assertNull("le silence suivant ne rend pas la flèche", quiet.top.pictogram)
        val now = scene(fix(alongM = 575.0, cue = unsure), fix(alongM = 585.0, atMs = t0 + 4_000,
            cue = cue(CueKind2027.NOW, "Tournez à gauche maintenant.", 600.0, ManeuverKind2027.LEFT, CueHaptic2027.CONFIRM)))
        assertEquals("Tournez à gauche maintenant.", now.top.lineFr)
        assertEquals(ManeuverPictogram2027.LEFT, now.top.pictogram)
    }

    @Test fun offRouteIsACautionWithTheOffsetTheDirectionAsTheCrowFliesAndTheReturnToStart() {
        val rts = ReturnToStartInput2027(2_100.0, 4_300.0, 1_700.0, "Revenir par l'itinéraire : 2100 m. La distance à vol d'oiseau n'est pas un chemin.")
        val sc = scene(fix(alongM = 2_100.0, state = GuidanceState2027.OFF_ROUTE, offsetM = 92.0, bearing = 45.0, returnToStart = rts,
            alerts = listOf(GuidanceAlert2027.OFF_ROUTE), cue = cue(CueKind2027.OFF_ROUTE, "Vous vous éloignez du parcours.", 2_100.0, haptic = CueHaptic2027.WARN)))
        assertEquals(GuidancePhase2027.OFF_ROUTE, sc.top.phase)
        assertEquals(GuidanceTone2027.CAUTION, sc.top.tone)
        assertEquals("Vous vous éloignez du parcours · à 90 m du tracé", sc.top.lineFr)
        assertEquals("Tracé : au nord-est, à vol d'oiseau", sc.top.secondFr)
        assertNull("aucune route proposée : pas de flèche", sc.top.pictogram)
        assertEquals("Revenir au départ : 2,1 km par le tracé", sc.bottom!!.returnToStartFr)
        assertNotNull(sc.bottom!!.arrivalFr)
        // Sans direction mesurée, rien n'est deviné ; sur une boucle plus courte devant, le moteur le dit.
        val blind = scene(fix(alongM = 4_000.0, state = GuidanceState2027.OFF_ROUTE, offsetM = 1_240.0,
            returnToStart = ReturnToStartInput2027(4_000.0, 2_400.0, 900.0, "Boucle")))
        assertEquals("Vous vous éloignez du parcours · à 1,2 km du tracé", blind.top.lineFr)
        assertNull(blind.top.secondFr)
        assertEquals("Revenir au départ : 2,4 km par le tracé, en continuant la boucle", blind.bottom!!.returnToStartFr)
        // Sur le tracé, le retour au départ n'est pas montré.
        assertNull(scene(fix(returnToStart = rts)).bottom!!.returnToStartFr)
        // La ligne D3 du même instant reprend les mêmes faits (panneau existant, écran verrouillé).
        val line = sc.line!!.offRoute!!
        assertEquals("à 90 m du tracé", line.offsetFr)
        assertEquals("au nord-est", line.directionFr)
        assertEquals("Revenir au départ : 2,1 km par le tracé", line.returnToStartFr)
    }

    @Test fun backOnTheRouteIsSaidForFourSecondsThenTheManeuver() {
        val back = fix(alongM = 480.0, atMs = t0, alerts = listOf(GuidanceAlert2027.BACK_ON_ROUTE),
            cue = cue(CueKind2027.BACK_ON_ROUTE, "Vous avez retrouvé votre itinéraire.", 480.0, haptic = CueHaptic2027.CONFIRM))
        val session = GuidanceSession2027().feed(fix(state = GuidanceState2027.OFF_ROUTE, atMs = t0 - 5_000)).feed(back)
        val now = session.scene(t0 + 3_900, recording = true)!!
        assertEquals(GuidancePhase2027.BACK_ON_ROUTE, now.top.phase)
        assertEquals("Vous avez retrouvé votre itinéraire.", now.top.lineFr)
        assertEquals(t0 + 4_000, now.nextChangeAtMs)
        val after = session.scene(t0 + 4_000, recording = true)!!
        assertEquals("À gauche dans 120 m", after.top.lineFr)
        assertNull("le hors-tracé est clos", session.offRouteSinceMs)
    }

    @Test fun anUnlinkedLegSaysNoPathIsInvented() {
        val gap = ManeuverInput2027(600.0, ManeuverKind2027.LEG_GAP, "Tronçon non relié")
        listOf(scene(fix(alongM = 480.0, next = gap, following = null)),
            scene(fix(alongM = 470.0, next = gap, following = null,
                cue = cue(CueKind2027.LEG_GAP, "Le tronçon suivant n'est pas relié. Aucun chemin n'est inventé.", 600.0, ManeuverKind2027.LEG_GAP))))
            .forEach { sc ->
                assertEquals(GuidancePhase2027.LEG_GAP, sc.top.phase)
                assertEquals("Le tronçon suivant n'est pas relié. Aucun chemin n'est inventé.", sc.top.lineFr)
            }
    }

    @Test fun pauseFreezesTheBandAndOffersResumeAtOnceWhetherAskedOrDetected() {
        val engine = scene(fix(state = GuidanceState2027.PAUSED, alerts = listOf(GuidanceAlert2027.PAUSED),
            cue = cue(CueKind2027.PAUSED, "Guidage en pause.", 480.0)))
        assertEquals(GuidancePhase2027.PAUSED, engine.top.phase)
        assertEquals("Guidage en pause", engine.top.lineFr)
        assertEquals(GuidancePauseAction2027.RESUME, engine.pauseAction)
        assertTrue(engine.bottom!!.frozen)
        assertTrue("les annonces se règlent en pause", engine.announcementsAvailable)
        // Demandée : l'écran suit tout de suite, avant le fix suivant.
        val asked = GuidanceSession2027().feed(fix()).on(GuidanceIntent2027.Pause, t0 + 1_000)
        assertEquals(GuidancePhase2027.PAUSED, asked.scene(t0 + 1_000, true)!!.top.phase)
        // Le moteur suit (PAUSED) ; reprise demandée : l'écran reprend, le moteur repartira au premier pas.
        val held = asked.feed(fix(state = GuidanceState2027.PAUSED, atMs = t0 + 2_000))
        val resumed = held.on(GuidanceIntent2027.Resume, t0 + 3_000)
        val sc = resumed.scene(t0 + 3_000, true)!!
        assertEquals("À gauche dans 120 m", sc.top.lineFr)
        assertEquals(GuidancePauseAction2027.PAUSE, sc.pauseAction)
        assertFalse(sc.bottom!!.frozen)
        assertFalse(sc.announcementsAvailable)
        val moving = resumed.feed(fix(alongM = 500.0, atMs = t0 + 9_000, alerts = listOf(GuidanceAlert2027.RESUMED),
            cue = cue(CueKind2027.RESUMED, "Guidage repris.", 500.0)))
        assertNull(moving.userPause)
        assertEquals("Guidage repris.", moving.scene(t0 + 9_000, true)!!.top.lineFr)
        // Pause demandée, puis le moteur repart de lui-même : l'écran suit le moteur.
        assertNull(asked.feed(fix(atMs = t0 + 5_000, alerts = listOf(GuidanceAlert2027.RESUMED))).userPause)
    }

    @Test fun theSignalIsLostAfterSixtySecondsAndSaysSinceWhenAndTheBandFreezes() {
        val session = GuidanceSession2027().feed(fix(atMs = t0))
        assertNotEquals(GuidancePhase2027.SIGNAL_LOST, session.scene(t0 + 60_000, true)!!.top.phase)
        assertEquals(t0 + 60_001, session.scene(t0 + 30_000, true)!!.nextChangeAtMs)
        val lost = session.scene(t0 + 75_000, true)!!
        assertEquals(GuidancePhase2027.SIGNAL_LOST, lost.top.phase)
        assertEquals("Signal GPS perdu · dernière position il y a 1 min", lost.top.lineFr)
        assertTrue(lost.bottom!!.frozen)
        assertEquals("Reste 5,9 km", lost.bottom!!.remainingFr)
        assertEquals(t0 + 120_000, lost.nextChangeAtMs)
        assertEquals("Signal GPS perdu · dernière position il y a 2 min", session.scene(t0 + 130_000, true)!!.top.lineFr)
        assertEquals(GuidancePauseAction2027.PAUSE, lost.pauseAction)
    }

    private fun assertNotEquals(a: Any, b: Any) = assertFalse("$a == $b", a == b)

    @Test fun arrivalSaysYouHaveArrivedWithACompleteProgress() {
        val sc = scene(fix(alongM = 6_400.0, state = GuidanceState2027.FINISHED, next = null, following = null, eta = EtaInput2027(0, EtaSource2027.MEASURED),
            alerts = listOf(GuidanceAlert2027.FINISHED), cue = cue(CueKind2027.FINISHED, "Vous êtes arrivé.", 6_400.0, ManeuverKind2027.FINISH, CueHaptic2027.ARRIVE)))
        assertEquals(GuidancePhase2027.ARRIVED, sc.top.phase)
        assertEquals("Vous êtes arrivé.", sc.top.lineFr)
        assertEquals(ManeuverPictogram2027.FINISH, sc.top.pictogram)
        assertEquals(1.0, sc.bottom!!.progress, 0.0)
        assertEquals("Parcours terminé", sc.bottom!!.remainingFr)
        assertNull("rien à estimer une fois arrivé", sc.bottom!!.arrivalFr)
        assertNull(sc.pauseAction)
        assertFalse(sc.canStop)
        assertEquals("Vous êtes arrivé.", sc.line!!.etaFr)
    }

    @Test fun theArrivalIsAlwaysSourcedOrExplained() {
        assertEquals("≈ 38 min d'après votre allure", s.arrivalFr(EtaInput2027(2_280, EtaSource2027.MEASURED), 4_300.0))
        assertEquals("≈ 1 h 5 min d'après l'allure prévue", s.arrivalFr(EtaInput2027(3_900, EtaSource2027.PLANNED_SPEED), 9_000.0))
        assertEquals("Arrivée non estimée : aucune allure mesurée encore", s.arrivalFr(null, 4_300.0))
        assertEquals("Arrivée non estimée : position sur le tracé inconnue", s.arrivalFr(null, null))
        fails { fix().copy(eta = null, etaWhyNotFr = null) }
        fails { fix().copy(etaWhyNotFr = "inconnue") }
        // Sur toute la sortie de démonstration, à chaque pas.
        OutdoorGuidanceDemo2027.steps.indices.forEach { k ->
            val step = OutdoorGuidanceDemo2027.steps[k]
            val sc = OutdoorGuidanceDemo2027.replay(k + 1).scene(step.nowMs, recording = true)!!
            val b = sc.bottom!!
            if (sc.top.phase == GuidancePhase2027.ARRIVED) assertNull(b.arrivalFr)
            else assertTrue("${step.titleFr} : ${b.arrivalFr}", b.arrivalFr!!.let {
                (b.arrivalEstimated && it.startsWith("≈ ") && " d'après " in it) || (!b.arrivalEstimated && it.startsWith("Arrivée non estimée : ")) })
            sc.line?.let { l -> assertTrue((l.etaFr == null) != (l.etaWhyNotFr == null)) }
        }
    }

    @Test fun theDemoOutingWalksEveryStateOfTheTableWithTheG53PhrasesAsIs() {
        val seen = OutdoorGuidanceDemo2027.steps.mapIndexed { k, step ->
            val sc = OutdoorGuidanceDemo2027.replay(k + 1).scene(step.nowMs, recording = true)!!
            val c = step.input?.cue
            if (c != null && sc.top.phase == GuidancePhase2027.MANEUVER) assertEquals(step.titleFr, c.textFr, sc.top.lineFr)
            if (sc.top.phase == GuidancePhase2027.IMPRECISE) assertNull(sc.top.pictogram)
            // Jamais un identifiant, un nom d'énumération ou un instant technique à l'écran.
            listOfNotNull(sc.top.lineFr, sc.top.secondFr, sc.top.distanceFr, sc.bottom?.remainingFr, sc.bottom?.arrivalFr, sc.bottom?.returnToStartFr)
                .forEach { assertFalse(it, Regex("[A-Z]{2,}_|_[A-Z]|\\d{4}-\\d\\d-\\d\\dT").containsMatchIn(it)) }
            step.titleFr to sc.top.phase
        }.toMap()
        assertEquals(GuidancePhase2027.WAITING, seen["Avant le tracé"])
        assertEquals(GuidancePhase2027.NOTICE, seen["Départ"])
        assertEquals(GuidancePhase2027.STRAIGHT, seen["Ligne droite"])
        assertEquals(GuidancePhase2027.MANEUVER, seen["Virage annoncé"])
        assertEquals(GuidancePhase2027.IMPRECISE, seen["Position imprécise"])
        assertEquals(GuidancePhase2027.MANEUVER, seen["Virage maintenant"])
        assertEquals(GuidancePhase2027.MANEUVER, seen["Étape annoncée"])
        assertEquals(GuidancePhase2027.NOTICE, seen["Étape atteinte"])
        assertEquals(GuidancePhase2027.OFF_ROUTE, seen["Hors tracé"])
        assertEquals(GuidancePhase2027.BACK_ON_ROUTE, seen["Retour sur le tracé"])
        assertEquals(GuidancePhase2027.STRAIGHT, seen["4 s plus tard"])
        assertEquals(GuidancePhase2027.SIGNAL_LOST, seen["Signal perdu"])
        assertEquals(GuidancePhase2027.PAUSED, seen["Pause"])
        assertEquals(GuidancePhase2027.NOTICE, seen["Reprise"])
        assertEquals(GuidancePhase2027.MANEUVER, seen["Virage à droite"])
        assertEquals(GuidancePhase2027.MANEUVER, seen["Arrivée en vue"])
        assertEquals(GuidancePhase2027.ARRIVED, seen["Arrivée"])
    }

    @Test fun stoppingAsksOnlyWhileRecordingThenSaysItAndTheBandsLeave() {
        val session = GuidanceSession2027().feed(fix())
        assertEquals("Le guidage s'arrête, l'enregistrement continue.", session.scene(t0, recording = true)!!.stopConfirmFr)
        assertNull("sans enregistrement, l'arrêt est immédiat", session.scene(t0, recording = false)!!.stopConfirmFr)
        assertTrue(session.scene(t0, recording = false)!!.canStop)
        val stopped = session.on(GuidanceIntent2027.StopGuidance, t0 + 1_000)
        val sc = stopped.scene(t0 + 1_000, recording = true)!!
        assertEquals(GuidancePhase2027.STOPPED, sc.top.phase)
        assertEquals("Guidage arrêté.", sc.top.lineFr)
        assertNull(sc.bottom)
        assertFalse(sc.canStop)
        assertNull("puis les bandes s'effacent", stopped.scene(t0 + 5_000, recording = true))
        assertEquals("un fix après l'arrêt ne relance rien", stopped, stopped.feed(fix(atMs = t0 + 2_000)))
    }

    @Test fun preferencesHaveTheDecidedDefaultsAndTheVoiceTogglesInOneIntent() {
        val p = AnnouncementPrefs2027()
        assertTrue(p.voice); assertTrue(p.vibration); assertFalse(p.offRouteSound); assertTrue(p.turns); assertTrue(p.waypoints)
        val rows = s.rows(p)
        assertEquals(listOf("Voix", "Vibrations", "Son de l'alerte hors tracé", "Annoncer les virages", "Annoncer les étapes"), rows.map { it.labelFr })
        assertEquals(listOf(true, true, false, true, true), rows.map { it.on })
        AnnouncementOption2027.entries.forEach { o -> assertEquals(p, s.toggle(s.toggle(p, o), o)) }
        val muted = GuidanceSession2027().on(GuidanceIntent2027.ToggleVoice, t0)
        assertFalse(muted.prefs.voice)
        assertFalse(muted.scene(t0, true)!!.voiceOn)
        assertTrue(muted.on(GuidanceIntent2027.ToggleVoice, t0).prefs.voice)
        val custom = p.copy(waypoints = false)
        assertEquals(custom, GuidanceSession2027().on(GuidanceIntent2027.SetPreferences(custom), t0).prefs)
    }

    @Test fun g53ChannelsPlayAccordingToThePreferencesAndTheD3Policy() {
        val p = AnnouncementPrefs2027()
        val approach = cue(CueKind2027.APPROACH, "Dans 120 mètres, tournez à gauche.", 600.0, ManeuverKind2027.LEFT, CueHaptic2027.TICK)
        val played = s.playback(approach, p)
        assertEquals("Dans 120 mètres, tournez à gauche.", played.speakFr)
        assertEquals(GuidanceVibration.SHORT, played.vibration)
        assertEquals(CueHaptic2027.TICK, played.motif)
        assertFalse(played.sound)
        // Voix coupée : la vibration reste ; vibrations coupées : la voix reste.
        assertNull(s.playback(approach, p.copy(voice = false)).speakFr)
        assertEquals(GuidanceVibration.SHORT, s.playback(approach, p.copy(voice = false)).vibration)
        assertEquals(GuidanceVibration.NONE, s.playback(approach, p.copy(vibration = false)).vibration)
        assertNull(s.playback(approach, p.copy(vibration = false)).motif)
        // Virages non annoncés : rien ne se joue pour un virage ; une étape, si.
        assertTrue(s.playback(approach, p.copy(turns = false)).silent)
        val ahead = cue(CueKind2027.WAYPOINT_AHEAD, "Prochaine étape, Fontaine, à 140 mètres.", 780.0, ManeuverKind2027.WAYPOINT, CueHaptic2027.TICK)
        assertFalse(s.playback(ahead, p.copy(turns = false)).silent)
        assertTrue(s.playback(ahead, p.copy(waypoints = false)).silent)
        assertTrue(s.playback(cue(CueKind2027.WAYPOINT_REACHED, "Étape Fontaine.", 780.0, ManeuverKind2027.WAYPOINT, CueHaptic2027.CONFIRM),
            p.copy(waypoints = false)).silent)
        // L'incertitude suit le sujet de la manœuvre en cours ; elle ne vibre jamais (G53 ne demande pas HAPTIC).
        val unsure = cue(CueKind2027.UNCERTAIN, "Position trop imprécise pour annoncer la manœuvre.", 600.0)
        assertEquals(GuidanceVibration.NONE, s.playback(unsure, p, ManeuverKind2027.LEFT).vibration)
        assertTrue(s.playback(unsure, p.copy(turns = false), ManeuverKind2027.LEFT).silent)
        assertFalse(s.playback(unsure, p.copy(turns = false), ManeuverKind2027.WAYPOINT).silent)
        // Hors tracé : vibration D3 (double longue), son seulement s'il est choisi ; arrivée : longue.
        val off = cue(CueKind2027.OFF_ROUTE, "Vous vous éloignez du parcours.", 2_100.0, haptic = CueHaptic2027.WARN)
        assertEquals(GuidanceVibration.DOUBLE_LONG, s.playback(off, p).vibration)
        assertFalse("son désactivé par défaut", s.playback(off, p).sound)
        assertTrue(s.playback(off, p.copy(offRouteSound = true)).sound)
        assertFalse("le son n'est que pour le hors-tracé", s.playback(approach, p.copy(offRouteSound = true)).sound)
        assertEquals(GuidanceVibration.LONG, s.playback(cue(CueKind2027.FINISHED, "Vous êtes arrivé.", 6_400.0, ManeuverKind2027.FINISH, CueHaptic2027.ARRIVE), p).vibration)
        assertEquals(GuidanceVibration.SHORT, s.playback(cue(CueKind2027.BACK_ON_ROUTE, "Vous avez retrouvé votre itinéraire.", 600.0, haptic = CueHaptic2027.CONFIRM), p).vibration)
        // L'arrêt se dit, même virages et étapes coupés ; sans voix, il ne vibre pas.
        val stop = cue(CueKind2027.STOPPED, "Guidage arrêté.", null)
        assertEquals("Guidage arrêté.", s.playback(stop, p.copy(turns = false, waypoints = false)).speakFr)
        assertTrue(s.playback(stop, p.copy(voice = false)).silent)
        // La session joue l'annonce du fix avec ses préférences.
        assertEquals("Dans 120 mètres, tournez à gauche.", GuidanceSession2027().playback(fix(cue = approach))!!.speakFr)
        assertNull(GuidanceSession2027().playback(fix()))
    }

    @Test fun offRouteRemindsAtTwoThenFiveMinutesWithTheSamePhrase() {
        val session = GuidanceSession2027().feed(fix(state = GuidanceState2027.OFF_ROUTE, atMs = t0))
        assertEquals(1, session.offRouteAlertsDue(t0))
        assertEquals(2, session.offRouteAlertsDue(t0 + 120_000))
        assertEquals(3, session.offRouteAlertsDue(t0 + 3_600_000))
        assertEquals("le début du hors-tracé reste celui du premier fix", t0, session.feed(fix(state = GuidanceState2027.OFF_ROUTE, atMs = t0 + 9_000)).offRouteSinceMs)
        assertEquals(0, GuidanceSession2027().feed(fix()).offRouteAlertsDue(t0 + 600_000))
        val r = s.offRouteReminder(AnnouncementPrefs2027())
        assertEquals("Vous vous éloignez du parcours.", r.speakFr)
        assertEquals(GuidanceVibration.DOUBLE_LONG, r.vibration)
        assertFalse(r.sound)
        assertTrue(s.offRouteReminder(AnnouncementPrefs2027(voice = false, vibration = false)).silent)
    }

    @Test fun wordsAndInputContracts() {
        assertEquals("au nord", s.compassFr(0.0)); assertEquals("au nord", s.compassFr(359.0)); assertEquals("au nord-est", s.compassFr(45.0))
        assertEquals("à l'est", s.compassFr(90.0)); assertEquals("à l'ouest", s.compassFr(-90.0)); assertEquals("au sud-ouest", s.compassFr(225.0))
        assertEquals("120 m", s.distanceFr(118.0)); assertEquals("10 m", s.distanceFr(2.0)); assertEquals("1 km", s.distanceFr(998.0)); assertEquals("2,1 km", s.distanceFr(2_100.0))
        assertEquals("À gauche", s.maneuverFr(left)); assertEquals("Étape Fontaine", s.maneuverFr(fontaine))
        assertEquals("Étape", s.maneuverFr(fontaine.copy(label = "  "))); assertEquals("Demi-tour", s.maneuverFr(left.copy(kind = ManeuverKind2027.U_TURN)))
        ManeuverPictogram2027.entries.forEach { assertTrue(s.pictogramFr(it).isNotBlank()) }
        ManeuverKind2027.entries.forEach { s.pictogram(it) }
        fails { fix().copy(cue = cue(CueKind2027.NOW, "Tournez à gauche maintenant.", 600.0), quietFr = "Rien de nouveau à annoncer.") }
        fails { fix(next = null).copy(toNextM = 10.0) }
        fails { cue(CueKind2027.NOW, " ", 600.0) }
        // La ligne D3 : manœuvre franche et distance ; un virage léger ne s'y annonce pas.
        val line = s.line(fix(alongM = 480.0))
        assertEquals("À gauche", line.nextFr); assertEquals("120 m", line.toNextFr); assertEquals("5,9 km", line.remainingFr)
        assertEquals("≈ 38 min d'après votre allure", line.etaFr)
        assertNull(s.line(fix(alongM = 480.0, next = left.copy(kind = ManeuverKind2027.SLIGHT_RIGHT))).nextFr)
        assertEquals("Arrivée non estimée : aucune allure mesurée encore", s.line(fix(eta = null)).etaWhyNotFr)
    }

    @Test fun withoutAVoiceOnThePhoneTheBandSaysSoAndNothingIsSpoken() {
        val c = cue(CueKind2027.APPROACH, "Dans 120 mètres, tournez à gauche.", 600.0, ManeuverKind2027.LEFT, CueHaptic2027.TICK)
        val i = fix(cue = c)
        val session = GuidanceSession2027().withVoice(VoiceAvailability2027.UNAVAILABLE).feed(i)
        val sc = session.scene(t0, recording = true)!!
        assertFalse(sc.voiceAvailable)
        assertFalse("la voix ne se dit pas active", sc.voiceOn)
        assertEquals("Voix indisponible sur ce téléphone : les annonces s'affichent seulement.", sc.voiceNoteFr)
        assertEquals("la phrase reste à l'écran", "Dans 120 mètres, tournez à gauche.", sc.top.lineFr)
        val play = session.playback(i)!!
        assertNull(play.speakFr)
        assertEquals("la vibration reste", CueHaptic2027.TICK, play.motif)
        assertNull(GuidanceSession2027().feed(i).scene(t0, true)!!.voiceNoteFr)
        assertEquals(OutdoorGuidanceSession.VOICE_PREPARING_FR, GuidanceSession2027().withVoice(VoiceAvailability2027.PREPARING).scene(t0, true)!!.voiceNoteFr)
    }

    @Test fun reopenedAfterAnInterruptionItSaysItResumedOnceThenGuides() {
        val session = GuidanceSession2027().resumedAfterInterruption(t0)
        val first = session.scene(t0 + 500, recording = true)!!
        assertEquals(GuidancePhase2027.NOTICE, first.top.phase)
        assertEquals("Guidage repris là où vous en étiez.", first.top.lineFr)
        assertEquals("Les annonces déjà faites ne sont pas répétées.", first.top.secondFr)
        assertEquals(t0 + OutdoorGuidanceSession.NOTICE_MS, first.nextChangeAtMs)
        val later = session.feed(fix(atMs = t0 + 5_000)).scene(t0 + 5_000, recording = true)!!
        assertTrue(later.top.phase != GuidancePhase2027.NOTICE)
        val off = session.feed(fix(atMs = t0 + 1_000, state = GuidanceState2027.OFF_ROUTE, offsetM = 90.0)).scene(t0 + 1_000, true)!!
        assertEquals("un hors-tracé passe avant la reprise", GuidancePhase2027.OFF_ROUTE, off.top.phase)
    }
}
