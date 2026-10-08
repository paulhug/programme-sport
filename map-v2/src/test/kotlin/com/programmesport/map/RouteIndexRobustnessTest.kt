package com.programmesport.map

import com.programmesport.GeoPoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cas soulevés par la revue Work du 7 octobre 2026 (docs/REVUE-INTEGRATION-CLAUDE-V2.md) : grille
 * non bornée sur la boîte de chaque arête, recherche en longitude non corrigée en latitude,
 * interpolation naïve à l'antiméridien. Chaque cas est un GPX que `GpxImport` de Work admet.
 */
class RouteIndexRobustnessTest {
    private fun route(vararg legs: List<GeoPoint>) =
        RunningRoute("r", "r", legs[0][0], legs.flatMap { it }, 0.0, null, null, mode = RunMode.EASY, computedAt = 0, segments = legs.toList(), imported = true)

    /** Point décalé de `eastM` mètres vers l'est et `northM` vers le nord. */
    private fun GeoPoint.moved(eastM: Double, northM: Double) = GeoPoint(
        lat + northM / 111_195.0,
        GeoWrap.normalizeLon(lon + eastM / (111_195.0 * Math.cos(Math.toRadians(lat)))),
    )

    @Test
    fun `une arete geante ne remplit pas sa boite englobante`() {
        // Un saut de ~1 500 km dans un GPX importé : l'ancienne grille aurait créé ~7 000 × 7 000 cellules.
        val a = GeoPoint(44.0, 6.0); val b = GeoPoint(54.0, 16.0)
        val t0 = System.nanoTime()
        val index = RouteIndex(route(listOf(a, b)))
        val ms = (System.nanoTime() - t0) / 1e6
        assertEquals(1, index.gridLongEdges)
        assertTrue("${index.gridCells} cellules", index.gridCells < 10)
        assertTrue("$ms ms", ms < 500)
        // Toujours retrouvée : la liste des arêtes longues est parcourue à chaque recherche.
        val mid = index.pointAt(index.lengthM / 2)!!.point
        assertNotNull(index.locate(mid.moved(30.0, 0.0), 50.0))
        // Une arête moyenne (~100 km) occupe des cellules proportionnelles à sa longueur, pas à sa surface.
        val medium = RouteIndex(route(listOf(GeoPoint(44.0, 6.0), GeoPoint(44.7, 6.9))))
        assertEquals(0, medium.gridLongEdges)
        assertTrue("${medium.gridCells} cellules", medium.gridCells < 2_000)
    }

    @Test
    fun `haute latitude - la portee en longitude suit cos(latitude)`() {
        // Tromsø (69,6° N) puis Longyearbyen (78,2° N) : un toucher à 240 m à l'est du tracé nord-sud.
        for (lat in listOf(45.0, 69.6, 78.2)) {
            val start = GeoPoint(lat, 18.9)
            val pts = (0..40).map { start.moved(0.0, it * 50.0) }
            val index = RouteIndex(route(pts))
            val probe = pts[20].moved(240.0, 0.0)
            val hit = index.locate(probe, 250.0)
            assertNotNull("latitude $lat : position à 240 m manquée", hit)
            assertEquals("latitude $lat", 240.0, hit!!.offsetM, 2.0)
            // Et pas de faux positif au-delà de la tolérance.
            assertEquals(null, index.locate(pts[20].moved(270.0, 0.0), 250.0))
        }
    }

    @Test
    fun `antimeridien - interpolation, projection et recherche continues`() {
        // Taveuni (Fidji) traverse 180° : 179,98° E → -179,98° (soit 180,02° E), ~4,2 km.
        val a = GeoPoint(-16.8, 179.98); val b = GeoPoint(-16.8, -179.98)
        val index = RouteIndex(route(listOf(a, b)))
        assertEquals(RouteIndex.haversine(a, b), index.lengthM, 1e-6)
        assertTrue("4,3 km et non 38 000 km", index.lengthM in 4_000.0..4_500.0)
        val mid = index.pointAt(index.lengthM / 2)!!.point
        assertTrue("milieu ${mid.lon}", kotlin.math.abs(kotlin.math.abs(mid.lon) - 180.0) < 1e-6)
        assertEquals(-16.8, mid.lat, 1e-9)
        // Un toucher de chaque côté de l'antiméridien est projeté sur le bon point.
        listOf(GeoPoint(-16.8005, 179.995), GeoPoint(-16.8005, -179.995)).forEach { p ->
            val hit = index.locate(p, 100.0)
            assertNotNull("$p", hit)
            assertTrue("écart ${hit!!.offsetM}", hit.offsetM in 50.0..60.0)
            assertTrue(kotlin.math.abs(GeoWrap.deltaLon(p.lon, hit.point.lon)) < 1e-6)
        }
        // Cadrage : une boîte de quelques kilomètres, centrée sur l'antiméridien, pas tout le globe.
        val box = CameraPlanner.bounds(listOf(a, b))!!
        assertTrue("largeur ${box.east - box.west}°", box.east - box.west < 0.1)
        val cam = CameraPlanner.fit(box, Viewport(1080, 2200, 2.75f))
        assertTrue("zoom ${cam.zoom}", cam.zoom > 10)
        assertTrue(kotlin.math.abs(kotlin.math.abs(cam.center.lon) - 180.0) < 0.01)
        // Simplification de rendu : continue à travers 180°.
        val dense = (0..100).map { GeoWrap.interpolate(a, b, it / 100.0) }
        assertEquals(2, RenderSimplifier.simplify(dense, 1.0).size)
    }

    @Test
    fun `utilitaires de longitude`() {
        assertEquals(0.04, GeoWrap.deltaLon(179.98, -179.98), 1e-9)
        assertEquals(-0.04, GeoWrap.deltaLon(-179.98, 179.98), 1e-9)
        assertEquals(180.0, GeoWrap.deltaLon(0.0, 180.0), 1e-9)
        assertEquals(-180.0, GeoWrap.normalizeLon(180.0), 1e-9)
        assertEquals(10.0, GeoWrap.normalizeLon(370.0), 1e-9)
        assertEquals(0.0, GeoWrap.normalizeLon(-0.0), 0.0)
    }
}
