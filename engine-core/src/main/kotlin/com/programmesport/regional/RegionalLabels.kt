package com.programmesport.regional

import com.programmesport.GeoPoint
import com.programmesport.RouteMath

/**
 * Inscriptions lues dans les tuiles déjà ouvertes.
 * Le texte est dessiné plus tard avec la police du téléphone, sans fichier de glyphes distant.
 * Au plus [limit] libellés : ce n'est pas une preuve que chaque nom de l'archive est affiché.
 */
object RegionalLabels {
    data class Label(val point: GeoPoint, val text: String, val kind: String)

    fun visible(archive: PmTiles.Archive, card: RegionalAtlas.Card, zoom: Int, limit: Int = 24,
        center:GeoPoint?=null,checkActive:()->Unit={}): List<Label> {
        val profile = RegionalStyleProfile.requireLocalReader(archive.metadataJson())
        val header = archive.header()
        require(header.minZoom in 0..26 && header.maxZoom in header.minZoom..26)
        val z = zoom.coerceIn(header.minZoom, header.maxZoom)
        val (x0, yNorth) = VectorTile.tileIndex(z, card.west, card.north)
        val (x1, ySouth) = VectorTile.tileIndex(z, card.east, card.south)
        val focus=center ?: GeoPoint((card.north+card.south)/2,(card.west+card.east)/2)
        val (cx,cy)=VectorTile.tileIndex(z,focus.lon,focus.lat)
        val found = mutableListOf<Label>()
        val xs = maxOf(minOf(x0,x1),cx-2)..minOf(maxOf(x0,x1),cx+2)
        val ys = maxOf(minOf(yNorth,ySouth),cy-2)..minOf(maxOf(yNorth,ySouth),cy+2)
        archive.forEachTile(z, xs, ys, checkActive) { x, y, tile ->
            if (found.size >= 512) return@forEachTile
            val textLayers = if(profile == RegionalStyleProfile.Schema.OPENMAPTILES)
                setOf("place", "transportation_name", "water_name") else null
            VectorTile.decode(tile, z, x, y, profile, namedOnly=true, limit=512-found.size, labelLayers=textLayers).forEach { feature ->
                if (found.size >= 512) return@forEach
                val text = feature.name?.trim()?.takeIf { it.isNotEmpty() } ?: return@forEach
                // A line can occur in several clipped tiles. Its first vertex may be
                // outside the screen even when the line crosses the camera centre.
                val at = feature.lonLat.minByOrNull {
                    RouteMath.distance(focus, GeoPoint(it.second, it.first))
                } ?: return@forEach
                val point = GeoPoint(at.second, at.first)
                if (!card.covers(point)) return@forEach
                found += Label(point, text.take(48), feature.kind.ifBlank { feature.layer })
            }
        }
        val rank = if(profile == RegionalStyleProfile.Schema.OPENMAPTILES)
            listOf("country", "state", "city", "town", "village", "suburb", "neighbourhood", "hamlet", "primary", "secondary", "tertiary", "minor")
            else listOf("village", "town", "alpine_hut", "peak", "path", "track", "footway", "residential", "primary", "secondary", "tertiary")
        return found
            // Keep the closest occurrence of each name before applying type priority.
            .sortedBy { RouteMath.distance(focus, it.point) }
            .distinctBy { it.text }
            .sortedWith(compareBy<Label> { label -> rank.indexOf(label.kind).let { if (it < 0) rank.size else it } }
                .thenBy { RouteMath.distance(focus, it.point) })
            .take(limit)
    }
}
