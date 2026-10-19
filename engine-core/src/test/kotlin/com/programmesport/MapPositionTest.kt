package com.programmesport

import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Coordonnées synthétiques ou déjà publiées (Guillestre, fixture du 12/10/2026).
 * Aucune position personnelle. Un écart de 200 m est un cas posé, pas une mesure Galaxy.
 */
class MapPositionTest {
    private val guillestre = GeoPoint(44.660355, 6.651146)

    @Test fun mercatorRoundTripStaysOnThePointAndGeoJsonDoesNotSwapAxes() {
        listOf(guillestre, GeoPoint(0.0, 0.0), GeoPoint(-44.66, -6.65), GeoPoint(46.2, 179.9), GeoPoint(44.0, -179.9)).forEach { point ->
            val back = MapMercator.geographic(MapMercator.worldX(point.lon), MapMercator.worldY(point.lat))
            assertTrue("${point.lat},${point.lon}", RouteMath.distance(point, back) < 0.05)
            val (lon, lat) = MapMercator.geoJsonLonLat(point)
            assertEquals(point.lon, lon, 0.0)
            assertEquals(point.lat, lat, 0.0)
            val swapped = GeoPoint(lon, lat)
            if (absLat(point) > 1.0 && kotlin.math.abs(point.lon) > 1.0)
                assertTrue(RouteMath.distance(point, swapped) > 1_000_000.0)
        }
    }

    @Test fun theMarkerSitsOnTheSameTileCornerAtSeveralZoomsDensitiesAndInsets() {
        val screens = listOf(1080 to 2400, 411 to 891, 1440 to 3120)
        val densities = listOf(1f, 2f, 3f, 3.5f)
        val zooms = listOf(12.0, 14.0, 15.0, 16.5, 17.0)
        screens.forEach { (width, height) ->
            densities.forEach { density ->
                zooms.forEach { zoom ->
                    val focalX = (width + 0 - 0) / 2.0
                    val focalY = (height + 0 - 480) / 2.0
                    val frame = MapMercator.frame(guillestre, zoom, density, focalX, focalY)
                    val z = floor(zoom).toInt()
                    val n = 1 shl z
                    val tileX = floor(MapMercator.worldX(guillestre.lon) * n).toInt()
                    val tileY = floor(MapMercator.worldY(guillestre.lat) * n).toInt()
                    val corner = MapMercator.geographic(tileX.toDouble() / n, tileY.toDouble() / n)
                    val screen = MapMercator.screen(corner, frame)
                    val tile = MapMercator.tileOrigin(tileX, tileY, z, frame)
                    assertEquals(tile.first, screen.first, 1e-6)
                    assertEquals(tile.second, screen.second, 1e-6)
                    val centre = MapMercator.screen(guillestre, frame)
                    assertEquals(focalX, centre.first, 1e-6)
                    assertEquals(focalY, centre.second, 1e-6)
                    val closed = MapMercator.unscreen(centre.first, centre.second, frame)
                    assertTrue(RouteMath.distance(guillestre, closed) < 0.05)
                    val shifted = MapMercator.unscreen(centre.first + 40.0, centre.second - 25.0, frame)
                    val back = MapMercator.screen(shifted, frame)
                    assertEquals(centre.first + 40.0, back.first, 1e-4)
                    assertEquals(centre.second - 25.0, back.second, 1e-4)
                }
            }
        }
    }

    @Test fun aSynthetic200MetreOffsetIsGroundDistanceNotAMarkerMove() {
        val north = RouteMath.destination(guillestre, 200.0, 0.0)
        assertEquals(200.0, RouteMath.distance(guillestre, north), 0.05)
        val frame = MapMercator.frame(guillestre, 15.0, 3f, 540.0, 1200.0)
        val here = MapMercator.screen(guillestre, frame)
        val there = MapMercator.screen(north, frame)
        val pixels = hypot(there.first - here.first, there.second - here.second)
        val metresPerPixel = 40075016.68557849 * cos(Math.toRadians(guillestre.lat)) / frame.scale
        assertEquals(200.0, pixels * metresPerPixel, 1.0)
        assertTrue(pixels > 50.0)
        val ring = MapMercator.accuracyRing(guillestre, 4.0)
        assertEquals(65, ring.size)
        ring.forEach { assertEquals(4.0, RouteMath.distance(guillestre, it), 0.05) }
        assertTrue(ring.none { RouteMath.distance(guillestre, it) > 10.0 })
    }

    @Test fun theOldFloatScaleDoesNotExplain200Metres() {
        listOf(12.0, 14.0, 15.0, 15.5, 17.0, 18.0).forEach { zoom ->
            listOf(1f, 2f, 2.75f, 3f, 3.5f, 4f).forEach { density ->
                val atFocus = PositionFidelity.legacyFloatGroundErrorM(guillestre, zoom, density, 0.0)
                val atEdge = PositionFidelity.legacyFloatGroundErrorM(guillestre, zoom, density, 1080.0)
                assertTrue("zoom=$zoom density=$density focus=$atFocus", atFocus.isFinite() && atFocus < 1e-6)
                assertTrue("zoom=$zoom density=$density edge=$atEdge", atEdge.isFinite() && atEdge < 0.001)
            }
        }
    }

    @Test fun aHalfTileIndexWouldBeAbout200MetresAtZoom16ButTheCornerIsNotShifted() {
        val zoom = 16
        val n = 1 shl zoom
        val frame = MapMercator.frame(guillestre, zoom.toDouble(), 3f, 540.0, 960.0)
        val tileX = floor(MapMercator.worldX(guillestre.lon) * n).toInt()
        val tileY = floor(MapMercator.worldY(guillestre.lat) * n).toInt()
        val corner = MapMercator.geographic(tileX.toDouble() / n, tileY.toDouble() / n)
        val screen = MapMercator.screen(guillestre, frame)
        val tile = MapMercator.tileOrigin(tileX, tileY, zoom, frame)
        val rendered = frame.scale / n
        assertTrue(screen.first - tile.first >= 0.0 && screen.first - tile.first < rendered)
        assertTrue(screen.second - tile.second >= 0.0 && screen.second - tile.second < rendered)
        assertEquals(tile.first, MapMercator.screen(corner, frame).first, 1e-6)
        assertEquals(tile.second, MapMercator.screen(corner, frame).second, 1e-6)
        val halfM = rendered / 2.0 * (40075016.68557849 * cos(Math.toRadians(guillestre.lat)) / frame.scale)
        assertEquals(217.5, halfM, 1.0)
        val over = MapMercator.sourceZoom(15.0, 3f, 0, 19)
        assertEquals(17, over)
        assertEquals(14, MapMercator.sourceZoom(14.0, 1f, 0, 19))
        assertEquals(19, MapMercator.sourceZoom(18.0, 3f, 0, 19))
        assertNull(MapMercator.sourceZoom(5.0, 1f, 6, 16))
        val z = over!!
        val count = 1 shl z
        val overFrame = MapMercator.frame(guillestre, 15.0, 3f, 200.0, 400.0)
        val ox = floor(MapMercator.worldX(guillestre.lon) * count).toInt()
        val oy = floor(MapMercator.worldY(guillestre.lat) * count).toInt()
        val origin = MapMercator.tileOrigin(ox, oy, z, overFrame)
        val at = MapMercator.screen(guillestre, overFrame)
        val side = overFrame.scale / count
        assertTrue(at.first - origin.first >= 0.0 && at.first - origin.first < side)
        assertTrue(at.second - origin.second >= 0.0 && at.second - origin.second < side)
    }

    @Test fun readingsSeparateMarkerProjectionReferenceCameraAndZoomWithoutNamingACause() {
        val beyond = PositionFidelity.read(
            markerM = 0.0, roundTripM = 0.0, referenceM = 200.0, cameraM = 0.0,
            startM = 12_000.0, accuracyM = 4.0, following = true,
        )
        assertTrue(beyond.any { it.kind == PositionFidelity.Kind.REFERENCE_BEYOND_RADIUS && it.lineFr.contains("200.0") && it.lineFr.contains("4.0") })
        assertTrue(beyond.none { it.kind == PositionFidelity.Kind.MARKER_DIFFERS || it.kind == PositionFidelity.Kind.CAMERA_AWAY_WHILE_FOLLOWING })
        assertTrue(beyond.all { !it.lineFr.contains("44.") && !it.lineFr.contains("GPS") && !it.lineFr.contains("tuile") })

        val marker = PositionFidelity.read(200.0, 0.0, null, null, null, 4.0, true)
        assertEquals(PositionFidelity.Kind.MARKER_DIFFERS, marker.single().kind)

        val free = PositionFidelity.read(0.0, 0.0, null, 5_000.0, null, 4.0, following = false)
        assertTrue(free.none { it.kind == PositionFidelity.Kind.CAMERA_AWAY_WHILE_FOLLOWING })
        val stuck = PositionFidelity.read(0.0, 0.0, null, 200.0, null, 4.0, following = true)
        assertEquals(PositionFidelity.Kind.CAMERA_AWAY_WHILE_FOLLOWING, stuck.single().kind)

        val place = PositionFidelity.read(0.0, 0.0, 200.0, 0.0, 190.0, 4.0, false)
        assertTrue(place.any { it.kind == PositionFidelity.Kind.START_NEAR_REFERENCE })

        val inside = PositionFidelity.read(0.0, 0.0, 3.0, null, null, 4.0, false)
        assertEquals(PositionFidelity.Kind.REFERENCE_INSIDE_RADIUS, inside.single().kind)

        assertEquals(PositionFidelity.Kind.ZOOM_LIKE_PIXELS, PositionFidelity.zoomRead(200.0, 15.0, 100.0, 16.0)!!.kind)
        assertEquals(PositionFidelity.Kind.ZOOM_LIKE_GROUND, PositionFidelity.zoomRead(200.0, 15.0, 200.0, 16.0)!!.kind)
        assertEquals(PositionFidelity.Kind.ZOOM_NOT_SEPARATED, PositionFidelity.zoomRead(200.0, 15.0, 140.0, 16.0)!!.kind)
        assertNull(PositionFidelity.zoomRead(200.0, 15.0, 200.0, 15.2))
    }

    @Test fun aNewerFixReplacesThePreviousPointAndDoesNotBlendIt() {
        val now = 10_000_000_000L
        val old = OutdoorLocationFix(guillestre, 4.0, now - 2_000_000_000L, "gps")
        val next = OutdoorLocationFix(RouteMath.destination(guillestre, 200.0, 90.0), 4.0, now - 1_000_000_000L, "gps")
        val kept = OutdoorProgress.acceptedFix(old, next, now)!!
        assertEquals(next.point.lat, kept.point.lat, 0.0)
        assertEquals(next.point.lon, kept.point.lon, 0.0)
        assertEquals(200.0, RouteMath.distance(guillestre, kept.point), 0.05)
        val late = OutdoorProgress.acceptedFix(kept, old, now)
        assertEquals(kept.point.lat, late!!.point.lat, 0.0)
        val clock = 40_000_000_000L
        val fresh = OutdoorLocationFix(guillestre, 4.0, clock - 1_000_000_000L, "gps")
        val stale = OutdoorLocationFix(RouteMath.destination(guillestre, 200.0, 180.0), 4.0, clock - 31_000_000_000L, "gps")
        val still = OutdoorProgress.acceptedFix(fresh, stale, clock)
        assertEquals(fresh.point.lat, still!!.point.lat, 0.0)
        assertEquals(fresh.point.lon, still.point.lon, 0.0)
    }

    private fun absLat(point: GeoPoint) = kotlin.math.abs(point.lat)
}
