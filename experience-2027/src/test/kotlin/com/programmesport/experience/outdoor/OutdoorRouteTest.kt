package com.programmesport.experience.outdoor

import com.programmesport.GeoPoint
import com.programmesport.OutdoorLocationFix
import com.programmesport.OutdoorLocationPermission
import com.programmesport.OutdoorLocationState
import com.programmesport.OutdoorLocationStatus
import com.programmesport.OutdoorProgressReason
import com.programmesport.OutdoorRouteProgress
import com.programmesport.RouteSegmentResult
import com.programmesport.RouteSegmentStatus
import com.programmesport.RouteShape
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OutdoorRouteTest {
    private val zone = ZoneId.of("Europe/Paris")
    /** DÉMONSTRATION : une ligne nord-sud, 0,001° ≈ 111 m. */
    private fun line(from: Double, n: Int, z0: Double?, dz: Double) = (0 until n).map { k -> GeoPoint(45.0 + (from + k) * 0.001, 6.0, z0?.let { it + k * dz }) }
    private fun route(legs: List<List<GeoPoint>>, relief: List<List<GeoPoint>>, ascent: Double? = null) = RunningRoute(
        "r", "Boucle du lac", legs.first().first(), legs.flatten(), legs.sumOf { l -> l.zipWithNext { a, b -> com.programmesport.RouteMath.distance(a, b) }.sum() },
        null, 3600, ascentM = ascent, mode = RunMode.TRAIL, computedAt = 1_790_000_000_000, segments = legs, elevationSegments = relief,
        travel = TravelMode.WALK, shape = RouteShape.ORDERED, waypoints = listOf(RouteWaypoint("w1", "Refuge", legs[1].first())))

    @Test fun reliefIsNeverJoinedAcrossLegsAndAMissingLegIsAGap() {
        val a = line(0.0, 10, 1000.0, 10.0); val b = line(9.0, 10, null, 0.0); val c = line(18.0, 10, 1200.0, -5.0)
        val r = route(listOf(a, b, c), listOf(a, emptyList(), c))
        val p = OutdoorScenes.profile(r)!!
        assertEquals(2, p.runs.size)
        assertEquals(listOf("Relief indisponible · tronçon 2"), p.gaps.map { it.labelFr })
        assertTrue("la lacune commence où finit le premier tronçon", p.gaps.single().fromM >= p.runs[0].samples.last().distanceM - 1)
        assertTrue("le troisième tronçon commence après la lacune", p.runs[1].samples.first().distanceM >= p.gaps.single().toM - 1)
        val scene = OutdoorScenes.route(OutdoorInputs(r, zone = zone))
        val ascent = scene.facts.first { it.labelFr == "Dénivelé +" }
        assertEquals("au moins 90 m", ascent.valueFr)
        assertTrue(ascent.noteFr!!, ascent.noteFr!!.startsWith("relief connu sur 6"))
        assertTrue(p.descriptionFr.contains("1 tronçon sans relief"))
    }

    @Test fun withoutReliefTheAscentIsSaidUnknownOrSourceEstimated() {
        val a = line(0.0, 5, null, 0.0); val b = line(4.0, 5, null, 0.0)
        assertEquals("inconnu", OutdoorScenes.route(OutdoorInputs(route(listOf(a, b), emptyList()))).facts.first { it.labelFr == "Dénivelé +" }.valueFr)
        val estimated = OutdoorScenes.route(OutdoorInputs(route(listOf(a, b), emptyList(), ascent = 140.0))).facts.first { it.labelFr == "Dénivelé +" }
        assertEquals("140 m", estimated.valueFr); assertEquals("estimé par la source, sans profil détaillé", estimated.noteFr)
    }

    @Test fun statusesSayStalePartialAndOutdatedOffline() {
        val a = line(0.0, 5, 900.0, 1.0); val b = line(4.0, 5, 905.0, 1.0)
        val legs = listOf(RouteSegmentResult(0, "Départ", "Refuge", RouteSegmentStatus.READY), RouteSegmentResult(1, "Refuge", "Col", RouteSegmentStatus.FAILED, error = "Aucun chemin trouvé"))
        val s = OutdoorScenes.route(OutdoorInputs(route(listOf(a, b), listOf(a, b)), legs, stale = true, offline = OfflineCoverage.OUTDATED))
        assertEquals(listOf("stale", "partial", "offline"), s.statuses.map { it.key })
        assertEquals("1/2 tronçons calculés : les manquants restent des trous, jamais des lignes droites.", s.statuses[1].textFr)
        assertEquals("Paquet hors ligne périmé : il couvre l’ancien tracé.", s.statuses[2].textFr)
        assertTrue(s.legs[1].failed && s.legs[1].stateFr.endsWith("aucun raccord inventé"))
        assertEquals("Marche · Par étapes", s.subtitleFr)
    }

    @Test fun progressIsShownOnlyWhenReliableOtherwiseTheReason() {
        val r = route(listOf(line(0.0, 5, null, 0.0), line(4.0, 5, null, 0.0)), emptyList())
        fun live(p: OutdoorRouteProgress?, st: OutdoorLocationState = OutdoorLocationState(OutdoorLocationStatus.ACTIVE, OutdoorLocationPermission.PRECISE)) =
            OutdoorScenes.live(OutdoorInputs(r, tracking = true, progress = p, location = st))!!
        val ok = live(OutdoorRouteProgress(progressM = 3200.0, remainingM = 6800.0, nextWaypoint = RouteWaypoint("w", "Refuge", GeoPoint(45.0, 6.0)),
            distanceToNextWaypointM = 1200.0, reason = OutdoorProgressReason.RELIABLE))
        assertEquals("Au km 3,2 du tracé · reste 6,8 km", ok.textFr)
        assertEquals("pas de décimale nulle", "6 km", OutdoorScenes.km(6000.0)); assertEquals("Prochaine étape : Refuge à 1,2 km", ok.detailFr); assertTrue(ok.reliable)
        val far = live(OutdoorRouteProgress(distanceToTraceM = 340.0, reason = OutdoorProgressReason.OFF_ROUTE))
        assertEquals("Hors du tracé, à environ 340 m.", far.textFr); assertEquals("Aucun recalcul automatique.", far.detailFr)
        val coarse = live(OutdoorRouteProgress(reason = OutdoorProgressReason.LOW_ACCURACY),
            OutdoorLocationState(OutdoorLocationStatus.ACTIVE, OutdoorLocationPermission.PRECISE, OutdoorLocationFix(GeoPoint(45.0, 6.0), 80.0, 1)))
        assertEquals("Précision actuelle : ±80 m", coarse.detailFr)
        assertEquals("Position refusée : le suivi ne peut pas commencer.", live(null, OutdoorLocationState(OutdoorLocationStatus.DENIED)).textFr)
        assertNull("sans suivi demandé, aucune ligne", OutdoorScenes.live(OutdoorInputs(r)))
    }

    /** CV-OUTDOOR-4 (WC-OUTDOOR-POSITION-001) : une position sur le tracé n'est pas une distance faite ; un reste absent n'est pas zéro. */
    @Test fun aPositionOnTheRouteIsNotADistanceDoneAndAnUnknownRemainderIsNeverZero() {
        val r = route(listOf(line(0.0, 5, null, 0.0), line(4.0, 5, null, 0.0)), emptyList())
        val p = OutdoorRouteProgress(progressM = 2100.0, remainingM = null, reason = OutdoorProgressReason.RELIABLE)
        val live = OutdoorScenes.live(OutdoorInputs(r, tracking = true, progress = p,
            location = OutdoorLocationState(OutdoorLocationStatus.ACTIVE, OutdoorLocationPermission.PRECISE)))!!
        assertEquals("Au km 2,1 du tracé · reste inconnu (tracé interrompu plus loin)", live.textFr)
        assertEquals("Au km 2,1 du tracé · reste 4,3 km", OutdoorScenes.positionFr(p.copy(remainingM = 4300.0)))
        assertFalse(live.textFr, live.textFr.contains("Fait") || live.textFr.contains("reste 0"))
    }

    /** CV-OUTDOOR-6 : chaque fait dit sa nature, d'après la lecture G49 ; les mots du moteur restent au diagnostic. */
    @Test fun routeFactsSayTheNatureOfEachValue() {
        val a = line(0.0, 5, null, 0.0); val b = line(4.0, 5, null, 0.0)
        fun fig(k: FigureKind2027, v: Double?, t: String) = Figure2027(k, v, t)
        val run = route(listOf(a, b), emptyList()).copy(travel = TravelMode.RUN, durationEstimateSeconds = 3_900)
        val g49 = PlanReading2027(
            fig(FigureKind2027.UNCERTAIN, run.distanceM, "Somme des cordes reçues, dont une de 2400 m. Cette corde n'est pas un chemin démontré."),
            fig(FigureKind2027.UNCERTAIN, 245.0, "Dénivelé fourni sans profil. L'espacement des altitudes n'est pas vérifiable."),
            fig(FigureKind2027.UNCERTAIN, 3_900.0, "Repère d'allure sur le plat. La montée, si elle existe, n'est pas dans ce nombre."))
        val facts = OutdoorScenes.route(OutdoorInputs(run, planReading = g49)).facts.associateBy { it.labelFr }
        assertEquals("≈ ${OutdoorScenes.km(run.distanceM)}", facts.getValue("Distance").valueFr)
        assertEquals(RouteFigures.STRAIGHT_NOTE_FR, facts.getValue("Distance").noteFr)
        assertEquals("la valeur de G49 ne sert que sans profil", "245 m", facts.getValue("Dénivelé +").valueFr)
        assertEquals("estimé par la source, sans profil détaillé", facts.getValue("Dénivelé +").noteFr)
        assertEquals("≈ 1 h 05", facts.getValue("Durée").valueFr)
        assertEquals("d'après votre allure, sans la montée", facts.getValue("Durée").noteFr)
        // Avec profil, le dénivelé reste celui du relief reçu, même si G49 en donne un autre.
        val c = line(18.0, 10, 1200.0, -5.0); val la = line(0.0, 10, 1000.0, 10.0); val lb = line(9.0, 10, null, 0.0)
        val profiled = route(listOf(la, lb, c), listOf(la, emptyList(), c))
        assertEquals("au moins 90 m", OutdoorScenes.route(OutdoorInputs(profiled, zone = zone, planReading = g49)).facts.first { it.labelFr == "Dénivelé +" }.valueFr)
        // Marche justifiée : « ≈ », la base dite, arrondie à 5 min ; la base d'une allure de 4 km/h et de 20 m de montée.
        val walk = route(listOf(a, b), emptyList(), ascent = 20.0)
        val s = walk.distanceM / 1000 * 900 + 20 * 6.0
        val justified = PlanReading2027(fig(FigureKind2027.MEASURED, walk.distanceM, "Somme des segments reçus."),
            fig(FigureKind2027.JUSTIFIED_ESTIMATE, 20.0, "Hystérésis de 3 m sur les altitudes reçues. Ce n'est pas un levé du sentier."),
            fig(FigureKind2027.JUSTIFIED_ESTIMATE, s, "Règle de marche : 4 km/h ou allure saisie, plus 1 min par 10 m montés."))
        val walkFacts = OutdoorScenes.route(OutdoorInputs(walk.copy(durationEstimateSeconds = s.toInt()), planReading = justified)).facts.associateBy { it.labelFr }
        assertEquals(OutdoorScenes.km(walk.distanceM), walkFacts.getValue("Distance").valueFr); assertNull(walkFacts.getValue("Distance").noteFr)
        assertEquals("≈ ${RouteFigures.clockFr(s)}", walkFacts.getValue("Durée").valueFr)
        assertEquals("marche : 4 km/h et 1 min par 10 m de montée, pauses non comprises", walkFacts.getValue("Durée").noteFr)
        // Non calculable : « non estimée » et sa cause.
        val steep = g49.copy(duration = fig(FigureKind2027.NOT_CALCULABLE, null,
            "Durée indicative de course non calculée : l’allure sur le plat ne suffit pas pour ce relief. Pour un trek, choisissez Marche."))
        val none = OutdoorScenes.route(OutdoorInputs(run.copy(durationEstimateSeconds = null), planReading = steep)).facts.first { it.labelFr == "Durée" }
        assertEquals("non estimée", none.valueFr); assertEquals("la montée compte trop pour une allure de plat", none.noteFr)
        // Ne s'affichent jamais : les mots de laboratoire, ni une durée à la seconde.
        val shown = listOf(facts.values, walkFacts.values, listOf(none)).flatten().flatMap { listOfNotNull(it.valueFr, it.noteFr) }
        RouteFigures.LAB_WORDS.forEach { w -> assertTrue(w, shown.none { it.contains(w, ignoreCase = true) }) }
        assertTrue(shown.none { Regex("\\d+ s\\b").containsMatchIn(it) })
    }

    @Test fun durationNotesGoToTheDiagnostic() {
        val r = route(listOf(line(0.0, 5, null, 0.0), line(4.0, 5, null, 0.0)), emptyList()).copy(notes = listOf(
            "Départ recalé de 12 m sur le réseau piéton.",
            "Durée indicative de marche : base indicative de 4 km/h, plus 1 min par 10 m de montée. Pauses, descente, terrain technique, météo et charge non modélisés ; ce n’est pas un découpage en journées.",
            "Repère d’allure de course : distance × allure saisie, hors relief, difficulté et pauses ; ce n’est pas une durée de trek."))
        assertEquals(listOf("Départ recalé de 12 m sur le réseau piéton."), OutdoorScenes.route(OutdoorInputs(r)).notesFr)
        assertEquals("sans lecture : approximative, jamais justifiée", "durée approximative",
            OutdoorScenes.route(OutdoorInputs(r)).facts.first { it.labelFr == "Durée" }.noteFr)
    }

    @Test fun theCursorIsSharedBetweenProfileAndMap() {
        val a = line(0.0, 10, 1000.0, 10.0)
        val p = OutdoorScenes.profile(route(listOf(a, line(9.0, 3, 1090.0, 0.0)), listOf(a, line(9.0, 3, 1090.0, 0.0))))!!
        val atKm = OutdoorScenes.nearest(p, 500.0)!!
        val fromMap = OutdoorScenes.nearest(p, GeoPoint(atKm.point.lat + 0.00001, 6.0))!!
        assertEquals(atKm, fromMap)
        assertEquals("445 m · 1040 m · tronçon 1", OutdoorScenes.readingFr(atKm, multiLeg = true))
        assertEquals(p.samples.last(), OutdoorScenes.step(p, null, -1))
        assertNotNull(OutdoorScenes.step(p, atKm, 1))
    }
}
