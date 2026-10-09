package com.programmesport.map

import com.programmesport.MapBounds
import com.programmesport.OfflineMapLayer
import java.net.URI
import java.net.URLEncoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Fond raster autorisé. Miroir EXACT des couches `MapLayer` de Work (`NativeMap.kt`, HEAD b8f60a3) :
 * mêmes paramètres WMTS, même ordre, même encodage (`RouteMath.query`), pour que les URL produites
 * passent le contrôle `nativeTileRequestAllowed` de Work (égalité stricte de chaîne).
 */
enum class BaseRasterLayer(val wmtsLayer: String, val matrix: String, val format: String = "image/png", val style: String = "normal",
                           val minZoom: Int = 0, val maxZoom: Int = 19, val attribution: String = "© IGN · Géoplateforme") {
    IGN("GEOGRAPHICALGRIDSYSTEMS.PLANIGNV2", "PM_0_19"),
    PHOTO("ORTHOIMAGERY.ORTHOPHOTOS", "PM_0_19", "image/jpeg"),
    OSM("", "", attribution = "© OpenStreetMap contributors"),
    RELIEF("ELEVATION.ELEVATIONGRIDCOVERAGE.SHADOW", "PM_0_15", style = "estompage_grayscale", maxZoom = 15),
    CONTOURS("ELEVATION.CONTOUR.LINE", "PM_6_18", minZoom = 6, maxZoom = 18),
    SLOPES("GEOGRAPHICALGRIDSYSTEMS.SLOPES.MOUNTAIN", "PM_0_17", maxZoom = 17),
    WINTER("TRACES.RANDO.HIVERNALE", "PM_6_16", minZoom = 6, maxZoom = 16, attribution = "© IGN · Géoplateforme · Petzl");

    fun url(x: Int, y: Int, z: Int): String =
        if (this == OSM) "https://tile.openstreetmap.org/$z/$x/$y.png"
        else "https://data.geopf.fr/wmts?" + linkedMapOf(
            "SERVICE" to "WMTS", "REQUEST" to "GetTile", "VERSION" to "1.0.0", "LAYER" to wmtsLayer, "STYLE" to style,
            "FORMAT" to format, "TILEMATRIXSET" to matrix, "TILEMATRIX" to z.toString(), "TILEROW" to y.toString(), "TILECOL" to x.toString(),
        ).entries.joinToString("&") { URLEncoder.encode(it.key, "UTF-8") + "=" + URLEncoder.encode(it.value, "UTF-8") }

    /** Gabarit MapLibre ({z}/{x}/{y}), construit comme celui de Work. */
    fun template(): String =
        if (this == OSM) "https://tile.openstreetmap.org/{z}/{x}/{y}.png"
        else url(17001, 17002, 17).replace("TILEMATRIX=17", "TILEMATRIX={z}").replace("TILEROW=17002", "TILEROW={y}").replace("TILECOL=17001", "TILECOL={x}")
}

enum class MapThemeMode { LIGHT, DARK }

/**
 * Palette Outdoor. LIGHT reprend les couleurs du style de Work (b8f60a3) ; DARK est une
 * proposition pour le thème sombre V2 (sauge profonde, eau lisible, tracé lilas sur halo nuit).
 */
data class MapPalette(
    val ground: String, val vegetation: String, val water: String, val buildings: String, val contours: String, val streams: String,
    val roads: String, val poi: String, val poiStroke: String, val routeGlow: String, val routeHalo: String, val routeLine: String,
    val alternativeHalo: String, val alternativeLine: String, val start: String, val stage: String, val finish: String,
    val inspection: String, val cursor: String, val coverage: String,
    /** Position live (même bleu que Work, `3d66b68`) et contour du point. */
    val live: String = "#267BC4", val liveStroke: String = "#FFFFFF",
    /** Ajustements des tuiles raster (IGN est claire : on la calme en sombre). */
    val rasterSaturation: Double, val rasterContrast: Double, val rasterBrightnessMin: Double, val rasterBrightnessMax: Double,
) {
    companion object {
        val LIGHT = MapPalette(
            ground = "#F0EEE5", vegetation = "#CDDCC8", water = "#8DBDCF", buildings = "#C9BFB2", contours = "#C2AD89", streams = "#79AFC5",
            roads = "#8A7D6C", poi = "#527364", poiStroke = "#FFFDF7", routeGlow = "#B599E6", routeHalo = "#FFFDF7", routeLine = "#7051CA",
            alternativeHalo = "#FFFDF7", alternativeLine = "#8C8198", start = "#237E73", stage = "#FFFDF7", finish = "#C06D45",
            inspection = "#7051CA", cursor = "#C06D45", coverage = "#9483A6",
            rasterSaturation = -0.12, rasterContrast = -0.06, rasterBrightnessMin = 0.0, rasterBrightnessMax = 1.0,
        )
        val DARK = MapPalette(
            ground = "#10141F", vegetation = "#22362C", water = "#1D4A63", buildings = "#3A3A44", contours = "#6E6250", streams = "#4A8DB0",
            roads = "#A49A88", poi = "#84DCCA", poiStroke = "#0A0D16", routeGlow = "#C3B2FF", routeHalo = "#0A0D16", routeLine = "#C3B2FF",
            alternativeHalo = "#0A0D16", alternativeLine = "#7E7696", start = "#84DCCA", stage = "#F4F2FB", finish = "#FFBB9E",
            inspection = "#C3B2FF", cursor = "#FFBB9E", coverage = "#9483A6",
            rasterSaturation = -0.35, rasterContrast = 0.1, rasterBrightnessMin = 0.0, rasterBrightnessMax = 0.72,
        )

        fun of(mode: MapThemeMode) = if (mode == MapThemeMode.DARK) DARK else LIGHT
    }
}

/**
 * Style MapLibre v8 pour Outdoor V2. Mêmes identifiants de sources et de couches que le style de
 * Work (`routeMapStyle`) pour qu'il puisse le remplacer sans changer le rendu natif ; en plus :
 * thème sombre, étapes typées (départ / étape / arrivée), tronçons indexés, curseur du profil et
 * priorité des libellés (`symbol-sort-key`). Aucune police, aucun sprite, aucun style distant.
 */
object MapStyleV2 {
    data class Options(
        val mode: MapThemeMode = MapThemeMode.LIGHT,
        val rasters: List<BaseRasterLayer> = listOf(BaseRasterLayer.IGN),
        /** Mode hors ligne : aucune tuile, seulement le paquet WFS chiffré de Work (source `offline`). */
        val local: Boolean = false,
        val coverage: MapBounds? = null,
    )

    private fun p(v: String) = JsonPrimitive(v)
    private fun n(v: Number) = JsonPrimitive(v)
    private fun arr(vararg e: JsonElement) = JsonArray(e.toList())
    private fun obj(vararg e: Pair<String, JsonElement>) = JsonObject(linkedMapOf(*e))
    private val emptyCollection get() = obj("type" to p("FeatureCollection"), "features" to JsonArray(emptyList()))
    private fun geojson(data: JsonElement = emptyCollection) = obj("type" to p("geojson"), "data" to data)

    fun build(o: Options = Options()): JsonObject {
        val pal = MapPalette.of(o.mode)
        val sources = linkedMapOf<String, JsonElement>()
        val layers = mutableListOf<JsonElement>()
        fun layer(id: String, type: String, source: String?, paint: JsonObject, layout: JsonObject? = null, filter: JsonElement? = null, minzoom: Double? = null) {
            layers += JsonObject(buildMap {
                put("id", p(id)); put("type", p(type)); source?.let { put("source", p(it)) }
                filter?.let { put("filter", it) }; minzoom?.let { put("minzoom", n(it)) }
                (layout ?: if (type == "line") obj("line-cap" to p("round"), "line-join" to p("round")) else null)?.let { put("layout", it) }
                put("paint", paint)
            })
        }
        layer("warm-ground", "background", null, obj("background-color" to p(pal.ground)))
        if (!o.local) o.rasters.forEach { r ->
            val id = "tiles-${r.name}"
            sources[id] = obj("type" to p("raster"), "tiles" to arr(p(r.template())), "tileSize" to n(256), "minzoom" to n(r.minZoom), "maxzoom" to n(r.maxZoom),
                "attribution" to p(r.attribution))
            layer(id, "raster", id, obj(
                "raster-opacity" to n(if (r == BaseRasterLayer.RELIEF) 0.32 else 1.0),
                "raster-saturation" to n(pal.rasterSaturation), "raster-contrast" to n(pal.rasterContrast),
                "raster-brightness-min" to n(pal.rasterBrightnessMin), "raster-brightness-max" to n(pal.rasterBrightnessMax),
                "raster-fade-duration" to n(0),
            ))
        }
        if (o.local) {
            sources["offline"] = geojson()
            val fills = linkedMapOf(OfflineMapLayer.VEGETATION to pal.vegetation, OfflineMapLayer.WATER to pal.water, OfflineMapLayer.BUILDINGS to pal.buildings)
            val lines = linkedMapOf(OfflineMapLayer.CONTOURS to pal.contours, OfflineMapLayer.STREAMS to pal.streams, OfflineMapLayer.ROADS to pal.roads)
            fills.forEach { (k, c) -> layer("local-${k.name}", "fill", "offline", obj("fill-color" to p(c), "fill-opacity" to n(0.9)), filter = arr(p("=="), arr(p("get"), p("layer")), p(k.name))) }
            lines.forEach { (k, c) ->
                layer("local-${k.name}", "line", "offline", obj("line-color" to p(c), "line-width" to n(if (k == OfflineMapLayer.CONTOURS) 0.65 else 1.8)),
                    filter = arr(p("=="), arr(p("get"), p("layer")), p(k.name)))
            }
            layer("local-poi", "circle", "offline", obj("circle-radius" to n(3), "circle-color" to p(pal.poi), "circle-stroke-color" to p(pal.poiStroke), "circle-stroke-width" to n(1.5)),
                filter = arr(p("=="), arr(p("get"), p("kind")), p("Point")), minzoom = 12.0)
        }
        sources["alternatives"] = geojson()
        layer("alternative-halo", "line", "alternatives", obj("line-color" to p(pal.alternativeHalo), "line-width" to n(5), "line-opacity" to n(0.85)))
        layer("alternative-lines", "line", "alternatives", obj("line-color" to p(pal.alternativeLine), "line-width" to n(2.5), "line-opacity" to n(0.72)))
        sources["route"] = geojson()
        // Le halo s'élargit avec le zoom : lisible de loin, discret de près.
        val widen = { base: Double -> arr(p("interpolate"), arr(p("linear")), arr(p("zoom")), n(10), n(base * 0.7), n(16), n(base * 1.25)) }
        layer("route-glow", "line", "route", obj("line-color" to p(pal.routeGlow), "line-width" to widen(14.0), "line-opacity" to n(0.25), "line-blur" to n(2)))
        layer("route-halo", "line", "route", obj("line-color" to p(pal.routeHalo), "line-width" to widen(8.0)))
        layer("route-line", "line", "route", obj("line-color" to p(pal.routeLine), "line-width" to widen(4.5)))
        sources["waypoints"] = geojson()
        layer("waypoints-marker", "circle", "waypoints", obj(
            "circle-radius" to arr(p("match"), arr(p("get"), p("role")), p("stage"), n(5), n(7)),
            "circle-color" to arr(p("match"), arr(p("get"), p("role")), p("start"), p(pal.start), p("finish"), p(pal.finish), p(pal.stage)),
            "circle-stroke-width" to n(2.5), "circle-stroke-color" to p(pal.routeHalo),
        ))
        listOf("origin" to pal.start, "venue" to pal.finish, "inspection" to pal.inspection, "profile-cursor" to pal.cursor).forEach { (id, color) ->
            sources[id] = geojson()
            layer("$id-marker", "circle", id, obj("circle-radius" to n(if (id == "inspection" || id == "profile-cursor") 7 else 5), "circle-color" to p(color),
                "circle-stroke-width" to n(2.5), "circle-stroke-color" to p(pal.routeHalo)))
        }
        sources["labels"] = geojson()
        layer("place-labels", "symbol", "labels", obj(), layout = obj(
            "icon-image" to arr(p("get"), p("image")), "icon-anchor" to p("left"), "icon-offset" to arr(n(8), n(-8)),
            "icon-allow-overlap" to JsonPrimitive(false), "icon-padding" to n(4), "symbol-sort-key" to arr(p("get"), p("rank")),
        ), minzoom = 12.5)
        // Position live de Work (3d66b68) : sources GeoJSON locales mises à jour sur le style chargé,
        // sans moteur de localisation MapLibre ni réseau ; mêmes identifiants et même ordre.
        sources["live-accuracy"] = geojson()
        layer("live-accuracy-disk", "fill", "live-accuracy", obj("fill-color" to p(pal.live), "fill-opacity" to n(0.18), "fill-outline-color" to p(pal.live)))
        sources["live-position"] = geojson()
        layer("live-position-halo", "circle", "live-position", obj("circle-radius" to n(11), "circle-color" to p(pal.live), "circle-opacity" to n(0.18)))
        layer("live-position-dot", "circle", "live-position", obj("circle-radius" to n(6), "circle-color" to p(pal.live),
            "circle-stroke-width" to n(2.5), "circle-stroke-color" to p(pal.liveStroke)))
        o.coverage?.let { b ->
            val ring = listOf(b.west to b.south, b.west to b.north, b.east to b.north, b.east to b.south, b.west to b.south)
            sources["coverage"] = geojson(obj("type" to p("Feature"), "properties" to obj(),
                "geometry" to obj("type" to p("LineString"), "coordinates" to JsonArray(ring.map { arr(n(it.first), n(it.second)) }))))
            layer("coverage-border", "line", "coverage", obj("line-color" to p(pal.coverage), "line-width" to n(1.5), "line-opacity" to n(0.75), "line-dasharray" to arr(n(2), n(2))))
        }
        return obj("version" to n(8), "name" to p("Programme Sport · Outdoor V2 · ${o.mode.name.lowercase()}"),
            "sources" to JsonObject(sources), "layers" to JsonArray(layers))
    }
}

/**
 * Contrôles propres au projet, en plus du validateur officiel (laboratoire) : aucune ressource
 * distante hors des hôtes de `MapNetworkPolicy`, aucune police ni sprite (pas de requête de glyphes
 * qui trahirait la zone consultée), données GeoJSON en ligne, couches cohérentes.
 */
object StyleLint {
    private val allowedTileHosts = setOf("data.geopf.fr", "tile.openstreetmap.org")
    private val types = setOf("background", "fill", "line", "symbol", "circle", "heatmap", "fill-extrusion", "raster", "hillshade", "color-relief")

    fun check(style: JsonObject): List<String> {
        val issues = mutableListOf<String>()
        if (style["version"]?.jsonPrimitive?.contentOrNull != "8") issues += "version 8 requise"
        listOf("glyphs", "sprite").forEach { if (it in style) issues += "« $it » interdit : pas de ressource de rendu distante" }
        val sources = style["sources"]?.jsonObject ?: JsonObject(emptyMap()).also { issues += "sources absentes" }
        sources.forEach { (id, s) ->
            val o = s.jsonObject
            if ("url" in o) issues += "source $id : TileJSON distant interdit"
            when (o["type"]?.jsonPrimitive?.contentOrNull) {
                "geojson" -> if (o["data"] is JsonPrimitive) issues += "source $id : GeoJSON par URL interdit (données en ligne seulement)"
                "raster", "vector", "raster-dem" -> o["tiles"]?.jsonArray?.forEach { t ->
                    val host = runCatching { URI(t.jsonPrimitive.content.replace("{", "%7B").replace("}", "%7D")).host }.getOrNull()
                    if (host !in allowedTileHosts) issues += "source $id : hôte non autorisé ($host)"
                    if (!t.jsonPrimitive.content.startsWith("https://")) issues += "source $id : HTTPS requis"
                } ?: run { issues += "source $id : tuiles absentes" }
                else -> issues += "source $id : type inconnu"
            }
        }
        val ids = mutableSetOf<String>()
        style["layers"]?.jsonArray?.forEach { l ->
            val o = l.jsonObject
            val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@forEach run { issues += "couche sans identifiant" }
            if (!ids.add(id)) issues += "couche $id en double"
            val type = o["type"]?.jsonPrimitive?.contentOrNull
            if (type !in types) issues += "couche $id : type $type inconnu"
            val source = o["source"]?.jsonPrimitive?.contentOrNull
            if (type != "background" && (source == null || source !in sources)) issues += "couche $id : source $source absente"
            if (o["layout"]?.jsonObject?.containsKey("text-field") == true) issues += "couche $id : text-field exige des polices distantes"
        } ?: run { issues += "couches absentes" }
        return issues
    }
}
