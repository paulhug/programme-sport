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
        require(absolutePath.startsWith("/") && !absolutePath.startsWith("//") &&
            !absolutePath.contains("://") && absolutePath.none { it.code < 33 || it in "\\?#%" } &&
            absolutePath.split('/').none { it == "." || it == ".." })
        return "pmtiles://file://$absolutePath"
    }

    data class Fragments(val sources: JsonObject, val layers: JsonArray, val attribution: String)

    /** Explicit schemas share the geometric palette. Text is drawn by RegionalLabels
     * with local bitmap labels; no glyph/style URL from the online style is retained. */
    fun fragments(archiveAbsolutePath: String, metadataJson: String, attribution: String,
        dark: Boolean = false): Fragments {
        return when (RegionalStyleProfile.requireLocalReader(metadataJson)) {
            RegionalStyleProfile.Schema.REGIONAL_LINES_V1 -> legacyFragments(archiveAbsolutePath, attribution, dark)
            RegionalStyleProfile.Schema.OPENMAPTILES -> {
                val online = com.programmesport.map.VectorBasemapStyle.fragments(dark)
                val source = buildJsonObject { put("type", "vector"); put("url", fileUrl(archiveAbsolutePath)) }
                val layers = JsonArray(online.layers.map { it as JsonObject }.filter {
                    it["type"] != JsonPrimitive("symbol")
                }.map { layer -> JsonObject(layer + buildMap {
                    put("id", JsonPrimitive((layer.getValue("id") as JsonPrimitive).content.replaceFirst("basemap-", "regional-")))
                    if (layer.containsKey("source")) put("source", JsonPrimitive("regional"))
                }) })
                Fragments(JsonObject(mapOf("regional" to source)), layers, attribution)
            }
            else -> error(RegionalStyleProfile.UNKNOWN_REFUSAL)
        }
    }

    private fun legacyFragments(path: String, attribution: String, dark: Boolean): Fragments {
        val url = fileUrl(path)
        val p = com.programmesport.map.VectorBasemapStyle.palette(dark)
        val sources = buildJsonObject { put("regional", buildJsonObject {
            put("type", "vector"); put("url", url)
        }) }
        val layers = buildJsonArray {
            add(layer("regional-ground", "background", null, paint("background-color" to p.ground)))
            add(line("regional-water", "water", p.stream, 1.4, 12))
            if (!dark) add(line("regional-road-casing", "roads", p.casing, 4.4, 12))
            add(line("regional-roads", "roads", p.road, 3.0, 12))
            add(line("regional-paths", "paths", p.path, 1.6, 12, dash = true))
            add(layer("regional-places", "circle", "regional", paint(
                "circle-radius" to 3, "circle-color" to p.path,
                "circle-stroke-color" to p.halo, "circle-stroke-width" to 1.5,
            ), "places", 14, filter = JsonArray(listOf(JsonPrimitive("in"), JsonPrimitive("kind")) +
                RegionalLabels.LOCAL_POINT_KINDS.sorted().map(::JsonPrimitive))))
        }
        return Fragments(sources, layers, attribution)
    }

    /** Backward-compatible legacy-only document. New arbitrary imports must use
     * fragments(..., metadataJson, ...) after the store's archive validation. */
    fun json(archiveAbsolutePath: String, route: List<List<GeoPoint>> = emptyList(), attribution: String,
        dark: Boolean = false): String {
        val f = legacyFragments(archiveAbsolutePath, attribution, dark)
        val sources = JsonObject(f.sources + ("route" to buildJsonObject {
            put("type", "geojson"); put("data", routeCollection(route))
        }))
        val layers = buildJsonArray {
            f.layers.forEach { add(it) }
            add(line("route-halo", null, "#FFFDF7", 7.0, null))
            add(line("route-line", null, "#7051CA", 4.0, null))
        }
        return buildJsonObject {
            put("version", 8); put("name", "Programme Sport · carte régionale")
            put("sources", sources); put("layers", layers)
            put("metadata", buildJsonObject { put("attribution", attribution) })
        }.toString()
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
            if (dash) put("line-dasharray", JsonArray(listOf(JsonPrimitive(4), JsonPrimitive(2))))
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
        filter: kotlinx.serialization.json.JsonElement? = null,
    ): JsonObject = buildJsonObject {
        put("id", id)
        put("type", type)
        source?.let { put("source", it) }
        sourceLayer?.let { put("source-layer", it) }
        minZoom?.let { put("minzoom", it) }
        put("paint", paint)
        filter?.let { put("filter", it) }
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
