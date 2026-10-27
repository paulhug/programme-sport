package com.programmesport.experience.outdoor

import com.programmesport.AtlasChoice
import com.programmesport.AtlasRibbonFeed
import com.programmesport.AtlasRun
import com.programmesport.GeoPoint
import com.programmesport.IgnRelief
import com.programmesport.RouteMath
import com.programmesport.RouteShape
import com.programmesport.RouteTerrain
import com.programmesport.RouteVariantSearch
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.outing.GpsSample
import com.programmesport.outing.OutdoorKind
import com.programmesport.outing.OutingMark
import com.programmesport.outing.OutingMarkKind
import com.programmesport.outing.RecorderPhase
import com.programmesport.outing.RecordingSummary
import com.programmesport.outing.SampleUse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Le ruban affiché, pas un second moteur. Géométries synthétiques. Pas une qualification téléphone. */
class AtlasJourneyReadingTest {
    private val origin = GeoPoint(45.9, 6.12)
    private val relief = IgnRelief.SOURCE_FR
    private val denial = "Relief synthétique de test. Pas une source IGN."

    @Test fun aPreviewOnTheMapIsNotCalledChosenAndKeepsTheReceivedGeometry() {
        val north = loop("nord")
        val east = loop("est", bearing = 40.0)
        val publication = AtlasRun.Desk().pursue(intent(), AtlasChoice.GeometryOrigin.SYNTHETIC, denial) {
            AtlasRun.Reply(routes = listOf(north, east), stop = RouteVariantSearch.Stop.COMPLETE)
        }
        val shown = if (publication.selectedId == east.id) east else north
        val other = if (shown.id == north.id) east else north
        val reading = AtlasJourneyReading.read(shown, publication, null, emptyList(), null, emptyList(), 0L, onMap = true)
        val aside = AtlasJourneyReading.read(other, publication, null, emptyList(), null, emptyList(), 0L, onMap = true)
        val feed = AtlasRibbonFeed.of(shown, denial, publication)
        assertSame(shown.points, feed.points)
        assertEquals(feed.measuredDistanceM, reading.routeM, 0.1)
        assertTrue(reading.segments.all { it.gradePercent == null })
        assertTrue(aside.segments.all { it.gradePercent == null })
        if (publication.selectedId == null) {
            assertTrue(reading.notesFr.any { it.contains("Aperçu") })
            assertTrue(reading.notesFr.any { it.contains("ne le publie pas comme un itinéraire complet") })
            assertFalse(reading.notesFr.any { it.contains("retenu par l'analyse") })
            assertFalse(aside.notesFr.any { it.contains("retenu par l'analyse") })
        } else {
            assertEquals(publication.selectedId, shown.id)
            assertTrue(reading.notesFr.any { it.contains("retenu par l'analyse") })
            assertFalse(aside.notesFr.any { it.contains("retenu par l'analyse") })
            assertTrue(aside.notesFr.any { it.contains("Aperçu") || it.contains("n'est pas celui") })
        }
        assertEquals(FollowVerdict.INSUFFICIENT, reading.verdict)
    }

    @Test fun anEstablishedNoteShowsSlopeButAFileNameAndADenialDoNot() {
        val route = loop("pente").copy(distanceM = 1.0)
        val file = AtlasJourneyReading.read(route, null, null, emptyList(), null, emptyList(), 0L, onMap = true)
        assertTrue(file.routeM > 100.0)
        assertTrue(file.notesFr.any { it.contains("Distance mesurée") })
        assertTrue(file.segments.all { it.gradePercent == null })
        assertTrue(file.notesFr.any { it.contains("n'est pas un choix d'analyse") })
        assertFalse(file.notesFr.any { it.contains("retenu par l'analyse") })
        val denied = AtlasJourneyReading.read(route, publication(route, denial), null, emptyList(), null, emptyList(), 0L, onMap = true)
        assertTrue(denied.segments.all { it.gradePercent == null })
        val noted = route.copy(notes = listOf(IgnRelief.PROFILE_NOTE_FR))
        val known = AtlasJourneyReading.read(noted, null, null, emptyList(), null, emptyList(), 0L, onMap = true)
        assertTrue(known.segments.any { it.gradePercent != null })
        assertFalse(known.notesFr.any { it.contains("retenu par l'analyse") })
    }

    @Test fun aTraceFromAnotherRouteIsIgnoredAndARealTraceKeepsItsName() {
        val points = line(80, GeoPoint(45.0, 6.0, 200.0))
        val route = route("suivi", points)
        val live = trace("aujourd'hui", points, 5_000)
        val foreign = AtlasJourneyReading.read(
            route, null, live.summary, live.marks, null, emptyList(), 1_700_000_100_000,
            "Aujourd'hui", null, liveRouteId = "autre", onMap = true,
        )
        assertEquals(0.0, foreign.followedM, 0.0)
        assertEquals(FollowVerdict.INSUFFICIENT, foreign.verdict)
        assertTrue(foreign.notesFr.none { it.startsWith("Trace :") })
        val previous = trace("hier", points, 7_000, start = 1_600_000_000_000)
        val linked = AtlasJourneyReading.read(
            route, publication(route, relief), live.summary, live.marks, previous.summary, previous.marks,
            1_700_000_100_000, "Aujourd'hui", "Hier", route.id, route.id, true,
        )
        assertTrue(linked.notesFr.any { it == "Trace : Aujourd'hui · aujourd'hui" })
        assertEquals(FollowVerdict.SAME_DIRECTION, linked.verdict)
        assertTrue(linked.followedM > 0.0)
        assertTrue(linked.activeSeconds != null && linked.activeSeconds > 0)
        assertEquals("Hier · hier", linked.ghost!!.referenceFr)
        val aside = trace("ailleurs", line(40, GeoPoint(48.8, 2.3, 40.0)), 5_000)
        val off = AtlasJourneyReading.read(
            route, null, live.summary, live.marks, aside.summary, aside.marks, 1_700_000_100_000,
            "Aujourd'hui", "Ailleurs", route.id, route.id, true,
        )
        assertEquals("Ailleurs · ailleurs", off.ghost!!.referenceFr)
        assertNull(off.ghost.deltaSeconds)
        assertTrue(off.notesFr.none { it.contains("heure d'arrivée") })
    }

    @Test fun aCancelledSearchStaysReadableAndDoesNotBecomeTheChoice() {
        val route = loop("tard")
        val desk = AtlasRun.Desk()
        val opened = desk.open(intent(), AtlasChoice.GeometryOrigin.SYNTHETIC, relief)
        desk.receive(opened.id, AtlasRun.Reply(routes = listOf(route), partial = true))
        val cancelled = desk.cancel(opened.id)!!
        val reading = AtlasJourneyReading.read(route, cancelled, null, emptyList(), null, emptyList(), 0L, onMap = true)
        assertTrue(reading.notesFr.any { it.contains("annulée") })
        assertTrue(reading.notesFr.any { it.contains("non terminée") || it.contains("Aperçu") || it.contains("ne le publie pas") })
        assertFalse(reading.notesFr.any { it.contains("retenu par l'analyse") })
        assertEquals(FollowVerdict.INSUFFICIENT, reading.verdict)
        assertTrue(reading.routeM > 0.0)
    }

    private fun publication(route: RunningRoute, elevation: String?) =
        AtlasRun.Desk().pursue(intent(), AtlasChoice.GeometryOrigin.SYNTHETIC, elevation) {
            AtlasRun.Reply(routes = listOf(route), stop = RouteVariantSearch.Stop.COMPLETE)
        }

    private fun intent() = AtlasChoice.Intention(
        discipline = AtlasChoice.Discipline.TRAIL,
        origin = origin,
        distanceM = 12_000.0,
        surfaceWish = AtlasChoice.SurfaceWish.PATHS,
        wantsMoreClimb = true,
    )

    private fun loop(id: String, bearing: Double = 0.0) =
        route(id, outAndBack(origin, 12_000.0, 500.0, bearing))

    private fun route(id: String, points: List<GeoPoint>) = RunningRoute(
        id = id,
        name = id,
        origin = points.first(),
        points = points,
        distanceM = points.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) },
        requestedDistanceM = null,
        durationEstimateSeconds = null,
        mode = RunMode.TRAIL,
        source = "géométrie synthétique de test",
        computedAt = 0L,
        travel = TravelMode.RUN,
        closed = true,
        shape = RouteShape.GENERATED_LOOP,
        terrain = listOf(RouteTerrain("sentier", 1.0, null)),
    )

    private fun outAndBack(from: GeoPoint, distanceM: Double, ascentM: Double, bearing: Double): List<GeoPoint> {
        val half = 40
        val step = (distanceM / 2.0) / half
        val going = (0..half).map { index ->
            RouteMath.destination(from, step * index, bearing).copy(elevation = 200.0 + ascentM * index / half)
        }
        return going + (half - 1 downTo 0).map { going[it] }
    }

    private fun line(steps: Int, start: GeoPoint): List<GeoPoint> {
        val points = ArrayList<GeoPoint>(steps + 1)
        var here = start
        points += here
        repeat(steps) {
            here = RouteMath.destination(here, 40.0, 90.0).copy(elevation = (here.elevation ?: 40.0) + 1.5)
            points += here
        }
        return points
    }

    private data class Trace(val summary: RecordingSummary, val marks: List<OutingMark>)

    private fun trace(id: String, points: List<GeoPoint>, stepMs: Long, start: Long = 1_700_000_000_000): Trace {
        var distance = 0.0
        val samples = points.mapIndexed { index, point ->
            if (index > 0) distance += RouteMath.distance(points[index - 1], point)
            GpsSample(point.lat, point.lon, start + index * stepMs, 5.0, point.elevation, SampleUse.ACCEPTED)
        }
        val elapsed = samples.last().timeMs - start
        return Trace(
            RecordingSummary(id, OutdoorKind.TRAIL, RecorderPhase.STOPPED, distance, elapsed, elapsed, null, null, null, null, null, false, samples),
            listOf(OutingMark(OutingMarkKind.START, start), OutingMark(OutingMarkKind.STOP, samples.last().timeMs)),
        )
    }
}
