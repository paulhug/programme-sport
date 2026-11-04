package com.programmesport.regional

import com.programmesport.GeoPoint
import com.programmesport.RouteMath

/** Local, bounded labels from the opened archive; never a glyph or network fallback. */
object RegionalLabels {
    enum class Role { SETTLEMENT, PEAK, WATER, PATH, ROAD, OUTDOOR_POI }
    data class Label(val point: GeoPoint, val text: String, val kind: String, val role: Role = roleForKind(kind))
    internal val OUTDOOR_KINDS = setOf("alpine_hut", "wilderness_hut", "shelter", "drinking_water", "water_point", "spring")
    private val pathKinds = setOf("path", "track", "footway", "pedestrian", "steps", "bridleway", "cycleway")
    private val roadKinds = setOf("motorway", "trunk", "primary", "secondary", "tertiary", "minor", "service", "residential")
    private val waterKinds = setOf("water", "lake", "river", "stream", "canal", "reservoir", "sea", "ocean")
    internal val LOCAL_POINT_KINDS = OUTDOOR_KINDS + setOf("peak", "mountain_peak", "volcano", "country", "state", "city", "town", "village", "hamlet", "suburb", "neighbourhood")

    fun roleForKind(kind: String): Role = when (kind) {
        "peak", "mountain_peak", "volcano" -> Role.PEAK
        in waterKinds -> Role.WATER
        in pathKinds -> Role.PATH
        in roadKinds -> Role.ROAD
        in OUTDOOR_KINDS -> Role.OUTDOOR_POI
        else -> Role.SETTLEMENT
    }

    private fun role(feature: VectorTile.Decoded, omt: Boolean): Role? {
        if (!omt) return if (feature.kind in LOCAL_POINT_KINDS || feature.kind in pathKinds ||
            feature.kind in roadKinds || feature.kind in waterKinds) roleForKind(feature.kind) else null
        return when (feature.layer) {
            "place" -> Role.SETTLEMENT
            "mountain_peak" -> Role.PEAK
            "water_name", "waterway" -> Role.WATER
            "transportation_name" -> when {
                feature.kind in pathKinds || feature.subclass in pathKinds -> Role.PATH
                feature.kind in roadKinds -> Role.ROAD
                else -> null
            }
            "poi" -> if (feature.kind in OUTDOOR_KINDS || feature.subclass in OUTDOOR_KINDS) Role.OUTDOOR_POI else null
            else -> null
        }
    }

    private fun outdoorName(feature: VectorTile.Decoded): String? = when (feature.subclass?.takeIf { it in OUTDOOR_KINDS } ?: feature.kind) {
        "alpine_hut", "wilderness_hut" -> "Refuge"
        "shelter" -> "Abri"
        "drinking_water", "water_point" -> "Point d’eau"
        "spring" -> "Source"
        else -> null
    }

    fun visible(archive: PmTiles.Archive, card: RegionalAtlas.Card, zoom: Int, limit: Int = 24,
        center: GeoPoint? = null, checkActive: () -> Unit = {}): List<Label> {
        val profile = RegionalStyleProfile.requireLocalReader(archive.metadataJson())
        val omt = profile == RegionalStyleProfile.Schema.OPENMAPTILES
        val header = archive.header()
        require(header.minZoom in 0..26 && header.maxZoom in header.minZoom..26)
        val z = zoom.coerceIn(header.minZoom, header.maxZoom)
        val (x0, yNorth) = VectorTile.tileIndex(z, card.west, card.north)
        val (x1, ySouth) = VectorTile.tileIndex(z, card.east, card.south)
        val focus = center ?: GeoPoint((card.north + card.south) / 2, (card.west + card.east) / 2)
        val (cx, cy) = VectorTile.tileIndex(z, focus.lon, focus.lat)
        val found = mutableListOf<Label>()
        val xs = maxOf(minOf(x0, x1), cx - 2)..minOf(maxOf(x0, x1), cx + 2)
        val ys = maxOf(minOf(yNorth, ySouth), cy - 2)..minOf(maxOf(yNorth, ySouth), cy + 2)
        archive.forEachTile(z, xs, ys, checkActive) { x, y, tile ->
            if (found.size >= 512) return@forEachTile
            val textLayers = if (omt) setOf("place", "transportation_name", "water_name", "waterway", "mountain_peak", "poi") else null
            VectorTile.decode(tile, z, x, y, profile, namedOnly = true, limit = 512 - found.size, labelLayers = textLayers).forEach { feature ->
                if (found.size >= 512) return@forEach
                val role = role(feature, omt) ?: return@forEach
                if (role == Role.ROAD && zoom < 15 || role == Role.PATH && zoom < 12 ||
                    role == Role.PEAK && zoom < 11 || role == Role.WATER && zoom < 10 ||
                    role == Role.OUTDOOR_POI && zoom < 13) return@forEach
                val raw = feature.name?.trim()?.takeIf { it.isNotEmpty() }
                    ?: if (role == Role.OUTDOOR_POI) outdoorName(feature) else null
                var text = raw?.take(48) ?: return@forEach
                if (role == Role.PEAK) feature.elevationM?.let {
                    val metres = java.math.BigDecimal.valueOf(it).stripTrailingZeros().toPlainString()
                    text += " · $metres m"
                }
                val at = feature.lonLat.minByOrNull { RouteMath.distance(focus, GeoPoint(it.second, it.first)) } ?: return@forEach
                val point = GeoPoint(at.second, at.first)
                if (!card.covers(point)) return@forEach
                val kind = feature.subclass?.takeIf { it in pathKinds || it in OUTDOOR_KINDS } ?: feature.kind.ifBlank { feature.layer }
                found += Label(point, text, kind, role)
            }
        }
        val rank = listOf("country", "state", "city", "town", "village", "hamlet", "suburb", "neighbourhood")
        fun priority(label: Label) = when (label.role) {
            Role.PEAK -> 2
            Role.OUTDOOR_POI -> 3
            Role.WATER -> 4
            Role.PATH -> 5
            Role.ROAD -> 6
            Role.SETTLEMENT -> rank.indexOf(label.kind).let { if (it < 0) 7 else it.coerceAtMost(5) }
        }
        return found.sortedBy { RouteMath.distance(focus, it.point) }.distinctBy { it.text }
            .sortedWith(compareBy<Label> { priority(it) }.thenBy { RouteMath.distance(focus, it.point) }).take(limit)
    }
}
