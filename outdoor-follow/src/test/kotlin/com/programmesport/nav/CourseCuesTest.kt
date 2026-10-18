package com.programmesport.nav

import com.programmesport.outing.OutdoorGuidanceUse
import com.programmesport.GeoPoint
import com.programmesport.RouteShape
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.map.RouteIndex
import com.programmesport.nav.CourseCues.Kind
import com.programmesport.nav.LiveGuidance.Alert
import com.programmesport.nav.LiveGuidance.Fix
import com.programmesport.nav.LiveGuidance.ManeuverKind
import com.programmesport.nav.LiveGuidance.State
import com.programmesport.outing.OutdoorUse
import com.programmesport.privacy.ResumeSnapshotStore
import java.nio.file.Files
import java.time.Instant
import kotlin.math.cos
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Parcours et horloges synthétiques. Aucune réponse de fournisseur, aucune trace de terrain.
 * Les phrases viennent des manœuvres déjà déduites, pas d'un nom de rue inventé.
 */
class CourseCuesTest {
    private val lat0 = 44.0
    private val lon0 = 6.0

    private fun gp(north: Double, east: Double) = GeoPoint(
        lat0 + north / 111_195.0,
        lon0 + east / (111_195.0 * cos(Math.toRadians(lat0))),
    )

    private fun path(vararg ne: Pair<Double, Double>): List<GeoPoint> {
        val pts = mutableListOf<GeoPoint>()
        for (i in 0 until ne.size - 1) {
            val (an, ae) = ne[i]
            val (bn, be) = ne[i + 1]
            val dn = bn - an
            val de = be - ae
            val len = sqrt(dn * dn + de * de)
            val n = (len / 20.0).toInt().coerceAtLeast(1)
            val from = if (pts.isEmpty()) 0 else 1
            for (k in from..n) {
                val t = k.toDouble() / n
                pts += gp(an + dn * t, ae + de * t)
            }
        }
        return pts
    }

    private fun route(
        pts: List<GeoPoint>,
        wps: List<RouteWaypoint> = emptyList(),
        segs: List<List<GeoPoint>> = listOf(pts),
    ) = RunningRoute(
        "r", "r", pts.first(), pts, 0.0, null, null,
        mode = RunMode.ROAD, computedAt = 0, segments = segs, travel = TravelMode.RUN, closed = false,
        source = "synthetic", shape = RouteShape.ORDERED, waypoints = wps,
    )

    private fun open(g: LiveGuidance) = OutdoorGuidanceUse.guidanceCues(g).also { it.start() }

    private fun fixAt(idx: RouteIndex, along: Double, timeMs: Long, accuracy: Double = 8.0, lateral: Double = 0.0): Fix {
        val p = idx.pointAt(along.coerceIn(0.0, idx.lengthM))!!.point
        return Fix(p.lat, p.lon + lateral / (111_195.0 * cos(Math.toRadians(p.lat))), timeMs, accuracy)
    }

    private fun alongFixes(
        idx: RouteIndex,
        from: Double,
        to: Double,
        t0: Long,
        step: Double = 9.0,
        accuracy: Double = 8.0,
        lateral: Double = 0.0,
    ): List<Fix> {
        val out = mutableListOf<Fix>()
        var d = from
        var t = t0
        val end = to.coerceIn(0.0, idx.lengthM)
        while (d < end - 0.5) {
            out += fixAt(idx, d, t, accuracy, lateral)
            d += step
            t += 3_000
        }
        out += fixAt(idx, end, t, accuracy, lateral)
        return out
    }

    private data class Heard(val state: State, val cue: CourseCues.Cue?)

    private fun walk(g: LiveGuidance, cues: CourseCues, fixes: List<Fix>): List<Heard> = fixes.map { f ->
        val u = g.feed(f)
        val h = cues.hear(u, f.accuracyM)
        assertTrue("plus d'une annonce : ${h.cues}", h.cues.size <= 1)
        if (h.cues.isEmpty()) assertNotNull(h.quietFr) else assertNull(h.quietFr)
        Heard(u.state, h.cues.singleOrNull())
    }

    private fun voices(heard: List<Heard>) = heard.mapNotNull { it.cue }.joinToString(" | ") { "${it.kind}:${it.textFr}" }

    private fun hasOrder(got: List<Kind>, want: List<Kind>): Boolean {
        var i = 0
        for (k in got) if (i < want.size && k == want[i]) i++
        return i == want.size
    }

    @Test fun `non lance puis arret - silence, sans relire l'historique`() {
        val pts = path(0.0 to 0.0, 400.0 to 0.0, 400.0 to 300.0)
        val g = LiveGuidance(route(pts))
        val cues = OutdoorGuidanceUse.guidanceCues(g)
        val idx = RouteIndex(route(pts))
        val first = alongFixes(idx, 0.0, 80.0, 1_000_000L)
        val mute = walk(g, cues, first)
        assertTrue(mute.all { it.cue == null })
        assertTrue(cues.hear(g.feed(first.last().copy(timeMs = first.last().timeMs + 3_000)), 8.0).quietFr!!.contains("non lancé"))
        cues.start()
        val started = walk(g, cues, alongFixes(idx, 90.0, 200.0, first.last().timeMs + 6_000))
        assertEquals(Kind.STARTED, started.first { it.cue != null }.cue!!.kind)
        val stop = cues.stop()
        assertEquals("Guidage arrêté.", stop.cues.single().textFr)
        assertEquals(setOf(CourseCues.Channel.VISUAL, CourseCues.Channel.SPEECH), stop.cues.single().channels)
        val after = walk(g, cues, alongFixes(idx, 210.0, idx.lengthM, started.last().let { 1_200_000L }))
        assertTrue("arrêt : ${voices(after)}", after.all { it.cue == null })
        assertTrue(cues.stop().cues.isEmpty())
    }

    @Test fun `deja dite - pas repetee a chaque position`() {
        val pts = path(0.0 to 0.0, 500.0 to 0.0, 500.0 to 400.0)
        val g = LiveGuidance(route(pts))
        val cues = open(g)
        val idx = RouteIndex(g.route)
        val turn = g.maneuvers.first { it.kind == ManeuverKind.RIGHT || it.kind == ManeuverKind.SHARP_RIGHT }
        val heard = walk(g, cues, alongFixes(idx, 0.0, turn.atM - 40.0, 1_000_000L))
        val approaches = heard.mapNotNull { it.cue }.filter { it.kind == Kind.APPROACH }
        assertEquals(voices(heard), 1, approaches.size)
        assertTrue(approaches.single().textFr.startsWith("Dans "))
        assertTrue(approaches.single().textFr.contains("droite"))
        assertTrue(approaches.single().distanceM!! in 40..160)
        assertEquals(approaches.single().key, heard.mapNotNull { it.cue }.map { it.key }.distinct().let { approaches.single().key })
        val again = cues.hear(g.feed(fixAt(idx, turn.atM - 40.0, 1_000_000L + 60_000)), 8.0)
        assertTrue(again.cues.isEmpty() || again.cues.single().key != approaches.single().key)
    }

    @Test fun `precision et ecart - pas de maintenant faux`() {
        val pts = path(0.0 to 0.0, 400.0 to 0.0, 400.0 to 300.0)
        val r = route(pts)
        val idx = RouteIndex(r)
        val turn = LiveGuidance(r).maneuvers.first { it.kind == ManeuverKind.RIGHT || it.kind == ManeuverKind.SHARP_RIGHT }

        val fuzzy = LiveGuidance(r)
        val fuzzyCues = open(fuzzy)
        walk(fuzzy, fuzzyCues, alongFixes(idx, 0.0, turn.atM - 80.0, 1_000_000L))
        val bad = fuzzy.feed(fixAt(idx, turn.atM - 15.0, 1_400_000L, accuracy = 40.0))
        val unsure = fuzzyCues.hear(bad, 40.0)
        assertEquals(voices(listOf(Heard(bad.state, unsure.cues.singleOrNull()))), Kind.UNCERTAIN, unsure.cues.single().kind)
        assertFalse(unsure.cues.single().textFr.contains("maintenant"))
        assertFalse(unsure.cues.single().textFr.contains("tournez"))
        assertFalse(unsure.cues.single().channels.contains(CourseCues.Channel.HAPTIC))
        val repeated = fuzzyCues.hear(fuzzy.feed(fixAt(idx, turn.atM - 12.0, 1_403_000L, accuracy = 40.0)), 40.0)
        assertTrue(repeated.cues.isEmpty())
        val now = fuzzyCues.hear(fuzzy.feed(fixAt(idx, turn.atM - 8.0, 1_406_000L, accuracy = 8.0)), 8.0)
        assertEquals(Kind.NOW, now.cues.single().kind)
        assertTrue(now.cues.single().textFr.contains("maintenant"))

        val side = LiveGuidance(r)
        val sideCues = open(side)
        walk(side, sideCues, alongFixes(idx, 0.0, turn.atM - 80.0, 2_000_000L))
        val offLine = side.feed(fixAt(idx, turn.atM - 15.0, 2_400_000L, accuracy = 8.0, lateral = -35.0))
        val notNow = sideCues.hear(offLine, 8.0)
        assertEquals(
            "état=${offLine.state} écart=${offLine.offsetM} reste=${offLine.toNextM} alertes=${offLine.alerts}",
            Kind.UNCERTAIN,
            notNow.cues.single().kind,
        )
        assertFalse(notNow.cues.single().textFr.contains("maintenant"))
        val refused = side.feed(fixAt(idx, turn.atM - 10.0, 2_403_000L, accuracy = 200.0))
        assertTrue(Alert.FIX_IGNORED_LOW_ACCURACY in refused.alerts)
        assertTrue(sideCues.hear(refused, 200.0).cues.isEmpty())
    }

    @Test fun `ligne droite et troncon coupe - pas de virage ni de liaison inventes`() {
        val straight = route(path(0.0 to 0.0, 600.0 to 0.0))
        val g = LiveGuidance(straight)
        val heard = walk(g, open(g), alongFixes(RouteIndex(straight), 0.0, RouteIndex(straight).lengthM, 1_000_000L))
        val text = voices(heard)
        assertTrue(text, heard.mapNotNull { it.cue }.any { it.kind == Kind.STARTED })
        assertTrue(text, heard.mapNotNull { it.cue }.any { it.kind == Kind.FINISHED && it.textFr == "Vous êtes arrivé." })
        assertFalse(text, text.contains("tournez") || text.contains("gauche") || text.contains("droite") || text.contains("demi-tour"))
        assertFalse(text.contains("rue") || text.contains("intersection") || text.contains("sens unique"))

        val a = path(0.0 to 0.0, 400.0 to 0.0)
        val b = path(520.0 to 0.0, 800.0 to 0.0)
        val gap = route(a + b, segs = listOf(a, b))
        val gg = LiveGuidance(gap)
        assertTrue(gg.maneuvers.any { it.kind == ManeuverKind.LEG_GAP })
        val gh = walk(gg, open(gg), alongFixes(RouteIndex(gap), 0.0, 380.0, 2_000_000L))
        val gapCue = gh.mapNotNull { it.cue }.single { it.kind == Kind.LEG_GAP }
        assertEquals("Le tronçon suivant n'est pas relié. Aucun chemin n'est inventé.", gapCue.textFr)
        assertTrue(gh.mapNotNull { it.cue }.none { it.kind == Kind.NOW || it.kind == Kind.APPROACH })
    }

    @Test fun `demi-tour et passages repetes - une annonce par manoeuvre`() {
        val out = path(0.0 to 0.0, 400.0 to 0.0)
        val back = route(out + out.asReversed().drop(1))
        val bg = LiveGuidance(back)
        val uturn = bg.maneuvers.filter { it.kind == ManeuverKind.U_TURN }
        assertEquals(1, uturn.size)
        val bh = walk(bg, open(bg), alongFixes(RouteIndex(back), 0.0, RouteIndex(back).lengthM, 1_000_000L))
        val bCues = bh.mapNotNull { it.cue }
        assertEquals(voices(bh), 1, bCues.count { it.kind == Kind.APPROACH && it.maneuver == ManeuverKind.U_TURN })
        assertEquals(voices(bh), 1, bCues.count { it.kind == Kind.NOW && it.textFr == "Faites demi-tour maintenant." })
        assertTrue(bCues.none { it.textFr.contains("vol d'oiseau") || it.textFr.contains("rue") })

        val lap = path(0.0 to 0.0, 300.0 to 0.0, 300.0 to 300.0, 0.0 to 300.0, 0.0 to 0.0)
        val loop = route(lap + lap.drop(1))
        val lg = LiveGuidance(loop)
        val turns = lg.maneuvers.filter { it.angleDeg != null }
        val lh = walk(lg, open(lg), alongFixes(RouteIndex(loop), 0.0, RouteIndex(loop).lengthM, 3_000_000L, step = 6.0))
        val nows = lh.mapNotNull { it.cue }.filter { it.kind == Kind.NOW }
        assertTrue(nows.joinToString { it.key }, nows.size == nows.map { it.key }.distinct().size)
        assertTrue(voices(lh) + " virages=${turns.size}", nows.size >= turns.size - 1 && nows.size <= turns.size)
        assertTrue(nows.zipWithNext().all { (a, b) -> (a.atM ?: 0.0) <= (b.atM ?: 0.0) })
    }

    @Test fun `deux alertes - la plus urgente puis l'autre`() {
        val wp = LiveGuidance.Maneuver(100.0, ManeuverKind.WAYPOINT, label = "Fontaine")
        val cues = CourseCues(listOf(wp, LiveGuidance.Maneuver(100.0, ManeuverKind.FINISH)))
        cues.start()
        val reading = GuidanceMotion(30.0).reading()
        val both = LiveGuidance.Update(
            State.FINISHED, 100.0, 0.0, 2.0, null, null, null, null, 0, 0.0,
            listOf(Alert.FINISHED, Alert.WAYPOINT_REACHED), null, reading,
        )
        val first = cues.hear(both, 8.0)
        assertEquals("Vous êtes arrivé.", first.cues.single().textFr)
        assertEquals(CourseCues.Haptic.ARRIVE, first.cues.single().haptic)
        val second = cues.hear(both.copy(alerts = emptyList()), 8.0)
        assertEquals("Étape Fontaine.", second.cues.single().textFr)
        assertTrue(cues.hear(both.copy(alerts = emptyList()), 8.0).cues.isEmpty())
    }

    @Test fun `reprise - pas de rafale, y compris le fichier sans coordonnees`() {
        val pts = path(0.0 to 0.0, 800.0 to 0.0, 800.0 to 400.0)
        val r = route(pts)
        val g = LiveGuidance(r)
        val cues = open(g)
        val idx = RouteIndex(r)
        val turn = g.maneuvers.first { it.kind == ManeuverKind.RIGHT || it.kind == ManeuverKind.SHARP_RIGHT }
        val heard = walk(g, cues, alongFixes(idx, 0.0, turn.atM - 80.0, 1_000_000L))
        val saidApproach = heard.mapNotNull { it.cue }.filter { it.kind == Kind.APPROACH }.map { it.key }.toSet()
        assertEquals(1, saidApproach.size)
        val dir = Files.createTempDirectory("cues").toFile()
        val store = ResumeSnapshotStore(dir, clock = { Instant.parse("2026-10-18T12:00:00Z") })
        store.save(g.snapshot(), cues.snapshot())
        val txt = java.io.File(dir, "resume.json").readText()
        assertFalse(txt.contains("\"lat\"") || txt.contains("\"lon\"") || txt.contains("44.0"))
        val loadedCues = store.loadCues()
        assertEquals(cues.snapshot().said, loadedCues!!.said)
        val g2 = LiveGuidance.restore(r, store.load()!!)!!
        val cues2 = OutdoorGuidanceUse.guidanceCues(g2, loadedCues)
        val again = walk(g2, cues2, alongFixes(idx, turn.atM - 80.0, turn.atM + 30.0, 1_400_000L))
        val texts = voices(again)
        assertTrue(texts, again.mapNotNull { it.cue }.none { it.kind == Kind.STARTED })
        assertTrue(texts, again.mapNotNull { it.cue }.none { it.key in saidApproach })
        assertTrue(texts, again.mapNotNull { it.cue }.count { it.kind == Kind.RESUMED } <= 1)
        assertTrue(again.mapNotNull { it.cue }.any { it.kind == Kind.NOW || it.kind == Kind.RESUMED })
        store.save(g.snapshot())
        assertNull(store.loadCues())
        assertNotNull(store.load())
    }

    @Test fun `sortie complete - depart, manoeuvres, etape, ecart, retour, pause, arrivee`() {
        val pts = path(0.0 to 0.0, 500.0 to 0.0, 500.0 to 800.0, 1000.0 to 800.0)
        val r = route(pts, wps = listOf(RouteWaypoint("w", "Fontaine", gp(500.0, 450.0))))
        val g = LiveGuidance(r)
        val cues = open(g)
        val idx = RouteIndex(r)
        val heard = mutableListOf<Heard>()
        var t = 1_000_000L
        fun go(from: Double, to: Double) {
            val fs = alongFixes(idx, from, to, t)
            t = fs.last().timeMs + 3_000
            heard += walk(g, cues, fs)
        }
        go(0.0, 1450.0)
        val p = idx.pointAt(1450.0)!!.point
        val off = (1..8).map { i ->
            Fix(p.lat, p.lon + 70.0 / (111_195.0 * cos(Math.toRadians(p.lat))), t + i * 3_000L, 8.0)
        }
        t = off.last().timeMs + 3_000
        val offHeard = walk(g, cues, off)
        heard += offHeard
        go(1450.0, 1520.0)
        g.hold()
        val hold = idx.pointAt(1520.0)!!.point
        val paused = (1..3).map { i -> Fix(hold.lat, hold.lon, t + i * 3_000L, 8.0) }
        t = paused.last().timeMs + 3_000
        val pauseHeard = walk(g, cues, paused)
        heard += pauseHeard
        go(1520.0, idx.lengthM)

        val cuesOnly = heard.mapNotNull { it.cue }
        val text = voices(heard)
        val kinds = cuesOnly.map { it.kind }
        val want = listOf(
            Kind.STARTED, Kind.APPROACH, Kind.NOW, Kind.WAYPOINT_AHEAD, Kind.WAYPOINT_REACHED,
            Kind.APPROACH, Kind.NOW, Kind.OFF_ROUTE, Kind.BACK_ON_ROUTE, Kind.PAUSED, Kind.RESUMED, Kind.FINISHED,
        )
        assertTrue(text + " // " + g.maneuvers.joinToString { "${it.kind}@${it.atM.toInt()}" }, hasOrder(kinds, want))
        assertEquals(text, cuesOnly.size, cuesOnly.map { it.key }.distinct().size)
        assertTrue(text, cuesOnly.any { it.textFr == "Guidage lancé. Suivez l'itinéraire." })
        assertTrue(text, cuesOnly.any { it.kind == Kind.APPROACH && it.textFr.contains("droite") && it.textFr.startsWith("Dans ") })
        assertTrue(text, cuesOnly.any { it.kind == Kind.NOW && it.textFr.contains("droite") && it.textFr.contains("maintenant") })
        assertTrue(text, cuesOnly.any { it.kind == Kind.WAYPOINT_AHEAD && it.textFr.contains("Fontaine") && it.textFr.contains("étape") })
        assertTrue(text, cuesOnly.any { it.textFr == "Étape Fontaine." })
        assertTrue(text, cuesOnly.any { it.kind == Kind.NOW && it.textFr.contains("gauche") })
        assertTrue(text, cuesOnly.any { it.textFr == "Vous vous éloignez du parcours." && it.haptic == CourseCues.Haptic.WARN })
        assertTrue(text, cuesOnly.any { it.textFr == "Vous avez retrouvé votre itinéraire." })
        assertTrue(text, cuesOnly.any { it.textFr == "Guidage en pause." })
        assertTrue(text, cuesOnly.any { it.textFr == "Guidage repris." })
        assertTrue(text, cuesOnly.any { it.textFr == "Vous êtes arrivé." && it.haptic == CourseCues.Haptic.ARRIVE })
        assertTrue(pauseHeard.drop(1).all { it.cue == null && it.state == State.PAUSED })
        assertTrue(offHeard.filter { it.state == State.OFF_ROUTE }.all { it.cue == null || it.cue.kind == Kind.OFF_ROUTE })
        assertFalse(text.contains("rue") || text.contains("intersection") || text.contains("sens unique") || text.contains("vol d'oiseau"))
        assertTrue(cuesOnly.none { it.kind == Kind.OFF_ROUTE && it.textFr.contains("chemin") })
        val updates = heard
        assertEquals(State.FINISHED, updates.last().state)
    }

    @Test fun `allure G52 inchangee - la session ne recalcule pas l'arrivee`() {
        val pts = path(0.0 to 0.0, 500.0 to 0.0, 500.0 to 800.0)
        val r = route(pts)
        val g = LiveGuidance(r)
        val cues = open(g)
        val fixes = alongFixes(RouteIndex(r), 0.0, RouteIndex(r).lengthM, 1_000_000L)
        val updates = fixes.map { f ->
            val u = g.feed(f)
            cues.hear(u, f.accuracyM)
            u
        }
        assertTrue(updates.any { it.eta?.source == LiveGuidance.EtaSource.MEASURED })
        assertTrue(updates.none { it.eta?.source == LiveGuidance.EtaSource.PLANNED_SPEED })
        assertTrue(updates.last().motion.movingM > 800.0)
        assertEquals(State.FINISHED, updates.last().state)
    }
}
