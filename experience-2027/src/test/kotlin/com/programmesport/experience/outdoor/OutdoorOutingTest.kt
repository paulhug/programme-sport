package com.programmesport.experience.outdoor

import com.programmesport.GeoPoint
import com.programmesport.OutdoorLocationFix
import com.programmesport.OutdoorLocationPermission
import com.programmesport.OutdoorLocationState
import com.programmesport.OutdoorLocationStatus
import com.programmesport.OutdoorProgress
import com.programmesport.OutdoorProgressReason
import com.programmesport.OutdoorRouteProgress
import com.programmesport.RouteMath
import com.programmesport.RouteShape
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** La sortie en cours : DÉMONSTRATION sur une géométrie synthétique (0,001° ≈ 111 m), aucune position réelle. */
class OutdoorOutingTest {
    private fun line(from: Double, n: Int, z0: Double?, dz: Double) = (0 until n).map { k -> GeoPoint(45.0 + (from + k) * 0.001, 6.0, z0?.let { it + k * dz }) }
    private val a = line(0.0, 10, 1000.0, 10.0); private val b = line(9.0, 10, null, 0.0); private val c = line(18.0, 10, 1200.0, -5.0)
    private val route = RunningRoute("r", "Traversée des crêtes", a.first(), a + b + c, listOf(a, b, c).sumOf { l -> l.zipWithNext { x, y -> RouteMath.distance(x, y) }.sum() },
        null, 3600, mode = RunMode.TRAIL, computedAt = 1_790_000_000_000, segments = listOf(a, b, c), elevationSegments = listOf(a, emptyList(), c),
        travel = TravelMode.WALK, shape = RouteShape.ORDERED, waypoints = listOf(RouteWaypoint("w1", "Refuge", b.first())))
    private val precise = OutdoorLocationState(OutdoorLocationStatus.ACTIVE, OutdoorLocationPermission.PRECISE)
    private val profile = OutdoorScenes.profile(route)!!

    @Test fun aReliablePositionGivesWhatIsLeftWhereIAmAndWhatComes() {
        val s = OutdoorOuting.scene(OutdoorInputs(route, tracking = true, location = precise, progress = OutdoorRouteProgress(progressM = 1000.0, remainingM = 2000.0,
            progressFraction = 1 / 3.0, nextWaypoint = route.waypoints.first(), distanceToNextWaypointM = 0.0, reason = OutdoorProgressReason.RELIABLE)))
        assertEquals("Reste 2 km", s.headlineFr)
        assertTrue(s.reliable)
        // CV-OUTDOOR-4 : un repère sur le tracé, jamais « Fait » ; la position relative est portée par la barre.
        assertEquals(listOf("Repère", "Prochaine étape"), s.metrics.map { it.labelFr })
        assertEquals("km 1 du tracé", s.metrics[0].valueFr)
        assertEquals(profile.totalM / 3, s.hereM!!, 0.01)
        assertEquals(1 / 3.0, s.doneFraction!!, 1e-9)
        assertEquals("Position dans le tracé", OutdoorOuting.POSITION_BAR_FR)
        assertEquals("Votre position sur le tracé. Cette sortie n'est pas enregistrée.", s.detailFr)
        assertEquals("la fenêtre tombe sur le tronçon sans relief : rien n'est comblé",
            "Prochain kilomètre : relief inconnu sur cette partie du tracé.", s.aheadFr)
        assertEquals("pas de carte hors ligne : dit dehors", listOf("offline"), s.warnings.map { it.key })
    }

    @Test fun withARecordingThePageAddsNoSentence() {
        val inputs = OutdoorInputs(route, tracking = true, location = precise,
            progress = OutdoorRouteProgress(progressM = 1000.0, remainingM = 2000.0, reason = OutdoorProgressReason.RELIABLE))
        assertNull(OutdoorOuting.scene(inputs, recording = true).detailFr)
        assertEquals("le titre ne change pas", "Reste 2 km", OutdoorOuting.scene(inputs, recording = true).headlineFr)
    }

    /**
     * Contre-exemple moteur de Work (`040da2c3`, WC-OUTDOOR-POSITION-001), avec les mots décidés (CV-OUTDOOR-4) : un
     * premier point au milieu du tracé est une position, pas un trajet ; une rupture de géométrie laisse le reste inconnu.
     */
    @Test fun aFirstFixInTheMiddleIsALocationAndAGeometryGapLeavesTheRemainderUnknown() {
        val points = listOf(GeoPoint(45.0, 6.0), GeoPoint(45.01, 6.0))
        val far = points.map { it.copy(lat = it.lat + 1.0) }
        val fix = OutdoorLocationFix(GeoPoint(45.006, 6.0), 3.0, 1_000_000_000L)
        listOf(false, true).forEach { gap ->
            val segments = if (gap) listOf(points, far) else listOf(points)
            val r = route.copy(points = segments.flatten(), segments = segments, elevationSegments = emptyList())
            val p = OutdoorProgress.calculate(r, fix, 1_000_000_001L, OutdoorLocationPermission.PRECISE)
            assertTrue(p.reliable)
            val scene = OutdoorOuting.scene(OutdoorInputs(r, tracking = true, location = precise.copy(fix = fix), progress = p))
            assertTrue(scene.metrics.none { it.labelFr in setOf("Fait", "Avancement", "Position relative", "Distance parcourue") })
            assertEquals(OutdoorOuting.NOT_RECORDED_FR, scene.detailFr)
            if (gap) {
                assertNull(p.remainingM)
                assertEquals("Au km 0,7 du tracé · reste inconnu (tracé interrompu plus loin)", scene.headlineFr)
                assertFalse(scene.headlineFr.contains("reste 0"))
                assertTrue("le titre dit déjà le repère", scene.metrics.none { it.labelFr == "Repère" })
            } else {
                assertTrue(p.remainingM!! > 0)
                assertTrue(scene.headlineFr, scene.headlineFr.startsWith("Reste "))
                assertEquals("km 0,7 du tracé", scene.metrics.first { it.labelFr == "Repère" }.valueFr)
            }
        }
    }

    @Test fun anUncertainPositionGivesTheReasonAndNoProgress() {
        val s = OutdoorOuting.scene(OutdoorInputs(route, tracking = true, location = precise, offline = OfflineCoverage.CURRENT,
            progress = OutdoorRouteProgress(distanceToTraceM = 340.0, reason = OutdoorProgressReason.OFF_ROUTE)))
        assertEquals("Hors du tracé, à environ 340 m.", s.headlineFr)
        assertEquals("Aucun recalcul automatique.", s.detailFr)
        assertTrue(!s.reliable && s.metrics.isEmpty())
        assertNull(s.hereM); assertNull(s.doneFraction); assertNull("sans position fiable, pas de « ce qui vient »", s.aheadFr)
        assertTrue(s.warnings.isEmpty())
        // Une progression « fiable » avec une position refusée n'est pas montrée.
        val denied = OutdoorOuting.scene(OutdoorInputs(route, tracking = true, location = OutdoorLocationState(OutdoorLocationStatus.DENIED),
            progress = OutdoorRouteProgress(progressM = 10.0, remainingM = 20.0, reason = OutdoorProgressReason.RELIABLE)))
        assertEquals("Position refusée : le suivi ne peut pas commencer.", denied.headlineFr)
        assertTrue(denied.metrics.isEmpty())
    }

    @Test fun theReliefAheadIsReadOnlyOnReceivedRelief() {
        assertEquals("Prochain kilomètre : +80 m.", OutdoorOuting.ahead(profile, 0.0))
        val half = OutdoorOuting.ahead(profile, 500.0)
        assertTrue(half, half.startsWith("Prochain kilomètre : au moins +40 m, relief connu sur 5"))
        assertEquals("Prochain kilomètre : relief inconnu sur cette partie du tracé.", OutdoorOuting.ahead(profile, 1100.0, 800.0))
        assertTrue(OutdoorOuting.ahead(profile, profile.totalM - 600).startsWith("D’ici l’arrivée (600 m) : "))
        assertEquals("Arrivée toute proche.", OutdoorOuting.ahead(profile, profile.totalM - 30))
    }

    @Test fun withoutRouteOrProfileTheScreenSaysSo() {
        val none = OutdoorOuting.scene(OutdoorInputs(null, tracking = true, location = precise))
        assertEquals("Aucun tracé à suivre.", none.headlineFr)
        assertTrue(none.warnings.isEmpty())
        val flat = route.copy(elevationSegments = emptyList(), segments = listOf(line(0.0, 5, null, 0.0), line(4.0, 5, null, 0.0)))
        val s = OutdoorOuting.scene(OutdoorInputs(flat, tracking = true, location = precise, stale = true,
            progress = OutdoorRouteProgress(progressM = 100.0, remainingM = 300.0, progressFraction = .25, reason = OutdoorProgressReason.RELIABLE)))
        assertEquals("Relief à venir inconnu : ce parcours n’a pas de profil.", s.aheadFr)
        assertNull(s.hereM)
        assertEquals(listOf("stale", "offline"), s.warnings.map { it.key })
    }
}
