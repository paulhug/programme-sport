package com.programmesport.outing

import com.programmesport.GeoPoint
import com.programmesport.OfflineCoverage
import com.programmesport.OutingFigures
import com.programmesport.RouteShape
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.map.RouteIndex
import com.programmesport.nav.GuidanceMotion
import com.programmesport.nav.LiveGuidance
import com.programmesport.offline.OfflinePreparation
import com.programmesport.privacy.ResumeSnapshotStore
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate
import kotlin.math.cos
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tracés synthétiques. Les mètres viennent de la géométrie posée ici, pas d'une mesure de terrain.
 */
class RoadbookTest {
    private val day = LocalDate.of(2026, 10, 18)
    private val depart = Instant.parse("2026-06-21T08:00:00Z").toEpochMilli()
    private val walk = 10.0 / 9.0

    private fun gp(north: Double, east: Double, elev: Double? = null) = GeoPoint(
        44.6 + north / 111_195.0,
        6.7 + east / (111_195.0 * cos(Math.toRadians(44.6))),
        elev,
    )

    private fun path(vararg ne: Pair<Double, Double>, elev: (Double) -> Double? = { null }): List<GeoPoint> {
        val raw = mutableListOf<Triple<Double, Double, Double>>()
        var cursor = 0.0
        for (i in 0 until ne.size - 1) {
            val (an, ae) = ne[i]
            val (bn, be) = ne[i + 1]
            val dn = bn - an
            val de = be - ae
            val len = sqrt(dn * dn + de * de)
            val n = (len / 20.0).toInt().coerceAtLeast(1)
            val from = if (raw.isEmpty()) 0 else 1
            for (k in from..n) {
                val t = k.toDouble() / n
                raw += Triple(an + dn * t, ae + de * t, cursor + len * t)
            }
            cursor += len
        }
        return raw.map { (n, e, d) -> gp(n, e, elev(d)) }
    }

    private fun route(pts: List<GeoPoint>, segs: List<List<GeoPoint>> = listOf(pts)) = RunningRoute(
        "r", "r", pts.first(), pts, 0.0, null, null,
        mode = RunMode.TRAIL, computedAt = 0, segments = segs, travel = TravelMode.WALK, closed = false,
        source = "synthetic", shape = RouteShape.ORDERED, imported = true,
    )

    private fun point(id: String, role: Roadbook.Role, name: String, at: GeoPoint, pause: Long? = null, note: String? = null) =
        Roadbook.Point(id, role, name, at.lat, at.lon, note, pause)

    @Test fun `sortie complete - etapes, pause, horaires, cartes, progression et bilan`() {
        val pts = path(0.0 to 0.0, 4_000.0 to 0.0, 4_000.0 to 2_000.0, 6_000.0 to 2_000.0) { d -> 1_000.0 + d / 10.0 }
        val r = route(pts)
        val before = r.points.size
        var book = OutdoorGuidanceUse.roadbook(r, OutdoorKind.HIKE, "rb")
            .depart(depart)
            .effort(TravelMode.WALK, walk)
            .declare(point("col", Roadbook.Role.STAGE, "Col", gp(4_000.0, 0.0, 1_400.0), note = "repère personnel"))
            .declare(point("pause", Roadbook.Role.PAUSE, "Pause casse-croûte", gp(4_000.0, 2_000.0), pause = 1_200))
            .declare(point("eau", Roadbook.Role.SUPPLY, "Gourde", gp(5_000.0, 2_000.0), note = "bouteille emportée"))
        val off = gp(2_000.0, 450.0)
        book = book.declare(point("hors", Roadbook.Role.CHECKPOINT, "Refuge imaginé", off))
        val sheet = OutdoorGuidanceUse.roadbookSheet(r, book, day)
        assertEquals(before, r.points.size)
        assertEquals(OfflineCoverage.geometryKey(r), sheet.routeKey)
        assertEquals(OfflinePreparation.Trace.ON_DEVICE, sheet.trace)
        assertEquals(OfflinePreparation.MapTiles.NOT_INSTALLED, sheet.mapTiles)
        assertTrue(sheet.mapsFr.contains("géométrie") && sheet.mapsFr.contains("ne prouve pas"))
        assertTrue(sheet.refusedFr.single().contains("Refuge imaginé") && sheet.refusedFr.single().contains("n'est pas un chemin"))
        val hors = sheet.points.first { it.id == "hors" }
        assertEquals(RoadbookSheet.Attach.NOT_ON_TRACE, hors.attach)
        assertNull(hors.alongM)
        assertTrue(hors.personalFr.contains("Aucune ressource"))
        assertTrue(sheet.points.first { it.id == "eau" }.personalFr.contains("bouteille emportée"))
        assertFalse(hors.personalFr.contains("ouvert") || hors.personalFr.contains("vérifié comme"))

        val toCol = sheet.legs.first { it.toId == "col" }
        assertEquals(4_000.0, toCol.distanceM!!, 40.0)
        assertEquals(4_000.0, toCol.cumulativeM!!, 40.0)
        assertEquals(OutingFigures.Kind.JUSTIFIED_ESTIMATE, toCol.ascent.kind)
        assertTrue(toCol.ascent.value!! in 350.0..450.0)
        assertEquals(OutingFigures.Kind.JUSTIFIED_ESTIMATE, toCol.moving.kind)
        assertEquals(4_000.0 / walk + toCol.ascent.value!! * 6.0, toCol.moving.value!!, 80.0)
        assertTrue(toCol.moving.textFr.contains("1 min"))
        assertTrue(toCol.descent.textFr.contains("n'entre pas"))
        assertTrue(toCol.limitsFr.contains("météo"))

        val pause = sheet.points.first { it.id == "pause" }
        assertNotNull(pause.arriveUtcMillis)
        assertEquals(1_200_000L, pause.leaveUtcMillis!! - pause.arriveUtcMillis!!)
        assertTrue(pause.sunlightFr.contains("astronomique") && pause.sunlightFr.contains("ni météo") && pause.sunlightFr.contains("ni sécurité"))

        val longer = book.replace(book.points.first { it.id == "pause" }.copy(pauseSeconds = 2_400))
        val again = OutdoorGuidanceUse.roadbookSheet(r, longer, day)
        val pause2 = again.points.first { it.id == "pause" }
        assertEquals(pause.arriveUtcMillis, pause2.arriveUtcMillis)
        assertEquals(1_200_000L, pause2.leaveUtcMillis!! - pause.leaveUtcMillis!!)
        assertEquals(toCol.distanceM, again.legs.first { it.toId == "col" }.distanceM)
        assertEquals(before, r.points.size)

        val bike = OutdoorGuidanceUse.roadbookSheet(r, book.effort(TravelMode.BIKE, 6.0), day)
        assertTrue(bike.legs.all { it.moving.kind == OutingFigures.Kind.NOT_CALCULABLE && it.moving.value == null })
        assertTrue(bike.legs.first().moving.textFr.contains("vélo"))

        val g = LiveGuidance(r)
        val idx = RouteIndex(r)
        val follow = OutdoorGuidanceUse.roadbookFollow(sheet)
        var t = 5_000_000L
        var along = 0.0
        var last: RoadbookFollow.View? = null
        while (along <= 4_200.0) {
            val p = idx.pointAt(along.coerceAtMost(idx.lengthM))!!.point
            val u = g.feed(LiveGuidance.Fix(p.lat, p.lon, t, 8.0))
            last = follow.observe(u, depart + (along / walk * 1000.0).toLong())
            along += 12.0
            t += 4_000
        }
        val col = last!!.stages.first { it.id == "col" }
        assertEquals(RoadbookFollow.State.REACHED, col.state)
        assertNotNull(col.deltaSeconds)
        assertTrue(last.remainingFr.contains("pas la distance du journal"))
        assertTrue(last.stages.none { it.id == "pause" && it.state == RoadbookFollow.State.REACHED })

        val jumped = last.copy()
        val gapReading = GuidanceMotion(30.0).reading().copy(span = GuidanceMotion.Span.GAP)
        val gap = follow.observe(
            LiveGuidance.Update(
                LiveGuidance.State.ON_ROUTE, 7_500.0, 0.0, 5.0, null, null, null, null,
                0, 0.0, emptyList(), null, gapReading,
            ),
            depart + 20_000_000L,
        )
        assertEquals(RoadbookFollow.State.SKIPPED_UNCONFIRMED, gap.stages.first { it.id == "eau" }.state)
        assertNull(gap.stages.first { it.id == "eau" }.observedAtMs)
        assertTrue(gap.stages.first { it.id == "eau" }.textFr.contains("n'est pas inventé"))
        assertEquals(RoadbookFollow.State.REACHED, gap.stages.first { it.id == "col" }.state)
        assertTrue(gap.balanceFr.contains("journal"))
        assertFalse(jumped.stages.first { it.id == "eau" }.state == RoadbookFollow.State.REACHED)

        val snap = follow.snapshot()
        val restored = OutdoorGuidanceUse.roadbookFollow(sheet)
        restored.restore(snap)
        val quiet = restored.view()
        assertEquals(RoadbookFollow.State.REACHED, quiet.stages.first { it.id == "col" }.state)
        assertEquals(RoadbookFollow.State.SKIPPED_UNCONFIRMED, quiet.stages.first { it.id == "eau" }.state)
        assertTrue(quiet.stages.none { it.state == RoadbookFollow.State.REACHED && it.id == "pause" })
    }

    @Test fun `relief absent et ordre inverse - pas de duree de montagne ni de raccord`() {
        val pts = (0..60).map { gp(it * 500.0, 0.0) }
        val r = route(pts)
        val book = OutdoorGuidanceUse.roadbook(r, OutdoorKind.LONG_DISTANCE)
            .effort(TravelMode.WALK, walk)
            .declare(point("mi", Roadbook.Role.STAGE, "Mi-parcours", gp(15_000.0, 0.0)))
        val sheet = OutdoorGuidanceUse.roadbookSheet(r, book, day)
        val leg = sheet.legs.first { it.toId == "mi" }
        assertEquals(15_000.0, leg.distanceM!!, 30.0)
        assertEquals(OutingFigures.Kind.NOT_CALCULABLE, leg.moving.kind)
        assertNull(leg.moving.value)
        assertTrue(leg.moving.textFr.contains("plat") && leg.moving.textFr.contains("montagne"))
        assertTrue(sheet.points.first { it.id == "mi" }.sunlightFr.contains("ne sont pas conclus"))

        val reversed = OutdoorGuidanceUse.roadbook(r, OutdoorKind.HIKE)
            .declare(point("loin", Roadbook.Role.STAGE, "Loin", gp(20_000.0, 0.0)))
            .declare(point("pres", Roadbook.Role.CHECKPOINT, "Près", gp(2_000.0, 0.0)))
        val bad = OutdoorGuidanceUse.roadbookSheet(r, reversed, day)
        val back = bad.legs.first { it.toId == "pres" }
        assertNull(back.distanceM)
        assertTrue(back.limitsFr.contains("ordre") || bad.points.first { it.id == "pres" }.attachFr.contains("ordre"))
    }

    @Test fun `plan a troncons separes - le trou n'est pas une ligne droite`() {
        val a = path(0.0 to 0.0, 1_000.0 to 0.0)
        val b = path(1_400.0 to 0.0, 2_200.0 to 0.0)
        val plan = CoursePlan("p", "p", OutdoorKind.HIKE, listOf(Stage("a", StageRole.LINK, a), Stage("b", StageRole.LINK, b)))
        val opened = OutdoorGuidanceUse.roadbook(plan)
        assertNotNull(opened)
        val (route, book) = opened!!
        val withHole = book.declare(point("trou", Roadbook.Role.SUPPLY, "Source", gp(1_200.0, 0.0)))
        val sheet = OutdoorGuidanceUse.roadbookSheet(route, withHole, day)
        val hole = sheet.points.first { it.id == "trou" }
        assertEquals(RoadbookSheet.Attach.NOT_ON_TRACE, hole.attach)
        assertTrue(sheet.legs.filter { it.fromId == "trou" || it.toId == "trou" }.all { it.distanceM == null })
        assertEquals(2, plan.stages.size)
        assertEquals(a.size, plan.stages[0].geometry.size)
    }

    @Test fun `reprise - etat confirme sans coordonnee et sans evenement invente`() {
        val pts = path(0.0 to 0.0, 2_000.0 to 0.0) { d -> 100.0 + d / 20.0 }
        val r = route(pts)
        val book = OutdoorGuidanceUse.roadbook(r, OutdoorKind.HIKE, "rb").depart(depart).effort(TravelMode.WALK, walk)
            .declare(point("col", Roadbook.Role.STAGE, "Col", gp(1_000.0, 0.0)))
        val sheet = OutdoorGuidanceUse.roadbookSheet(r, book, day)
        val g = LiveGuidance(r)
        val idx = RouteIndex(r)
        val follow = OutdoorGuidanceUse.roadbookFollow(sheet)
        var t = 5_000_000L
        var along = 0.0
        while (along <= 1_100.0) {
            val p = idx.pointAt(along.coerceAtMost(idx.lengthM))!!.point
            follow.observe(g.feed(LiveGuidance.Fix(p.lat, p.lon, t, 8.0)), depart + 60_000L)
            along += 12.0
            t += 4_000
        }
        val before = follow.view()
        assertEquals(RoadbookFollow.State.REACHED, before.stages.first { it.id == "col" }.state)
        val dir = Files.createTempDirectory("rb").toFile()
        val store = ResumeSnapshotStore(dir, clock = { Instant.parse("2026-10-18T12:00:00Z") })
        store.save(
            LiveGuidance.Snapshot(r.id, 1_100.0, LiveGuidance.State.ON_ROUTE, 0L, 0.0, null, emptySet()),
            roadbook = follow.snapshot(),
        )
        val txt = File(dir, "resume.json").readText()
        assertFalse(Regex("\"(lat|lon)\"").containsMatchIn(txt) || txt.contains("44.6"))
        val loaded = store.loadRoadbook()
        assertNotNull(loaded)
        val restored = OutdoorGuidanceUse.roadbookFollow(sheet)
        restored.restore(loaded!!)
        val quiet = restored.view()
        assertEquals(RoadbookFollow.State.REACHED, quiet.stages.first { it.id == "col" }.state)
        assertEquals(before.stages.first { it.id == "col" }.observedAtMs, quiet.stages.first { it.id == "col" }.observedAtMs)
        assertEquals(RoadbookFollow.State.AHEAD, quiet.stages.first { it.id == "trace-finish" }.state)
        assertNull(store.loadRoadbook()?.reached?.get("trace-finish"))
    }
}
