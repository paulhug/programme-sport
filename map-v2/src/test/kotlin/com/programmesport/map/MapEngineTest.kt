package com.programmesport.map

import com.programmesport.GeoPoint
import com.programmesport.MapBounds
import com.programmesport.OfflineMapFeature
import com.programmesport.OfflineMapLayer
import com.programmesport.RouteMath
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import kotlin.math.abs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapEngineTest {
    private val trek = PublicTrek.route
    private val index = RouteIndex(trek)

    @Test
    fun `le trek public reel - cinq troncons, distances de RouteMath et d IGN`() {
        assertTrue(RouteMath.valid(trek))
        assertEquals(5, index.legs.size)
        val routeMath = PublicTrek.legs.sumOf { leg -> leg.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) } }
        assertEquals(routeMath, index.lengthM, 1e-6)
        index.legs.forEachIndexed { i, leg -> assertEquals("tronçon $i", PublicTrek.ignDistances[i], leg.lengthM, PublicTrek.ignDistances[i] * 0.01) }
    }

    @Test
    fun `profil vers carte vers profil - aller-retour exact, jamais entre deux troncons`() {
        var worst = 0.0
        for (k in 0..400) {
            val d = index.lengthM * k / 400
            val pos = index.pointAt(d)!!
            val back = index.locate(pos.point, 5.0, near = d)!!
            worst = maxOf(worst, abs(back.distanceM - d))
            assertTrue(back.offsetM < 0.5)
        }
        assertTrue("écart maximal $worst m", worst < 1.0)
        // À la jonction, le point appartient au tronçon qui se termine : pas de ligne entre deux tronçons.
        val end0 = index.pointAt(index.legs[0].endM)!!
        assertEquals(0, end0.leg)
        assertEquals(PublicTrek.legs[0].last(), end0.point)
        // Ceillac : départ du tronçon 2 et arrivée du trek. Deux passages, tous deux rendus.
        val ceillac = PublicTrek.legs[1].first()
        val passes = index.locateAll(ceillac, 30.0)
        assertTrue("passages : ${passes.map { it.distanceM.toInt() }}", passes.size >= 2)
        assertEquals(index.legs[1].startM, index.locate(ceillac, 30.0, near = index.legs[1].startM + 5)!!.distanceM, 30.0)
        assertEquals(index.lengthM, index.locate(ceillac, 30.0, near = index.lengthM - 5)!!.distanceM, 60.0)
        assertNull(index.pointAt(index.lengthM + 10))
        assertNull(index.pointAt(-1.0))
    }

    @Test
    fun `carte vers profil - tolerance stricte`() {
        val onRoute = index.pointAt(20_000.0)!!.point
        val far = GeoPoint(onRoute.lat + 0.01, onRoute.lon) // ~1,1 km au nord
        assertNull(index.locate(far, 100.0))
        val near = GeoPoint(onRoute.lat + 0.0002, onRoute.lon) // ~22 m
        assertEquals(20_000.0, index.locate(near, 60.0)!!.distanceM, 60.0)
        assertTrue(MapTapRouter.route(near, index, 15.0) is MapEvent.RouteTapped)
        assertTrue(MapTapRouter.route(far, index, 15.0) is MapEvent.MapTapped)
    }

    @Test
    fun `relief absent - aucun total presente comme complet, aucune altitude inventee`() {
        val profile = RouteProfile(index)
        assertEquals(listOf(0, 1, 2, 3, 4), profile.stats.legsWithoutRelief)
        assertNull(profile.stats.ascentM)
        assertNull(profile.stats.partialAscentM)
        assertNull(profile.elevationAt(10_000.0))
        val lines = RouteAccessibility.summary(trek, profile, PublicTrek.stops.map { it.first })
        assertTrue(lines.first(), lines.first().contains("en 5 tronçons") && lines.first().contains("relief non disponible"))
        assertTrue(lines[1].startsWith("Tronçon 1 : Guillestre → Ceillac, 12,"))
    }

    @Test
    fun `relief synthetique - meme hysteresis que RouteMath, pas d interpolation entre troncons`() {
        // Données CONSTRUITES pour le test (pas une route réelle) : deux tronçons, le second sans relief.
        val a = (0..60).map { GeoPoint(45.0 + it * 0.0005, 6.0, 1000.0 + 40 * kotlin.math.sin(it / 6.0) + (it % 3)) }
        val b = (0..30).map { GeoPoint(45.04 + it * 0.0005, 6.01) }
        val route = RunningRoute("syn", "Synthétique", a.first(), a + b, 5000.0, null, null, mode = RunMode.TRAIL, computedAt = 0, segments = listOf(a, b),
            elevationSegments = listOf(a, emptyList()))
        val profile = RouteProfile(RouteIndex(route))
        assertEquals(RouteMath.ascent(a)!!, RouteProfile.hysteresis(a.map { it.elevation!! }).first, 1e-9)
        assertNull("un tronçon sans relief interdit le total", profile.stats.ascentM)
        assertEquals(RouteMath.ascent(a)!!, profile.stats.partialAscentM!!, 1e-9)
        assertEquals(listOf(1), profile.stats.legsWithoutRelief)
        assertNotNull(profile.elevationAt(500.0))
        assertNull(profile.elevationAt(profile.index.legs[1].startM + 100))
    }

    @Test
    fun `camera - le cadrage contient tout le trek, au-dessus de la feuille basse`() {
        val bounds = CameraPlanner.bounds(trek.points)!!
        val vp = Viewport(1080, 2340, 2.75f)
        val insets = Insets(bottom = 900)
        val cam = CameraPlanner.fit(bounds, vp, insets, tileSize = 512.0)
        assertTrue(cam.zoom in 10.0..13.0)
        // Les quatre coins du trek tombent dans la zone utile (au-dessus de la feuille).
        val scale = 512.0 * Math.pow(2.0, cam.zoom)
        fun px(p: GeoPoint) = (CameraPlanner.mercX(p.lon) - CameraPlanner.mercX(cam.center.lon)) * scale * vp.density + vp.widthPx / 2.0 to
            (CameraPlanner.mercY(p.lat) - CameraPlanner.mercY(cam.center.lat)) * scale * vp.density + vp.heightPx / 2.0
        trek.points.forEach { p -> val (x, y) = px(p); assertTrue(x in -1.0..vp.widthPx + 1.0 && y in -1.0..(vp.heightPx - insets.bottom) + 1.0) }
        assertEquals(45.3, CameraPlanner.latOf(CameraPlanner.mercY(45.3)), 1e-9)
        assertEquals(0L, CameraAnimation.forMotion(reducedMotion = true).durationMs)
        assertTrue(CameraAnimation.forMotion(reducedMotion = false).durationMs in 200..350)
    }

    @Test
    fun `simplification de rendu - fidele a la tolerance, extremites et etapes gardees`() {
        val leg = PublicTrek.legs[3]
        val tol = RenderSimplifier.toleranceFor(12.0, leg.first().lat)
        val keep = setOf(1000)
        val s = RenderSimplifier.simplify(leg, tol, keep)
        assertTrue("${leg.size} → ${s.size}", s.size < leg.size * 0.4)
        assertEquals(leg.first(), s.first()); assertEquals(leg.last(), s.last()); assertTrue(leg[1000] in s)
        val simplified = RouteIndex(RunningRoute("s", "s", s.first(), s, 1000.0, null, null, mode = RunMode.TRAIL, computedAt = 0))
        assertTrue(leg.all { simplified.locate(it, tol * 1.05) != null })
    }

    @Test
    fun `GeoJSON - un tronçon par entite, etapes typees`() {
        val legs = Json.parseToJsonElement(RouteGeoJson.legs(trek)).jsonObject["features"]!!.jsonArray
        assertEquals(5, legs.size)
        assertEquals(PublicTrek.legs[2].size, legs[2].jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray.size)
        val stops = Json.parseToJsonElement(RouteGeoJson.waypoints(trek)).jsonObject["features"]!!.jsonArray.map { it.jsonObject["properties"]!!.jsonObject["role"]!!.jsonPrimitive.content }
        assertEquals(listOf("start", "stage", "stage", "stage", "stage", "finish"), stops)
        assertTrue(RouteGeoJson.quote("a\"b").contains("\\\""))
    }

    @Test
    fun `hierarchie des lieux - nommes seulement, rang puis budget de zoom`() {
        fun f(layer: OfflineMapLayer, name: String?, lat: Double) = OfflineMapFeature("$layer-$name", layer, "Point", listOf(listOf(GeoPoint(lat, 6.8))), MapBounds(6.79, lat - .001, 6.81, lat + .001), name)
        val features = listOf(f(OfflineMapLayer.LOCALITIES, "Le Pré", 44.6), f(OfflineMapLayer.SUMMIT_POI, "Tête de la Cula", 44.61), f(OfflineMapLayer.PLACES, "Refuge X", 44.62),
            f(OfflineMapLayer.PLACES, "Aire de pique-nique", 44.63), f(OfflineMapLayer.SUMMIT_POI, null, 44.64), f(OfflineMapLayer.TRANSPORT, "Parking", 44.65))
        assertEquals(listOf("Tête de la Cula", "Refuge X"), PoiHierarchy.labels(features, 13.0).map { it.text })
        assertEquals(listOf("Tête de la Cula", "Refuge X", "Le Pré"), PoiHierarchy.labels(features, 16.0).map { it.text })
        assertEquals(emptyList<String>(), PoiHierarchy.labels(features, 11.0).map { it.text })
    }

    @Test
    fun `style V2 - memes identifiants que Work, URL identiques, aucune ressource interdite`() {
        listOf(MapStyleV2.Options(), MapStyleV2.Options(MapThemeMode.DARK, BaseRasterLayer.entries.toList()), MapStyleV2.Options(local = true, coverage = MapBounds(6.6, 44.6, 6.9, 44.75))).forEach { o ->
            val style = MapStyleV2.build(o)
            assertEquals(emptyList<String>(), StyleLint.check(style))
        }
        val ids = MapStyleV2.build(MapStyleV2.Options(local = true, coverage = MapBounds(6.6, 44.6, 6.9, 44.75))).getValue("layers").jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content }.toSet()
        val workIds = setOf("warm-ground", "local-VEGETATION", "local-WATER", "local-BUILDINGS", "local-CONTOURS", "local-STREAMS", "local-ROADS", "local-poi",
            "alternative-halo", "alternative-lines", "route-glow", "route-halo", "route-line", "waypoints-marker", "origin-marker", "venue-marker", "inspection-marker",
            "place-labels", "coverage-border", "live-accuracy-disk", "live-position-halo", "live-position-dot")
        assertTrue("identifiants de Work manquants : ${workIds - ids}", ids.containsAll(workIds))
        // Même URL que MapLayer.url de Work (RouteMath.query, même ordre de paramètres).
        val expected = "https://data.geopf.fr/wmts?" + RouteMath.query(linkedMapOf("SERVICE" to "WMTS", "REQUEST" to "GetTile", "VERSION" to "1.0.0",
            "LAYER" to "GEOGRAPHICALGRIDSYSTEMS.PLANIGNV2", "STYLE" to "normal", "FORMAT" to "image/png", "TILEMATRIXSET" to "PM_0_19", "TILEMATRIX" to "14", "TILEROW" to "5830", "TILECOL" to "8504"))
        assertEquals(expected, BaseRasterLayer.IGN.url(8504, 5830, 14))
        assertEquals(expected, BaseRasterLayer.IGN.template().replace("{z}", "14").replace("{y}", "5830").replace("{x}", "8504"))
    }

    @Test
    fun `controle de style - chaque defaut connu est nomme`() {
        val good = MapStyleV2.build()
        fun with(vararg e: Pair<String, kotlinx.serialization.json.JsonElement>) = JsonObject(good + e.toMap())
        assertTrue(StyleLint.check(with("glyphs" to JsonPrimitive("https://fonts.example/{fontstack}/{range}.pbf"))).any { it.contains("glyphs") })
        val badSource = JsonObject(good.getValue("sources").jsonObject + ("evil" to JsonObject(mapOf("type" to JsonPrimitive("raster"), "tiles" to JsonArray(listOf(JsonPrimitive("https://tiles.example/{z}/{x}/{y}.png")))))))
        assertTrue(StyleLint.check(with("sources" to badSource)).any { it.contains("hôte non autorisé") })
        val urlData = JsonObject(good.getValue("sources").jsonObject + ("remote" to JsonObject(mapOf("type" to JsonPrimitive("geojson"), "data" to JsonPrimitive("https://x.example/a.json")))))
        assertTrue(StyleLint.check(with("sources" to urlData)).any { it.contains("GeoJSON par URL") })
        val layers = good.getValue("layers").jsonArray
        assertTrue(StyleLint.check(with("layers" to JsonArray(layers + layers.first()))).any { it.contains("en double") })
        val textLayer = JsonObject(mapOf("id" to JsonPrimitive("t"), "type" to JsonPrimitive("symbol"), "source" to JsonPrimitive("labels"), "layout" to JsonObject(mapOf("text-field" to JsonPrimitive("x")))))
        assertTrue(StyleLint.check(with("layers" to JsonArray(layers + textLayer))).any { it.contains("text-field") })
    }
}
