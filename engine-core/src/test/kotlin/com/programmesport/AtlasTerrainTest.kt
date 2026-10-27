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
 * Profils synthétiques. Aucune trace réelle n'est lue ici.
 * Les chiffres attendus sont ceux du moteur, pas une mesure de terrain.
 */
class AtlasTerrainTest {
    private val source = "Relief synthétique de test. Pas une source IGN."

    private fun east(origin: GeoPoint, metres: Double) = RouteMath.destination(origin, metres, 90.0)

    private fun line(steps: Int, stepM: Double, rise: Double, startZ: Double = 200.0): List<GeoPoint> {
        val points = ArrayList<GeoPoint>(steps + 1)
        var here = GeoPoint(45.0, 6.0, startZ)
        points += here
        repeat(steps) {
            here = east(here, stepM).copy(elevation = here.elevation!! + rise)
            points += here
        }
        return points
    }

    private fun profile(points: List<GeoPoint>, segmentM: Double = 5_000.0) =
        AtlasSegmentEffort.ofPoints(points, provenance = source, segmentM = segmentM)

    private data class Trace(val summary: RecordingSummary, val marks: List<OutingMark>)

    /** Points synthétiques recopiés comme échantillons GPS acceptés. */
    private fun trace(
        id: String,
        points: List<GeoPoint>,
        kind: OutdoorKind = OutdoorKind.RUN,
        start: Long = 1_700_000_000_000,
        stepMs: Long = 10_000,
        extraMs: Long = 0,
    ): Trace {
        var distance = 0.0
        val samples = points.mapIndexed { index, point ->
            if (index > 0) distance += RouteMath.distance(points[index - 1], point)
            val time = start + index * stepMs + if (index == 0) 0 else extraMs
            GpsSample(point.lat, point.lon, time, 5.0, point.elevation, SampleUse.ACCEPTED)
        }
        val elapsed = samples.last().timeMs - start
        val summary = RecordingSummary(
            id = id,
            kind = kind,
            phase = RecorderPhase.STOPPED,
            distanceM = distance,
            movingMs = elapsed,
            elapsedMs = elapsed,
            averageSpeedMps = null,
            instantSpeedMps = null,
            paceSecondsPerKm = null,
            ascentM = null,
            descentM = null,
            elevationPartial = points.any { it.elevation == null },
            samples = samples,
        )
        val marks = listOf(
            OutingMark(OutingMarkKind.START, start),
            OutingMark(OutingMarkKind.STOP, samples.last().timeMs),
        )
        return Trace(summary, marks)
    }

    @Test fun walkingDurationStaysTheFirstGenerationEstimate() {
        val climb = profile(line(10, 100.0, 10.0))
        val before = climb.effortSeconds!!
        val after = AtlasActivity.read(climb, AtlasActivity.Lens(TravelMode.WALK))
        assertEquals(1500.0, before, 2.0)
        assertEquals(before, after.duration.value!!, 0.01)
        assertEquals(GeoSource.WALK_RULE, after.duration.source)
        assertEquals(OutingFigures.Kind.JUSTIFIED_ESTIMATE, after.duration.kind)
        assertTrue(after.relativeCostM.value!! > climb.distanceM)
    }

    @Test fun runDoesNotInheritTheWalkingClock() {
        val climb = profile(line(10, 100.0, 10.0))
        val run = AtlasActivity.read(climb, AtlasActivity.Lens(TravelMode.RUN, OutdoorKind.RUN))
        assertNull(run.duration.value)
        assertTrue(run.causes.contains(GeoCause.PACE_OR_SPEED_ABSENT))
        assertNotNull(run.relativeCostM.value)
        assertTrue(run.relativeCostM.formulaFr.contains("pas une durée de course"))
        assertFalse(run.duration.formulaFr.contains("4 km/h"))
    }

    @Test fun steepEnteredRunPaceIsRefused() {
        val climb = profile(line(10, 100.0, 10.0))
        val run = AtlasActivity.read(
            climb,
            AtlasActivity.Lens(TravelMode.RUN, OutdoorKind.RUN, enteredPaceSecondsPerKm = 300),
        )
        assertNull(run.duration.value)
        assertTrue(run.causes.contains(GeoCause.SLOPE_TOO_STEEP))
    }

    @Test fun comparablePastRunSuppliesADurationTheFlatFormulaDoesNotInvent() {
        val climb = profile(line(10, 100.0, 10.0))
        val evidence = AtlasActivity.PaceEvidence(
            recordingId = "sortie-synthetique-1",
            observedOn = "2026-10-20",
            distanceM = climb.distanceM,
            movingSeconds = 420,
            ascentM = climb.ascentM,
            kind = OutdoorKind.RUN,
        )
        val run = AtlasActivity.read(
            climb,
            AtlasActivity.Lens(TravelMode.RUN, OutdoorKind.RUN, evidence = listOf(evidence)),
        )
        assertEquals(420.0, run.duration.value!!, 1.0)
        assertEquals(listOf("sortie-synthetique-1"), run.paceRecordingIds)
        assertEquals(listOf("2026-10-20"), run.observedOn)
        assertEquals(GeoSource.RECEIVED_PROFILE, run.duration.source)
        assertTrue(run.notes.any { it.contains("une seule sortie") })
    }

    @Test fun trailEvidenceWithADifferentClimbIsNotReusable() {
        val climb = profile(line(10, 100.0, 10.0))
        val evidence = AtlasActivity.PaceEvidence(
            "plat-synthetique", "2026-10-01", climb.distanceM, 300, ascentM = 0.0, kind = OutdoorKind.TRAIL,
        )
        val trail = AtlasActivity.read(
            climb,
            AtlasActivity.Lens(TravelMode.RUN, OutdoorKind.TRAIL, evidence = listOf(evidence)),
        )
        assertNull(trail.duration.value)
        assertTrue(trail.causes.contains(GeoCause.PACE_OR_SPEED_ABSENT))
    }

    @Test fun bikeClimbRefusesPowerAndDuration() {
        val climb = profile(line(10, 100.0, 10.0))
        val bike = AtlasActivity.read(
            climb,
            AtlasActivity.Lens(TravelMode.BIKE, OutdoorKind.BIKE, enteredSpeedKmh = 22.0),
        )
        assertNull(bike.duration.value)
        assertNull(bike.relativeCostM.value)
        assertTrue(bike.notes.any { it.contains("Aucune puissance") })
        assertTrue(bike.duration.formulaFr.contains("Aucune puissance"))
    }

    @Test fun flatBikeKeepsAnUncertainSpeedMarker() {
        val flat = profile(line(10, 100.0, 0.0))
        val bike = AtlasActivity.read(
            flat,
            AtlasActivity.Lens(TravelMode.BIKE, OutdoorKind.BIKE, enteredSpeedKmh = 20.0),
        )
        assertEquals(180.0, bike.duration.value!!, 1.0)
        assertEquals(OutingFigures.Kind.UNCERTAIN, bike.duration.kind)
        assertTrue(bike.causes.contains(GeoCause.RELIEF_EXCLUDED))
        assertNull(bike.relativeCostM.value)
    }

    @Test fun followedTraceMatchesDirectionAndSkipsAPauseGap() {
        val points = line(10, 100.0, 1.0)
        val ridden = trace("live", points)
        val followed = AtlasFollow.compare(points, ridden.summary, ridden.marks)
        assertEquals(AtlasFollow.Verdict.SAME_DIRECTION, followed.verdict)
        assertEquals(followed.routeM, followed.followedM, 5.0)
        assertEquals(0.0, followed.reversedM, 1.0)
        assertNotNull(followed.activeSeconds)
        val gapped = ridden.summary.samples.mapIndexed { index, sample ->
            if (index < 6) sample else sample.copy(timeMs = sample.timeMs + 120_000)
        }
        val summary = ridden.summary.copy(samples = gapped)
        val paused = AtlasFollow.compare(points, summary, ridden.marks)
        assertNull(paused.activeSeconds)
        assertTrue(paused.causes.contains(GeoCause.GAP_OR_DISCONTINUITY))
    }

    @Test fun reverseImpreciseAndOffsetTracesAreNotTheSamePath() {
        val points = line(8, 80.0, 0.0)
        val reversed = trace("retour", points.asReversed())
        val back = AtlasFollow.compare(points, reversed.summary, reversed.marks)
        assertEquals(AtlasFollow.Verdict.REVERSED, back.verdict)
        assertTrue(back.reversedM > back.followedM)

        val noisy = trace("bruit", points).summary.samples.map {
            it.copy(use = SampleUse.LOW_ACCURACY, accuracyM = 40.0)
        }
        val imprecise = AtlasFollow.compare(points, trace("bruit", points).summary.copy(samples = noisy), trace("bruit", points).marks)
        assertEquals(AtlasFollow.Verdict.INSUFFICIENT, imprecise.verdict)
        assertEquals(0.0, imprecise.followedM, 0.0)

        val offset = points.map { point ->
            RouteMath.destination(point, 80.0, 0.0).copy(elevation = point.elevation)
        }
        val beside = AtlasFollow.compare(points, trace("cote", offset).summary, trace("cote", offset).marks)
        assertEquals(AtlasFollow.Verdict.INSUFFICIENT, beside.verdict)
        assertTrue(beside.notes.any { it.contains("corridor") })
    }

    @Test fun aShortcutDoesNotProveTheDetour() {
        val start = GeoPoint(45.0, 6.0, 300.0)
        val mid = east(start, 400.0).copy(elevation = 300.0)
        val north = RouteMath.destination(mid, 400.0, 0.0).copy(elevation = 340.0)
        val end = east(north, 400.0).copy(elevation = 300.0)
        val route = listOf(start, mid, north, end)
        val chord = listOf(start, east(start, 400.0).copy(elevation = 300.0), east(start, 800.0).copy(elevation = 300.0))
        val report = AtlasFollow.compare(route, trace("corde", chord).summary, trace("corde", chord).marks)
        assertTrue(report.followedM < 500.0)
        assertTrue(report.verdict != AtlasFollow.Verdict.SAME_DIRECTION)
    }

    @Test fun ghostUsesRecordedTimeOnlyOnTheSameRun() {
        val points = line(6, 100.0, 2.0)
        val past = trace("ref", points, start = 1_700_000_000_000, stepMs = 10_000)
        val live = trace("now", points, start = 1_700_100_000_000, stepMs = 10_000, extraMs = 30_000)
        val same = AtlasGhost.frame(live.summary, live.marks, past.summary, past.marks, live.summary.samples.last().timeMs)
        assertEquals(AtlasGhost.Kind.TIME_DELTA, same.kind)
        assertEquals(30, same.deltaSeconds)
        assertFalse(same.estimated)
        assertNotNull(same.liveSampleIndex)
        assertNotNull(same.referenceSampleIndex)

        val other = trace("autre", line(6, 100.0, 2.0, startZ = 500.0).map { east(it, 5_000.0).copy(elevation = it.elevation) })
        val different = AtlasGhost.frame(other.summary, other.marks, past.summary, past.marks, other.summary.samples.last().timeMs)
        assertEquals(AtlasGhost.Kind.DIFFERENT_PATH, different.kind)
        assertNull(different.deltaSeconds)
        assertFalse(different.estimated)
    }

    @Test fun ghostStopsOnInterruptPauseAndElevationGap() {
        val points = line(6, 100.0, 0.0)
        val past = trace("ref", points)
        val live = trace("now", points, extraMs = 5_000)
        val cut = live.marks + OutingMark(OutingMarkKind.INTERRUPT, live.summary.samples[2].timeMs)
        val interrupted = AtlasGhost.frame(live.summary, cut, past.summary, past.marks, live.summary.samples.last().timeMs)
        assertEquals(AtlasGhost.Kind.GPS_INTERRUPT, interrupted.kind)
        assertNull(interrupted.deltaSeconds)

        val paused = live.summary.copy(phase = RecorderPhase.PAUSED)
        val holding = AtlasGhost.frame(paused, live.marks, past.summary, past.marks, live.summary.samples.last().timeMs)
        assertEquals(AtlasGhost.Kind.RECORDED_EVENT, holding.kind)

        val high = live.summary.copy(samples = live.summary.samples.map { it.copy(elevationM = (it.elevationM ?: 0.0) + 40.0) })
        val relief = AtlasGhost.frame(high, live.marks, past.summary, past.marks, high.samples.last().timeMs)
        assertEquals(AtlasGhost.Kind.ELEVATION_MISMATCH, relief.kind)
        assertNull(relief.deltaSeconds)
    }

    @Test fun portraitsCompareClimbWithoutASingleScore() {
        val flat = AtlasCharacter.portrait("plat", profile(line(10, 100.0, 0.0)))
        val hill = AtlasCharacter.portrait("cote", profile(line(10, 100.0, 10.0)))
        assertEquals(false, AtlasCharacter.hasRealClimbs(flat).yes)
        assertEquals(true, AtlasCharacter.hasRealClimbs(hill).yes)
        assertTrue(hill.constraints.any { it.textFr.contains("Montée recevable") })
        assertTrue(flat.constraints.any { it.textFr.contains("Revêtement non fourni") })
        val compared = AtlasCharacter.compare(flat, hill)
        assertTrue(compared.dimensions.any { it.nameFr == "Dénivelé positif" && it.comparable })
        assertTrue(compared.notes.any { it.contains("Pas de score") })
        val surfaced = AtlasCharacter.portrait(
            "route",
            profile(line(4, 100.0, 0.0)),
            listOf(RouteTerrain("voie", 400.0, surface = "asphalt")),
        )
        assertEquals(listOf("voie · asphalt · 400 m"), surfaced.surfaces)
    }

    @Test fun missingAndContradictoryReliefStayUnknown() {
        val bare = line(6, 100.0, 0.0).map { it.copy(elevation = null) }
        val missing = AtlasSegmentEffort.ofPoints(bare, provenance = source, segmentM = 5_000.0)
        val portrait = AtlasCharacter.portrait("nu", missing)
        assertNull(portrait.ascentM)
        assertFalse(AtlasCharacter.hasRealClimbs(portrait).known)
        val points = line(4, 100.0, 5.0)
        val cells = points.map { CellAltitude((it.elevation ?: 0.0) + 50.0, source) }
        val clash = AtlasSegmentEffort.ofPoints(points, cells, segmentM = 5_000.0)
        assertNull(clash.effortSeconds)
        assertTrue(clash.notes.any { it.contains("contradictoire") })
    }

    @Test fun contractIdsDoNotWriteTheJournal() {
        val points = line(10, 100.0, 4.0)
        val effort = profile(points)
        val activity = AtlasActivity.read(
            effort,
            AtlasActivity.Lens(
                TravelMode.RUN,
                OutdoorKind.RUN,
                evidence = listOf(
                    AtlasActivity.PaceEvidence("journal-42", "2026-10-12", effort.distanceM, 500, effort.ascentM, OutdoorKind.RUN),
                ),
            ),
        )
        val followed = AtlasFollow.compare(points, trace("live", points).summary, trace("live", points).marks, effort.segments, "boucle")
        val bundle = AtlasContract.bundle("boucle", effort, activity, followed, sourceActivityIds = listOf("journal-42"))
        assertEquals("boucle#0#0", bundle.segments.first().id)
        assertFalse(bundle.writesJournal)
        assertTrue(bundle.notAFatigueDiagnosis)
        assertTrue(bundle.sourceActivityIds.contains("journal-42"))
        assertTrue(bundle.estimates.any { it.nameFr == "Durée indicative" && it.value != null })
        assertTrue(bundle.segments.all { it.provenance.single() == source })
    }

    @Test fun repeatedLongSyntheticTraceStaysBounded() {
        val points = line(800, 20.0, 0.2)
        val started = System.nanoTime()
        val effort = AtlasSegmentEffort.ofPoints(points, provenance = source, segmentM = 500.0)
        val reading = AtlasActivity.read(effort, AtlasActivity.Lens(TravelMode.WALK))
        val followed = AtlasFollow.compare(points, trace("long", points, stepMs = 2_000).summary, trace("long", points, stepMs = 2_000).marks)
        repeat(10) { AtlasCharacter.portrait("long", effort) }
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertTrue(effort.segments.size > 5)
        assertNotNull(reading.duration.value)
        assertEquals(AtlasFollow.Verdict.SAME_DIRECTION, followed.verdict)
        assertTrue("calcul trop long : ${elapsedMs} ms", elapsedMs < 8_000)
    }

    @Test fun outAndBackFollowedForwardIsNotAReverse() {
        val out = line(5, 100.0, 8.0)
        val back = out.asReversed().drop(1)
        val loop = out + back
        val report = AtlasFollow.compare(loop, trace("ar", loop, kind = OutdoorKind.HIKE).summary, trace("ar", loop, kind = OutdoorKind.HIKE).marks)
        assertTrue(report.notes.any { it.contains("même corridor") })
        assertTrue(report.verdict != AtlasFollow.Verdict.SAME_DIRECTION)
    }
}
