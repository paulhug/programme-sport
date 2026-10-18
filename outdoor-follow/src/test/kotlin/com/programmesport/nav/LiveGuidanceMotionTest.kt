package com.programmesport.nav

import com.programmesport.GeoPoint
import com.programmesport.RouteShape
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.map.RouteIndex
import com.programmesport.nav.LiveGuidance.Alert
import com.programmesport.nav.LiveGuidance.EtaSource
import com.programmesport.nav.LiveGuidance.Fix
import com.programmesport.nav.LiveGuidance.State
import com.programmesport.privacy.ResumeSnapshotStore
import java.nio.file.Files
import java.time.Instant
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Itinéraires synthétiques. Les mètres viennent de la géométrie posée ici, pas d'une mesure de terrain
 * ni d'une réponse IGN ou BRouter.
 */
class LiveGuidanceMotionTest {
    private fun route(pts: List<GeoPoint>, segs: List<List<GeoPoint>> = listOf(pts)) = RunningRoute(
        "r", "r", pts.first(), pts, 0.0, null, null,
        mode = RunMode.ROAD, computedAt = 0, segments = segs, travel = TravelMode.RUN, closed = false,
        source = "synthetic", shape = RouteShape.ORDERED,
    )

    private fun line(lat: Double, lon: Double, dLatM: Double, dLonM: Double, n: Int) = (0..n).map {
        GeoPoint(
            lat + it * dLatM / n / 111_195.0,
            lon + it * dLonM / n / (111_195.0 * cos(Math.toRadians(lat))),
        )
    }

    private fun circle(lat: Double, lon: Double, rM: Double, n: Int = 80) = (0..n).map { k ->
        val a = 2 * Math.PI * k / n
        GeoPoint(lat + rM * sin(a) / 111_195.0, lon + rM * cos(a) / (111_195.0 * cos(Math.toRadians(lat))))
    }

    private fun at(r: RunningRoute, along: Double, timeMs: Long, accuracy: Double = 5.0): Fix {
        val p = RouteIndex(r).pointAt(along.coerceIn(0.0, RouteIndex(r).lengthM))!!.point
        return Fix(p.lat, p.lon, timeMs, accuracy)
    }

    private fun ride(r: RunningRoute, from: Double, to: Double, v: Double = 3.0, dtMs: Long = 3_000, t0: Long = 1_000_000): List<Fix> {
        val end = to.coerceAtMost(RouteIndex(r).lengthM)
        val out = ArrayList<Fix>()
        var d = from
        var t = t0
        while (d <= end + 0.01) {
            out += at(r, d.coerceAtMost(end), t)
            if (d >= end) break
            d = (d + v * dtMs / 1000.0).coerceAtMost(end)
            t += dtMs
        }
        return out
    }

    @Test fun `arret avant la pause - quarante-cinq secondes immobiles ne sont pas du mouvement`() {
        val r = route(line(44.0, 6.0, 3000.0, 0.0, 150))
        val g = LiveGuidance(r)
        val going = ride(r, 0.0, 200.0)
        going.forEach(g::feed)
        val before = g.motion()
        val stop = going.last()
        val still = (1..15).map { stop.copy(timeMs = stop.timeMs + it * 3_000L, lat = stop.lat + (it % 3) / 111_195.0) }
        val updates = still.map(g::feed)
        assertTrue(updates.none { it.state == State.PAUSED })
        assertEquals(before.movingMs, g.motion().movingMs)
        assertEquals(before.movingM, g.motion().movingM, 0.001)
        assertEquals(GuidanceMotion.Span.STILL, updates.last().motion.span)
    }

    @Test fun `pause detectee puis reprise - la station exclue, la suite comptee`() {
        val r = route(line(44.0, 6.0, 3000.0, 0.0, 150))
        val g = LiveGuidance(r)
        val going = ride(r, 0.0, 400.0)
        going.forEach(g::feed)
        val stop = going.last()
        val waiting = (1..30).map { stop.copy(timeMs = stop.timeMs + it * 3_000L) }
        val held = waiting.map(g::feed)
        assertEquals(1, held.count { Alert.PAUSED in it.alerts })
        val frozen = g.motion().movingMs
        assertTrue(frozen < 200_000)
        val again = ride(r, 430.0, 700.0, t0 = waiting.last().timeMs + 3_000)
        val back = again.map(g::feed)
        assertTrue(back.any { Alert.RESUMED in it.alerts })
        assertTrue(g.motion().movingMs > frozen + 20_000)
        assertTrue(g.motion().movingMs < frozen + 120_000)
    }

    @Test fun `pause volontaire - les positions immobiles ne comptent pas, la reprise oui`() {
        val r = route(line(44.0, 6.0, 3000.0, 0.0, 150))
        val g = LiveGuidance(r)
        val going = ride(r, 0.0, 300.0)
        going.forEach(g::feed)
        val frozen = g.motion().movingMs
        g.hold()
        val stop = going.last()
        val waiting = (1..20).map { i -> g.feed(stop.copy(timeMs = stop.timeMs + i * 3_000L)) }
        assertEquals(State.PAUSED, waiting.last().state)
        assertTrue(waiting.any { Alert.PAUSED in it.alerts })
        assertEquals(frozen, g.motion().movingMs)
        val again = ride(r, 340.0, 600.0, t0 = stop.timeMs + 21 * 3_000L)
        again.forEach(g::feed)
        assertTrue(g.motion().movingMs > frozen + 20_000)
        assertTrue("la minute de pause reste dehors", g.motion().movingMs < frozen + 110_000)
    }

    @Test fun `coupure courte comptee - cinq minutes retrouvent la place sans la distance`() {
        val r = route(line(44.0, 6.0, 4000.0, 0.0, 200))
        val g = LiveGuidance(r)
        val going = ride(r, 0.0, 600.0)
        going.forEach(g::feed)
        val seen = g.snapshot()
        assertTrue(seen.movingM > 500.0)
        val short = g.feed(at(r, seen.alongM!! + 36.0, going.last().timeMs + 12_000))
        assertEquals(GuidanceMotion.Span.MEASURED, short.motion.span)
        val gained = g.motion().movingS - seen.movingMs / 1000
        assertTrue("court $gained s", gained in 11L..13L)
        val afterShort = g.snapshot()
        val far = g.feed(at(r, afterShort.alongM!! + 800.0, going.last().timeMs + 12_000 + 5 * 60_000))
        assertEquals(GuidanceMotion.Span.GAP, far.motion.span)
        assertEquals(afterShort.movingM, g.motion().movingM, 0.001)
        assertEquals(afterShort.movingMs, g.motion().movingMs)
        assertTrue(g.motion().recoveredUnmeasuredM >= 700.0)
        assertTrue((far.alongM ?: 0.0) > afterShort.alongM + 700.0)
        val speed = g.motion().measuredSpeedMps!!
        assertEquals(EtaSource.MEASURED, far.eta!!.source)
        assertTrue(kotlin.math.abs(far.eta.seconds - (far.remainingM!! / speed).toLong()) <= 2)
        assertTrue(kotlin.math.abs(far.eta.seconds - far.remainingM / (800.0 / 300.0)) > 30)
    }

    @Test fun `retour apres ecart - la corde hors parcours n'est pas parcourue`() {
        val r = route(line(44.0, 6.0, 3000.0, 0.0, 150))
        val g = LiveGuidance(r)
        val on = ride(r, 0.0, 400.0)
        on.forEach(g::feed)
        val left = on.last()
        val away = (1..12).map { i -> Fix(left.lat, left.lon + i * 4e-4, left.timeMs + i * 3_000L, 8.0) }
        val off = away.map(g::feed)
        assertTrue(off.any { Alert.OFF_ROUTE in it.alerts })
        val frozen = g.motion().movingM
        assertEquals(frozen, off.last().movingM, 5.0)
        val tBack = away.last().timeMs
        val rejoined = (0..3).map { i -> g.feed(at(r, 700.0 + i * 9.0, tBack + (i + 1) * 3_000L)) }
        assertTrue(rejoined.any { Alert.REJOINED in it.alerts || Alert.BACK_ON_ROUTE in it.alerts })
        assertTrue(g.motion().recoveredUnmeasuredM >= 200.0)
        assertTrue(g.motion().movingM < frozen + 40.0)
    }

    @Test fun `saut et precision insuffisante - ni l'un ni le silence qui suit`() {
        val r = route(line(44.0, 6.0, 3000.0, 0.0, 150))
        val g = LiveGuidance(r)
        val on = ride(r, 0.0, 300.0)
        on.forEach(g::feed)
        val before = g.snapshot()
        val jumped = g.feed(at(r, before.alongM!! + 100.0, on.last().timeMs + 3_000))
        assertEquals(GuidanceMotion.Span.JUMP, jumped.motion.span)
        assertEquals(before.movingM, g.motion().movingM, 0.001)
        assertTrue(g.motion().recoveredUnmeasuredM >= 90.0)
        val low = g.feed(at(r, g.snapshot().alongM!!, on.last().timeMs + 6_000, accuracy = 200.0))
        assertTrue(Alert.FIX_IGNORED_LOW_ACCURACY in low.alerts)
        assertEquals(before.movingM, g.motion().movingM, 0.001)
        val later = g.feed(at(r, before.alongM + 250.0, on.last().timeMs + 6_000 + 40_000))
        assertEquals(GuidanceMotion.Span.GAP, later.motion.span)
        assertEquals(before.movingM, later.movingM, 0.001)
        assertNull(later.eta)
        assertTrue(later.etaWhyNotFr!!.contains("inconnue"))
    }

    @Test fun `aller-retour et boucle - la distance mesuree suit le parcours, pas la corde`() {
        val out = line(44.0, 6.0, 800.0, 0.0, 40)
        val back = route(out + out.reversed().drop(1))
        val gb = LiveGuidance(back)
        val length = RouteIndex(back).lengthM
        ride(back, 0.0, length, v = 3.0, dtMs = 2_000).forEach(gb::feed)
        assertEquals(State.FINISHED, gb.snapshot().state)
        assertEquals(length, gb.motion().movingM, length * 0.2)
        assertTrue(gb.motion().movingM > length * 0.75)

        val lap = circle(44.65, 6.78, 300.0)
        val loop = route(lap + lap.drop(1))
        val gl = LiveGuidance(loop)
        val lapM = RouteIndex(loop).lengthM / 2
        ride(loop, 0.0, lapM).forEach(gl::feed)
        val one = gl.motion().movingM
        val clock = gl.snapshot().lastTimeMs!!
        assertEquals(lapM, one, lapM * 0.25)
        ride(loop, lapM, lapM * 2, t0 = clock + 3_000).forEach(gl::feed)
        assertTrue(gl.motion().movingM > one + lapM * 0.6)
        assertTrue(gl.motion().movingM < lapM * 2.3)
    }

    @Test fun `interruption de processus - cinq minutes plus loin ne recredite pas`() {
        val r = route(line(44.0, 6.0, 3000.0, 0.0, 150))
        val g = LiveGuidance(r)
        ride(r, 0.0, 500.0).forEach(g::feed)
        val snap = g.snapshot()
        val dir = Files.createTempDirectory("g52-resume").toFile()
        val store = ResumeSnapshotStore(dir, clock = { Instant.parse("2026-10-18T12:00:00Z") })
        store.save(snap)
        val loaded = store.load()!!
        assertEquals(snap.movingM, loaded.movingM, 0.001)
        assertEquals(snap.gapCount, loaded.gapCount)
        assertEquals(snap.recoveredUnmeasuredM, loaded.recoveredUnmeasuredM, 0.001)
        val g2 = LiveGuidance.restore(r, loaded)!!
        assertEquals(State.PAUSED, g2.snapshot().state)
        val far = g2.feed(at(r, snap.alongM!! + 700.0, snap.lastTimeMs!! + 5 * 60_000))
        assertEquals(snap.movingM, far.movingM, 0.001)
        assertEquals(snap.movingMs / 1000, far.movingS)
        assertTrue(far.motion.recoveredUnmeasuredM >= 600.0)
        assertEquals(GuidanceMotion.Span.GAP, far.motion.span)
        assertTrue(far.motion.gapCount >= 1)
        val next = g2.feed(at(r, snap.alongM + 709.0, snap.lastTimeMs + 5 * 60_000 + 3_000))
        assertEquals(GuidanceMotion.Span.MEASURED, next.motion.span)
        assertEquals(snap.movingM + 9.0, next.movingM, 2.0)
    }

    @Test fun `allure prevue distincte tant que la mesure ne suffit pas`() {
        val r = route(line(44.0, 6.0, 3000.0, 0.0, 80))
        val planned = LiveGuidance(r, LiveGuidance.Options(plannedSpeedMps = 2.0))
        val early = ride(r, 0.0, 40.0).map(planned::feed).last()
        assertEquals(EtaSource.PLANNED_SPEED, early.eta!!.source)
        assertEquals((early.remainingM!! / 2.0).toLong(), early.eta.seconds)
        val plain = LiveGuidance(r)
        val none = ride(r, 0.0, 40.0).map(plain::feed).last()
        assertNull(none.eta)
        assertTrue(none.etaWhyNotFr!!.contains("inconnue"))
    }
}
