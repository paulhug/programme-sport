package com.programmesport.regional

import com.programmesport.GeoPoint

/**
 * Inscriptions lues dans les tuiles déjà ouvertes.
 * Le texte est dessiné plus tard avec la police du téléphone, sans fichier de glyphes distant.
 * Au plus [limit] libellés : ce n'est pas une preuve que chaque nom de l'archive est affiché.
 */
object RegionalLabels {
    data class Label(val point: GeoPoint, val text: String, val kind: String)

    fun visible(archive: PmTiles.Archive, card: RegionalAtlas.Card, zoom: Int, limit: Int = 24): List<Label> {
        val z = zoom.coerceIn(RegionalAtlas.ZOOMS.first, RegionalAtlas.ZOOMS.last)
        val (x0, yNorth) = VectorTile.tileIndex(z, card.west, card.north)
        val (x1, ySouth) = VectorTile.tileIndex(z, card.east, card.south)
        val found = mutableListOf<Label>()
        for (x in minOf(x0, x1)..maxOf(x0, x1)) {
            for (y in minOf(yNorth, ySouth)..maxOf(yNorth, ySouth)) {
                val tile = archive.tile(z, x, y) ?: continue
                VectorTile.decode(tile, z, x, y).forEach { feature ->
                    val text = feature.name?.trim()?.takeIf { it.isNotEmpty() } ?: return@forEach
                    val at = feature.lonLat.firstOrNull() ?: return@forEach
                    val point = GeoPoint(at.second, at.first)
                    if (!card.covers(point)) return@forEach
                    found += Label(point, text.take(48), feature.kind.ifBlank { feature.layer })
                }
            }
        }
        val rank = listOf("village", "town", "alpine_hut", "peak", "path", "track", "footway", "residential", "primary", "secondary", "tertiary")
        return found
            .distinctBy { it.text }
            .sortedBy { label -> rank.indexOf(label.kind).let { if (it < 0) rank.size else it } }
            .take(limit)
    }
}
