package com.programmesport.navigation

import com.programmesport.GeoPoint
import com.programmesport.RouteShape
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.map.CameraCommand
import com.programmesport.map.RouteIndex
import com.programmesport.map.RouteProfile
import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Simulations sur le trek public RÉEL (5 tronçons, 51,7 km) : il repasse par Ceillac, revient sur
 * ses pas après le lac Sainte-Anne (1,7 km) et fait l'aller-retour de Saint-Véran (10,4 km communs
 * aux tronçons 4 et 5). Les positions sont simulées (`FixSource.SIMULATED`), jamais présentées
 * comme une sortie réelle.
 */
class NavigationEngineTest {
    private val route = PublicTrek.route
    private val index = RouteIndex(route)
    private fun sim(seed: Int = 7) = TrackSimulator(index, seed)

    private class Run(val states: List<NavigationState>, val samples: List<TrackSimulator.Sample>) {
        val events get() = states.flatMap { it.events }
        fun errors() = states.indices.map { abs(states[it].progressM - samples[it].trueAlongM) }
    }

    private fun run(samples: List<TrackSimulator.Sample>, nav: RouteNavigator = RouteNavigator(route, index = index)) =
        Run(samples.map { nav.update(it.fix) }, samples)

    private fun pct(values: List<Double>, q: Double) = values.sorted()[((values.size - 1) * q).toInt()]

    @Test
    fun fullTrekWithCorrectGpsNeverJumpsToAnotherPass() {
        val r = run(sim().walk(1.3, 5.0, 4.0, 8.0))
        val errors = r.errors()
        assertTrue("p99 ${pct(errors, .99)}", pct(errors, .99) <= 15.0)
        assertTrue("max ${errors.max()}", errors.max() <= 50.0)
        assertTrue(r.states.count { it.status == TrackStatus.ON_ROUTE } >= r.states.size * 0.995)
        assertTrue(r.events.none { it is NavigationEvent.Relocated || it is NavigationEvent.LeftRoute })
        // Étapes franchies une fois chacune, dans l'ordre (Ceillac deux fois : au km 12,5 et à l'arrivée).
        assertEquals(listOf(0, 1, 2, 3, 4), r.events.filterIsInstance<NavigationEvent.WaypointReached>().map { it.placement.order })
        assertEquals(1, r.events.count { it == NavigationEvent.Finished })
        assertTrue(r.states.last().remainingM <= 30.0)
        // Distance vécue : proche de l'itinéraire, le bruit à l'arrêt ou en marche ne la gonfle pas.
        assertEquals(index.lengthM, r.states.last().travelledM, index.lengthM * 0.05)
        assertTrue(r.samples.all { it.fix.source == FixSource.SIMULATED })
    }

    @Test
    fun fiveOtherSeedsGiveNoParasiticEvent() {
        for (seed in 21..25) {
            val r = run(sim(seed).walk(1.3, 5.0, 4.0, 8.0))
            assertTrue("graine $seed", r.events.none { it is NavigationEvent.Relocated || it == NavigationEvent.LeftRoute })
            assertTrue("graine $seed : max ${r.errors().max()}", r.errors().max() <= 60.0)
        }
    }

    @Test
    fun overlappingOutAndBackSectionsKeepTheCurrentPass() {
        val r = run(sim(11).walk(1.3, 5.0, 4.0, 8.0))
        val stVeran = 20490.0 + 8514.0..20490.0 + 18957.0 + 10400.0
        val inside = r.samples.indices.filter { r.samples[it].trueAlongM in stVeran }
        assertTrue(inside.size > 1000)
        assertTrue(inside.all { abs(r.states[it].progressM - r.samples[it].trueAlongM) < 60.0 })
        // Progression monotone à quelques mètres près, y compris au demi-tour.
        r.states.zipWithNext().forEach { (a, b) -> assertTrue(b.progressM >= a.progressM - 15.0) }
    }

    @Test
    fun poorAndSparseGpsDegradeGracefully() {
        val poor = run(sim(3).walk(1.3, 5.0, 12.0, 20.0)).errors()
        assertTrue("p99 ${pct(poor, .99)}", pct(poor, .99) <= 60.0)
        assertTrue("max ${poor.max()}", poor.max() <= 150.0)
        val sparse = run(sim(5).walk(1.3, 30.0, 6.0, 10.0)).errors()
        assertTrue("p99 ${pct(sparse, .99)}", pct(sparse, .99) <= 25.0)
    }

    @Test
    fun leavingTheRouteFreezesProgressAndRejoiningAheadIsNotAJump() {
        val r = run(sim().walk(1.3, 5.0, 3.0, 6.0, toM = 12_000.0, events = listOf(TrackSimulator.Event.Detour(10_000.0, 10_400.0, 90.0))))
        val during = r.samples.indices.filter { r.samples[it].trueAlongM in 10_100.0..10_350.0 }
        assertTrue(during.all { r.states[it].status == TrackStatus.OFF_ROUTE })
        assertTrue(during.all { r.states[it].progressM <= 10_060.0 })
        val hint = r.states[during.first()].rejoin
        assertNotNull(hint); assertFalse(hint!!.isPath); assertTrue(hint.ahead)
        assertTrue(hint.straightLineM in 60.0..130.0)
        assertTrue(r.states[during.first()].reason.describeFr(TrackStatus.OFF_ROUTE).startsWith("Hors tracé : à "))
        assertEquals(1, r.events.count { it == NavigationEvent.LeftRoute })
        assertEquals(1, r.events.count { it == NavigationEvent.BackOnRoute })
        assertTrue(r.events.none { it is NavigationEvent.Relocated })
        val after = r.samples.indices.filter { r.samples[it].trueAlongM > 10_500 }
        assertTrue(after.all { abs(r.states[it].progressM - r.samples[it].trueAlongM) < 20.0 })
    }

    @Test
    fun aModerateDriftIsReportedWithItsThresholds() {
        val r = run(sim().walk(1.3, 5.0, 1.0, 5.0, toM = 3_000.0, events = listOf(TrackSimulator.Event.Detour(2_000.0, 2_300.0, 38.0))))
        val drifting = r.samples.indices.filter { r.samples[it].trueAlongM in 2_050.0..2_250.0 }
        assertTrue(drifting.all { r.states[it].status == TrackStatus.DRIFTING })
        val text = r.states[drifting.first()].reason.describeFr(TrackStatus.DRIFTING)
        assertTrue(text, text.startsWith("Écart modéré : à 3") && "entre 25 et 55 m" in text)
        assertTrue(r.events.none { it == NavigationEvent.LeftRoute })
    }

    @Test
    fun aShortcutRelocatesOnlyAfterConfirmationAndSkipsWaypointsHonestly() {
        // 5 min pour 7 km : impossible à pied, donc ni suivi normal ni reprise directe.
        val r = run(sim().walk(1.3, 5.0, 3.0, 6.0, toM = 22_000.0, events = listOf(TrackSimulator.Event.Jump(11_000.0, 18_000.0, 300))))
        val relocated = r.events.filterIsInstance<NavigationEvent.Relocated>().single()
        assertEquals(11_000.0, relocated.fromM, 20.0); assertEquals(18_000.0, relocated.toM, 30.0)
        val firstAfter = r.samples.indexOfFirst { it.trueAlongM >= 18_000 }
        assertEquals(TrackStatus.REACQUIRING, r.states[firstAfter].status)
        assertTrue(r.states[firstAfter].progressM < 11_100)
        val reached = r.events.filterIsInstance<NavigationEvent.WaypointReached>().map { it.placement.order }
        assertEquals("Ceillac et le lac Miroir ont été court-circuités : pas annoncés comme atteints", listOf(2), reached)
        assertEquals(3, r.states.last().next!!.placement.order)
    }

    @Test
    fun resumingFarAwayAfterALongInterruptionIsARelocationToo() {
        // Plus de 10 min sans position : la suivante est cherchée sur tout l'itinéraire, mais le saut est dit.
        val r = run(sim().walk(1.3, 5.0, 3.0, 6.0, toM = 22_000.0, events = listOf(TrackSimulator.Event.Jump(11_000.0, 18_000.0, 1_800))))
        val relocated = r.events.filterIsInstance<NavigationEvent.Relocated>().single()
        assertEquals(18_000.0, relocated.toM, 30.0)
        val firstAfter = r.samples.indexOfFirst { it.trueAlongM >= 18_000 }
        assertEquals(TrackStatus.ON_ROUTE, r.states[firstAfter].status)
        assertEquals(listOf(2), r.events.filterIsInstance<NavigationEvent.WaypointReached>().map { it.placement.order })
        assertEquals("distance vécue : le trajet inconnu n'est pas compté", 11_000.0 + 4_000.0, r.states.last().travelledM, 200.0)
    }

    @Test
    fun signalLossIsVisibleAndTrackingResumesAfterwards() {
        val samples = sim().walk(1.3, 5.0, 3.0, 6.0, toM = 18_000.0, events = listOf(TrackSimulator.Event.Dropout(15_000.0, 16_500.0)))
        val nav = RouteNavigator(route, index = index)
        val before = samples.filter { it.trueAlongM < 15_000 }
        before.forEach { nav.update(it.fix) }
        val last = before.last().fix
        assertEquals(SignalState.GOOD, nav.tick(last.timeMillis!! + 5_000, last.monotonicNanos!! + 5_000_000_000).signal)
        assertEquals(SignalState.STALE, nav.tick(last.timeMillis!! + 20_000, last.monotonicNanos!! + 20_000_000_000).signal)
        val lost = nav.tick(last.timeMillis!! + 70_000, last.monotonicNanos!! + 70_000_000_000)
        assertEquals(SignalState.LOST, lost.signal)
        assertEquals(listOf(NavigationEvent.SignalLost), lost.events)
        val firstBack = samples.first { it.trueAlongM > 16_500 }
        val back = nav.update(firstBack.fix)
        assertTrue(NavigationEvent.SignalBack in back.events)
        assertEquals(TrackStatus.ON_ROUTE, back.status)
        assertEquals("lacets : la projection peut tomber sur la branche voisine", firstBack.trueAlongM, back.progressM, 30.0)
        assertTrue(back.events.none { it is NavigationEvent.Relocated })
    }

    @Test
    fun impreciseFixesAndIsolatedOutliersNeverMoveProgress() {
        val r = run(sim().walk(1.3, 5.0, 3.0, 6.0, toM = 30_000.0, events = listOf(
            TrackSimulator.Event.Imprecise(25_000.0, 25_500.0, 150.0),
            TrackSimulator.Event.Outlier(27_000.0, 300.0),
        )))
        val imprecise = r.samples.indices.filter { r.samples[it].fix.accuracyM == 150.0 }
        assertTrue(imprecise.isNotEmpty())
        assertTrue(imprecise.all { r.states[it].lastOutcome == FixOutcome.REJECTED_IMPRECISE && r.states[it].signal == SignalState.IMPRECISE })
        assertTrue(imprecise.all { r.states[it].progressM <= 25_010 })
        assertTrue(r.states.none { it.status == TrackStatus.OFF_ROUTE })
        assertTrue(r.events.none { it == NavigationEvent.LeftRoute || it is NavigationEvent.Relocated })
        val after = r.samples.indices.filter { r.samples[it].trueAlongM > 27_100 }
        assertTrue(after.all { abs(r.states[it].progressM - r.samples[it].trueAlongM) < 20.0 })
    }

    @Test
    fun aLongPauseDoesNotInflateDistanceOrProgress() {
        val r = run(sim().walk(1.3, 5.0, 4.0, 8.0, toM = 3_000.0, events = listOf(TrackSimulator.Event.Pause(1_500.0, 600))))
        val pause = r.samples.indices.filter { abs(r.samples[it].trueAlongM - r.samples.first { s -> s.trueAlongM >= 1_500 }.trueAlongM) < 1 }
        assertTrue(pause.size > 100)
        val p = pause.map { r.states[it].progressM }
        assertTrue(p.max() - p.min() < 25.0)
        assertEquals(3_000.0, r.states.last().travelledM, 150.0)
    }

    @Test
    fun invalidLateAndDuplicateFixesAreCountedNotUsed() {
        val nav = RouteNavigator(route, index = index)
        val a = route.points[100]
        val first = nav.update(PositionFix(a, 10_000, 5.0))
        assertEquals(FixOutcome.USED, first.lastOutcome)
        assertEquals(FixOutcome.REJECTED_OUT_OF_ORDER, nav.update(PositionFix(route.points[120], 9_000, 5.0)).lastOutcome)
        assertEquals(FixOutcome.DUPLICATE, nav.update(PositionFix(a, 10_000, 5.0)).lastOutcome)
        assertEquals(FixOutcome.REJECTED_INVALID, nav.update(PositionFix(GeoPoint(Double.NaN, 6.7), 11_000, 5.0)).lastOutcome)
        assertEquals(FixOutcome.REJECTED_INVALID, nav.update(PositionFix(a, 12_000, -1.0)).lastOutcome)
        assertEquals(first.progressM, nav.state.progressM, 0.0)
    }

    @Test
    fun workOutdoorFixesWithOnlyAMonotonicClockAreEnough() {
        // OutdoorLocationFix de Work (3d66b68) ne porte que elapsedRealtimeNanos : aucune heure n'est inventée.
        val nav = RouteNavigator(route, index = index)
        val samples = sim().walk(1.3, 5.0, 3.0, 6.0, toM = 2_000.0).map { PositionFix(it.fix.point, accuracyM = it.fix.accuracyM, monotonicNanos = it.fix.monotonicNanos) }
        samples.forEach { nav.update(it) }
        assertEquals(2_000.0, nav.state.progressM, 20.0)
        assertNull(nav.state.lastFixTimeMillis)
        assertEquals(SignalState.LOST, nav.tick(nowMonotonicNanos = samples.last().monotonicNanos!! + 61_000_000_000).signal)
        assertEquals(FixOutcome.REJECTED_CLOCK_MISMATCH, nav.update(PositionFix(route.points[300], timeMillis = 5)).lastOutcome)
    }

    @Test
    fun anApproximatePermissionGivesDistanceButNeverProgress() {
        val nav = RouteNavigator(route, index = index)
        nav.update(PositionFix(index.pointAt(1_000.0)!!.point, 1, 5.0))
        val s = nav.update(PositionFix(TrackSimulator.shift(index.pointAt(3_000.0)!!.point, 300.0, 0.0), 600_000, 1_500.0, approximate = true))
        assertEquals(FixOutcome.APPROXIMATE_ONLY, s.lastOutcome)
        assertEquals(1_000.0, s.progressM, 5.0)
        assertTrue(s.distanceToRouteM!! > 100.0)
        assertNull(s.match)
    }

    @Test
    fun theMonotonicClockWinsOverAWallClockJump() {
        val nav = RouteNavigator(route, index = index)
        nav.update(PositionFix(route.points[100], 1_000_000, 5.0, monotonicNanos = 1_000_000_000))
        // L'heure murale recule d'une heure (synchronisation réseau) ; l'horloge monotone avance de 5 s.
        val s = nav.update(PositionFix(route.points[103], 1_000_000 - 3_600_000, 5.0, monotonicNanos = 6_000_000_000))
        assertEquals(FixOutcome.USED, s.lastOutcome)
        assertEquals("l'instant affiché est celui de la mesure, jamais réécrit", 1_000_000 - 3_600_000L, s.lastFixTimeMillis)
    }

    @Test
    fun startingAtARepeatedPlaceUsesTheStartHint() {
        val ceillac = PublicTrek.stops[1].second
        val fromStart = RouteNavigator(route, index = index).update(PositionFix(ceillac, 1, 5.0))
        assertEquals(12_534.0, fromStart.progressM, 30.0)
        val resumed = RouteNavigator(route, index = index, startHintM = 50_000.0).update(PositionFix(ceillac, 1, 5.0))
        assertEquals(index.lengthM, resumed.progressM, 60.0)
    }

    @Test
    fun startingFarFromTheRouteSaysSoAndPointsToIt() {
        val far = TrackSimulator.shift(route.points.first(), 0.0, -2_000.0)
        val s = RouteNavigator(route, index = index).update(PositionFix(far, 1, 5.0))
        assertEquals(TrackStatus.OFF_ROUTE, s.status)
        assertEquals(0.0, s.progressM, 0.0)
        assertTrue(s.rejoin!!.straightLineM in 1_900.0..2_100.0)
        assertTrue(s.events.isEmpty())
    }

    @Test
    fun waypointsArePlacedInOrderOnTheRealGeometry() {
        val nav = RouteNavigator(route, index = index)
        val d = nav.waypoints.map { it.distanceM!! }
        assertEquals(d.sorted(), d)
        assertEquals(index.legs[0].endM, d[0], 30.0)
        assertEquals(index.lengthM, d.last(), 30.0)
        val off = RouteNavigator(route.copy(waypoints = route.waypoints + RouteWaypoint("x", "Refuge lointain", GeoPoint(44.8, 6.9))), index = index)
        assertNull("trop loin du tracé : non rattachée", off.waypoints.last().distanceM)
    }

    @Test
    fun workRulesAfterReviewNoAccuracyAndUnprovenJunctions() {
        // Revue Work du 7 octobre 2026 : précision absente → pas de progression ; 50 m → rejet ;
        // un écart de 0,24 m entre tronçons n'est pas une connexion prouvée.
        val nav = RouteNavigator(route, index = index)
        val start = index.pointAt(500.0)!!.point
        val blind = nav.update(PositionFix(start, 0, null, monotonicNanos = 0))
        assertEquals(FixOutcome.REJECTED_NO_ACCURACY, blind.lastOutcome)
        assertEquals(TrackStatus.WAITING, blind.status)
        assertNotNull("distance au tracé toujours affichée", blind.distanceToRouteM)
        assertEquals(FixOutcome.REJECTED_IMPRECISE, nav.update(PositionFix(start, 1_000, 60.0, monotonicNanos = 1_000_000_000)).lastOutcome)
        val ok = nav.update(PositionFix(start, 2_000, 8.0, monotonicNanos = 2_000_000_000))
        assertEquals(TrackStatus.ON_ROUTE, ok.status)
        // Les quatre raccords réels du trek : 0,24 m, 3,42 m, puis deux exacts.
        assertEquals(listOf(0, 1), ok.junctionsAhead.map { it.fromLeg })
        assertNull("distance restante non prouvée avant le dernier raccord", ok.remainingProvenM)
        assertEquals(index.lengthM - ok.progressM, ok.remainingM, 1e-6)
        // Au-delà des raccords non prouvés, la distance restante redevient sûre.
        val late = RouteNavigator(route, index = index)
        val onLeg3 = index.pointAt(index.legs[2].startM + 2_000)!!.point
        val s = late.update(PositionFix(onLeg3, 0, 6.0, monotonicNanos = 0))
        assertTrue(s.junctionsAhead.isEmpty())
        assertEquals(s.remainingM, s.remainingProvenM!!, 1e-9)
        // Rejeu d'une trace ancienne sans précision : explicite seulement.
        val replay = RouteNavigator(route, config = NavigationConfig(unknownAccuracyM = 25.0), index = index)
        assertEquals(FixOutcome.USED, replay.update(PositionFix(start, 0, null, monotonicNanos = 0)).lastOutcome)
    }

    @Test
    fun unconnectedLegsStayUnconnected() {
        val a = (0..20).map { GeoPoint(45.0 + it * 0.0005, 6.0) }
        val b = (0..20).map { GeoPoint(45.0 + 20 * 0.0005, 6.0 + 0.0065 + it * 0.0005) } // ~510 m à l'est de la fin de a
        val legs = listOf(a, b)
        val r = RunningRoute("gap", "Deux tronçons", a.first(), legs.flatten(), 2_000.0, null, null, mode = RunMode.TRAIL,
            computedAt = 0, segments = legs, closed = false, travel = TravelMode.WALK, shape = RouteShape.ORDERED)
        val idx = RouteIndex(r)
        assertEquals("aucune liaison comptée", idx.legs.sumOf { it.lengthM }, idx.lengthM, 1e-6)
        val nav = RouteNavigator(r, index = idx)
        assertEquals(1, nav.legGaps.size); assertTrue(nav.legGaps[0] in 450.0..560.0)
        val nearEnd = nav.update(PositionFix(idx.pointAt(idx.legs[0].endM - 100)!!.point, 0, 3.0, monotonicNanos = 0))
        assertEquals(500.0, nearEnd.legGap!!.gapM, 60.0)
        assertTrue(RouteGuidance.ahead(idx, nearEnd.progressM, 1_000.0).all { abs(it.lon - 6.0) < 1e-9 })
        // Traverser le vide entre les deux tronçons : hors tracé, la progression ne remplit pas le trou.
        val mid = GeoPoint(45.01, 6.00325)
        nav.update(PositionFix(mid, 200_000, 3.0, monotonicNanos = 200_000_000_000))
        val crossing = nav.update(PositionFix(mid, 205_000, 3.0, monotonicNanos = 205_000_000_000))
        assertEquals(TrackStatus.OFF_ROUTE, crossing.status)
        val onB = nav.update(PositionFix(b[1], 400_000, 3.0, monotonicNanos = 400_000_000_000))
        assertEquals(TrackStatus.ON_ROUTE, onB.status)
        assertEquals(idx.legs[1].startM + idx.legs[1].cumulative[1], onB.progressM, 5.0)
    }

    @Test
    fun anOutAndBackOnTheSameTrackKeepsProgressing() {
        val out = (0..80).map { GeoPoint(45.0 + it * 0.0001, 6.0) }
        val pts = out + out.reversed().drop(1)
        val r = RunningRoute("oab", "Aller-retour", pts.first(), pts, 1_780.0, null, null, mode = RunMode.TRAIL, computedAt = 0,
            outAndBack = true, travel = TravelMode.WALK, shape = RouteShape.OUT_AND_BACK)
        val idx = RouteIndex(r)
        val run = run(TrackSimulator(idx).walk(1.3, 5.0, 3.0, 6.0), RouteNavigator(r, index = idx))
        assertTrue(run.errors().max() < 25.0)
        assertTrue(run.events.none { it is NavigationEvent.Relocated })
        assertEquals(idx.lengthM, run.states.last().progressM, 15.0)
    }

    @Test
    fun cameraFollowIsIndependentFromTracking() {
        val samples = sim().walk(1.3, 5.0, 3.0, 6.0, toM = 2_000.0)
        val nav = RouteNavigator(route, index = index)
        val camera = CameraFollow()
        nav.update(samples[0].fix).let { assertNotNull(camera.onState(it, reducedMotion = false)) }
        camera.onUserGesture()
        samples.drop(1).forEach { assertNull("carte libre : elle ne bouge pas seule", camera.onState(nav.update(it.fix), false)) }
        assertEquals(samples.last().trueAlongM, nav.state.progressM, 20.0)
        val (command, animation) = camera.resume(nav.state, reducedMotion = true)!!
        assertEquals(0L, animation.durationMs)
        val center = (command as CameraCommand.FlyTo).state.center
        assertEquals(nav.state.match!!.point, center)
        assertEquals(CameraFollow.Mode.FOLLOW, camera.mode)
    }

    @Test
    fun guidanceComesFromTheGeometryOnly() {
        val pts = (0..10).map { GeoPoint(45.0 + it * 0.0002, 6.0) } + (1..10).map { GeoPoint(45.002, 6.0 + it * 0.00028) }
        val r = RunningRoute("l", "Angle droit", pts.first(), pts, 400.0, null, null, mode = RunMode.TRAIL, computedAt = 0, closed = false)
        val idx = RouteIndex(r)
        val turns = RouteGuidance.turns(idx, 0.0, 1_000.0)
        assertEquals(1, turns.size)
        assertTrue(turns[0].angleDeg in 70.0..110.0); assertFalse(turns[0].left)
        assertEquals(idx.legs[0].cumulative[10], turns[0].distanceM, 15.0)
        assertNull("trek sans relief : pas de dénivelé deviné", RouteGuidance.remainingClimb(RouteProfile(index), 0.0))
    }

    @Test
    fun noCoordinatesInTextAndNoNetworkOrClockInTheEngine() {
        val fix = PositionFix(GeoPoint(44.660355, 6.651146), 1, 5.0)
        val s = RouteNavigator(route, index = index).update(fix)
        listOf(fix.toString(), s.toString()).forEach { assertFalse(it, "44.66" in it || "6.65" in it) }
        val main = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
            .map { File(it, "navigation-v2/src/main/kotlin") }.first { it.isDirectory }
        val code = main.walkTopDown().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        listOf("java.net", "URL(", "Socket", "HttpURLConnection", "okhttp", "currentTimeMillis", "Instant.now", "Clock.", "println", "Log.")
            .forEach { assertFalse("interdit dans le moteur : $it", it in code) }
    }
}
