package com.programmesport.experience.training

import com.programmesport.ActionKind
import com.programmesport.Stage
import com.programmesport.experience.training.TrainingDemo.Driver
import com.programmesport.experience.training.TrainingDemo.START
import com.programmesport.experience.training.TrainingDemo.exercises
import com.programmesport.experience.training.TrainingDemo.upper
import com.programmesport.experience.training.TrainingDemo.zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LivePresenceTest {
    private val minute = 60_000L

    @Test fun theBadgeSaysWhatIsHappeningNowWithHumanNamesAndOnlyProvenProgress() {
        val d = Driver(upper)
        val first = LivePresence.badge(d.session, exercises, START + 2 * minute, zone)
        assertEquals("Haut du corps (démonstration)", first.titleFr)
        assertEquals("${exercises.getValue("arm_circle").fr} · série 1 sur 1", first.nowFr)
        assertEquals("0 série sur 14", first.progressFr)
        assertEquals("commencée à 12:00", first.startedFr)
        assertEquals(LiveIdle.ACTIVE, first.idle)
        d.validate()
        while (d.session.stage != Stage.REST) { d.act(ActionKind.READY); d.validate() }
        val rest = LivePresence.badge(d.session, exercises, d.wall + minute, zone)
        assertEquals(Stage.REST, d.session.stage)
        assertTrue(rest.nowFr, rest.nowFr.startsWith("Repos après "))
        assertEquals("${d.session.actual.size} séries sur 14", rest.progressFr)
        assertEquals(d.session.timer, rest.restTimer)
        d.act(ActionKind.PAUSE)
        assertEquals("En pause", LivePresence.badge(d.session, exercises, d.wall, zone).nowFr)
        assertNull(LivePresence.badge(d.session, exercises, d.wall, zone).restTimer)
    }

    @Test fun aSessionLeftOpenStaysInTheBarAndDoesNotTakeOverTheAppAtLaunch() {
        val d = Driver(upper)
        d.validate()
        val last = LivePresence.lastActivity(d.session)
        assertTrue(LivePresence.openOnLaunch(d.session, last + 10 * minute))
        assertTrue(LivePresence.openOnLaunch(d.session, last + LivePresence.REOPEN_WITHIN_MS - 1))
        assertFalse(LivePresence.openOnLaunch(d.session, last + LivePresence.REOPEN_WITHIN_MS))
        assertEquals(LiveIdle.QUIET, LivePresence.idle(d.session, last + 25 * minute, zone))
        assertFalse("1 h 30 sans geste : la séance attend dans la barre", LivePresence.openOnLaunch(d.session, last + 91 * minute))
        assertEquals(LiveIdle.LEFT_OPEN, LivePresence.idle(d.session, last + 4 * 60 * minute, zone))
        // Le lendemain : restée ouverte, même sans 3 h d'écart civil réel entre 23:59 et 00:01.
        val nextDay = LivePresence.badge(d.session, exercises, START + 24 * 60 * minute, zone)
        assertEquals(LiveIdle.LEFT_OPEN, nextDay.idle)
        assertEquals("commencée hier à 12:00", nextDay.startedFr)
        assertTrue(nextDay.accessibilityFr.startsWith("Séance restée ouverte"))
        // Horloge civile revenue en arrière : rien ne se rouvre sur une date future.
        assertFalse(LivePresence.openOnLaunch(d.session, last - minute))
        // Une séance terminée n'est jamais une séance ouverte.
        d.act(ActionKind.ABORT)
        assertFalse(LivePresence.openOnLaunch(d.session, LivePresence.lastActivity(d.session) + minute))
    }

    @Test fun startDatesAreCivilFacts() {
        val d = Driver(upper)
        assertEquals("commencée le 9 octobre", LivePresence.startedFr(d.session, START + 3 * 24 * 60 * minute, zone))
    }

    @Test fun aSessionWaitingForADeferredStepIsNotBetweenTwoSteps() {
        val d = Driver(upper)
        // Toutes les étapes sont faites, sauf la dernière : elle est remise à plus tard.
        while (true) {
            when (val focus = d.scene().focus) {
                is Focus.Work -> if (focus.step.id == "cd") {
                    d.act(ActionKind.OCCUPIED)
                    break
                } else {
                    d.validate()
                    if (d.scene().focus is Focus.Rest) d.act(ActionKind.READY)
                }
                is Focus.Rest, is Focus.Transition -> d.act(ActionKind.READY)
                else -> break
            }
        }
        // La séance attend une étape reportée : elle ne se dit pas « entre deux étapes ».
        assertEquals("Étapes remises à plus tard", LivePresence.badge(d.session, exercises, d.wall, zone).nowFr)
    }

    @Test fun noTechnicalIdentifierReachesTheScreen() {
        assertEquals("Full body a", Readable.planFr("full_body_a"))
        assertEquals("Full Body · premiers repères", Readable.planFr("Full Body à la demande · prise de repères"))
        assertEquals("Haut du corps (démonstration)", Readable.planFr("Haut du corps (démonstration)"))
        assertEquals("Bench press", Readable.exerciseFr("bench-press"))
        assertEquals("Développé couché", Readable.exerciseFr("Développé couché"))
        // Les codes d'anomalie d'horloge du runtime deviennent une phrase ; jamais une durée inventée.
        assertEquals("Durée inconnue · séance commencée avant que l'application mesure le temps",
            SessionClockWording.humanize("Durée inconnue · LEGACY_NO_ORIGIN"))
        assertEquals("le téléphone a redémarré pendant la séance", SessionClockWording.reasonFr("ORIGIN_CHANGED"))
        assertEquals("le temps n'a pas pu être mesuré", SessionClockWording.reasonFr(null))
        assertEquals("Durée non mesurée · commencée à 18:00", SessionClockWording.liveFr("commencée à 18:00"))
        assertEquals("Durée inconnue : l'horloge du téléphone est revenue en arrière",
            DurationView.Unknown("MONOTONIC_REGRESSION").textFr())
        assertEquals("Durée inconnue : séance en cours", DurationView.Unknown("séance en cours").textFr())
    }
}
