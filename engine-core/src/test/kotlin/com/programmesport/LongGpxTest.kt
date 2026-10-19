package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** JVM seulement. Rejoue les volumes du laboratoire (boucle ~210 km, 26 220 points, 64 segments, trous). */
class LongGpxTest {
    @Test fun brouterSizedLoopStaysTwoHundredKilometresAndRejoinsWithoutLoss() {
        val loop = circle(26_220, 210_000.0)
        val exchange = LongGpx.exchange(listOf(loop), "Boucle reçue")
        assertEquals(26_220, exchange.pointCount)
        assertEquals(2, exchange.parts.size)
        assertTrue("distance ${exchange.distanceM}", exchange.distanceM > 200_000.0)
        assertTrue(exchange.distanceM < 220_000.0)
        assertEquals(listOf(20_000, 6_221), exchange.parts.map { it.pointCount })
        assertTrue(exchange.parts.all { it.lot == exchange.parts.first().lot && it.count == 2 })
        assertEquals(listOf(false, true), exchange.parts.map { it.overlapsPrevious })
        val back = exchange.rejoined
        assertEquals(1, back?.size)
        assertEquals(26_220, back!!.sumOf { it.size })
        assertEquals(loop, back.single())
        assertFalse(exchange.straightLinesAdded)
        assertTrue(exchange.noticesFr.any { it.contains("aucun point de géométrie retiré") })
        exchange.parts.forEach { part ->
            val imported = GpxImport.parse(part.bytes, 0).single()
            assertTrue(imported.imported)
            assertNull(imported.durationEstimateSeconds)
            assertTrue(imported.notes.any { it.contains("ne deviennent pas une activité réalisée") })
            assertFalse(part.bytes.toString(Charsets.UTF_8).contains("<time>"))
        }
        assertNull(LongGpx.read(exchange.parts.dropLast(1)))
        assertNull(LongGpx.read(listOf(exchange.parts[0].copy(lot = "ffffffffffffffff"), exchange.parts[1])))
        assertNull(LongGpx.read(listOf(exchange.parts[0], exchange.parts[0].copy(index = 1))))
    }

    @Test fun oneFileOfTheLaboratoryPointCountIsRefusedByTheExistingReader() {
        val xml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8"?><gpx version="1.1" creator="t" xmlns="http://www.topografix.com/GPX/1/1"><trk><trkseg>""")
            repeat(26_220) { i -> append("<trkpt lat=\"${45.0 + i * 1e-5}\" lon=\"6.0\"></trkpt>") }
            append("</trkseg></trk></gpx>")
        }
        val failure = runCatching { GpxImport.parse(xml.toByteArray(), 0) }
        assertTrue(failure.exceptionOrNull() is IllegalArgumentException)
        val text = generateSequence(failure.exceptionOrNull()) { it.cause }.joinToString(" | ") { it.message ?: "" }
        assertTrue(text, text.contains("20"))
    }

    @Test fun sixtyFourSegmentsAndAMissingPieceAreNotJoinedByAStraightLine() {
        val segments = (0 until 64).map { i -> line(44.0, 6.0 + i * 0.05, 8) }
        val exchange = LongGpx.exchange(segments)
        assertEquals(64, exchange.rejoined?.size)
        assertEquals(64 * 8, exchange.pointCount)
        assertTrue(exchange.distanceM < 20_000.0)
        assertFalse(exchange.straightLinesAdded)
        val jump = RouteMath.distance(segments[0].last(), segments[1].first())
        assertTrue(jump > 1_000.0)
        val joinedByChords = exchange.distanceM + (0 until 63).sumOf { i ->
            RouteMath.distance(segments[i].last(), segments[i + 1].first())
        }
        assertTrue(joinedByChords > exchange.distanceM + 100_000.0)
        assertEquals(segments, exchange.rejoined)
    }

    @Test fun anEmptySegmentBetweenTwoPolylinesDoesNotBecomeAChord() {
        val left = line(45.0, 6.0, 6)
        val right = line(45.2, 6.4, 6)
        val exchange = LongGpx.exchange(listOf(left, emptyList(), right))
        assertEquals(2, exchange.rejoined?.size)
        assertEquals(listOf(left, right), exchange.rejoined)
        assertFalse(exchange.straightLinesAdded)
        assertTrue(exchange.noticesFr.any { it.contains("sans géométrie") })
        val jump = RouteMath.distance(left.last(), right.first())
        assertTrue(jump > 1_000.0)
        assertTrue(exchange.distanceM < jump)
    }

    @Test fun noTraceDoesNotInventGeometry() {
        val none = LongGpx.exchange(emptyList())
        assertTrue(none.parts.isEmpty())
        assertEquals(emptyList<List<GeoPoint>>(), none.rejoined)
        assertTrue(none.noticesFr.single().contains("inventée"))
        val alone = LongGpx.exchange(listOf(listOf(GeoPoint(45.0, 6.0))))
        assertTrue(alone.parts.isEmpty())
        assertNull(alone.rejoined)
        assertEquals(0.0, alone.distanceM, 0.0)
        assertFalse(alone.noticesFr.any { it.contains("France") })
    }

    @Test fun importedPartRemainsAPlannedRoute() {
        val a = GeoPoint(45.0, 6.0)
        val b = RouteMath.destination(a, 80.0, 10.0)
        val exchange = LongGpx.exchange(listOf(listOf(a, b)), "Col & <lac>")
        val text = exchange.parts.single().bytes.toString(Charsets.UTF_8)
        val escaped = "Col " + '&' + "amp; " + '&' + "lt;lac" + '&' + "gt;"
        assertTrue(text, text.contains(escaped))
        assertFalse(text.contains("<time>"))
        val route = GpxImport.parse(exchange.parts.single().bytes, 0).single()
        assertEquals("Col & <lac>", route.name)
        assertTrue(route.imported)
        assertNull(route.durationEstimateSeconds)
        assertTrue(route.notes.any { it.contains("ne deviennent pas une activité réalisée") })
    }

    private fun line(lat: Double, lon: Double, count: Int): List<GeoPoint> {
        val start = GeoPoint(lat, lon)
        return List(count) { i -> RouteMath.destination(start, i * 25.0, 90.0) }
    }

    /** Anneau régulier. La somme des cordes reste de l'ordre du périmètre demandé. */
    private fun circle(count: Int, circumferenceM: Double): List<GeoPoint> {
        val centre = GeoPoint(44.8, 6.5)
        val radius = circumferenceM / (2.0 * Math.PI)
        return List(count) { i -> RouteMath.destination(centre, radius, 360.0 * i / count) }
    }
}
