package com.programmesport.map

import kotlinx.serialization.json.*

/** Original style over OpenMapTiles schema. Candidate colours/hierarchy await Claude's visa.
 * Fragments go below IGN and private route/position overlays. No sprites or downloaded style.
 * Regional PMTiles currently use a different local schema: keep RegionalMapStyle for those files.
 */
object VectorBasemapStyle {
    data class Fragments(val sources: JsonObject, val layers: JsonArray, val glyphs: String)

    fun fragments(dark: Boolean, resource: (String) -> String = { it }): Fragments {
        val p = palette(dark)
        val sources = buildJsonObject { put(VectorBasemapSource.SOURCE_ID, buildJsonObject {
            put("type", "vector"); put("tiles", array(resource(VectorBasemapSource.TILES)))
            put("minzoom", 0); put("maxzoom", VectorBasemapSource.MAX_ZOOM)
            put("attribution", VectorBasemapSource.ATTRIBUTION_HTML)
        }) }
        val layers = buildJsonArray {
            add(layer("ground", "background", paint = obj("background-color" to JsonPrimitive(p.ground))))
            add(layer("vegetation", "fill", "landcover", obj("fill-color" to JsonPrimitive(p.vegetation)),
                classes("wood", "grass", "farmland", "wetland")))
            add(layer("park", "fill", "park", obj("fill-color" to JsonPrimitive(p.vegetation), "fill-opacity" to JsonPrimitive(.6))))
            add(layer("water", "fill", "water", obj("fill-color" to JsonPrimitive(p.water))))
            add(line("streams", "waterway", p.stream, .6, 2.0))
            add(layer("buildings", "fill", "building", obj("fill-color" to JsonPrimitive(p.building)), minzoom = 13))
            add(line("road-casing", "transportation", p.casing, 1.0, 8.0,
                classes("motorway", "trunk", "primary", "secondary", "tertiary", "minor", "service")))
            add(line("roads", "transportation", p.road, .5, 5.5,
                classes("motorway", "trunk", "primary", "secondary", "tertiary", "minor", "service")))
            add(line("tracks", "transportation", p.path, .6, 2.7, classes("track"), 10))
            add(line("paths", "transportation", p.path, .5, 2.3, classes("path"), 11, true))
            add(layer("place-labels", "symbol", "place", obj("text-color" to JsonPrimitive(p.text),
                "text-halo-color" to JsonPrimitive(p.halo), "text-halo-width" to JsonPrimitive(1.3)),
                layout = textLayout(false)))
            add(layer("road-labels", "symbol", "transportation_name", obj("text-color" to JsonPrimitive(p.text),
                "text-halo-color" to JsonPrimitive(p.halo), "text-halo-width" to JsonPrimitive(1.4)),
                minzoom = 13, layout = textLayout(true)))
            add(layer("water-labels", "symbol", "water_name", obj("text-color" to JsonPrimitive(p.text),
                "text-halo-color" to JsonPrimitive(p.water), "text-halo-width" to JsonPrimitive(1.2)),
                minzoom = 10, layout = textLayout(false)))
            // No synthetic contours, hillshade or safety/access claim: the source has no DEM.
        }
        return Fragments(sources, layers, resource(VectorBasemapSource.GLYPHS))
    }

    fun json(dark: Boolean, resource: (String) -> String = { it }): String {
        val f = fragments(dark, resource)
        return buildJsonObject {
            put("version", 8); put("name", "Expérience 2027 · " + if (dark) "Nuit" else "Jour")
            put("sources", f.sources); put("layers", f.layers); put("glyphs", f.glyphs)
        }.toString()
    }

    internal fun palette(dark: Boolean): Palette = if (dark) Palette("#14292C", "#1C3C37", "#153F52", "#668B99", "#294342", "#566865", "#A8B5AB", "#8BD47F", "#E5F1E9", "#14292C")
        else Palette("#F0EEE5", "#CDDCC8", "#8DBDCF", "#5794AE", "#D7D2C6", "#C3B6A1", "#FFFDF7", "#2E7A28", "#253B37", "#F0EEE5")

    internal data class Palette(val ground: String, val vegetation: String, val water: String,
        val stream: String, val building: String, val casing: String, val road: String,
        val path: String, val text: String, val halo: String)
    private fun array(vararg values: String) = JsonArray(values.map(::JsonPrimitive))
    private fun obj(vararg values: Pair<String, JsonElement>) = JsonObject(mapOf(*values))
    private fun classes(vararg values: String) = JsonArray(listOf(JsonPrimitive("in"), JsonPrimitive("class")) + values.map(::JsonPrimitive))
    private fun layer(id: String, type: String, sourceLayer: String? = null, paint: JsonObject,
        filter: JsonElement? = null, minzoom: Int? = null, layout: JsonObject? = null) = buildJsonObject {
        put("id", "basemap-$id"); put("type", type); put("paint", paint)
        sourceLayer?.let { put("source", VectorBasemapSource.SOURCE_ID); put("source-layer", it) }
        filter?.let { put("filter", it) }; minzoom?.let { put("minzoom", it) }; layout?.let { put("layout", it) }
    }
    private fun line(id: String, source: String, colour: String, low: Double, high: Double,
        filter: JsonElement? = null, minzoom: Int? = null, dash: Boolean = false): JsonObject {
        val paint = buildJsonObject {
            put("line-color", colour)
            put("line-width", buildJsonArray { add("interpolate"); add(array("linear")); add(array("zoom")); add(5); add(low); add(16); add(high) })
            if (dash) put("line-dasharray", buildJsonArray { add(2); add(1.6) })
        }
        return layer(id, "line", source, paint, filter, minzoom,
            obj("line-cap" to JsonPrimitive("round"), "line-join" to JsonPrimitive("round")))
    }
    private fun textLayout(line: Boolean) = buildJsonObject {
        put("text-field", buildJsonArray { add("coalesce"); add(array("get", "name:fr")); add(array("get", "name")); add("") })
        put("text-font", array(VectorBasemapSource.FONT)); put("text-size", if (line) 11 else 13)
        put("text-max-width", 9); put("text-padding", 3); put("text-allow-overlap", false)
        if (line) put("symbol-placement", "line")
    }
}
