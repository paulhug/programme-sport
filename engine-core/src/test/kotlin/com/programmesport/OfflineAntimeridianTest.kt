package com.programmesport

import kotlin.math.abs
import kotlin.math.cos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Emprises hors ligne autour de ±180°. JVM seulement : pas une carte téléchargée, pas un téléphone.
 * L'extrait réel de Taveuni est dans WorldFixturesTest. Ici, la géométrie est synthétique.
 */
class OfflineAntimeridianTest {
    private fun route(pts: List<GeoPoint>, elev: Boolean = false) = RunningRoute(
        "r", "r", pts.first(), if (elev) pts else pts,
        pts.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }.coerceAtLeast(1.0),
        null, null, mode = RunMode.EASY, computedAt = 0, travel = TravelMode.WALK, imported = true, closed = false,
    )

    private fun km2(b: MapBounds) =
        (b.east - b.west) * (b.north - b.south) * 111_000.0 * 111_000.0 * cos(Math.toRadians((b.south + b.north) / 2)) / 1e6

    private fun covered(pts: List<GeoPoint>, boxes: List<MapBounds>) =
        pts.all { p -> boxes.any { it.contains(p) } }

    private fun noWorld(boxes: List<MapBounds>) =
        boxes.none { it.west < -170 && it.east > 170 } && boxes.all { it.valid() && km2(it) <= 500.0 }

    @Test fun ordinaryBoxIsUnchangedAndSingle() {
        val r = route(listOf(GeoPoint(44.6702, 6.7742), GeoPoint(44.65, 6.78), GeoPoint(44.6343, 6.7919)))
        val one = OfflineMapGeometry.area(r, 500)
        assertEquals(listOf(one), OfflineMapGeometry.areas(r, 500))
        assertTrue("$one", one.contains(GeoPoint(44.65, 6.78)) && one.west < 6.78 && one.east > 6.79)
        assertTrue("$one ${km2(one)}", km2(one) < 20)
    }

    @Test fun greenwichStaysOneBoxAcrossZero() {
        val r = route(listOf(GeoPoint(51.477, -0.01), GeoPoint(51.478, 0.01)))
        val box = OfflineMapGeometry.area(r, 500)
        assertEquals(listOf(box), OfflineMapGeometry.areas(r, 500))
        assertTrue(box.west < 0 && box.east > 0 && box.east - box.west < 1)
    }

    @Test fun highLatitudeWidensLongitudeNotTheFormula() {
        val pts = listOf(GeoPoint(78.220, 15.630), GeoPoint(78.221, 15.640))
        val r = route(pts)
        val box = OfflineMapGeometry.area(r, 500)
        val dLat = pts.minOf { it.lat } - box.south
        assertEquals(500 / 111_000.0, dLat, 1e-3)
        assertTrue(pts.minOf { it.lon } - box.west > 4 * dLat)
    }

    @Test fun marginPast180IsTwoSmallBoxesNotARefusalAsTooLarge() {
        val pts = listOf(GeoPoint(-16.800, -179.999), GeoPoint(-16.798, -179.996))
        val before = pts.toList()
        val r = route(pts)
        val refused = assertThrows(IllegalArgumentException::class.java) { OfflineMapGeometry.area(r, 500) }
        assertTrue(refused.message, refused.message!!.contains("180"))
        assertTrue(refused.message, !refused.message!!.contains("étendue"))
        val boxes = OfflineMapGeometry.areas(r, 500)
        assertTrue(boxes.size >= 2)
        assertTrue(noWorld(boxes))
        assertTrue(boxes.sumOf { km2(it) } < 5)
        assertTrue(covered(pts, boxes))
        assertTrue(boxes.any { it.east > 179.0 })
        assertTrue(boxes.any { it.west < -179.0 && it.contains(pts[0]) })
        assertEquals(before, r.points)
    }

    @Test fun crossingBothDirectionsSplitsWithoutAWorldBox() {
        val eastward = listOf(GeoPoint(-16.80, 179.995, 10.0), GeoPoint(-16.80, -179.995, 30.0))
        val westward = eastward.reversed()
        for (pts in listOf(eastward, westward)) {
            val r = route(pts)
            assertThrows(IllegalArgumentException::class.java) { OfflineMapGeometry.area(r, 250) }
            val boxes = OfflineMapGeometry.areas(r, 250)
            assertTrue(noWorld(boxes))
            assertTrue(covered(pts, boxes))
            assertTrue(boxes.any { it.west > 170 })
            assertTrue(boxes.any { it.east < -170 })
            assertTrue(boxes.none { it.contains(pts[0]) && it.contains(pts[1]) })
            assertEquals(pts, r.points)
        }
    }

    @Test fun severalCrossingsStayLocal() {
        val pts = listOf(
            GeoPoint(-16.80, 179.99), GeoPoint(-16.80, -179.99),
            GeoPoint(-16.81, 179.98), GeoPoint(-16.81, -179.98),
        )
        val boxes = OfflineMapGeometry.areas(route(pts), 250)
        assertTrue(boxes.size >= 2)
        assertTrue(noWorld(boxes))
        assertTrue(covered(pts, boxes))
        assertTrue(boxes.all { it.east - it.west < 2 })
    }

    @Test fun longitudeAtTheCutAndInvalidGeometry() {
        val onCut = route(listOf(GeoPoint(-16.8, 180.0), GeoPoint(-16.8, 179.99)))
        val boxes = OfflineMapGeometry.areas(onCut, 250)
        assertTrue(covered(onCut.points, boxes) || boxes.any { it.east == 180.0 || it.west == -180.0 })
        assertTrue(noWorld(boxes))
        assertThrows(IllegalArgumentException::class.java) { OfflineMapGeometry.bounds(listOf(GeoPoint(86.0, 0.0))) }
        assertThrows(IllegalArgumentException::class.java) { OfflineMapGeometry.bounds(emptyList()) }
        assertThrows(IllegalArgumentException::class.java) { OfflineMapGeometry.area(route(listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 0.01))), 200) }
        val wide = route(listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 6.0)))
        val too = assertThrows(IllegalArgumentException::class.java) { OfflineMapGeometry.areas(wide, 500) }
        assertTrue(too.message, too.message!!.contains("étendue"))
    }

    @Test fun clipDoesNotDrawTheLongWayThroughGreenwich() {
        val jump = listOf(GeoPoint(-16.80, 179.99), GeoPoint(-16.80, -179.99))
        val feature = line(jump)
        assertNull(OfflineMapGeometry.clip(feature, MapBounds(-1.0, -17.0, 1.0, -16.0)))
        val east = OfflineMapGeometry.clip(feature, MapBounds(179.90, -16.90, 180.0, -16.70))
        assertNotNull(east)
        assertTrue(east!!.paths.flatten().any { it.lon > 179.9 })
        assertTrue(east.paths.flatten().none { abs(it.lon) < 10 })
        assertTrue(east.paths.all { path -> path.zipWithNext().all { (a, b) -> abs(b.lon - a.lon) <= 180 } })
        val west = OfflineMapGeometry.clip(feature, MapBounds(-180.0, -16.90, -179.90, -16.70))
        assertNotNull(west)
        assertTrue(west!!.paths.flatten().any { it.lon < -179.9 })
        assertTrue(west.paths.flatten().none { abs(it.lon) < 10 })
        val back = listOf(GeoPoint(-16.80, -179.99), GeoPoint(-16.80, 179.99))
        val westToEast = OfflineMapGeometry.clip(line(back), MapBounds(-180.0, -16.90, -179.90, -16.70))
        assertNotNull(westToEast)
        assertTrue(westToEast!!.paths.flatten().none { abs(it.lon) < 10 })
    }

    @Test fun pointsPolygonsAndOrdinaryLines() {
        val points = OfflineMapFeature(
            "p", OfflineMapLayer.SUMMIT_POI, "MultiPoint",
            listOf(listOf(GeoPoint(-16.8, 179.99)), listOf(GeoPoint(-16.8, -179.99))),
            OfflineMapGeometry.bounds(listOf(GeoPoint(-16.8, 179.99), GeoPoint(-16.8, -179.99))),
        )
        val kept = OfflineMapGeometry.clip(points, MapBounds(179.9, -16.9, 180.0, -16.7))
        assertEquals(1, kept!!.paths.sumOf { it.size })
        assertEquals(179.99, kept.paths.flatten().single().lon, 0.0)
        val ring = listOf(GeoPoint(-16.80, 179.98), GeoPoint(-16.80, -179.98), GeoPoint(-16.79, 179.99))
        val poly = OfflineMapFeature("g", OfflineMapLayer.WATER, "Polygon", listOf(ring), OfflineMapGeometry.bounds(ring))
        assertNull(OfflineMapGeometry.clip(poly, MapBounds(-1.0, -17.0, 1.0, -16.0)))
        val piece = OfflineMapGeometry.clip(poly, MapBounds(179.90, -16.90, 180.0, -16.70))
        assertNotNull(piece)
        assertTrue(piece!!.paths.all { path -> path.size >= 3 && path.all { it.lon > 170 || it.lon == -180.0 } })
        val plainA = GeoPoint(44.66, 6.77)
        val plainB = GeoPoint(44.67, 6.78)
        val plain = line(listOf(plainA, plainB))
        val same = OfflineMapGeometry.clip(plain, MapBounds(6.7, 44.6, 6.9, 44.8))
        assertEquals(listOf(plainA, plainB), same!!.paths.single())
    }

    @Test fun manyPointsStayBounded() {
        val straight = (0..19_999).map { GeoPoint(44.65, 6.77 + it * 0.00001) }
        val t0 = System.nanoTime()
        val one = OfflineMapGeometry.areas(route(straight), 500)
        val msStraight = (System.nanoTime() - t0) / 1e6
        assertEquals(1, one.size)
        assertTrue(km2(one.single()) <= 500)
        val zigzag = (0 until 400).flatMap {
            listOf(GeoPoint(-16.8, 179.995), GeoPoint(-16.8, -179.995))
        }
        val t1 = System.nanoTime()
        val many = OfflineMapGeometry.areas(route(zigzag), 250)
        val msZigzag = (System.nanoTime() - t1) / 1e6
        println("ANTIMERIDIAN 20000 points : ${"%.1f".format(msStraight)} ms, 1 emprise ; 400 franchissements : ${"%.1f".format(msZigzag)} ms, ${many.size} emprises")
        assertTrue(noWorld(many))
        assertTrue(covered(listOf(zigzag.first(), zigzag.last()), many))
        assertTrue(msStraight < 2_000 && msZigzag < 2_000)
    }

    private fun line(pts: List<GeoPoint>) = OfflineMapFeature(
        "l", OfflineMapLayer.ROADS, "LineString", listOf(pts), OfflineMapGeometry.bounds(pts),
    )
}
