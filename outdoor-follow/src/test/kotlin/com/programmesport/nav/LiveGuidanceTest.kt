package com.programmesport.nav

import com.programmesport.GeoPoint
import com.programmesport.RouteShape
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.map.RouteIndex
import com.programmesport.nav.LiveGuidance.Alert
import com.programmesport.nav.LiveGuidance.Fix
import com.programmesport.nav.LiveGuidance.ManeuverKind
import com.programmesport.nav.LiveGuidance.State
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveGuidanceTest {
    private fun route(pts: List<GeoPoint>, wps: List<RouteWaypoint> = emptyList(), segs: List<List<GeoPoint>> = listOf(pts)) = RunningRoute("r", "r", pts.first(), pts, 0.0, null, null,
        mode = RunMode.ROAD, computedAt = 0, segments = segs, travel = TravelMode.RUN, closed = false, source = "test", shape = RouteShape.ORDERED, waypoints = wps)
    private fun circle(lat: Double, lon: Double, rM: Double, n: Int = 120) = (0..n).map { k -> val a = 2 * Math.PI * k / n
        GeoPoint(lat + rM * sin(a) / 111_195.0, lon + rM * cos(a) / (111_195.0 * cos(Math.toRadians(lat)))) }
    private fun line(lat: Double, lon: Double, dLatM: Double, dLonM: Double, n: Int) = (0..n).map { GeoPoint(lat + it * dLatM / n / 111_195.0, lon + it * dLonM / n / (111_195.0 * cos(Math.toRadians(lat)))) }
    /** Positions simulées : `v` m/s, toutes les `dt` s, bruit ±noise m, graine fixe ; `shift` décale latéralement (m) selon la distance. */
    private fun ride(r: RunningRoute, v: Double = 3.0, dt: Long = 3, noise: Double = 5.0, t0: Long = 1_000_000, shift: (Double) -> Double = { 0.0 }, from: Double = 0.0, to: Double? = null): List<Fix> {
        val idx = RouteIndex(r); val rnd = Random(7); val end = to ?: idx.lengthM
        return generateSequence(from) { it + v * dt }.takeWhile { it <= end }.mapIndexed { i, d -> val p = idx.pointAt(d)!!.point; val s = shift(d)
            Fix(p.lat + ((rnd.nextDouble() * 2 - 1) * noise + s) / 111_195.0, p.lon + (rnd.nextDouble() * 2 - 1) * noise / 80_000.0, t0 + i * dt * 1000, 8.0) }.toList() +
            listOf(idx.pointAt(end)!!.point.let { Fix(it.lat, it.lon, t0 + ((end - from) / (v * dt)).toLong() * dt * 1000 + dt * 1000, 5.0) })
    }
    private fun run(g: LiveGuidance, fixes: List<Fix>) = fixes.map(g::feed)

    @Test fun `parcours en L - virage a droite mesure, prochaine manoeuvre, arrivee, ETA mesure seulement`() {
        val r = route(line(44.0, 6.0, 1000.0, 0.0, 50) + line(44.0 + 1000 / 111_195.0, 6.0, 0.0, 1000.0, 50).drop(1))
        val g = LiveGuidance(r)
        val turns = g.maneuvers.filter { it.kind == ManeuverKind.RIGHT || it.kind == ManeuverKind.SHARP_RIGHT }
        assertEquals(1, turns.size); assertEquals(1000.0, turns[0].atM, 30.0); assertEquals(90.0, turns[0].angleDeg!!, 15.0)
        assertEquals(ManeuverKind.FINISH, g.maneuvers.last().kind)
        val u = run(g, ride(r))
        assertNull("pas d'ETA inventée au départ", u[2].eta); assertNotNull(u[2].etaWhyNotFr)
        assertEquals(1000.0 - u[10].alongM!!, u[10].toNextM!!, 30.0)
        val mid = u[u.size / 2]; assertEquals(LiveGuidance.EtaSource.MEASURED, mid.eta!!.source)
        assertEquals(mid.remainingM!! / 3.0, mid.eta!!.seconds.toDouble(), mid.remainingM!! / 3.0 * 0.15)
        assertEquals(State.FINISHED, u.last().state); assertEquals(1, u.count { Alert.FINISHED in it.alerts })
        assertTrue(u.none { Alert.OFF_ROUTE in it.alerts })
    }

    @Test fun `circuit 3 tours - progression continue, arrivee seulement au 3e passage`() {
        val lap = circle(44.65, 6.78, 400.0); val r = route(lap + lap.drop(1) + lap.drop(1)); val L = RouteIndex(r).lengthM
        val u = run(LiveGuidance(r), ride(r))
        val al = u.mapNotNull { it.alongM }; assertTrue("aucun recul au-delà du bruit", al.zipWithNext().all { (a, b) -> b >= a - 20 })
        assertEquals(L, al.last(), 40.0)
        assertTrue("pas d'arrivée au 1er passage", u.indexOfFirst { it.state == State.FINISHED } > u.size - 8)
        assertTrue(u.none { Alert.OFF_ROUTE in it.alerts })
    }

    @Test fun `aller-retour - demi-tour annonce, retour jamais rattache a l'aller`() {
        val out = line(44.0, 6.0, 2000.0, 0.0, 100); val r = route(out + out.reversed().drop(1)); val g = LiveGuidance(r)
        assertTrue(g.maneuvers.any { it.kind == ManeuverKind.U_TURN && kotlin.math.abs(it.atM - 2000) < 40 })
        val u = run(g, ride(r)); assertTrue(u.drop(u.size * 6 / 10).all { (it.alongM ?: 0.0) > 2000 })
        assertEquals(State.FINISHED, u.last().state)
    }

    @Test fun `hors itineraire - hysteresis, pic isole sans alerte, detour une seule alerte, pas de battement`() {
        val r = route(line(44.0, 6.0, 3000.0, 0.0, 150))
        // Pic isolé de 80 m.
        val spike = run(LiveGuidance(r), ride(r, shift = { d -> if (d in 900.0..905.0) 80.0 else 0.0 }))
        assertTrue(spike.none { Alert.OFF_ROUTE in it.alerts })
        // Détour soutenu de 150 m sur 300 m de parcours.
        val det = run(LiveGuidance(r), ride(r, shift = { d -> if (d in 1000.0..1300.0) 150.0 else 0.0 }))
        assertEquals(1, det.count { Alert.OFF_ROUTE in it.alerts }); assertEquals(1, det.count { Alert.BACK_ON_ROUTE in it.alerts })
        assertTrue("progression gelée pendant le détour", det.filter { it.state == State.OFF_ROUTE }.mapNotNull { it.alongM }.let { it.max() - it.min() < 120 })
        // Oscillation entre seuils de sortie et d'entrée (30–45 m) : au plus une paire d'alertes.
        val hover = run(LiveGuidance(r), ride(r, noise = 0.0, shift = { d -> if (d in 1000.0..2000.0) (if ((d / 9).toInt() % 2 == 0) 30.0 else 45.0) else 0.0 }))
        assertTrue(hover.count { Alert.OFF_ROUTE in it.alerts } <= 1)
        // Précision médiocre : un écart de 60 m annoncé à ±45 m n'est pas une alerte.
        val g = LiveGuidance(r); val f = ride(r).take(40)
        run(g, f.take(20)); val noisy = f.drop(20).map { it.copy(lat = it.lat + 60 / 111_195.0, accuracyM = 45.0) }
        assertTrue(run(g, noisy).none { Alert.OFF_ROUTE in it.alerts })
    }

    @Test fun `positions rejetees - imprecise, temps non croissant, invalide, saut impossible`() {
        val r = route(line(44.0, 6.0, 3000.0, 0.0, 150)); val g = LiveGuidance(r); val f = ride(r)
        run(g, f.take(10)); val before = g.snapshot().alongM
        assertTrue(Alert.FIX_IGNORED_LOW_ACCURACY in g.feed(f[10].copy(accuracyM = 200.0)).alerts)
        assertTrue(Alert.FIX_IGNORED_TIME in g.feed(f[10].copy(timeMs = f[5].timeMs)).alerts)
        assertTrue(Alert.FIX_IGNORED_INVALID in g.feed(Fix(Double.NaN, 6.0, f[10].timeMs)).alerts)
        assertTrue(Alert.FIX_IGNORED_INVALID in g.feed(Fix(95.0, 6.0, f[10].timeMs)).alerts)
        assertEquals(before, g.snapshot().alongM)
        // Téléportation de 2 km en 3 s : jamais acceptée comme progression.
        val far = RouteIndex(r).pointAt(2800.0)!!.point; g.feed(Fix(far.lat, far.lon, f[10].timeMs, 5.0))
        assertTrue(g.snapshot().alongM!! < before!! + 200)
    }

    @Test fun `pause et reprise - temps en mouvement hors pause, une alerte chacune`() {
        val r = route(line(44.0, 6.0, 3000.0, 0.0, 150)); val g = LiveGuidance(r); val f = ride(r, to = 1500.0)
        run(g, f); val stop = f.last()
        val wait = (1..60).map { stop.copy(timeMs = stop.timeMs + it * 3000L, lat = stop.lat + (it % 3) / 111_195.0) }
        val w = run(g, wait); assertEquals(1, w.count { Alert.PAUSED in it.alerts }); assertEquals(State.PAUSED, w.last().state)
        val movingBefore = w.last().movingS
        val rest = ride(r, from = 1500.0, t0 = wait.last().timeMs + 3000).let { run(g, it) }
        assertEquals(1, rest.count { Alert.RESUMED in it.alerts })
        assertTrue("≈ 3 min de pause exclues", movingBefore < (stop.timeMs - f.first().timeMs) / 1000 + 70)
        assertEquals(State.FINISHED, rest.last().state)
    }

    @Test fun `parcours interrompu - instantane, reprise, refus si l'itineraire a change`() {
        val r = route(line(44.0, 6.0, 3000.0, 0.0, 150)); val g = LiveGuidance(r); val f = ride(r)
        run(g, f.take(f.size / 2)); val s = g.snapshot()
        val g2 = LiveGuidance.restore(r, s)!!; assertEquals(State.PAUSED, g2.snapshot().state)
        val rest = run(g2, f.drop(f.size / 2)); assertTrue(Alert.RESUMED in rest.first().alerts || rest.first().state == State.ON_ROUTE)
        assertEquals(State.FINISHED, rest.last().state); assertTrue(rest.last().movingM > 2900)
        assertNull(LiveGuidance.restore(route(line(44.0, 6.0, 3100.0, 0.0, 150)), s))
    }

    @Test fun `retour au depart - boucle conseille de continuer, lineaire de revenir, vol d'oiseau jamais un chemin`() {
        val loop = route(circle(44.65, 6.78, 500.0)); val L = RouteIndex(loop).lengthM
        val u = run(LiveGuidance(loop), ride(loop, to = L * 0.8)).last().returnToStart!!
        assertTrue(u.forwardLoopM!! < u.backAlongRouteM); assertTrue("Boucle" in u.recommendFr)
        val lin = route(line(44.0, 6.0, 3000.0, 0.0, 150))
        val v = run(LiveGuidance(lin), ride(lin, to = 1000.0)).last().returnToStart!!
        assertNull(v.forwardLoopM); assertEquals(1000.0, v.backAlongRouteM, 30.0); assertTrue("pas un chemin" in v.recommendFr)
    }

    @Test fun `etapes - atteintes dans l'ordre, etape repassee sur un circuit non re-signalee, troncon non relie annonce`() {
        val lap = circle(44.65, 6.78, 400.0); val w = RouteWaypoint("w", "Fontaine", lap[30])
        val r = route(lap + lap.drop(1), wps = listOf(w)); val g = LiveGuidance(r)
        assertEquals(1, g.maneuvers.count { it.kind == ManeuverKind.WAYPOINT })
        assertEquals(1, run(g, ride(r)).count { Alert.WAYPOINT_REACHED in it.alerts })
        val a = line(44.0, 6.0, 1000.0, 0.0, 20); val b = line(44.0 + 1100 / 111_195.0, 6.0, 1000.0, 0.0, 20)
        assertTrue(LiveGuidance(route(a + b, segs = listOf(a, b))).maneuvers.any { it.kind == ManeuverKind.LEG_GAP })
    }

    @Test fun `antimeridien - progression continue a travers 180 degres`() {
        val r = route(line(-17.0, 179.9, 0.0, 20_000.0, 200).map { GeoPoint(it.lat, if (it.lon > 180) it.lon - 360 else it.lon) })
        val u = run(LiveGuidance(r), ride(r, v = 8.0, dt = 2))
        assertEquals(State.FINISHED, u.last().state); assertTrue(u.none { Alert.OFF_ROUTE in it.alerts })
    }

    @Test fun `allure prevue explicite - source etiquetee, jamais confondue avec la mesure`() {
        val r = route(line(44.0, 6.0, 3000.0, 0.0, 150))
        val u = run(LiveGuidance(r, LiveGuidance.Options(plannedSpeedMps = 2.0)), ride(r).take(5)).last()
        assertEquals(LiveGuidance.EtaSource.PLANNED_SPEED, u.eta!!.source)
    }

    @Test fun `cadence GPS proposee selon l'etat`() {
        val r = route(line(44.0, 6.0, 3000.0, 0.0, 150)); val u = run(LiveGuidance(r), ride(r).take(20)).last()
        val far = SamplingPolicy.recommend(u, 3.0, screenOn = false)
        assertTrue(far.intervalMs in 2_000..10_000 && far.maxBatchDelayMs > 0)
        assertEquals(1_000, SamplingPolicy.recommend(u.copy(state = State.OFF_ROUTE), 3.0, false).intervalMs)
        assertEquals(15_000, SamplingPolicy.recommend(u.copy(state = State.PAUSED), 0.0, false).intervalMs)
        assertEquals(1_000, SamplingPolicy.recommend(u.copy(toNextM = 20.0), 3.0, true).intervalMs)
        assertEquals(0, SamplingPolicy.recommend(u, 3.0, screenOn = true).maxBatchDelayMs)
    }

    @Test fun `perf - velo 210 km, 1 position par seconde`() {
        val pts = (0..2100).map { k -> GeoPoint(44.0 + (k / 100) * 0.02 + (if ((k / 100) % 2 == 0) (k % 100) else 100 - k % 100) * 0.0 , 6.0 + (if ((k / 100) % 2 == 0) k % 100 else 100 - k % 100) * 100.0 / 80_000.0) }
        val r = route(pts); val len = RouteIndex(r).lengthM
        val f = ride(r, v = 7.0, dt = 1, noise = 4.0)
        val t0 = System.nanoTime(); val g = LiveGuidance(r); val build = (System.nanoTime() - t0) / 1e6
        val t1 = System.nanoTime(); val u = run(g, f); val ms = (System.nanoTime() - t1) / 1e6
        println("NAV route=${(len / 1000).toInt()}km fixes=${f.size} build=${build.toInt()}ms feed=${ms.toInt()}ms (${"%.1f".format(java.util.Locale.ROOT, ms * 1000 / f.size)} µs/position) maneuvers=${g.maneuvers.size}")
        assertTrue(len > 200_000); assertEquals(State.FINISHED, u.last().state); assertTrue(ms * 1000 / f.size < 2_000)
    }

    @Test fun `circuit - long ecart puis retour reste sur le meme tour`() {
        val lap = circle(44.65, 6.78, 400.0); val r = route(lap + lap.drop(1) + lap.drop(1)); val L = RouteIndex(r).lengthM / 3
        val g = LiveGuidance(r); val on = ride(r, to = 400.0); run(g, on)
        val left = on.last()
        val away = (1..80).map { i -> Fix(left.lat + i * 3e-4, left.lon + i * 3e-4, left.timeMs + i * 3_000L, 8.0) }
        val back = (79 downTo 1).map { i -> Fix(left.lat + i * 3e-4, left.lon + i * 3e-4, away.last().timeMs + (80 - i) * 3_000L, 8.0) }
        val off = run(g, away + back)
        assertTrue(off.any { Alert.OFF_ROUTE in it.alerts })
        val rest = run(g, ride(r, from = 400.0, t0 = back.last().timeMs + 3_000))
        val resumed = rest.firstOrNull { it.alongM != null && (Alert.BACK_ON_ROUTE in it.alerts || Alert.REJOINED in it.alerts || it.state == State.ON_ROUTE) }
        assertTrue("reprise ${resumed?.alongM} tour $L", resumed?.alongM != null && resumed.alongM!! < L)
        assertEquals(State.FINISHED, rest.last().state)
        assertTrue(rest.last().alongM!! > 3 * L - 80)
    }
}
