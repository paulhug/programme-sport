package com.programmesport.experience.outdoor

import com.programmesport.GeoPoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Les valeurs d'un parcours dites selon leur nature (CV-OUTDOOR-5 et 6) : DÉMONSTRATION sur un parcours synthétique. Les
 * phrases du moteur sont recopiées de `RouteDuration` et `OutingFigures` (G49, branche Work `f7602b1a`) : la cause n'est
 * pas encore typée (CV-MOTEURS-1), chaque phrase reconnue a donc son cas ici (convergence §6).
 */
class RouteFiguresTest {
    private val start = GeoPoint(45.0, 6.0)
    private fun route(travel: TravelMode, seconds: Int? = 11_340, notes: List<String> = emptyList()) =
        RunningRoute("r", "Boucle", start, listOf(start, GeoPoint(45.1, 6.0)), 11_200.0, null, seconds, ascentM = 210.0,
            mode = RunMode.TRAIL, computedAt = 0, travel = travel, notes = notes)
    private fun reading(duration: Figure2027, distance: FigureKind2027 = FigureKind2027.MEASURED) = PlanReading2027(
        Figure2027(distance, 11_200.0, "Somme des segments reçus."),
        Figure2027(FigureKind2027.JUSTIFIED_ESTIMATE, 210.0, "Hystérésis de 3 m sur les altitudes reçues. Ce n'est pas un levé du sentier."),
        duration)

    @Test fun everyKnownEnginePhraseGivesItsCauseAndAnUnknownOneGuessesNothing() {
        mapOf(
            "Durée indicative non calculée : la géométrie ou le relief est trop discontinu." to FigureCause2027.DISCONTINUOUS,
            "Durée indicative non calculée : le dénivelé reste inconnu." to FigureCause2027.RELIEF_UNKNOWN,
            "Durée indicative de course non calculée : le dénivelé reste inconnu et l’allure sur le plat ne suffit pas en trail." to FigureCause2027.RELIEF_UNKNOWN,
            "Durée indicative de course non calculée : la géométrie ou le relief est trop discontinu." to FigureCause2027.DISCONTINUOUS,
            "Durée indicative de course non calculée : l’allure sur le plat ne suffit pas pour ce relief. Pour un trek, choisissez Marche." to FigureCause2027.CLIMB_TOO_STEEP,
            "Durée indicative de course non calculée : l’allure sur le plat ne suffit pas pour cette montée. Aucune allure de montagne n’est inventée." to FigureCause2027.CLIMB_TOO_STEEP,
            "Repère d’allure de course : distance × allure saisie, hors relief, difficulté et pauses ; ce n’est pas une durée de trek." to FigureCause2027.PACE_MISSING,
            "Repère de vitesse à vélo : hors relief, difficulté, circulation et pauses." to FigureCause2027.PACE_MISSING,
            "Durée non calculée." to FigureCause2027.UNKNOWN,
        ).forEach { (text, cause) ->
            assertEquals(text, cause, RouteFigures.missingCause(text))
            val d = RouteFigures.planDuration(route(TravelMode.RUN, null), reading(Figure2027(FigureKind2027.NOT_CALCULABLE, null, text)))
            assertEquals(text, cause, d.cause); assertNull("une phrase reconnue n'est pas citée", d.engineFr)
        }
        assertEquals("apostrophe droite", FigureCause2027.CLIMB_TOO_STEEP, RouteFigures.missingCause("L'allure sur le plat ne suffit pas pour ce relief."))
        val unknown = "Durée indicative en attente du relais."
        assertNull(RouteFigures.missingCause(unknown))
        val d = RouteFigures.planDuration(route(TravelMode.WALK, null), reading(Figure2027(FigureKind2027.NOT_CALCULABLE, null, unknown)))
        assertEquals(FigureCause2027.UNKNOWN, d.cause); assertEquals(unknown, d.engineFr)
        assertEquals("Le moteur indique : « $unknown »", RouteFigures.engineSaysFr(unknown))
        assertNull("un mot de laboratoire reste au diagnostic", RouteFigures.engineSaysFr("Somme des cordes reçues, dont une de 2400 m."))
        assertNull(RouteFigures.engineSaysFr("Hystérésis de 3 m sur les altitudes reçues."))
    }

    @Test fun theG49ReadingGivesEachDurationItsNatureAndCause() {
        // Marche justifiée : 11,2 km à 4 km/h et 210 m de montée (1 min par 10 m) = 3 h 09 → « ≈ 3 h 10 ».
        val walk = RouteFigures.planDuration(route(TravelMode.WALK), reading(Figure2027(FigureKind2027.JUSTIFIED_ESTIMATE, 11_340.0, "Règle de marche…")))
        assertEquals(FigureKind2027.JUSTIFIED_ESTIMATE, walk.kind)
        val fr = RouteFigures.durationFr(walk.kind, walk.seconds, walk.cause, walk.basisFr)
        assertEquals("≈ 3 h 10", fr.valueFr)
        assertEquals("marche : 4 km/h et 1 min par 10 m de montée, pauses non comprises", fr.noteFr)
        // L'allure saisie (12 min/km) remplace les 4 km/h : la base le dit, d'après les nombres du moteur.
        val paced = RouteFigures.planDuration(route(TravelMode.WALK, 9_324), reading(Figure2027(FigureKind2027.JUSTIFIED_ESTIMATE, 9_324.0, "Règle de marche…")))
        assertEquals("marche : 5 km/h et 1 min par 10 m de montée, pauses non comprises", paced.basisFr)
        // Course ou vélo : l'allure de plat ne compte pas la montée.
        listOf(TravelMode.RUN, TravelMode.BIKE).forEach { t ->
            val d = RouteFigures.planDuration(route(t, 3_900), reading(Figure2027(FigureKind2027.UNCERTAIN, 3_900.0, "Repère d'allure sur le plat.")))
            assertEquals(FigureCause2027.CLIMB_NOT_COUNTED, d.cause)
            val f = RouteFigures.durationFr(d.kind, d.seconds, d.cause)
            assertEquals("≈ 1 h 05", f.valueFr); assertEquals("d'après votre allure, sans la montée", f.noteFr)
        }
        // Marche incertaine : une portion en ligne droite, sinon un relief trop peu connu.
        val uncertainWalk = Figure2027(FigureKind2027.UNCERTAIN, 11_340.0, "Règle de marche appliquée à un relief ou une distance qui n'est pas serré.")
        assertEquals(FigureCause2027.STRAIGHT_SEGMENT, RouteFigures.planDuration(route(TravelMode.WALK), reading(uncertainWalk, FigureKind2027.UNCERTAIN)).cause)
        assertEquals(FigureCause2027.RELIEF_UNKNOWN, RouteFigures.planDuration(route(TravelMode.WALK), reading(uncertainWalk)).cause)
    }

    @Test fun withoutAReadingNoDurationIsJustified() {
        val d = RouteFigures.planDuration(route(TravelMode.WALK), null)
        assertEquals(FigureKind2027.UNCERTAIN, d.kind); assertEquals(FigureCause2027.UNKNOWN, d.cause)
        assertEquals(FigureFr("≈ 3 h 10", "durée approximative", FigureKind2027.UNCERTAIN), RouteFigures.durationFr(d.kind, d.seconds, d.cause))
        assertEquals("calcul distance × allure sans allure", FigureCause2027.PACE_MISSING, RouteFigures.planDuration(route(TravelMode.RUN, null), null).cause)
        val noted = route(TravelMode.WALK, null, listOf("Départ recalé de 12 m sur le réseau piéton.", "Durée indicative non calculée : le dénivelé reste inconnu."))
        assertEquals("une note de durée reconnue donne sa cause", FigureCause2027.RELIEF_UNKNOWN, RouteFigures.planDuration(noted, null).cause)
    }

    @Test fun aDistanceTracedInAStraightLineIsNeverShownAsMeasured() {
        val r = route(TravelMode.WALK)
        assertEquals(FigureFr("11,2 km", null, FigureKind2027.MEASURED), RouteFigures.planDistanceFr(r, reading(Figure2027(FigureKind2027.NOT_CALCULABLE, null, ""))))
        val straight = RouteFigures.planDistanceFr(r, reading(Figure2027(FigureKind2027.NOT_CALCULABLE, null, ""), FigureKind2027.UNCERTAIN))
        assertEquals("≈ 11,2 km", straight.valueFr)
        assertEquals("une portion est tracée en ligne droite : la distance réelle peut être plus longue", straight.noteFr)
        assertEquals("sans lecture : la géométrie source", "11,2 km", RouteFigures.planDistanceFr(r, null).valueFr)
    }

    @Test fun durationNotesAreRecognisedForTheDiagnostic() {
        assertTrue(RouteFigures.isDurationNote("Durée indicative de marche : base indicative de 4 km/h, plus 1 min par 10 m de montée."))
        assertTrue(RouteFigures.isDurationNote("Repère d'allure de course : distance × allure saisie, hors relief."))
        assertTrue(RouteFigures.isDurationNote("Repère de vitesse à vélo : hors relief, difficulté, circulation et pauses."))
        assertFalse(RouteFigures.isDurationNote("Départ recalé de 12 m sur le réseau piéton."))
    }
}
