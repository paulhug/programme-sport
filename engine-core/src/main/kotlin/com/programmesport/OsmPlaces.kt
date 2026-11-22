package com.programmesport

import java.net.URLEncoder
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Recherche groupée de lieux utiles déjà cartographiés. Aucune position n'est déduite d'un nom.
 * La potabilité ne vient que du tag drinking_water. Un refuge cartographié n'est pas déclaré ouvert.
 */
object OsmPlaces {
    const val HOST = "overpass-api.de"
    /** Instance publique de secours (banc réel du 19/11 : seule à répondre quand l'instance principale ne répondait pas). */
    const val MIRROR = "overpass.private.coffee"
    val HOSTS = listOf(HOST, MIRROR)
    const val MAX_AREA = 0.25
    const val FAILURE_FR = "La recherche de lieux n'a pas abouti. Cela ne signifie pas que le lieu n'existe pas."
    const val LICENCE = "© contributeurs OpenStreetMap, ODbL"
    const val POLICY = "https://dev.overpass-api.de/overpass-doc/en/preface/commons.html"

    data class Box(val south: Double, val west: Double, val north: Double, val east: Double) {
        val key: String
            get() = listOf(south, west, north, east).joinToString(",") { "%.2f".format(Locale.ROOT, it) }
    }

    sealed class BoxDecision {
        data class Ready(val box: Box) : BoxDecision()
        data class Refused(val messageFr: String) : BoxDecision()
    }

    data class Place(
        val name: String,
        val kind: String,
        val lat: Double,
        val lon: Double,
        val sourceFr: String,
        val waterFr: String,
        val detailFr: String,
        /** Tag opening_hours brut, tel que reçu ; null s'il n'est pas renseigné. Jamais interprété ici. */
        val openingHours: String? = null,
    ) {
        override fun toString() = "OsmPlace(kind=$kind)"
    }

    data class Parse(
        val places: List<Place>,
        val dropped: Int,
        val licenceFr: String,
        val noticeFr: String,
        val failed: Boolean = false,
    )

    fun decide(points: List<GeoPoint>): BoxDecision {
        if (points.isEmpty()) return BoxDecision.Refused("Aucun point de parcours. Aucune recherche n'est envoyée.")
        if (points.any { !it.valid() }) return BoxDecision.Refused("Point de parcours invalide. Aucune recherche n'est envoyée.")
        val south0 = points.minOf { it.lat }
        val north0 = points.maxOf { it.lat }
        val west0 = points.minOf { it.lon }
        val east0 = points.maxOf { it.lon }
        if (east0 - west0 > 180.0) {
            return BoxDecision.Refused("Le parcours traverse l'antiméridien. La boîte ne serait pas la zone utile. Aucune recherche n'est envoyée.")
        }
        val south = floor( (south0 - 0.01) * 100.0) / 100.0
        val north = ceil((north0 + 0.01) * 100.0) / 100.0
        val west = floor((west0 - 0.01) * 100.0) / 100.0
        val east = ceil((east0 + 0.01) * 100.0) / 100.0
        if (south < -85.0 || north > 85.0 || west < -180.0 || east > 180.0) {
            return BoxDecision.Refused("La zone sort des limites géographiques. Aucune recherche n'est envoyée.")
        }
        if ((north - south) * (east - west) > MAX_AREA) {
            return BoxDecision.Refused("La zone dépasse 0,25 degré carré. Aucune recherche n'est envoyée.")
        }
        return BoxDecision.Ready(Box(south, west, north, east))
    }

    fun query(box: Box): String {
        val b = listOf(box.south, box.west, box.north, box.east).joinToString(",") { "%.2f".format(Locale.ROOT, it) }
        return "[out:json][timeout:25];\n(\n" +
            "node[\"amenity\"=\"drinking_water\"]($b);\n" +
            "node[\"man_made\"=\"water_tap\"]($b);\n" +
            "node[\"natural\"=\"spring\"]($b);\n" +
            "node[\"tourism\"~\"alpine_hut|wilderness_hut|camp_site\"]($b);\n" +
            "node[\"amenity\"=\"shelter\"]($b);\n" +
            "node[\"shop\"~\"convenience|supermarket|general\"]($b);\n" +
            "node[\"railway\"=\"station\"]($b);\n" +
            "node[\"amenity\"=\"toilets\"]($b);\n" +
            "node[\"natural\"~\"peak|saddle\"]($b);\n" +
            ");\nout center 40;"
    }

    /**
     * DIRECTION-IA §10 — une étape générique d'itinéraire demandée à l'Assistant (« point d'eau », « boulangerie »…).
     * Une seule catégorie par requête, dans une boîte autour du départ ; jamais un nom propre (il passe par le géocodeur).
     */
    enum class Category(val label: String, val selectors: List<String>) {
        WATER("Point d'eau", listOf("node[\"amenity\"=\"drinking_water\"]", "node[\"man_made\"=\"water_tap\"]", "node[\"natural\"=\"spring\"]", "node[\"amenity\"=\"fountain\"][\"drinking_water\"=\"yes\"]")),
        BAKERY("Boulangerie", listOf("node[\"shop\"=\"bakery\"]")),
        SUPPLY("Ravitaillement", listOf("node[\"shop\"~\"convenience|supermarket|general\"]")),
        CAFE("Café", listOf("node[\"amenity\"~\"cafe|bar\"]")),
        TOILETS("Toilettes", listOf("node[\"amenity\"=\"toilets\"]")),
        SHELTER("Abri", listOf("node[\"amenity\"=\"shelter\"]", "node[\"tourism\"~\"alpine_hut|wilderness_hut\"]")),
        VIEWPOINT("Point de vue", listOf("node[\"tourism\"=\"viewpoint\"]")),
        PEAK("Sommet", listOf("node[\"natural\"=\"peak\"]")),
        BEACH("Plage", listOf("node[\"natural\"=\"beach\"]", "way[\"natural\"=\"beach\"]")),
        PICNIC("Aire de pique-nique", listOf("node[\"leisure\"=\"picnic_table\"]", "node[\"tourism\"=\"picnic_site\"]")),
        // Réel (Lille, 19/11) : beaucoup de pistes sont des nœuds ou n'ont pas d'étiquette sport ; les pistes hippiques et
        // de karting sont exclues par leur sport, pas par l'absence d'étiquette.
        TRACK("Piste d'athlétisme", listOf("nwr[\"leisure\"=\"track\"][\"sport\"~\"athletics|running\"]", "nwr[\"leisure\"=\"track\"][!\"sport\"]",
            "nwr[\"leisure\"=\"pitch\"][\"sport\"=\"athletics\"]", "nwr[\"leisure\"~\"stadium|sports_centre\"][\"sport\"~\"athletics\"]")),
        STADIUM("Stade", listOf("way[\"leisure\"=\"stadium\"]", "way[\"leisure\"=\"sports_centre\"][\"sport\"~\"athletics|multi\"]")),
        PARK("Parc", listOf("way[\"leisure\"=\"park\"][\"name\"]")),
        // Recette du 20/11 (Bercy Street Workout = way 629272043) : chaque agrès isolé est aussi un nœud fitness_station
        // (fitness_station=hyperextension…) et saturait la limite de 40 réponses à Paris. Seuls les parcs sont demandés :
        // surfaces et relations, nœuds qui ne décrivent pas un agrès isolé, terrains de street workout.
        FITNESS("Agrès en plein air", listOf("way[\"leisure\"=\"fitness_station\"]", "relation[\"leisure\"=\"fitness_station\"]",
            "node[\"leisure\"=\"fitness_station\"][!\"fitness_station\"]", "nwr[\"leisure\"=\"pitch\"][\"sport\"~\"fitness|calisthenics|street_workout\"]")),
        FOREST("Forêt", listOf("way[\"landuse\"=\"forest\"][\"name\"]", "way[\"natural\"=\"wood\"][\"name\"]")),
        VILLAGE("Village ou ville", listOf("node[\"place\"~\"^(village|town|city)$\"]")),
        LODGING("Hébergement de randonnée", listOf("nwr[\"tourism\"~\"alpine_hut|wilderness_hut|camp_site|guest_house|hostel\"]")),
        // Propriétaire, 21/11 : bivouac et van life, partout dans le monde, à partir des seules données libres d'OpenStreetMap.
        VAN("Bivouac, aire de camping-car ou de van", listOf(
            "nwr[\"tourism\"=\"caravan_site\"]", "nwr[\"tourism\"=\"camp_site\"][\"camp_site\"~\"basic|backcountry\"]",
            "nwr[\"tourism\"=\"camp_site\"][\"backcountry\"=\"yes\"]", "nwr[\"amenity\"=\"sanitary_dump_station\"]",
            "nwr[\"amenity\"=\"parking\"][\"motorhome\"~\"yes|designated\"]")),
    }

    private val CATEGORY_WORDS = listOf(
        Category.WATER to Regex("""(?i)^(un |une |le |la |des )?(point d'eau|points d'eau|eau potable|fontaine|robinet|source|ravitaillement en eau|remplir (ma |mes )?(gourde|flasque)s?)$"""),
        Category.BAKERY to Regex("""(?i)^(une |la )?(boulangerie|boulanger|patisserie|pâtisserie)$"""),
        Category.SUPPLY to Regex("""(?i)^(une |un |le )?(supérette|superette|épicerie|epicerie|supermarché|supermarche|commerce|ravitaillement|ravito)$"""),
        Category.CAFE to Regex("""(?i)^(un |le )?(café|cafe|bar|buvette)$"""),
        Category.TOILETS to Regex("""(?i)^(des |les )?(toilettes|wc|sanitaires)$"""),
        Category.SHELTER to Regex("""(?i)^(un |le )?(abri|refuge|cabane)$"""),
        Category.VIEWPOINT to Regex("""(?i)^(un |le )?(point de vue|panorama|belvédère|belvedere|vue)$"""),
        Category.PEAK to Regex("""(?i)^(un |le )?(sommet|point culminant)$"""),
        Category.BEACH to Regex("""(?i)^(une |la )?(plage|baignade|coin baignade)$"""),
        Category.PICNIC to Regex("""(?i)^(une |un |le )?(aire de pique-nique|pique-nique|pique nique|picnic)$"""),
    )

    /** La catégorie d'une étape générique ; null pour un nom propre (« Calanque de Sugiton »). */
    fun category(stop: String): Category? = stop.trim().trimEnd('.', '!').let { t -> CATEGORY_WORDS.firstOrNull { it.second.matches(t) }?.first }

    /** Une boîte autour d'un point, au rayon donné ; refusée au-delà de [MAX_AREA] comme la recherche d'Explorer. */
    fun around(center: GeoPoint, radiusM: Int): BoxDecision {
        val dLat = radiusM / 111_320.0
        val dLon = radiusM / (111_320.0 * kotlin.math.cos(Math.toRadians(center.lat)).coerceAtLeast(0.1))
        return decide(listOf(GeoPoint(center.lat - dLat, center.lon - dLon), GeoPoint(center.lat + dLat, center.lon + dLon)))
    }

    /** [country] (ISO alpha-2) limite la recherche à ce pays, par sa frontière OpenStreetMap ; null = toute la boîte. */
    fun categoryQuery(box: Box, category: Category, country: String? = null): String {
        val b = listOf(box.south, box.west, box.north, box.east).joinToString(",") { "%.2f".format(Locale.ROOT, it) }
        val code = country?.uppercase()?.takeIf { Regex("^[A-Z]{2}$").matches(it) }
        val area = if (code == null) "" else "area[\"ISO3166-1\"=\"$code\"][admin_level=2]->.pays;\n"
        val scope = if (code == null) "($b)" else "(area.pays)($b)"
        return "[out:json][timeout:25];\n$area(\n" + category.selectors.joinToString("") { "$it$scope;\n" } + ");\nout center 40;"
    }

    fun categoryUrl(box: Box, category: Category, country: String? = null, host: String = HOST): String {
        require(host in HOSTS)
        return "https://$host/api/interpreter?data=" + URLEncoder.encode(categoryQuery(box, category, country), "UTF-8")
    }

    fun url(box: Box): String =
        "https://$HOST/api/interpreter?data=" + URLEncoder.encode(query(box), "UTF-8")

    fun parse(text: String, fetchedOn: String): Parse {
        InputLimits.json(text, 1_000_000)
        val root = Codec.json.parseToJsonElement(text).jsonObject
        val elements = root["elements"]?.jsonArray ?: error("Réponse Overpass sans éléments. Aucun lieu n'est inventé.")
        val osm = root["osm3s"]?.jsonObject
        val dataDate = osm?.get("timestamp_osm_base")?.jsonPrimitive?.contentOrNull?.take(40).orEmpty()
        val copyright = osm?.get("copyright")?.jsonPrimitive?.contentOrNull?.take(180).orEmpty()
        val licence = "$LICENCE. overpass-api.de. ${copyright.ifBlank { "ODbL" }}. Données ${dataDate.ifBlank { "date non fournie" }}. Lecture $fetchedOn."
        val perPlace = "$LICENCE. overpass-api.de. Données ${dataDate.ifBlank { "date non fournie" }.take(32)}. Lecture $fetchedOn. Nœud reçu."
        val places = ArrayList<Place>()
        var dropped = 0
        for (element in elements) {
            val obj = element as? JsonObject ?: continue
            val place = toPlace(obj, perPlace.take(200))
            if (place == null) dropped += 1 else if (places.size < 40) places += place else dropped += 1
        }
        val notice = when {
            elements.isNotEmpty() && places.isEmpty() ->
                "La réponse contient ${elements.size} éléments sans position exploitable. Aucun lieu n'est placé. Cela ne signifie pas qu'il n'y en a pas."
            places.isEmpty() ->
                "Aucun lieu des catégories demandées dans cette boîte. Cela ne signifie pas qu'il n'en existe pas ailleurs, ni sous une autre étiquette."
            else -> ""
        }
        return Parse(places, dropped, licence.take(400), notice)
    }

    private fun toPlace(obj: JsonObject, source: String): Place? {
        val tags = obj["tags"]?.jsonObject ?: return null
        val map = tags.mapNotNull { (key, value) ->
            val text = value.jsonPrimitive.contentOrNull ?: return@mapNotNull null
            key to text
        }.toMap()
        val lat = obj["lat"]?.jsonPrimitive?.doubleOrNull
            ?: obj["center"]?.jsonObject?.get("lat")?.jsonPrimitive?.doubleOrNull
        val lon = obj["lon"]?.jsonPrimitive?.doubleOrNull
            ?: obj["center"]?.jsonObject?.get("lon")?.jsonPrimitive?.doubleOrNull
        if (lat == null || lon == null || !GeoPoint(lat, lon).valid()) return null
        val kind = kindOf(map)
        val name = map["name"]?.trim()?.take(80)?.takeIf { it.isNotEmpty() } ?: defaultName(kind, map)
        val water = when (map["drinking_water"]) {
            "yes" -> "Potabilité indiquée par le tag drinking_water=yes. À confirmer sur place."
            "no" -> "Tag drinking_water=no : non indiqué comme potable."
            else -> if (kind == "WATER") "Potabilité inconnue." else ""
        }
        val detail = buildString {
            append("Cartographié dans OpenStreetMap. ")
            if (kind == "LODGING") append("Un refuge, un abri ou un camping cartographié n'est pas une ouverture. ")
            if (kind == "VAN" || map["camp_site"] in setOf("basic", "backcountry")) append("Cartographié par OpenStreetMap : vérifie sur place la signalisation et la règle locale de stationnement de nuit. ")
            if (map["natural"] == "peak" || map["natural"] == "saddle") append("Difficulté non déduite. ")
            if (map["natural"] == "spring" || map["amenity"] == "drinking_water") {
                append("La nature cartographiée ne rend pas l'eau potable à elle seule. ")
            }
            map["opening_hours"]?.take(120)?.let {
                append("Tag opening_hours reçu : $it. Ce n'est pas une disponibilité vérifiée. ")
            }
            append("Aucune réservation n'est connue.")
        }
        return Place(name.take(80), kind, lat, lon, source.take(200), water.take(200), detail.take(4_000), map["opening_hours"]?.trim()?.take(400)?.takeIf { it.isNotEmpty() })
    }

    private fun kindOf(tags: Map<String, String>): String = when {
        tags["amenity"] == "drinking_water" || tags["man_made"] == "water_tap" || tags["natural"] == "spring" -> "WATER"
        tags["tourism"] == "caravan_site" || tags["amenity"] == "sanitary_dump_station" ||
            (tags["amenity"] == "parking" && tags["motorhome"] in setOf("yes", "designated")) -> "VAN"
        tags["tourism"] in setOf("alpine_hut", "wilderness_hut", "camp_site", "guest_house", "hostel") || tags["amenity"] == "shelter" -> "LODGING"
        tags["shop"] in setOf("convenience", "supermarket", "general") -> "SUPPLY"
        else -> "PRACTICAL"
    }

    private fun defaultName(kind: String, tags: Map<String, String>): String = when {
        kind == "WATER" && tags["natural"] == "spring" -> "Source cartographiée"
        kind == "WATER" -> "Point d'eau cartographié"
        kind == "VAN" && tags["amenity"] == "sanitary_dump_station" -> "Borne de vidange cartographiée"
        kind == "VAN" && tags["amenity"] == "parking" -> "Parking ouvert aux camping-cars"
        kind == "VAN" -> "Aire de camping-car cartographiée"
        kind == "LODGING" -> "Abri ou refuge cartographié"
        kind == "SUPPLY" -> "Commerce cartographié"
        tags["natural"] == "peak" -> "Sommet cartographié"
        tags["natural"] == "saddle" -> "Col cartographié"
        tags["amenity"] == "toilets" -> "Toilettes cartographiées"
        tags["shop"] == "bakery" -> "Boulangerie cartographiée"
        tags["tourism"] == "viewpoint" -> "Point de vue cartographié"
        tags["natural"] == "beach" -> "Plage cartographiée"
        tags["amenity"] == "cafe" || tags["amenity"] == "bar" -> "Café cartographié"
        tags["leisure"] == "picnic_table" || tags["tourism"] == "picnic_site" -> "Aire de pique-nique cartographiée"
        tags["railway"] == "station" -> "Gare cartographiée"
        else -> "Lieu cartographié"
    }
}
