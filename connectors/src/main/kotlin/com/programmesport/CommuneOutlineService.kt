package com.programmesport

import kotlinx.serialization.json.*

/** Contour officiel d'une commune (IGN ADMIN EXPRESS) et son chef-lieu, le village lui-même. */
data class CommuneOutline(val name: String, val insee: String, val rings: List<List<GeoPoint>>, val chefLieu: GeoPoint?) {
    val bounds: MapBounds get() {
        val all = rings.flatten()
        return MapBounds(all.minOf { it.lon }, all.minOf { it.lat }, all.maxOf { it.lon }, all.maxOf { it.lat })
    }

    /** GeoJSON des anneaux extérieurs, pour un trait en pointillés. */
    fun lineJson(): String = buildJsonObject {
        put("type", "Feature"); put("properties", buildJsonObject {})
        put("geometry", buildJsonObject {
            put("type", "MultiLineString")
            put("coordinates", buildJsonArray { rings.forEach { ring -> add(buildJsonArray { ring.forEach { p -> add(buildJsonArray { add(p.lon); add(p.lat) }) } }) } })
        })
    }.toString()
}

/**
 * Recherche d'une commune : la carte montre la commune entière, pas un point au milieu de la vallée.
 * Deux lectures WFS publiques de la Géoplateforme (déjà autorisée) ; aucune donnée personnelle envoyée,
 * seulement le point du résultat de recherche.
 */
class CommuneOutlineService(private val get: suspend (String) -> String) {
    private fun wfs(type: String, extra: Map<String, String>) = "https://data.geopf.fr/wfs/ows?" + RouteMath.query(linkedMapOf(
        "SERVICE" to "WFS", "VERSION" to "2.0.0", "REQUEST" to "GetFeature", "TYPENAMES" to type,
        "OUTPUTFORMAT" to "application/json", "SRSNAME" to "EPSG:4326", "COUNT" to "1") + extra)

    suspend fun read(point: GeoPoint): CommuneOutline? {
        require(point.valid())
        val d = 0.0005
        val commune = parse(get(wfs(COMMUNES, mapOf("BBOX" to
            "${point.lon - d},${point.lat - d},${point.lon + d},${point.lat + d},urn:ogc:def:crs:OGC::CRS84")))).firstOrNull() ?: return null
        val props = commune["properties"]?.jsonObject ?: return null
        val insee = (props["code_insee"] ?: props["insee_com"])?.jsonPrimitive?.contentOrNull?.takeIf { INSEE.matches(it) } ?: return null
        val name = (props["nom_officiel"] ?: props["nom"])?.jsonPrimitive?.contentOrNull ?: return null
        val rings = outerRings(commune["geometry"]?.jsonObject ?: return null).takeIf { it.isNotEmpty() } ?: return null
        val chefLieu = runCatching {
            parse(get(wfs(CHEF_LIEU, mapOf("CQL_FILTER" to "code_insee_de_la_commune='$insee'")))).firstOrNull()
                ?.get("geometry")?.jsonObject?.let(::firstPoint)
        }.getOrNull()
        return CommuneOutline(name, insee, rings, chefLieu)
    }

    companion object {
        const val COMMUNES = "ADMINEXPRESS-COG.LATEST:commune"
        const val CHEF_LIEU = "ADMINEXPRESS-COG.LATEST:chef_lieu_de_commune"
        private val INSEE = Regex("[0-9][0-9AB][0-9]{3}")
        private const val MAX_POINTS = 20_000

        internal fun parse(text: String): List<JsonObject> =
            Json.parseToJsonElement(text).jsonObject["features"]?.jsonArray?.map { it.jsonObject }.orEmpty()

        private fun point(e: JsonElement): GeoPoint? = e.jsonArray.takeIf { it.size >= 2 }?.let {
            GeoPoint(it[1].jsonPrimitive.double, it[0].jsonPrimitive.double).takeIf(GeoPoint::valid)
        }

        internal fun outerRings(geometry: JsonObject): List<List<GeoPoint>> {
            val c = geometry["coordinates"]?.jsonArray ?: return emptyList()
            val polygons = when (geometry["type"]?.jsonPrimitive?.contentOrNull) {
                "Polygon" -> listOf(c); "MultiPolygon" -> c.map { it.jsonArray }; else -> return emptyList()
            }
            var budget = MAX_POINTS
            return polygons.mapNotNull { polygon ->
                polygon.firstOrNull()?.jsonArray?.mapNotNull(::point)?.takeIf { it.size >= 4 && it.size <= budget }?.also { budget -= it.size }
            }
        }

        private fun firstPoint(geometry: JsonObject): GeoPoint? {
            val c = geometry["coordinates"] ?: return null
            return when (geometry["type"]?.jsonPrimitive?.contentOrNull) {
                "Point" -> point(c); "MultiPoint" -> c.jsonArray.firstOrNull()?.let(::point); else -> null
            }
        }
    }
}
