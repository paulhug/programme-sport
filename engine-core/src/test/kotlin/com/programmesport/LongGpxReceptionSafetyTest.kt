package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNotEquals
import org.junit.Test

class LongGpxReceptionSafetyTest {
    private fun line(count: Int) = List(count) { i -> GeoPoint(45.0, 6.0 + i * 0.00001) }

    @Test fun aDensePointPastThePartLimitRoundTripsInsteadOfThrowing() {
        val dense = line(20_001)
        val second = listOf(GeoPoint(46.0, 7.0), GeoPoint(46.001, 7.001))
        val withHole = LongGpx.exchange(listOf(dense, emptyList(), second))
        assertEquals(2, withHole.parts.size)
        assertEquals(listOf(dense, emptyList(), second), LongGpx.readFiles(withHole.parts.map { it.bytes }))
        assertFalse(withHole.straightLinesAdded)
        val alone = LongGpx.exchange(listOf(dense))
        assertTrue(alone.parts.size >= 2)
        assertEquals(listOf(dense), LongGpx.readFiles(alone.parts.map { it.bytes }))
        assertFalse(alone.straightLinesAdded)
    }

    @Test fun aNewSegmentDoesNotConsumeTheSinglePointLeftInAPart() {
        val first = line(19_999)
        val second = listOf(GeoPoint(46.0, 7.0), GeoPoint(46.001, 7.001))
        val exchange = LongGpx.exchange(listOf(first, emptyList(), second))
        assertEquals(listOf(first, emptyList(), second), LongGpx.readFiles(exchange.parts.map { it.bytes }))
        assertEquals(2, exchange.parts.size)
        assertFalse(exchange.straightLinesAdded)
    }

    @Test fun aDamagedPartMarkerMustNotFallBackToAnOrdinaryGpxImport() {
        val part = LongGpx.exchange(listOf(line(10))).parts.single().bytes
        val damaged = part.toString(Charsets.UTF_8).replace("programme-sport-partie=1/1", "programme-sport-partie=2/1").toByteArray()
        assertTrue(LongGpx.isClosedPart(damaged))
        assertTrue(runCatching { LongGpx.restore(listOf(damaged), "Synthétique", TravelMode.RUN, 0) }.isFailure)
    }

    @Test fun isolatedOrInvalidPointsAreRefusedRatherThanSilentlyRemoved() {
        val points = line(10)
        listOf(listOf(points, listOf(GeoPoint(46.0, 7.0))),
            listOf(points + GeoPoint(Double.NaN, 7.0))).forEach { segments ->
            val refused = LongGpx.exchange(segments)
            assertTrue(refused.parts.isEmpty())
            assertTrue(refused.rejoined == null)
        }
    }

    @Test fun lotIdentityIncludesSegmentBoundariesAndHoles() {
        val points = line(10)
        val continuous = LongGpx.exchange(listOf(points)).parts.single().lot
        val broken = LongGpx.exchange(listOf(points.take(5), emptyList(), points.drop(5))).parts.single().lot
        assertNotEquals(continuous, broken)
        assertTrue(LongGpx.session(LongGpx.exchange(listOf(points))).names.single().contains(continuous))
    }
}
