package com.programmesport.regional

import kotlinx.serialization.json.*

/** Metadata is a schema hint, never evidence of coverage or of tile integrity.
 * The archive reader/store still performs its complete PMTiles validation.
 */
object RegionalStyleProfile {
    enum class Schema { REGIONAL_LINES_V1, OPENMAPTILES, UNSUPPORTED }
    const val OPENMAPTILES_REFUSAL = "Archive OpenMapTiles : lecteur et libellés locaux compatibles requis ; aucune lecture réseau de secours."
    const val UNKNOWN_REFUSAL = "Schéma de carte régionale non pris en charge ; l’ancienne archive est conservée."
    private val legacy = setOf("roads", "paths", "water", "places")
    val openMapTilesLayers = setOf("water", "aerodrome_label", "aeroway", "housenumber", "mountain_peak", "park", "transportation", "transportation_name", "place", "landcover", "landuse", "building", "water_name", "waterway", "boundary", "poi")

    fun detect(metadata: String): Schema {
        require(metadata.length <= PmTiles.MAX_INFLATE_METADATA &&
            metadata.toByteArray(Charsets.UTF_8).size <= PmTiles.MAX_INFLATE_METADATA) { UNKNOWN_REFUSAL }
        var depth = 0; var quoted = false; var escaped = false
        for (char in metadata) {
            if (quoted) {
                if (escaped) escaped = false else if (char == '\\') escaped = true else if (char == '"') quoted = false
            } else when (char) {
                '"' -> quoted = true
                '{', '[' -> { depth++; if (depth > 16) return Schema.UNSUPPORTED }
                '}', ']' -> { depth--; if (depth < 0) return Schema.UNSUPPORTED }
            }
        }
        if (depth != 0 || quoted) return Schema.UNSUPPORTED
        val parsed = try { Json.parseToJsonElement(metadata) } catch (_: IllegalArgumentException) { return Schema.UNSUPPORTED }
        val root = parsed as? JsonObject ?: return Schema.UNSUPPORTED
        if (root.keys.any { it in setOf("tiles", "url", "glyphs", "sprite", "sources", "imports") }) return Schema.UNSUPPORTED
        val layers = root["vector_layers"] as? JsonArray ?: return Schema.UNSUPPORTED
        if (layers.size !in 1..64) return Schema.UNSUPPORTED
        val ids = mutableSetOf<String>()
        val fields = mutableMapOf<String, JsonObject>()
        for (value in layers) {
            val layer = value as? JsonObject ?: return Schema.UNSUPPORTED
            val id = (layer["id"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return Schema.UNSUPPORTED
            if (id.length !in 1..64 || !ids.add(id)) return Schema.UNSUPPORTED
            val declared = layer["fields"] as? JsonObject ?: return Schema.UNSUPPORTED
            if (declared.size > 64 || declared.keys.any { it.length > 128 }) return Schema.UNSUPPORTED
            fields[id] = declared
        }
        // Legacy subsets remain valid; common "water" is distinguished by its fields.
        val legacyOnly = ids.any { it in legacy && it != "water" }
        val omtOnly = ids.any { it in openMapTilesLayers && it !in legacy }
        if (legacyOnly && omtOnly) return Schema.UNSUPPORTED
        fun stringField(layer: String, key: String) =
            (fields[layer]?.get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content == "String"
        if (ids.all { it in legacy } && ids.all { stringField(it,"kind") && stringField(it,"name") })
            return Schema.REGIONAL_LINES_V1
        if (ids.all { it in openMapTilesLayers } &&
            ids.filter { it in setOf("transportation", "place", "water") }.all { stringField(it,"class") })
            return Schema.OPENMAPTILES
        return Schema.UNSUPPORTED
    }

    fun requireLocalReader(metadata: String): Schema = detect(metadata).also {
        require(it in setOf(Schema.REGIONAL_LINES_V1, Schema.OPENMAPTILES)) { UNKNOWN_REFUSAL }
    }
}
