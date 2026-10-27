package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AtlasSegmentEffortTest {
    private val source = "IGN RGE ALTI, fixture de test. Échantillons, pas une interpolation."

    private fun east(origin: GeoPoint, metres: Double) = RouteMath.destination(origin, metres, 90.0)

    /** 11 points, arêtes de 100 m, +10 m d'altitude : 1 km à 10 %. */
    private fun climb(): List<GeoPoint> {
        val points = ArrayList<GeoPoint>(11)
        var here = GeoPoint(44.0, 6.0, 1000.0)
        points += here
        repeat(10) {
            here = east(here, 100.0).copy(elevation = here.elevation!! + 10.0)
            points += here
        }
        return points
    }

    @Test fun fullClimbIsEstimatedWithProvenanceAndDoesNotPretendToBeMeasured() {
        val profile = AtlasSegmentEffort.ofPoints(climb(), provenance = source, segmentM = 5_000.0)
        assertEquals(1, profile.segments.size)
        val segment = profile.segments.single()
        assertEquals(1000.0, segment.distanceM, 1.0)
        assertEquals(100.0, segment.ascentM!!, 0.05)
        assertEquals(0.0, segment.descentM!!, 0.05)
        assertEquals(10.0, segment.meanGradePercent!!, 0.05)
        assertEquals(10.0, segment.climbPercent!!, 0.05)
        assertEquals(1500.0, segment.effortSeconds!!, 1.0)
        assertEquals(AtlasSegmentEffort.Band.DUR, segment.band)
        assertEquals(OutingFigures.Kind.JUSTIFIED_ESTIMATE, segment.kind)
        assertEquals(listOf(source), segment.provenance)
        assertNull(segment.gapFr)
        assertEquals(1500.0, profile.effortSeconds!!, 1.0)
        assertEquals(OutingFigures.Kind.JUSTIFIED_ESTIMATE, profile.kind)
        assertTrue(profile.formulaFr.contains("Estimation du moteur"))
        assertTrue(profile.sources.single().contains("IGN RGE ALTI"))
    }

    @Test fun longTraceIsCutOnExistingPoints() {
        val profile = AtlasSegmentEffort.ofPoints(climb(), provenance = source, segmentM = 250.0)
        assertEquals(4, profile.segments.size)
        assertEquals(300.0, profile.segments[0].distanceM, 2.0)
        assertEquals(300.0, profile.segments[1].distanceM, 2.0)
        assertEquals(300.0, profile.segments[2].distanceM, 2.0)
        assertEquals(100.0, profile.segments[3].distanceM, 2.0)
        assertEquals(1000.0, profile.distanceM, 2.0)
        assertEquals(100.0, profile.ascentM!!, 0.05)
        assertEquals(1500.0, profile.effortSeconds!!, 2.0)
        assertEquals(0.0, profile.segments[0].fromM, 0.01)
        assertEquals(profile.distanceM, profile.segments.last().toM, 0.01)
    }

    @Test fun missingElevationIsNotZeroAndDoesNotCompleteTheEffort() {
        val points = climb().mapIndexed { index, point -> if (index == 5) point.copy(elevation = null) else point }
        val profile = AtlasSegmentEffort.ofPoints(points, provenance = source, segmentM = 5_000.0)
        val segment = profile.segments.single()
        assertNull(segment.ascentM)
        assertNull(segment.descentM)
        assertNull(segment.effortSeconds)
        assertNull(segment.band)
        assertNull(segment.climbPercent)
        assertEquals(OutingFigures.Kind.NOT_CALCULABLE, segment.kind)
        assertTrue(segment.gapFr!!.contains("pas mise à zéro"))
        assertTrue(segment.gradePairs > 0)
        assertEquals(10.0, segment.meanGradePercent!!, 0.05)
        assertNull(profile.effortSeconds)
        assertNull(profile.ascentM)
        assertEquals(OutingFigures.Kind.NOT_CALCULABLE, profile.kind)
        assertTrue(profile.notes.any { it.contains("Aucun tronçon") })
    }

    @Test fun elevationWithoutProvenanceIsIgnored() {
        val profile = AtlasSegmentEffort.ofPoints(climb(), provenance = "  ", segmentM = 5_000.0)
        assertNull(profile.effortSeconds)
        assertNull(profile.segments.single().meanGradePercent)
        assertEquals(0, profile.segments.single().gradePairs)
        assertTrue(profile.notes.any { it.contains("sans provenance") })
    }

    @Test fun contradictoryReliefIsNotAveraged() {
        val points = climb()
        val cells = points.map { CellAltitude(it.elevation!! + 30.0, source) }
        val profile = AtlasSegmentEffort.ofPoints(points, cells, segmentM = 5_000.0)
        assertNull(profile.effortSeconds)
        assertEquals(0, profile.segments.single().gradePairs)
        assertTrue(profile.notes.any { it.contains("contradictoire") && it.contains("sans moyenne") })
    }

    @Test fun reliefHoleBeatsANumberAlreadyOnThePoint() {
        val points = climb()
        val cells = points.mapIndexed { index, point ->
            if (index == 4) CellAltitude(null, "Aucune tuile pour cet emplacement. Trou conservé. Ce n'est pas une altitude zéro.")
            else CellAltitude(point.elevation, source)
        }
        val profile = AtlasSegmentEffort.ofPoints(points, cells, segmentM = 5_000.0)
        assertNull(profile.ascentM)
        assertNull(profile.effortSeconds)
        assertTrue(profile.notes.any { it.contains("Trou de relief conservé") })
        assertTrue(profile.segments.single().gapFr!!.contains("incomplet"))
    }

    @Test fun absentTraceHasNoInventedGrade() {
        val bare = climb().map { it.copy(elevation = null) }
        val profile = AtlasSegmentEffort.ofPoints(bare, provenance = source, segmentM = 5_000.0)
        val segment = profile.segments.single()
        assertNull(segment.meanGradePercent)
        assertNull(segment.maxUphillPercent)
        assertNull(segment.ascentM)
        assertNull(segment.effortSeconds)
        assertEquals(0.0, segment.coveredGradeM, 0.0)
        assertTrue(segment.gapFr!!.contains("Altitude absente"))
    }

    @Test fun denseSamplesStillYieldTheSlope() {
        var here = GeoPoint(44.0, 6.0, 500.0)
        val points = ArrayList<GeoPoint>()
        points += here
        repeat(10) {
            here = east(here, 10.0).copy(elevation = here.elevation!! + 1.0)
            points += here
        }
        val profile = AtlasSegmentEffort.ofPoints(points, provenance = source, segmentM = 5_000.0)
        val segment = profile.segments.single()
        assertEquals(10.0, segment.meanGradePercent!!, 0.2)
        assertTrue(segment.gradePairs >= 1)
        assertEquals(9.0, segment.ascentM!!, 0.05)
        assertEquals(AtlasSegmentEffort.Band.DUR, segment.band)
    }

    @Test fun separatedLegsAreNotBridged() {
        val first = climb().take(6)
        val second = climb().drop(6).map { point -> east(point, 5_000.0).copy(elevation = point.elevation) }
        val points = first + second
        val route = RunningRoute(
            id = "legs",
            name = "jambes",
            origin = points.first(),
            points = points,
            distanceM = 1_000.0,
            requestedDistanceM = null,
            durationEstimateSeconds = null,
            mode = RunMode.TRAIL,
            computedAt = 0,
            segments = listOf(first, second),
            travel = TravelMode.WALK,
            closed = false,
        )
        val profile = AtlasSegmentEffort.ofRoute(route, provenance = source, segmentM = 5_000.0)
        assertEquals(2, profile.segments.size)
        assertTrue(profile.segments.all { it.effortSeconds != null })
        assertTrue(profile.notes.any { it.contains("Aucune liaison") })
        assertEquals(profile.segments.sumOf { it.effortSeconds!! }, profile.effortSeconds!!, 0.01)
    }

    @Test fun comparisonRanksCompleteEstimatesAndRefusesAPartialOne() {
        val steep = AtlasSegmentEffort.ofPoints(climb(), provenance = source, segmentM = 5_000.0)
        val flatPoints = climb().map { it.copy(elevation = 1000.0) }
        val flat = AtlasSegmentEffort.ofPoints(flatPoints, provenance = source, segmentM = 5_000.0)
        val ranked = AtlasSegmentEffort.compare(flat, steep)
        assertEquals(AtlasSegmentEffort.Harder.RIGHT, ranked.harder)
        assertEquals(100.0, ranked.ascentDeltaM!!, 0.05)
        assertTrue(ranked.effortSecondsDelta!! > 500.0)
        assertTrue(ranked.effortPerKmRight!! > ranked.effortPerKmLeft!!)
        val holed = climb().mapIndexed { index, point -> if (index == 3) point.copy(elevation = null) else point }
        val partial = AtlasSegmentEffort.ofPoints(holed, provenance = source, segmentM = 5_000.0)
        val refused = AtlasSegmentEffort.compare(steep, partial)
        assertEquals(AtlasSegmentEffort.Harder.NOT_COMPARABLE, refused.harder)
        assertNull(refused.effortSecondsDelta)
        assertNull(refused.ascentDeltaM)
        assertNull(refused.effortPerKmRight)
        assertTrue(refused.notes.any { it.contains("n'est pas recopié") })
    }
}
