package com.programmesport.regional

import com.programmesport.GeoPoint
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Style MapLibre 8 pour une archive déjà sur le disque.
 * `pmtiles://file://` est lu par MapLibre Android depuis 11.7.0 ; le projet est en 13.6.1.
 * `asset://` n'est pas utilisé : les lectures par plage y échouent.
 * Aucune URL http n'est émise. Les glyphes distants ne sont pas demandés.
 */
object RegionalMapStyle {
    fun fileUrl(absolutePath: String): String {
        require(absolutePath.startsWith("/") && !absolutePath.contains("://") && !absolutePath.contains(" "))
        return "pmtiles://file://$absolutePath"
    }

    fun json(archiveAbsolutePath: String, route: List<List<GeoPoint>> = emptyList(), attribution: String): String {
        val url = fileUrl(archiveAbsolutePath)
        val sources = buildJsonObject {
            put("regional", buildJsonObject {
                put("type", "vector")
                put("url", url)
            })
            put("route", buildJsonObject {
                put("type", "geojson")
                put("data", routeCollection(route))
            })
        }
        val layers = buildJsonArray {
            add(layer("ground", "background", null, paint("background-color" to "#F0EEE5")))
            add(line("water", "water", "#79AFC5", 1.4, 12))
            add(line("roads", "roads", "#5C5346", 1.8, 12))
            add(line("paths", "paths", "#2F6B45", 1.6, 13, dash = true))
            add(layer("places", "circle", "regional", paint(
                "circle-radius" to 3,
                "circle-color" to "#527364",
                "circle-stroke-color" to "#FFFDF7",
                "circle-stroke-width" to 1.5,
            ), "places", 14))
            add(line("route-halo", null, "#FFFDF7", 7.0, null))
            add(line("route-line", null, "#7051CA", 4.0, null))
        }
        val style = buildJsonObject {
            put("version", 8)
            put("name", "Programme Sport · carte régionale")
            put("sources", sources)
            put("layers", layers)
            put("metadata", buildJsonObject { put("attribution", attribution) })
        }
        return style.toString()
    }

    private fun routeCollection(route: List<List<GeoPoint>>): JsonObject {
        val lines = route.filter { segment -> segment.size >= 2 && segment.all { it.valid() } }
        return buildJsonObject {
            put("type", "FeatureCollection")
            put("features", JsonArray(lines.map { segment ->
                buildJsonObject {
                    put("type", "Feature")
                    put("properties", buildJsonObject { })
                    put("geometry", buildJsonObject {
                        put("type", "LineString")
                        put("coordinates", JsonArray(segment.map { point ->
                            JsonArray(listOf(JsonPrimitive(point.lon), JsonPrimitive(point.lat)))
                        }))
                    })
                }
            }))
        }
    }

    private fun line(id: String, sourceLayer: String?, color: String, width: Double, minZoom: Int?, dash: Boolean = false): JsonObject {
        val paint = buildJsonObject {
            put("line-color", color)
            put("line-width", width)
            if (dash) put("line-dasharray", JsonArray(listOf(JsonPrimitive(1), JsonPrimitive(1.4))))
        }
        val source = if (sourceLayer == null) "route" else "regional"
        return layer(id, "line", source, paint, sourceLayer, minZoom, lineCap = true)
    }

    private fun layer(
        id: String,
        type: String,
        source: String?,
        paint: JsonObject,
        sourceLayer: String? = null,
        minZoom: Int? = null,
        lineCap: Boolean = false,
    ): JsonObject = buildJsonObject {
        put("id", id)
        put("type", type)
        source?.let { put("source", it) }
        sourceLayer?.let { put("source-layer", it) }
        minZoom?.let { put("minzoom", it) }
        put("paint", paint)
        if (lineCap) put("layout", buildJsonObject {
            put("line-cap", "round")
            put("line-join", "round")
        })
    }

    private fun paint(vararg pairs: Pair<String, Any>): JsonObject = buildJsonObject {
        pairs.forEach { (key, value) ->
            when (value) {
                is String -> put(key, value)
                is Int -> put(key, value)
                is Double -> put(key, value)
                else -> error(key)
            }
        }
    }
}
