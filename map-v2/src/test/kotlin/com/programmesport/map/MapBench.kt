package com.programmesport.map

import com.programmesport.GeoPoint
import com.programmesport.MapBounds
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * Styles V2 remplis avec le trek public réel, et mesures JVM de la préparation des données :
 *     tools/v2/harness.sh run com.programmesport.map.MapBench <dossier>
 * (rendu et validation : tools/v2/maplibre-lab/).
 */
object MapBench {
    private fun filled(style: JsonObject, route: com.programmesport.RunningRoute, cursor: GeoPoint?): JsonObject {
        val sources = style.getValue("sources").jsonObject.toMutableMap()
        fun put(id: String, json: String) { sources[id] = JsonObject(mapOf("type" to kotlinx.serialization.json.JsonPrimitive("geojson"), "data" to Json.parseToJsonElement(json))) }
        put("route", RouteGeoJson.legs(route))
        put("waypoints", RouteGeoJson.waypoints(route))
        put("profile-cursor", RouteGeoJson.point(cursor))
        return JsonObject(style + ("sources" to JsonObject(sources)))
    }

    private inline fun timeUs(repeat: Int, block: () -> Unit): Double {
        repeat(3) { block() }
        val s = System.nanoTime(); repeat(repeat) { block() }; return (System.nanoTime() - s) / 1e3 / repeat
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val out = File(args.firstOrNull() ?: "map-bench").apply { mkdirs() }
        val trek = PublicTrek.route
        val index = RouteIndex(trek)
        val cursor = index.pointAt(index.legs[2].startM + 1200)!!.point
        val modes = mapOf(
            "v2-light" to MapStyleV2.Options(MapThemeMode.LIGHT),
            "v2-dark" to MapStyleV2.Options(MapThemeMode.DARK),
            "v2-local-dark" to MapStyleV2.Options(MapThemeMode.DARK, local = true, coverage = CameraPlanner.bounds(trek.points)),
        )
        modes.forEach { (name, o) -> File(out, "$name.json").writeText(filled(MapStyleV2.build(o), trek, cursor).toString()) }
        val bounds = CameraPlanner.bounds(trek.points)!!
        val cam = CameraPlanner.fit(bounds, Viewport(1080, 1350, 2.0f), Insets(64, 64, 64, 64))
        File(out, "camera.json").writeText("""{"lon":${cam.center.lon},"lat":${cam.center.lat},"zoom":${cam.zoom},"cursor":[${cursor.lon},${cursor.lat}]}""")

        val buildUs = timeUs(50) { RouteIndex(trek) }
        val rnd = java.util.Random(3)
        val taps = (1..2000).map { index.pointAt(rnd.nextDouble() * index.lengthM)!!.point.let { p -> GeoPoint(p.lat + (rnd.nextDouble() - .5) * 4e-4, p.lon + (rnd.nextDouble() - .5) * 4e-4) } }
        val locateUs = timeUs(5) { taps.forEach { index.locate(it, 40.0) } } / taps.size
        val pointUs = timeUs(5) { (0 until 2000).forEach { index.pointAt(index.lengthM * it / 2000) } } / 2000
        val full = RouteGeoJson.legs(trek)
        val tol12 = RenderSimplifier.toleranceFor(12.0, 44.65)
        val simplified = RouteGeoJson.legs(trek, tol12)
        val geoUs = timeUs(20) { RouteGeoJson.legs(trek) }
        val simpUs = timeUs(20) { RouteGeoJson.legs(trek, tol12) }
        val points = trek.points.size
        val kept = Json.parseToJsonElement(simplified).jsonObject.toString().count { it == '[' } - 6
        println("trek public réel : $points points, 5 tronçons, %.1f km".format(index.lengthM / 1000))
        println("index : construction %.0f µs ; carte→profil %.1f µs/toucher ; profil→carte %.2f µs".format(buildUs, locateUs, pointUs))
        println("GeoJSON complet : %d octets en %.0f µs ; simplifié zoom 12 (tolérance %.1f m) : %d octets en %.0f µs".format(full.length, geoUs, tol12, simplified.length, simpUs))
        println("caméra : zoom %.2f".format(cam.zoom))
    }
}
