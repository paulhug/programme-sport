package com.programmesport.map

import java.net.URI

/** D47: public OpenFreeMap. No key, remote style, TileJSON or transitive resource authority. */
object VectorBasemapSource {
    const val HOST = "tiles.openfreemap.org"
    const val TILES = "https://tiles.openfreemap.org/planet/latest/{z}/{x}/{y}.pbf"
    const val GLYPHS = "https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf"
    const val SOURCE_ID = "experience-vector"
    const val FONT = "Noto Sans Regular"
    const val FONT_BOLD = "Noto Sans Bold"
    const val FONT_ITALIC = "Noto Sans Italic"
    val FONTS = setOf(FONT, FONT_BOLD, FONT_ITALIC)
    const val ATTRIBUTION = "OpenFreeMap · © OpenMapTiles · © OpenStreetMap contributors"
    const val ATTRIBUTION_HTML = "<a href=\"https://openfreemap.org/\">OpenFreeMap</a> · <a href=\"https://www.openmaptiles.org/\">© OpenMapTiles</a> · <a href=\"https://www.openstreetmap.org/copyright\">© OpenStreetMap contributors</a>"
    const val MAX_ZOOM = 14
    // Conservative limits for each explicit area download; not permission for bulk harvesting.
    const val OFFLINE_MAX_TILES = 3_000
    const val OFFLINE_MAX_BYTES = 50_000_000L
    const val OFFLINE_MAX_PARALLEL = 4

    enum class Kind { TILE, GLYPH }
    data class Resource(val kind: Kind, val maxBytes: Long)
    private val tile = Regex("/planet/latest/(0|[1-9][0-9]?)/(0|[1-9][0-9]*)/(0|[1-9][0-9]*)\\.pbf")
    private val glyph = Regex("/fonts/Noto%20Sans%20(?:Regular|Bold|Italic)/(0|[1-9][0-9]*)-(0|[1-9][0-9]*)\\.pbf")

    /** Check each actual SDK request, including redirect targets (redirects remain forbidden). */
    fun resource(value: String): Resource? {
        if (value.length > 1_024 || value.any { it.code < 33 || it == '\\' }) return null
        val uri = runCatching { URI(value) }.getOrNull() ?: return null
        if (uri.scheme != "https" || uri.host != HOST || uri.port !in setOf(-1, 443) ||
            uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null) return null
        tile.matchEntire(uri.rawPath)?.let { m ->
            val z = m.groupValues[1].toIntOrNull() ?: return null
            val x = m.groupValues[2].toIntOrNull() ?: return null
            val y = m.groupValues[3].toIntOrNull() ?: return null
            if (z !in 0..MAX_ZOOM || x !in 0 until (1 shl z) || y !in 0 until (1 shl z)) return null
            return Resource(Kind.TILE, 2L * 1024 * 1024)
        }
        glyph.matchEntire(uri.rawPath)?.let { m ->
            val from = m.groupValues[1].toIntOrNull() ?: return null
            val through = m.groupValues[2].toIntOrNull() ?: return null
            if (from !in 0..65280 || from % 256 != 0 || through != from + 255) return null
            return Resource(Kind.GLYPH, 1024L * 1024)
        }
        return null
    }
}
