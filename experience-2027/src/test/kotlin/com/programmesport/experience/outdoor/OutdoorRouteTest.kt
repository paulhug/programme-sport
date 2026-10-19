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
    @Test fun durationMetadataDoesNotClaimAnOldWalkingEstimateIncludesClimb() {
        val p = GeoPoint(45.0, 6.0)
        val old = RunningRoute("SYNTHETIC", "Marche", p, listOf(p, p.copy(lat = 45.01)), 1110.0,
            null, 1000, ascentM = 140.0, mode = RunMode.TRAIL, computedAt = 0, travel = TravelMode.WALK)
        fun note(r: RunningRoute) = OutdoorScenes.route(OutdoorInputs(r)).facts.first { it.labelFr == "Durée" }.noteFr!!
        assertTrue(note(old).contains("méthode non documentée"))
        val current = com.programmesport.RouteDuration.apply(old, com.programmesport.RouteRequest(p, travel = TravelMode.WALK))
        // L'hôte fournit la lecture calculée hors du thread UI. Les anciennes notes
        // françaises ne sont pas des métadonnées typées de la méthode de calcul.
        assertTrue(note(current).contains("méthode non documentée"))
        val reading = com.programmesport.outing.OutdoorUse.plan(current)
        val fact = OutdoorScenes.route(OutdoorInputs(current, planReading = reading))
            .facts.single { it.labelFr == "Durée" }
        assertTrue(fact.valueFr.startsWith("≈ "))
        assertEquals("relief inconnu sur une partie du tracé",fact.noteFr)
        assertTrue(note(old.copy(notes = listOf("Durée indicative : montée"))).contains("méthode non documentée"))
        assertTrue(note(old.copy(durationEstimateSeconds = null)).contains("indisponible"))
    }
    @Test fun durationReadingKeepsTheJustifiedClimbAndNeverFallsBackOverAnExplicitAbsence() {
        val points = line(0.0, 10, 1000.0, 10.0)
        val r = RunningRoute("SYNTHETIC", "Marche", points.first(), points, 1000.0,
            null, null, ascentM = 90.0, mode = RunMode.TRAIL, computedAt = 0, travel = TravelMode.WALK)
        val current = com.programmesport.RouteDuration.apply(r,
            com.programmesport.RouteRequest(points.first(), travel = TravelMode.WALK))
        val reading = com.programmesport.outing.OutdoorUse.plan(current)
        fun fact(value: com.programmesport.outing.OutdoorUse.Plan) = OutdoorScenes.route(
            OutdoorInputs(current, planReading = value)).facts.single { it.labelFr == "Durée" }
        assertEquals(com.programmesport.OutingFigures.Kind.JUSTIFIED_ESTIMATE, reading.duration.kind)
        assertTrue(fact(reading).noteFr!!.contains("montée"))
        val absent = reading.copy(duration = com.programmesport.OutingFigures.Figure(
            com.programmesport.OutingFigures.Kind.NOT_CALCULABLE, null, "Durée non calculée."))
        assertEquals("non estimée", fact(absent).valueFr)
        assertEquals("Durée indisponible : cause non documentée.", fact(absent).noteFr)
    }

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
        assertEquals("Position à 3,2 km sur le tracé · reste 6,8 km", ok.textFr)
        assertEquals("pas de décimale nulle", "6 km", OutdoorScenes.km(6000.0)); assertEquals("Prochaine étape : Refuge à 1,2 km", ok.detailFr); assertTrue(ok.reliable)
        val far = live(OutdoorRouteProgress(distanceToTraceM = 340.0, reason = OutdoorProgressReason.OFF_ROUTE))
        assertEquals("Hors du tracé, à environ 340 m.", far.textFr); assertEquals("Aucun recalcul automatique.", far.detailFr)
        val coarse = live(OutdoorRouteProgress(reason = OutdoorProgressReason.LOW_ACCURACY),
            OutdoorLocationState(OutdoorLocationStatus.ACTIVE, OutdoorLocationPermission.PRECISE, OutdoorLocationFix(GeoPoint(45.0, 6.0), 80.0, 1)))
        assertEquals("Précision actuelle : ±80 m", coarse.detailFr)
        assertEquals("Position refusée : le suivi ne peut pas commencer.", live(null, OutdoorLocationState(OutdoorLocationStatus.DENIED)).textFr)
        assertNull("sans suivi demandé, aucune ligne", OutdoorScenes.live(OutdoorInputs(r)))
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

    @Test fun aLocalPackageIsNamedReadyMissingOrInterrupted() {
        val a = line(0.0, 4, 1000.0, 1.0); val b = line(3.0, 4, 1003.0, 1.0)
        val r = route(listOf(a, b), listOf(a, b))
        fun text(coverage: OfflineCoverage) = OutdoorScenes.route(OutdoorInputs(r, offline = coverage)).statuses.single { it.key == "offline" }.textFr
        assertEquals("Disponible hors ligne pour ce tracé.", text(OfflineCoverage.CURRENT))
        assertEquals("Téléchargement hors ligne en cours…", text(OfflineCoverage.DOWNLOADING))
        assertEquals("Téléchargement hors ligne interrompu : l’ancien paquet, s’il existe, est conservé.", text(OfflineCoverage.FAILED))
        assertEquals("Pas de paquet hors ligne pour ce tracé.", text(OfflineCoverage.NONE))
    }

    @Test fun noLocalRouteIsInventedAndAnImportStaysTheFile() {
        val empty = OutdoorScenes.route(OutdoorInputs(null))
        assertEquals("Choisissez votre horizon.", empty.titleFr)
        assertTrue(empty.facts.isEmpty())
        val a = line(0.0, 4, null, 0.0); val b = line(3.0, 4, null, 0.0)
        val scene = OutdoorScenes.route(OutdoorInputs(route(listOf(a, b), emptyList()).copy(imported = true), computing = true, stale = true))
        assertTrue(scene.statuses.any { it.key == "imported" && it.textFr.contains("GPX") })
        assertTrue(scene.statuses.any { it.key == "computing" })
        assertTrue(scene.statuses.none { it.key == "stale" })
    }

    @Test fun thisDeviceWithoutAFixDoesNotInventProgress() {
        val a = line(0.0, 4, null, 0.0); val b = line(3.0, 4, null, 0.0)
        val r = route(listOf(a, b), emptyList())
        val missing = OutdoorScenes.live(OutdoorInputs(r, tracking = true, location = OutdoorLocationState(OutdoorLocationStatus.UNAVAILABLE)))!!
        assertEquals("Position indisponible sur cet appareil.", missing.textFr)
        assertFalse(missing.reliable)
        val disabled = OutdoorScenes.live(OutdoorInputs(r, tracking = true, location = OutdoorLocationState(OutdoorLocationStatus.DISABLED)))!!
        assertEquals("Localisation désactivée sur le téléphone.", disabled.textFr)
    }
}
