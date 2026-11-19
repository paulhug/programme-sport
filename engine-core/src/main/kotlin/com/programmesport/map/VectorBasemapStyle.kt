package com.programmesport.map

import kotlinx.serialization.json.*

/** CW076: outdoor-first OpenMapTiles geometry and labels. No remote style, sprites, DEM or invented contours.
 * These fragments stay below optional IGN and the product's private overlays.
 */
object VectorBasemapStyle {
    data class Fragments(val sources: JsonObject, val layers: JsonArray, val glyphs: String)

    /** Shared with local bitmap labels: no duplicated light/dark colour tables in Android. */
    data class Palette(val ground: String, val vegetation: String, val grass: String, val rock: String,
        val snow: String, val water: String, val stream: String, val building: String, val urban: String,
        val casing: String, val road: String, val primary: String, val motorway: String, val rail: String,
        val path: String, val cycle: String, val text: String, val waterText: String, val pathText: String,
        val halo: String)

    fun palette(dark: Boolean): Palette = if (dark) Palette(
        "#1E211F", "#25332A", "#27302A", "#34312C", "#3A4246", "#28485A", "#3D6B82", "#2C2E2C", "#242725",
        "#6E6352", "#3A3D3A", "#454845", "#4E4A40", "#6A6258", "#E08B5E", "#5FA2E0", "#D8D2C6", "#7FC3B8", "#E7A07A", "#1E211F")
        else Palette("#F0EEE5", "#CDDCC8", "#DCE5D3", "#DAD3C7", "#F4F7F8", "#8DBDCF", "#79AFC5", "#E3DED3", "#E9E5DB",
            "#C9BFB2", "#FFFDF7", "#FFFDF7", "#F4E7CF", "#8A7D6C", "#C06D45", "#267BC4", "#5C5346", "#237E73", "#9A5434", "#F0EEE5")

    fun fragments(dark: Boolean, resource: (String) -> String = { it }): Fragments {
        val p = palette(dark)
        val source = buildJsonObject {
            put("type", "vector"); put("tiles", strings(resource(VectorBasemapSource.TILES)))
            put("minzoom", 0); put("maxzoom", VectorBasemapSource.MAX_ZOOM)
            put("attribution", VectorBasemapSource.ATTRIBUTION_HTML)
        }
        val secondary = classes("secondary", "tertiary", "minor", "service", "residential")
        val primary = classes("primary", "trunk")
        val motorway = classes("motorway")
        val cycle = eitherField("cycleway")
        val tracks = expression("all", eitherField("track"), expression("!", cycle))
        // OMT exports highway=footway as class=path/subclass=footway. It does NOT export
        // the OSM footway=sidewalk/crossing tag, so never pretend those can be distinguished.
        // CW081: pedestrian streets and steps share the existing thin footway treatment.
        val footways = expression("all", eitherField("footway", "pedestrian", "steps"), expression("!", cycle))
        val paths = expression("all", eitherField("path", "pedestrian", "steps", "bridleway"),
            expression("!", cycle), expression("!", footways))
        val allPaths = expression("any", tracks, paths, footways, cycle)
        val outdoors = eitherField("alpine_hut", "wilderness_hut", "shelter", "drinking_water", "water_point", "spring")
        val layers = buildJsonArray {
            add(layer("ground", "background", paint = obj("background-color" to value(p.ground))))
            add(fill("urban", "landuse", p.urban, classes("residential")))
            add(fill("vegetation", "landcover", p.vegetation, eitherField("wood", "forest")))
            add(fill("grass", "landcover", p.grass, eitherField("grass", "grassland", "meadow")))
            add(fill("park", "park", p.grass))
            add(fill("rock", "landcover", p.rock, eitherField("rock", "scree", "bare_rock")))
            add(fill("snow", "landcover", p.snow, eitherField("ice", "glacier", "snow")))
            add(fill("water", "water", p.water))
            add(line("streams", "waterway", p.stream, 1.0, expression("!", classes("river", "canal")), bounded = true))
            add(line("rivers", "waterway", p.stream, 3.0, classes("river", "canal"), bounded = true))
            add(layer("buildings", "fill", "building", obj("fill-color" to value(p.building), "fill-opacity" to value(.6)), minzoom = 14))
            // CW081: pedestrian background detail stays below every street and its casing.
            add(line("footways", "transportation", p.road, .6, footways, 12,
                width = expression("interpolate", expression("linear"), expression("zoom"), 5, .09, 15, .6, 17, 1.0),
                opacity = .5))
            // All road casings disappear below z11 and in the dark theme.
            if (!dark) {
                add(line("secondary-casing", "transportation", p.casing, 4.4, secondary, 11))
                add(line("road-casing", "transportation", "#B5A994", 5.4, primary, 11))
                add(line("motorway-casing", "transportation", "#B5A994", 6.4, motorway, 11))
            }
            add(line("secondary-roads", "transportation", p.road, 3.0, secondary))
            add(line("roads", "transportation", p.primary, 4.0, primary))
            add(line("motorways", "transportation", p.motorway, 5.0, motorway))
            add(line("rail-ties", "transportation", p.rail, 3.0, classes("rail"), 11, expression(.2, 3.0)))
            add(line("rail", "transportation", p.rail, 1.0, classes("rail"), 10))
            // Trails are drawn after every road: they cannot disappear under a secondary road.
            add(line("tracks", "transportation", p.path, 1.6, tracks, 12, expression(4, 2)))
            add(line("paths", "transportation", p.path, 1.6, paths, 12, expression(4, 2)))
            add(line("cycleways", "transportation", p.cycle, 1.6, cycle, 12, expression(4, 2)))
            add(label("place-labels", "place", p.text, p, VectorBasemapSource.FONT_BOLD,
                classes("city", "town", "village", "hamlet", "suburb", "neighbourhood"), 4))
            add(label("peak-labels", "mountain_peak", p.text, p, VectorBasemapSource.FONT_ITALIC,
                minzoom = 11, field = peakName()))
            add(label("water-labels", "water_name", p.waterText, p, VectorBasemapSource.FONT_ITALIC, minzoom = 10))
            add(label("river-labels", "waterway", p.waterText, p, VectorBasemapSource.FONT_ITALIC, minzoom = 12, line = true))
            add(label("path-labels", "transportation_name", p.pathText, p, VectorBasemapSource.FONT, allPaths, 12, line = true))
            add(label("road-labels", "transportation_name", p.text, p, VectorBasemapSource.FONT,
                expression("all", expression("!", allPaths), expression("any", secondary, primary, motorway)), 15, line = true))
            // Recette 19/11 : plus de petits points muets (fontaines, refuges) sans légende ni fiche ; les calques
            // « Points d'eau », « Refuges et abris » les montrent clairement, avec une fiche au toucher. Le nom reste.
            add(label("outdoor-labels", "poi", p.text, p, VectorBasemapSource.FONT, outdoors, 13))
        }
        return Fragments(JsonObject(mapOf(VectorBasemapSource.SOURCE_ID to source)), layers, resource(VectorBasemapSource.GLYPHS))
    }

    fun json(dark: Boolean, resource: (String) -> String = { it }): String {
        val f = fragments(dark, resource)
        return buildJsonObject {
            put("version", 8); put("name", "Expérience 2027 · " + if (dark) "Nuit" else "Jour")
            put("sources", f.sources); put("layers", f.layers); put("glyphs", f.glyphs)
            put("transition", buildJsonObject { put("duration", 0); put("delay", 0) })
        }.toString()
    }

    private fun value(v: Any): JsonPrimitive = when (v) {
        is String -> JsonPrimitive(v); is Number -> JsonPrimitive(v); is Boolean -> JsonPrimitive(v)
        else -> error("Unsupported style literal")
    }
    private fun expression(vararg values: Any): JsonArray = JsonArray(values.map { if (it is JsonElement) it else value(it) })
    private fun strings(vararg v: String) = JsonArray(v.map(::JsonPrimitive))
    private fun obj(vararg v: Pair<String, JsonElement>) = JsonObject(mapOf(*v))
    private fun fieldIn(key: String, vararg values: String) = expression("in", expression("get", key), expression("literal", strings(*values)))
    private fun classes(vararg values: String) = fieldIn("class", *values)
    private fun eitherField(vararg values: String) = expression("any", classes(*values), fieldIn("subclass", *values))
    private fun name() = expression("case", expression("!=", expression("coalesce", expression("get", "name:fr"), ""), ""),
        expression("get", "name:fr"), expression("coalesce", expression("get", "name"), ""))
    private fun peakName(): JsonArray {
        val elevation = expression("get", "ele")
        return expression("case", expression("all", expression("==", expression("typeof", elevation), "number"),
            expression(">=", expression("to-number", elevation, -20000), -12000),
            expression("<=", expression("to-number", elevation, 20000), 12000)),
            expression("concat", name(), " · ", expression("to-string", elevation), " m"), name())
    }
    private fun layer(id: String, type: String, sourceLayer: String? = null, paint: JsonObject,
        filter: JsonElement? = null, minzoom: Int? = null, layout: JsonObject? = null) = buildJsonObject {
        put("id", "basemap-$id"); put("type", type); put("paint", paint)
        sourceLayer?.let { put("source", VectorBasemapSource.SOURCE_ID); put("source-layer", it) }
        filter?.let { put("filter", it) }; minzoom?.let { put("minzoom", it) }; layout?.let { put("layout", it) }
    }
    private fun fill(id: String, source: String, color: String, filter: JsonElement? = null) =
        layer(id, "fill", source, obj("fill-color" to value(color)), filter)
    private fun line(id: String, source: String, color: String, at15: Double, filter: JsonElement? = null,
        minzoom: Int? = null, dash: JsonArray? = null, bounded: Boolean = false,
        width: JsonArray? = null, opacity: Double? = null): JsonObject {
        val paint = buildJsonObject {
            put("line-color", color)
            put("line-width", width ?: if (bounded) value(at15) else expression("interpolate", expression("linear"), expression("zoom"), 5, at15 * .15, 15, at15, 18, at15 * 2))
            dash?.let { put("line-dasharray", it) }
            opacity?.let { put("line-opacity", it) }
        }
        return layer(id, "line", source, paint, filter, minzoom,
            obj("line-cap" to value(if (id == "rail-ties") "butt" else "round"), "line-join" to value("round")))
    }
    private fun label(id: String, source: String, color: String, p: Palette, font: String,
        filter: JsonElement? = null, minzoom: Int? = null, line: Boolean = false, field: JsonElement = name()) =
        layer(id, "symbol", source, obj("text-color" to value(color), "text-halo-color" to value(p.halo), "text-halo-width" to value(1.5)),
            filter, minzoom, buildJsonObject {
                put("text-field", field); put("text-font", strings(font)); put("text-size", if (line) 11 else 13)
                put("text-max-width", 9); put("text-padding", 3); put("text-allow-overlap", false)
                if (line) put("symbol-placement", "line") else {
                    // Let the SDK move the same real name around the reserved marker/route,
                    // instead of offering only a central label that must be rejected on collision.
                    put("text-variable-anchor", strings("top", "bottom", "left", "right",
                        "top-left", "top-right", "bottom-left", "bottom-right"))
                    put("text-radial-offset", .8)
                    put("text-justify", "auto")
                }
            })
}
