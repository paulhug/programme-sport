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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Traces synthétiques seulement. Les temps mesurés ici ne sont pas des performances de terrain.
 * La référence est le balayage complet : l'index doit choisir le même segment.
 */
class AtlasLongTraceTest {
    private val relief = "Relief synthétique de test. Pas une source IGN."

    private fun east(origin: GeoPoint, metres: Double) = RouteMath.destination(origin, metres, 90.0)

    private fun line(steps: Int, stepM: Double, rise: Double, start: GeoPoint = GeoPoint(45.0, 6.0, 200.0)): List<GeoPoint> {
        val points = ArrayList<GeoPoint>(steps + 1)
        var here = start
        points += here
        repeat(steps) {
            here = east(here, stepM).copy(elevation = (here.elevation ?: 0.0) + rise)
            points += here
        }
        return points
    }

    private fun square(stepsPerSide: Int, stepM: Double): List<GeoPoint> {
        val bearings = doubleArrayOf(90.0, 0.0, 270.0, 180.0)
        val points = ArrayList<GeoPoint>(stepsPerSide * 4 + 1)
        var here = GeoPoint(45.2, 6.2, 400.0)
        points += here
        for (bearing in bearings) {
            repeat(stepsPerSide) {
                here = RouteMath.destination(here, stepM, bearing).copy(elevation = 400.0)
                points += here
            }
        }
        return points
    }

    private fun trace(id: String, points: List<GeoPoint>, start: Long = 1_700_000_000_000, stepMs: Long = 2_000): Pair<RecordingSummary, List<OutingMark>> {
        var distance = 0.0
        val samples = points.mapIndexed { index, point ->
            if (index > 0) distance += RouteMath.distance(points[index - 1], point)
            GpsSample(point.lat, point.lon, start + index * stepMs, 5.0, point.elevation, SampleUse.ACCEPTED)
        }
        val elapsed = samples.last().timeMs - start
        val summary = RecordingSummary(
            id, OutdoorKind.RUN, RecorderPhase.STOPPED, distance, elapsed, elapsed,
            null, null, null, null, null, points.any { it.elevation == null }, samples,
        )
        val marks = listOf(OutingMark(OutingMarkKind.START, start), OutingMark(OutingMarkKind.STOP, samples.last().timeMs))
        return summary to marks
    }

    private fun queries(points: List<GeoPoint>): List<GeoPoint> {
        val out = ArrayList<GeoPoint>(points.size * 2)
        out += points
        points.forEachIndexed { index, point ->
            if (index % 7 == 0) out += RouteMath.destination(point, 12.0, 0.0)
            if (index % 11 == 0) out += RouteMath.destination(point, 70.0, 180.0)
        }
        return out
    }

    private fun assertEquivalent(points: List<GeoPoint>, sampleEvery: Int = 1) {
        val index = AtlasSpatial.build(points)
        val asked = queries(points).filterIndexed { i, _ -> i % sampleEvery == 0 }
        for (point in asked) {
            val fast = index.locate(point, AtlasFollow.CORRIDOR_M, 30.0)
            val slow = index.locateExhaustive(point, AtlasFollow.CORRIDOR_M, 30.0)
            assertEquals(slow?.segmentIndex, fast?.segmentIndex)
            assertEquals(slow?.ambiguous, fast?.ambiguous)
            if (slow != null && fast != null) {
                assertEquals(slow.alongM, fast.alongM, 1e-4)
                assertEquals(slow.lateral, fast.lateral, 1e-4)
            }
        }
    }

    @Test fun indexedLocateMatchesTheExhaustiveReference() {
        assertEquivalent(line(40, 25.0, 0.5))
        assertEquivalent(line(80, 25.0, 0.0) + line(80, 25.0, 0.0, line(80, 25.0, 0.0).last()).asReversed().drop(1))
        assertEquivalent(square(15, 30.0))
        val cross = line(30, 20.0, 0.0) + square(8, 20.0).drop(1)
        assertEquivalent(cross)
        assertEquivalent(line(200, 15.0, 0.2), sampleEvery = 3)
        val near = line(40, 25.0, 0.5)
        val far = RouteMath.destination(near.first(), 180_000.0, 270.0)
        val index = AtlasSpatial.build(near)
        val fast = index.locate(far, AtlasFollow.CORRIDOR_M, 30.0)
        val slow = index.locateExhaustive(far, AtlasFollow.CORRIDOR_M, 30.0)
        assertEquals(slow?.segmentIndex, fast?.segmentIndex)
        assertEquals(slow?.ambiguous, fast?.ambiguous)
        if (slow != null && fast != null) {
            assertEquals(slow.alongM, fast.alongM, 1e-4)
            assertEquals(slow.lateral, fast.lateral, 1e-4)
            assertTrue(fast.lateral > AtlasFollow.CORRIDOR_M)
        }
    }

    @Test fun followDecisionsMatchTheReferenceEngine() {
        val shapes = listOf(line(60, 20.0, 1.0), square(10, 25.0))
        for (points in shapes) {
            val (summary, marks) = trace("cmp", points)
            val indexed = AtlasFollow.compare(points, summary, marks, locateMode = AtlasFollow.LocateMode.INDEXED)
            val scanned = AtlasFollow.compare(points, summary, marks, locateMode = AtlasFollow.LocateMode.EXHAUSTIVE)
            assertEquals(scanned.verdict, indexed.verdict)
            assertEquals(scanned.passage, indexed.passage)
            assertEquals(scanned.followedM, indexed.followedM, 0.01)
            assertEquals(scanned.reversedM, indexed.reversedM, 0.01)
            assertEquals(scanned.activeSeconds, indexed.activeSeconds)
            assertEquals(scanned.causes, indexed.causes)
        }
    }

    @Test fun longTraceStaysInsideTheSameBudgetAsTheShortBenchmark() {
        val sizes = intArrayOf(800, 4_000, 20_000)
        for (size in sizes) {
            val points = line(size - 1, 8.0, 0.05)
            require(points.size == size)
            val index = AtlasSpatial.build(points)
            val started = System.nanoTime()
            var cursor = 0
            while (cursor < points.size) {
                index.locate(points[cursor], AtlasFollow.CORRIDOR_M, 30.0)
                cursor += if (size >= 20_000) 1 else 1
            }
            val locateMs = (System.nanoTime() - started) / 1_000_000
            val (summary, marks) = trace("long-$size", points, stepMs = 1_000)
            val followStarted = System.nanoTime()
            val followed = AtlasFollow.compare(points, summary, marks)
            val followMs = (System.nanoTime() - followStarted) / 1_000_000
            val heapKb = index.bytesEstimate / 1024
            println("ATLAS_LONG points=$size locate_ms=$locateMs follow_ms=$followMs index_kb=$heapKb cells=${index.occupiedFine} verdict=${followed.verdict}")
            assertEquals(AtlasFollow.Verdict.SAME_DIRECTION, followed.verdict)
            assertEquals(AtlasFollow.Passage.FOLLOWED, followed.passage)
            assertTrue("index trop gros : $heapKb Ko", heapKb < 32_000)
            assertTrue("suivi $size points trop long : $followMs ms", followMs < 8_000)
            assertTrue("localisation $size points trop longue : $locateMs ms", locateMs < 8_000)
        }
    }

    @Test fun beforeAndAfterOnTheSameSyntheticLine() {
        val points = line(400, 20.0, 0.2)
        val index = AtlasSpatial.build(points)
        val slowStarted = System.nanoTime()
        points.forEach { index.locateExhaustive(it, AtlasFollow.CORRIDOR_M, 30.0) }
        val slowMs = (System.nanoTime() - slowStarted) / 1_000_000
        val fastStarted = System.nanoTime()
        points.forEach { index.locate(it, AtlasFollow.CORRIDOR_M, 30.0) }
        val fastMs = (System.nanoTime() - fastStarted) / 1_000_000
        println("ATLAS_COMPARE points=400 exhaustive_ms=$slowMs indexed_ms=$fastMs index_kb=${index.bytesEstimate / 1024}")
        assertTrue("l'index n'est pas plus rapide ($fastMs ms contre $slowMs ms)", fastMs * 3 < slowMs || fastMs < 400)
        val sample = points.filterIndexed { i, _ -> i % 25 == 0 } + RouteMath.destination(points[10], 40.0, 0.0)
        for (point in sample) {
            val fast = index.locate(point, 25.0, 30.0)
            val slow = index.locateExhaustive(point, 25.0, 30.0)
            assertEquals(slow?.segmentIndex, fast?.segmentIndex)
            assertEquals(slow?.ambiguous, fast?.ambiguous)
        }
    }

    @Test fun ambiguousLoopIsUnknownRatherThanADirection() {
        val out = line(6, 80.0, 0.0)
        val loop = out + out.asReversed().drop(1)
        val (summary, marks) = trace("aller-retour", loop)
        val report = AtlasFollow.compare(loop, summary, marks)
        assertTrue(report.verdict != AtlasFollow.Verdict.SAME_DIRECTION)
        assertEquals(AtlasFollow.Passage.UNKNOWN, report.passage)
        assertTrue(report.doubts.any { it.becauseFr.contains("corridor") })
        assertTrue(report.notes.any { it.contains("boucle") || it.contains("corridor") })
    }

    @Test fun backwardClockDoesNotInventMetres() {
        val points = line(8, 50.0, 0.0)
        val (summary, marks) = trace("horloge", points, stepMs = 5_000)
        val broken = summary.samples.mapIndexed { index, sample ->
            if (index == 4) sample.copy(timeMs = summary.samples[2].timeMs - 1_000) else sample
        }
        val indexed = AtlasFollow.compare(points, summary.copy(samples = broken), marks)
        val scanned = AtlasFollow.compare(points, summary.copy(samples = broken), marks, locateMode = AtlasFollow.LocateMode.EXHAUSTIVE)
        assertEquals(scanned.followedM, indexed.followedM, 0.01)
        assertEquals(scanned.verdict, indexed.verdict)
        assertTrue(indexed.notes.any { it.contains("Horodatage incohérent") })
        assertTrue(indexed.doubts.any { it.becauseFr.contains("Horodatage") })
        val prefix = AtlasFollow.compare(points, summary.copy(samples = summary.samples.dropLast(1)), marks)
        val rewound = summary.samples.dropLast(1) + summary.samples.last().copy(timeMs = summary.samples.first().timeMs - 1_000)
        val stopped = AtlasFollow.compare(points, summary.copy(samples = rewound), marks)
        assertEquals(prefix.followedM, stopped.followedM, 1.0)
        assertTrue(stopped.followedM + 40.0 < stopped.routeM)
    }

    @Test fun sparseSamplesAndAPauseStayUncertain() {
        val points = line(6, 80.0, 0.0)
        val (summary, marks) = trace("trous", points, stepMs = 30_000)
        val gapped = AtlasFollow.compare(points, summary, marks)
        assertTrue(gapped.causes.contains(GeoCause.GAP_OR_DISCONTINUITY))
        assertNull(gapped.activeSeconds)
        assertTrue(gapped.doubts.any { it.becauseFr.contains("trop rares") })
        val pauseAt = summary.samples[3].timeMs
        val pausedMarks = marks + listOf(
            OutingMark(OutingMarkKind.PAUSE, pauseAt - 1),
            OutingMark(OutingMarkKind.RESUME, pauseAt + 1),
        )
        val paused = AtlasFollow.compare(points, summary, pausedMarks)
        assertTrue(paused.notes.any { it.contains("Pause") })
        assertTrue(paused.doubts.any { it.knownFr.contains("pause") })
    }

    @Test fun shortenedLoopDoesNotPublishAGhostAdvantage() {
        val loop = square(8, 40.0)
        val shortcut = loop.take(10) + loop.last()
        val (reference, referenceMarks) = trace("ref", loop)
        val (live, liveMarks) = trace("live", shortcut, start = 1_700_100_000_000, stepMs = 4_000)
        val ghost = AtlasGhost.frame(live, liveMarks, reference, referenceMarks, live.samples.last().timeMs)
        assertNull(ghost.deltaSeconds)
        assertFalse(ghost.estimated)
        assertFalse(ghost.scope.futureInvented)
        assertNull(ghost.scope.globalDeltaSeconds)
        assertNotNull(ghost.scope.lastComparableToM)
        assertNotNull(ghost.scope.interruptionFr)
        assertTrue(ghost.kind == AtlasGhost.Kind.DIFFERENT_PATH || ghost.kind == AtlasGhost.Kind.UNMEASURED)
    }

    @Test fun ghostOnTheSameRunSeparatesPauseFromTheMeasuredDelta() {
        val points = line(6, 100.0, 1.0)
        val (reference, referenceMarks) = trace("ref", points, stepMs = 10_000)
        val (live, liveMarks) = trace("now", points, start = 1_700_100_000_000, stepMs = 10_000)
        val ghost = AtlasGhost.frame(live, liveMarks, reference, referenceMarks, live.samples.last().timeMs)
        assertEquals(AtlasGhost.Kind.TIME_DELTA, ghost.kind)
        assertEquals(0, ghost.deltaSeconds)
        assertFalse(ghost.scope.futureInvented)
        assertEquals(0, ghost.scope.globalDeltaSeconds)
        assertEquals(0, ghost.scope.movingDeltaSeconds)
        assertNotNull(ghost.scope.currentFromM)
        assertNull(ghost.scope.interruptionFr)
    }

    @Test fun gpxNameIsNotElevationProvenance() {
        val points = line(8, 100.0, 5.0)
        val named = AtlasSegmentEffort.ofPoints(points, provenance = "sortie.gpx")
        assertNull(named.ascentM)
        assertNull(named.effortSeconds)
        assertTrue(named.notes.any { it.contains("pas une provenance d'altitude") })
        val known = AtlasSegmentEffort.ofPoints(points, provenance = relief)
        assertNotNull(known.ascentM)
        val chain = AtlasContract.integration(
            routeKey = "boucle",
            geometryLabel = "imports/sortie.gpx",
            profile = known,
            activity = AtlasActivity.read(known, AtlasActivity.Lens(TravelMode.WALK)),
            activityKind = OutdoorKind.HIKE,
        )
        assertFalse(chain.geometryIsElevationProof)
        assertFalse(chain.writesJournal)
        assertEquals(AtlasProvenance.Standing.ESTABLISHED, chain.altitude.standing)
        assertTrue(chain.terrainKnown)
        assertNotNull(chain.estimatedDurationSeconds)
        assertNull(chain.measuredMovingSeconds)
        assertTrue(chain.limitsFr.any { it.contains("durée estimée") })
        val fileChain = AtlasContract.integration("fichier", "trace importée", named)
        assertFalse(fileChain.terrainKnown)
        assertNull(fileChain.terrainAscentM)
        assertEquals(AtlasProvenance.Standing.ABSENT, fileChain.altitude.standing)
    }

    @Test fun oneOutingIsNotAStableCapacityAndAFlatRunDoesNotTimeAClimb() {
        val climb = AtlasSegmentEffort.ofPoints(line(10, 100.0, 10.0), provenance = relief)
        val one = AtlasActivity.PaceEvidence("seule", "2026-09-01", climb.distanceM, 500, climb.ascentM, OutdoorKind.RUN)
        val flat = AtlasActivity.PaceEvidence("plat", "2026-09-02", climb.distanceM, 300, 0.0, OutdoorKind.RUN)
        val single = AtlasActivity.read(climb, AtlasActivity.Lens(TravelMode.RUN, OutdoorKind.RUN, evidence = listOf(one)))
        assertEquals(1, single.history.accepted)
        assertEquals(1, single.history.examined)
        assertFalse(single.history.stableCapacity)
        assertEquals(listOf("2026-09-01"), single.history.dates)
        assertTrue(single.history.limits.any { it.contains("VO2") })
        assertTrue(single.history.limits.any { it.contains("puissance") })
        assertTrue(single.history.limits.any { it.contains("prédiction") })
        val mixed = AtlasActivity.read(climb, AtlasActivity.Lens(TravelMode.RUN, OutdoorKind.RUN, evidence = listOf(one, flat)))
        assertEquals(1, mixed.history.accepted)
        assertEquals(2, mixed.history.examined)
        assertFalse(mixed.history.uses.single { it.recordingId == "plat" }.accepted)
        assertTrue(mixed.history.uses.single { it.recordingId == "plat" }.similarityFr.contains("Dénivelé"))
        val second = one.copy(recordingId = "autre", observedOn = "2026-10-01", movingSeconds = 520)
        val both = AtlasActivity.read(climb, AtlasActivity.Lens(TravelMode.RUN, OutdoorKind.RUN, evidence = listOf(one, second)))
        assertEquals(2, both.history.accepted)
        assertTrue(both.history.stableCapacity)
        assertEquals(listOf("2026-09-01", "2026-10-01"), both.history.dates)
        assertTrue(both.duration.kind != OutingFigures.Kind.MEASURED)
        assertTrue(both.history.limits.any { it.contains("prédiction") })
    }

    @Test fun missingElevationAndIncoherentGhostDoNotInventALead() {
        val bare = line(6, 40.0, 0.0).map { it.copy(elevation = null) }
        val profile = AtlasSegmentEffort.ofPoints(bare, provenance = relief)
        assertNull(profile.ascentM)
        val (reference, referenceMarks) = trace("ref", line(6, 40.0, 0.0))
        val (live, liveMarks) = trace("live", line(6, 40.0, 0.0), start = 1_700_100_000_000)
        val samples = live.samples.mapIndexed { index, sample ->
            if (index == 3) sample.copy(timeMs = live.samples.first().timeMs - 5_000) else sample
        }
        val ghost = AtlasGhost.frame(live.copy(samples = samples), liveMarks, reference, referenceMarks, samples.last().timeMs)
        assertNull(ghost.deltaSeconds)
        assertFalse(ghost.scope.futureInvented)
        assertTrue(ghost.scope.interruptionFr!!.contains("Horodatage") || ghost.kind != AtlasGhost.Kind.TIME_DELTA)
    }
}
