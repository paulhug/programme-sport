package com.programmesport.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import com.programmesport.GeoPoint
import com.programmesport.OsmPlaces
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Calque « Parcs de sport » : les agrès et aires de street workout ne sont pas dans les tuiles vectorielles (audit du
 * 19/11 : Paris-Bercy, New York, Berlin, Sydney, Lille). Ils sont lus à la demande dans OpenStreetMap (Overpass, hôte déjà
 * autorisé), au zoom 13 et plus, par cellule de 0,05° gardée en mémoire ; un échec ou l'absence de réseau ne montre rien.
 */
internal object FitnessParks {
    const val MIN_ZOOM = 13.0
    private const val CELL = 0.05
    private val cache = object : LinkedHashMap<String, List<OsmPlaces.Place>>(32, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<OsmPlaces.Place>>?) = size > 40
    }

    /** La cellule de la grille qui contient [center], et sa boîte (un peu élargie pour couvrir l'écran). */
    fun cell(center: GeoPoint): Pair<String, OsmPlaces.Box> {
        val i = kotlin.math.floor(center.lat / CELL).toInt(); val j = kotlin.math.floor(center.lon / CELL).toInt()
        val pad = CELL / 2
        return "$i:$j" to OsmPlaces.Box(i * CELL - pad, j * CELL - pad, (i + 1) * CELL + pad, (j + 1) * CELL + pad)
    }

    @Synchronized fun cached(key: String): List<OsmPlaces.Place>? = cache[key]
    @Synchronized fun put(key: String, places: List<OsmPlaces.Place>) { cache[key] = places }

    fun geoJson(places: List<OsmPlaces.Place>): String = JsonObject(mapOf("type" to JsonPrimitive("FeatureCollection"),
        "features" to JsonArray(places.map { p -> JsonObject(mapOf("type" to JsonPrimitive("Feature"),
            "geometry" to JsonObject(mapOf("type" to JsonPrimitive("Point"), "coordinates" to JsonArray(listOf(JsonPrimitive(p.lon), JsonPrimitive(p.lat))))),
            "properties" to JsonObject(mapOf("class" to JsonPrimitive("fitness_station"),
                "name" to JsonPrimitive(p.name.takeUnless { it.endsWith("cartographié") } ?: "")))) ) }))).toString()

    private var search: com.programmesport.OsmSearch? = null
    @Synchronized private fun search(cacheDir: java.io.File) = search ?: com.programmesport.MapHttp(java.io.File(cacheDir, "osm-gate"), minimumIntervalMillis = 2000)
        .let { http -> com.programmesport.OsmSearch { url -> http.text(url, ttlSeconds = 0, cacheResponse = false, retryTransient = true,
            channel = com.programmesport.MapChannel.PLACES) } }.also { search = it }

    suspend fun load(cacheDir: java.io.File, center: GeoPoint, local: ((OsmPlaces.Box) -> OsmPlaces.Parse?)? = null): List<OsmPlaces.Place>? {
        val (key, box) = cell(center)
        cached(key)?.let { return it }
        // Données détaillées téléchargées d'abord : aucune requête réseau dans une région couverte.
        local?.let { runCatching { it(box) }.getOrNull() }?.let { return it.places.also { p -> put(key, p) } }
        val parse = search(cacheDir).lookup(box, OsmPlaces.Category.FITNESS, java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString())
        if (parse.failed) return null
        return parse.places.also { put(key, it) }
    }
}

/** Les parcs de sport autour du centre de la carte, en GeoJSON ; null tant que le calque est éteint ou le zoom trop large. */
@Composable
internal fun rememberFitnessParksJson(enabled: Boolean, lat: Double, lon: Double, zoom: Double): String? {
    val context = LocalContext.current
    val cacheDir = context.cacheDir
    val key = if (enabled && zoom >= FitnessParks.MIN_ZOOM && GeoPoint(lat, lon).valid()) FitnessParks.cell(GeoPoint(lat, lon)).first else null
    return produceState<String?>(null, key) {
        if (key == null) { value = null; return@produceState }
        kotlinx.coroutines.delay(600) // la carte s'est posée : une seule demande par cellule
        val places = try { FitnessParks.load(cacheDir, GeoPoint(lat, lon)) { box -> OsmModulesImpl.get(context).localPlaces(OsmPlaces.Category.FITNESS, box) } }
            catch (c: kotlinx.coroutines.CancellationException) { throw c } catch (_: Exception) { null }
        value = places?.let(FitnessParks::geoJson)
    }.value
}
