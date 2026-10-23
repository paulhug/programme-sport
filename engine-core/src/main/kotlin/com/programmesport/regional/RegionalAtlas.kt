package com.programmesport.regional

import com.programmesport.GeoPoint
import com.programmesport.MapBounds
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Archive régionale vectorielle. Ce n'est pas un extrait IGN et pas un `.omap`.
 * Les phrases de limite sont des faits du produit, pas une réécriture des géométries.
 */
object RegionalAtlas {
    val ZOOMS = 12..14
    val LAYERS = setOf("roads", "paths", "water")
    val LIMITS_FR = listOf(
        "Une carte présente n'est pas un calcul d'itinéraire hors ligne.",
        "Un relief connu n'est pas un chemin praticable.",
        "Un point d'eau cartographié n'est pas une preuve de potabilité.",
        "Un refuge cartographié n'est pas une preuve qu'il est ouvert.",
        "La boîte préparée n'est pas une preuve que chaque chemin y figure.",
    )
    private val DRINKING = setOf("yes", "no")

    @Serializable
    data class Card(
        val slug: String,
        val titleFr: String,
        val west: Double,
        val south: Double,
        val east: Double,
        val north: Double,
        val license: String,
        val attribution: String,
        val dataDate: String,
        val methodFr: String,
        val sha256: String = "",
        val bytes: Long = 0,
        val limitsFr: List<String> = LIMITS_FR,
    ) {
        fun bounds() = MapBounds(west, south, east, north)
        fun covers(point: GeoPoint) = point.valid() && bounds().contains(point)
        override fun toString() = "RegionalAtlas.Card($slug)"
    }

    data class Line(val layer: String, val kind: String, val name: String?, val points: List<GeoPoint>)
    data class Place(val kind: String, val name: String?, val point: GeoPoint, val drinking: String?)

    fun build(card: Card, lines: List<Line>, places: List<Place>): ByteArray {
        require(card.slug.matches(Regex("[a-z0-9][a-z0-9-]{1,40}"))) { "Identifiant d'archive illisible" }
        val box = card.bounds()
        require(box.valid()) { "Emprise illisible" }
        val keptLines = lines.mapNotNull { line ->
            if (line.layer !in LAYERS || line.kind.isBlank()) return@mapNotNull null
            val points = line.points.filter { it.valid() }
            if (points.size < 2 || !points.any { box.contains(it) }) return@mapNotNull null
            line.copy(name = line.name?.trim()?.take(120)?.ifBlank { null }, points = points)
        }
        val keptPlaces = places.mapNotNull { place ->
            if (!place.point.valid() || !box.contains(place.point) || place.kind.isBlank()) return@mapNotNull null
            val drinking = place.drinking?.takeIf { it in DRINKING }
            place.copy(name = place.name?.trim()?.take(120)?.ifBlank { null }, drinking = drinking)
        }
        require(keptLines.isNotEmpty() || keptPlaces.isNotEmpty()) { "Aucune géométrie reçue dans l'emprise : rien n'est inventé." }
        val tiles = mutableListOf<PmTiles.BuiltTile>()
        for (z in ZOOMS) {
            val buckets = linkedMapOf<Pair<Int, Int>, Bucket>()
            keptLines.forEach { line ->
                tilesOf(z, line.points).forEach { index ->
                    buckets.getOrPut(index) { Bucket() }.lines += VectorTile.Line(
                        line.layer, line.kind, line.name, line.points.map { it.lat to it.lon },
                    )
                }
            }
            keptPlaces.forEach { place ->
                val index = VectorTile.tileIndex(z, place.point.lon, place.point.lat)
                buckets.getOrPut(index) { Bucket() }.places += VectorTile.Place(
                    place.kind, place.name, place.point.lat, place.point.lon, place.drinking,
                )
            }
            buckets.forEach { (index, bucket) ->
                val mvt = VectorTile.encode(z, index.first, index.second, bucket.lines, bucket.places)
                if (mvt.isNotEmpty()) tiles += PmTiles.BuiltTile(z, index.first, index.second, mvt)
            }
        }
        require(tiles.isNotEmpty()) { "Aucune dalle produite" }
        return PmTiles.build(
            tiles = tiles,
            metadataJson = metadata(card),
            minLon = box.west,
            minLat = box.south,
            maxLon = box.east,
            maxLat = box.north,
            centerZoom = 13,
            centerLon = (box.west + box.east) / 2.0,
            centerLat = (box.south + box.north) / 2.0,
        )
    }

    fun metadata(card: Card): String {
        val layers = listOf("roads", "paths", "water", "places").map { id ->
            buildJsonObject {
                put("id", id)
                put("fields", buildJsonObject {
                    put("kind", "String")
                    put("name", "String")
                    if (id == "places") put("drinking", "String")
                })
            }
        }
        return buildJsonObject {
            put("name", card.slug)
            put("description", card.titleFr)
            put("attribution", card.attribution)
            put("license", card.license)
            put("dataDate", card.dataDate)
            put("method", card.methodFr)
            put("vector_layers", JsonArray(layers))
            put("limitsFr", JsonArray(card.limitsFr.map { JsonPrimitive(it) }))
        }.toString()
    }

    /** JSON compact issu de `tools/regional-map/compact_osm.py`, sans géométrie inventée. */
    fun parseCompact(text: String): Triple<Card, List<Line>, List<Place>> {
        val json = Json { ignoreUnknownKeys = true }
        val card = json.decodeFromString(Card.serializer(), text)
        val root = json.parseToJsonElement(text).jsonObject
        fun textOf(obj: JsonObject, key: String): String? {
            val value = obj[key] ?: return null
            if (value is JsonNull) return null
            return value.jsonPrimitive.content
        }
        val lines = root.getValue("lines").jsonArray.map { element ->
            val obj = element.jsonObject
            Line(
                textOf(obj, "layer")!!,
                textOf(obj, "kind")!!,
                textOf(obj, "name"),
                obj.getValue("pts").jsonArray.map { pair ->
                    val coords = pair.jsonArray
                    GeoPoint(coords[0].jsonPrimitive.content.toDouble(), coords[1].jsonPrimitive.content.toDouble())
                },
            )
        }
        val places = root.getValue("places").jsonArray.map { element ->
            val obj = element.jsonObject
            Place(
                textOf(obj, "kind")!!,
                textOf(obj, "name"),
                GeoPoint(textOf(obj, "lat")!!.toDouble(), textOf(obj, "lon")!!.toDouble()),
                textOf(obj, "drinking"),
            )
        }
        return Triple(card, lines, places)
    }

    /** Carte lue dans l'en-tête et les métadonnées, pas dans le nom de fichier. */
    fun fromArchive(header: PmTiles.Header, metadataJson: String): Card {
        val obj = Json.parseToJsonElement(metadataJson).jsonObject
        fun text(key: String): String? {
            val value = obj[key] ?: return null
            if (value is JsonNull || value !is JsonPrimitive) return null
            return value.content.takeIf { it.isNotBlank() }
        }
        val slug = text("name") ?: throw IllegalArgumentException("Archive sans identifiant de région")
        val limits = obj["limitsFr"]?.jsonArray?.mapNotNull { element ->
            if (element is JsonNull || element !is JsonPrimitive) null else element.content
        }?.takeIf { it.isNotEmpty() } ?: LIMITS_FR
        return Card(
            slug = slug,
            titleFr = text("description") ?: slug,
            west = header.minLon,
            south = header.minLat,
            east = header.maxLon,
            north = header.maxLat,
            license = text("license") ?: throw IllegalArgumentException("Archive sans licence"),
            attribution = text("attribution") ?: throw IllegalArgumentException("Archive sans attribution"),
            dataDate = text("dataDate") ?: throw IllegalArgumentException("Archive sans date de donnée"),
            methodFr = text("method") ?: "Archive PMTiles importée",
            limitsFr = limits,
        )
    }

    private class Bucket {
        val lines = mutableListOf<VectorTile.Line>()
        val places = mutableListOf<VectorTile.Place>()
    }

    private fun tilesOf(z: Int, points: List<GeoPoint>): List<Pair<Int, Int>> {
        val west = points.minOf { it.lon }
        val east = points.maxOf { it.lon }
        val south = points.minOf { it.lat }
        val north = points.maxOf { it.lat }
        val (x0, yNorth) = VectorTile.tileIndex(z, west, north)
        val (x1, ySouth) = VectorTile.tileIndex(z, east, south)
        val tiles = mutableListOf<Pair<Int, Int>>()
        for (x in minOf(x0, x1)..maxOf(x0, x1)) {
            for (y in minOf(yNorth, ySouth)..maxOf(yNorth, ySouth)) tiles += x to y
        }
        return tiles
    }
}
