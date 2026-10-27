package com.programmesport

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

/**
 * Géométries synthétiques, sauf mention. Pas une qualification Galaxy.
 */
class AtlasRibbonFeedTest {
    private val origin = GeoPoint(45.9, 6.12)
    private val relief = IgnRelief.SOURCE_FR
    private val denial = "Relief synthétique de test. Pas une source IGN."

    @Test fun aFinishedChoiceKeepsMeasuredDistanceAndDoesNotInventGeometry() {
        val route = loop("choisie", 12_000.0, 500.0, "sentier")
        val publication = choose(route)
        val before = route.points
        val feed = AtlasRibbonFeed.ofPublication(publication, relief)
        assertSame(before, feed.points)
        assertEquals(before.size, feed.points.size)
        assertTrue(feed.searchFinished)
        assertEquals("choisie", feed.chosenId)
        assertEquals(AtlasRibbonFeed.Selection.CHOSEN, feed.selection)
        assertTrue(feed.alternativeIds.isEmpty())
        assertTrue(feed.completeItinerary)
        assertTrue(feed.reading.routeM > 10_000.0)
        assertTrue(feed.reading.segments.isNotEmpty())
        assertTrue(feed.reading.segments.all { it.gradePercent != null })
        assertEquals(AtlasRibbonFeed.FollowVerdict.INSUFFICIENT, feed.reading.verdict)
        assertTrue(feed.missing.any { it.contains("Pas de trace observée") })
        assertNull(feed.observedSeconds)
        assertTrue(feed.estimatedSeconds != null)
        assertTrue(feed.estimateFormulaFr!!.contains("pas une mesure") || feed.estimateFormulaFr.contains("Estimation"))
        assertFalse(feed.geometryInvented)
        assertFalse(feed.writesJournal)
    }

    @Test fun anUnfinishedOrCancelledSearchIsNotACompleteItinerary() {
        val route = loop("tard", 12_000.0, 500.0, "sentier")
        val desk = AtlasRun.Desk()
        val opened = desk.open(intent(), AtlasChoice.GeometryOrigin.SYNTHETIC, relief)
        val partial = desk.receive(opened.id, AtlasRun.Reply(routes = listOf(route), partial = true))
        val mid = AtlasRibbonFeed.ofPublication(partial.publication, relief)
        assertFalse(mid.searchFinished)
        assertFalse(mid.completeItinerary)
        assertTrue(mid.reading.notesFr.any { it.contains("non terminée") })
        assertSame(route.points, mid.points)
        val cancelled = desk.cancel(opened.id)!!
        val feed = AtlasRibbonFeed.ofPublication(cancelled, relief)
        assertEquals(AtlasRun.Phase.CANCELLED, feed.searchPhase)
        assertFalse(feed.completeItinerary)
        assertTrue(feed.reading.notesFr.any { it.contains("annulée") })
        assertEquals(route.points.size, feed.points.size)
    }

    @Test fun anOlderPublicationDoesNotBecomeTheFinishedRibbon() {
        val older = loop("ancienne", 12_000.0, 500.0, "sentier")
        val newer = loop("récente", 12_000.0, 480.0, "sentier", bearing = 30.0)
        val desk = AtlasRun.Desk()
        val first = desk.open(intent(), AtlasChoice.GeometryOrigin.SYNTHETIC, relief)
        desk.receive(first.id, AtlasRun.Reply(routes = listOf(older), partial = true))
        val second = desk.open(intent(), AtlasChoice.GeometryOrigin.SYNTHETIC, relief)
        val late = desk.receive(first.id, AtlasRun.Reply(routes = listOf(older), stop = RouteVariantSearch.Stop.COMPLETE))
        assertFalse(late.accepted)
        val current = desk.receive(second.id, AtlasRun.Reply(routes = listOf(newer), stop = RouteVariantSearch.Stop.COMPLETE))
        val stale = AtlasRibbonFeed.of(older, relief, late.publication)
        val live = AtlasRibbonFeed.ofPublication(current.publication, relief)
        assertTrue(stale.reading.notesFr.any { it.contains("remplacée") } || !stale.completeItinerary)
        assertEquals("récente", live.routeId)
        assertFalse(live.points.any { it == older.points[older.points.lastIndex] && older.points[older.points.lastIndex] != newer.points[newer.points.lastIndex] })
    }

    @Test fun aGapAndARestrictionAreNotCompleted() {
        val first = outAndBack(origin, 4_000.0, 40.0, steps = 40)
        val second = outAndBack(RouteMath.destination(first.last(), 80.0, 40.0), 4_000.0, 40.0, steps = 40, bearing = 40.0)
        val gapped = route("trou", first + second, "chemin", segments = listOf(first, second))
        val gap = AtlasRibbonFeed.of(gapped, relief)
        assertSame(gapped.points, gap.points)
        assertEquals(gapped.points.size, gap.points.size)
        assertFalse(gap.completeItinerary)
        assertTrue(gap.missing.any { it.contains("séparés") || it.contains("liaison") })
        val blocked = loop("privé", 12_000.0, 400.0, "sentier", access = "restreint")
        val refused = AtlasRibbonFeed.of(blocked, relief)
        assertTrue(refused.restrictedM > 0.0)
        assertFalse(refused.completeItinerary)
        assertTrue(refused.missing.any { it.contains("restreint") })
        assertTrue(refused.reading.notesFr.any { it.contains("disponible") })
    }

    @Test fun aFileDoesNotJustifyGradeAndARealPhraseDoes() {
        val route = loop("pente", 8_000.0, 300.0, "sentier")
        val file = AtlasRibbonFeed.of(route, "sortie.gpx")
        assertFalse(file.provenanceEstablished)
        assertTrue(file.reading.segments.all { it.gradePercent == null })
        assertTrue(file.missing.any { it.contains("Altitude") })
        val known = AtlasRibbonFeed.of(route, relief)
        assertTrue(known.provenanceEstablished)
        assertTrue(known.reading.segments.any { it.gradePercent != null })
        val denied = AtlasRibbonFeed.of(route, denial)
        assertFalse(denied.provenanceEstablished)
        assertTrue(denied.reading.segments.all { it.gradePercent == null })
        val declared = AtlasRibbonFeed.of(route, "altitude barométrique de l'enregistrement")
        assertFalse(declared.provenanceEstablished)
        val noted = route.copy(notes = listOf(IgnRelief.PROFILE_NOTE_FR))
        val fromNote = AtlasRibbonFeed.of(noted, "sortie.gpx")
        assertTrue(fromNote.provenanceEstablished)
        assertEquals(IgnRelief.SOURCE_FR, fromNote.provenanceFr)
    }

    @Test fun severalReceivedRoutesStayAPreviewUntilOneIsChosen() {
        val north = loop("nord", 12_000.0, 500.0, "sentier")
        val east = loop("est", 12_000.0, 480.0, "sentier", bearing = 40.0)
        val publication = AtlasRun.Desk().pursue(intent(), AtlasChoice.GeometryOrigin.SYNTHETIC, relief) {
            AtlasRun.Reply(routes = listOf(north, east), stop = RouteVariantSearch.Stop.COMPLETE)
        }
        val feed = AtlasRibbonFeed.ofPublication(publication, denial)
        assertTrue(feed.points == north.points || feed.points == east.points)
        assertEquals(feed.points.size, if (feed.routeId == north.id) north.points.size else east.points.size)
        assertFalse(feed.points.size == north.points.size + east.points.size)
        if (publication.selectedId == null) {
            assertEquals(AtlasRibbonFeed.Selection.PREVIEW, feed.selection)
            assertFalse(feed.completeItinerary)
            assertNull(feed.chosenId)
            assertTrue(feed.reading.notesFr.any { it.contains("Aperçu") })
            assertEquals(1, feed.alternativeIds.size)
        } else {
            assertEquals(publication.selectedId, feed.routeId)
            assertEquals(AtlasRibbonFeed.Selection.CHOSEN, feed.selection)
            assertTrue(feed.alternativeIds.single() != feed.routeId)
        }
        val missing = publication.copy(selectedId = "absent", finished = true, phase = AtlasRun.Phase.PUBLISHED)
        val none = AtlasRibbonFeed.ofPublication(missing, relief)
        assertTrue(none.points.isEmpty())
        assertEquals(AtlasRibbonFeed.Selection.NONE, none.selection)
        assertFalse(none.completeItinerary)
        assertTrue(none.reading.notesFr.any { it.contains("absent") })
        assertTrue(none.alternativeIds.contains(north.id))
    }

    @Test fun aRecordedProviderFixtureIsNotRedrawnAndHasNoInventedSlope() {
        val text = javaClass.getResourceAsStream("/ign-public-loop.json")!!.bufferedReader().readText()
        val start = GeoPoint(48.867478, 2.363498)
        val request = RouteRequest(start, distanceM = 2500.0, seed = 8)
        val parsed = RouteMath.parseRoute(text, request, 1_700_000_000_000)
        val publication = AtlasRun.Desk().pursue(
            AtlasChoice.Intention(AtlasChoice.Discipline.ROAD_RUN, start, distanceM = 2500.0),
            AtlasChoice.GeometryOrigin.RECORDED_PROVIDER_FIXTURE,
            null,
        ) { AtlasRun.Reply(routes = listOf(parsed), stop = RouteVariantSearch.Stop.COMPLETE) }
        val feed = AtlasRibbonFeed.ofPublication(publication, null)
        assertSame(parsed.points, feed.points)
        assertFalse(feed.geometryInvented)
        assertFalse(feed.provenanceEstablished)
        assertTrue(feed.reading.segments.all { it.gradePercent == null })
        if (publication.selectedId == null) {
            assertEquals(AtlasRibbonFeed.Selection.PREVIEW, feed.selection)
            assertFalse(feed.completeItinerary)
        } else {
            assertEquals(AtlasRibbonFeed.Selection.CHOSEN, feed.selection)
            assertEquals(parsed.id, feed.routeId)
        }
    }

    @Test fun theGhostUsesThePreviousOutingAndDoesNotInventADeltaOffThePath() {
        val points = line(80, 40.0, 1.5)
        val route = route("suivi", points, "sentier")
        val live = trace("aujourd'hui", points, stepMs = 5_000)
        val previous = trace("hier", points, stepMs = 7_000, start = 1_600_000_000_000)
        val feed = AtlasRibbonFeed.of(
            route, relief, live = live.summary, liveMarks = live.marks,
            previous = previous.summary, previousMarks = previous.marks,
        )
        assertEquals("hier", feed.reading.ghost!!.referenceFr)
        if (feed.reading.ghost.kind != AtlasRibbonFeed.GhostKind.TIME_DELTA) {
            assertNull(feed.reading.ghost.deltaSeconds)
        }
        assertTrue(feed.observedSeconds == null || feed.estimatedSeconds == null || feed.observedSeconds != feed.estimatedSeconds.toInt())
        assertTrue(feed.reading.verdict == AtlasRibbonFeed.FollowVerdict.SAME_DIRECTION || feed.reading.followedM > 0.0)
        val aside = trace("ailleurs", line(80, 40.0, 0.2, GeoPoint(48.8, 2.3, 40.0)), stepMs = 5_000)
        val offStarted = System.nanoTime()
        val other = AtlasRibbonFeed.of(
            route, relief, live = live.summary, liveMarks = live.marks,
            previous = aside.summary, previousMarks = aside.marks,
        )
        val offMs = (System.nanoTime() - offStarted) / 1_000_000
        println("P9 RUBAN fantôme hors chemin ${offMs} ms (hôte, pas S21+)")
        assertTrue("fantôme hors chemin ${offMs} ms", offMs < 2_000)
        assertEquals("ailleurs", other.reading.ghost!!.referenceFr)
        assertNull(other.reading.ghost.deltaSeconds)
        assertTrue(other.unmatchedSegmentIds.isNotEmpty() || other.reading.ghost.kind != AtlasRibbonFeed.GhostKind.TIME_DELTA)
    }

    @Test fun providerAbsenceDoesNotDrawARoute() {
        val publication = AtlasRun.Desk().pursue(intent(), AtlasChoice.GeometryOrigin.SYNTHETIC, relief) {
            throw java.io.IOException("service indisponible")
        }
        val feed = AtlasRibbonFeed.ofPublication(publication, relief)
        assertTrue(feed.points.isEmpty())
        assertFalse(feed.completeItinerary)
        assertEquals(AtlasRibbonFeed.FollowVerdict.INSUFFICIENT, feed.reading.verdict)
        assertTrue(feed.reading.segments.isEmpty())
        assertTrue(feed.reading.notesFr.any { it.contains("Aucun itinéraire") || it.contains("indisponible") || it.contains("interrom") })
    }

    @Test fun twentyThousandPointsStayTheSameGeometryOnASecondReading() {
        val points = line(19_999)
        assertEquals(20_000, points.size)
        val route = route("longue", points, "sentier").copy(distanceM = points.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) })
        val samples = points.filterIndexed { index, _ -> index % 10 == 0 }
        val live = trace("suivi-long", samples, stepMs = 2_000)
        val started = System.nanoTime()
        val first = AtlasRibbonFeed.of(route, relief, live = live.summary, liveMarks = live.marks)
        val once = System.nanoTime() - started
        val againAt = System.nanoTime()
        val second = AtlasRibbonFeed.of(route, relief, live = live.summary, liveMarks = live.marks)
        val twice = System.nanoTime() - againAt
        assertSame(points, first.points)
        assertEquals(points.size, second.points.size)
        assertEquals(first.reading.segments.map { it.id }, second.reading.segments.map { it.id })
        assertEquals(first.measuredDistanceM, second.measuredDistanceM, 0.1)
        assertFalse(first.geometryInvented)
        val runtime = Runtime.getRuntime()
        println(
            "P9 RUBAN hôte (pas S21+) points=20000 échantillons=${samples.size} " +
                "première=${once / 1_000_000} ms seconde=${twice / 1_000_000} ms " +
                "tronçons=${first.reading.segments.size} tas=${runtime.totalMemory() - runtime.freeMemory()}",
        )
        assertTrue("première lecture ${once / 1_000_000} ms", once < 15_000_000_000L)
        assertTrue("seconde lecture ${twice / 1_000_000} ms", twice < 15_000_000_000L)
    }

    private fun choose(route: RunningRoute): AtlasRun.Publication {
        val publication = AtlasRun.Desk().pursue(intent(), AtlasChoice.GeometryOrigin.SYNTHETIC, relief) {
            AtlasRun.Reply(routes = listOf(route), stop = RouteVariantSearch.Stop.COMPLETE)
        }
        assertEquals(route.id, publication.selectedId)
        return publication
    }

    private fun intent() = AtlasChoice.Intention(
        discipline = AtlasChoice.Discipline.TRAIL,
        origin = origin,
        distanceM = 12_000.0,
        surfaceWish = AtlasChoice.SurfaceWish.PATHS,
        wantsMoreClimb = true,
    )

    private fun loop(
        id: String,
        distanceM: Double,
        ascentM: Double?,
        nature: String,
        bearing: Double = 0.0,
        access: String? = null,
    ) = route(id, outAndBack(origin, distanceM, ascentM, bearing = bearing), nature, access)

    private fun route(
        id: String,
        points: List<GeoPoint>,
        nature: String,
        access: String? = null,
        segments: List<List<GeoPoint>> = emptyList(),
    ): RunningRoute {
        val measured = points.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) }
        return RunningRoute(
            id = id,
            name = id,
            origin = points.first(),
            points = points,
            distanceM = measured,
            requestedDistanceM = null,
            durationEstimateSeconds = null,
            ascentM = null,
            mode = RunMode.TRAIL,
            source = "géométrie synthétique de test",
            computedAt = 0L,
            travel = TravelMode.RUN,
            closed = points.size >= 2 && RouteMath.distance(points.first(), points.last()) <= 30.0,
            shape = RouteShape.GENERATED_LOOP,
            terrain = listOf(RouteTerrain(nature, measured, access)),
            segments = segments,
        )
    }

    private fun outAndBack(
        from: GeoPoint,
        distanceM: Double,
        ascentM: Double?,
        steps: Int = 80,
        bearing: Double = 0.0,
    ): List<GeoPoint> {
        val half = steps / 2
        val step = (distanceM / 2.0) / half
        val going = (0..half).map { index ->
            val elevation = ascentM?.let { 200.0 + it * index / half }
            RouteMath.destination(from, step * index, bearing).copy(elevation = elevation)
        }
        return going + (half - 1 downTo 0).map { going[it] }
    }

    private fun line(steps: Int, stepM: Double = 3.0, rise: Double = 0.02, start: GeoPoint = GeoPoint(45.0, 6.0, 200.0)): List<GeoPoint> {
        val points = ArrayList<GeoPoint>(steps + 1)
        var here = start
        points += here
        repeat(steps) {
            here = RouteMath.destination(here, stepM, 90.0).copy(elevation = here.elevation!! + rise)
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
            RecordingSummary(
                id, OutdoorKind.TRAIL, RecorderPhase.STOPPED, distance, elapsed, elapsed,
                null, null, null, null, null, false, samples,
            ),
            listOf(OutingMark(OutingMarkKind.START, start), OutingMark(OutingMarkKind.STOP, samples.last().timeMs)),
        )
    }
}
