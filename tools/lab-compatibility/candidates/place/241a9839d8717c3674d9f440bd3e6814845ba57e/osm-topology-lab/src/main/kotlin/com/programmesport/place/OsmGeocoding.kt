package com.programmesport.place

import com.programmesport.GeoPoint
import com.programmesport.InputLimits
import com.programmesport.place.PlaceSearch.Candidate
import com.programmesport.place.PlaceSearch.Category
import com.programmesport.place.PlaceSearch.Precision
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Adaptateur CANDIDAT (aucun branchement de production) : réponses de géocodeurs OpenStreetMap (Nominatim `jsonv2`,
 * Photon GeoJSON) → modèle [PlaceSearch.Candidate]. Données ODbL : l'attribution est portée par chaque candidat.
 * Les instances publiques interdisent l'usage intensif d'une application (voir docs/grok/STUDY-OSM-GEOCODER.md) :
 * l'URL et l'instance restent une décision de Work / du propriétaire.
 */
object OsmGeocoding {
    const val ATTRIBUTION = "© contributeurs OpenStreetMap (ODbL)"
    private val json = Json { ignoreUnknownKeys = true }
    private val INSEE_COMMUNE = Regex("^(\\d{5}|2[AB]\\d{3})$")
    private val COMMUNE_TYPES = setOf("city", "town", "village", "municipality", "hamlet")

    private fun JsonObject.s(k: String) = this[k]?.let { e -> runCatching { e.jsonPrimitive.contentOrNull }.getOrNull() }

    /** Catégorie depuis (clé, valeur, type d'adresse) OSM. Ce qui n'est pas reconnu reste un « lieu », jamais promu. */
    fun categorize(key: String?, value: String?, addressType: String?, hasHouseNumber: Boolean): Pair<Category, Precision> = when {
        key == "place" && value in COMMUNE_TYPES -> Category.COMMUNE to Precision.AREA
        key == "boundary" && value == "administrative" && addressType in COMMUNE_TYPES -> Category.COMMUNE to Precision.AREA
        key == "boundary" -> Category.ADMIN_AREA to Precision.AREA
        key == "place" && value in setOf("state", "region", "province", "county", "country", "district") -> Category.ADMIN_AREA to Precision.AREA
        key == "place" && value in setOf("suburb", "quarter", "neighbourhood", "city_block", "borough") -> Category.QUARTER to Precision.LOCALITY
        key == "place" && value in setOf("island", "islet", "locality", "isolated_dwelling", "farm", "square") -> Category.LOCALITY to Precision.LOCALITY
        key == "natural" && value in setOf("water", "bay", "spring") || key == "water" || key == "waterway" -> Category.WATER to Precision.FEATURE
        key == "natural" -> Category.NATURAL to Precision.FEATURE
        key == "mountain_pass" || key == "highway" && value == "mountain_pass" -> Category.NATURAL to Precision.FEATURE
        key == "leisure" && value in setOf("sports_centre", "stadium", "pitch", "swimming_pool", "track", "fitness_station") || key == "sport" -> Category.SPORT_SITE to Precision.FEATURE
        (key == "building" || key == "place" && value == "house") && hasHouseNumber -> Category.ADDRESS to Precision.ADDRESS
        key == "highway" && value in setOf("residential", "primary", "secondary", "tertiary", "unclassified", "living_street", "pedestrian", "service", "trunk", "footway", "path", "track", "cycleway") -> Category.STREET to Precision.STREET
        else -> Category.POI to Precision.FEATURE
    }

    private val LABELS = mapOf("river" to "rivière", "stream" to "ruisseau", "peak" to "sommet", "volcano" to "volcan", "bay" to "baie",
        "station" to "gare", "island" to "île", "islet" to "îlot", "lake" to "lac", "water" to "plan d'eau", "administrative" to "territoire administratif",
        "suburb" to "quartier", "neighbourhood" to "quartier", "quarter" to "quartier", "bus_station" to "gare routière", "charging_station" to "borne de recharge",
        "village" to "village", "town" to "ville", "city" to "ville", "hamlet" to "hameau", "locality" to "lieu-dit", "isolated_dwelling" to "lieu-dit habité")
    /** Libellé français du type OSM ; inconnu → la catégorie du modèle (jamais « other »). */
    fun labelFr(value: String?, cat: Category) = LABELS[value] ?: cat.fr

    fun fromNominatim(text: String): List<Candidate> {
        InputLimits.json(text)
        val arr = json.parseToJsonElement(text).jsonArray
        return arr.mapNotNull { e ->
            val o = e.jsonObject
            val lat = o.s("lat")?.toDoubleOrNull(); val lon = o.s("lon")?.toDoubleOrNull()
            val p = if (lat != null && lon != null) GeoPoint(lat, lon) else return@mapNotNull null
            if (!p.valid()) return@mapNotNull null
            val adr = o["address"]?.jsonObject
            val extra = o["extratags"]?.let { x -> runCatching { x.jsonObject }.getOrNull() }
            val name = o.s("name")?.takeIf { it.isNotBlank() } ?: o.s("display_name")?.substringBefore(',') ?: return@mapNotNull null
            val (cat0, prec) = categorize(o.s("category"), o.s("type"), o.s("addresstype"), adr?.s("house_number") != null)
            // Limite administrative portant un ref:INSEE COMMUNAL explicite = commune, même si OSM la type « suburb »
            // (cas réel : la relation de Paris 75056). L'identifiant explicite prime sur le type d'adresse.
            val explicitInsee = extra?.s("ref:INSEE")?.takeIf { INSEE_COMMUNE.matches(it) && o.s("category") == "boundary" && adr?.s("country_code") == "fr" }
            // ref:INSEE explicite NON communal (« 75 » = département) : territoire administratif, jamais commune.
            val nonCommunal = extra?.s("ref:INSEE")?.let { !INSEE_COMMUNE.matches(it) } == true && o.s("category") == "boundary"
            val cat = if (explicitInsee != null) Category.COMMUNE else if (nonCommunal) Category.ADMIN_AREA else cat0
            val commune = adr?.let { a -> a.s("city") ?: a.s("town") ?: a.s("village") ?: a.s("municipality") ?: a.s("hamlet") }
            // Code INSEE seulement s'il est EXPLICITE (ref:INSEE) et de forme communale : « 75 » (département) est refusé.
            val insee = extra?.s("ref:INSEE")?.takeIf { cat == Category.COMMUNE && INSEE_COMMUNE.matches(it) }
            val cc = adr?.s("country_code")?.uppercase()
            Candidate(name, cat, prec, p, commune ?: name.takeIf { cat == Category.COMMUNE }, insee, adr?.s("postcode"), cc,
                listOf("osm:${o.s("category")}=${o.s("type")}", labelFr(o.s("type"), cat)), "OpenStreetMap (Nominatim)", o["importance"]?.jsonPrimitive?.doubleOrNull,
                regionName = adr?.let { a -> a.s("state") ?: a.s("province") ?: a.s("region") ?: a.s("county") }, countryName = adr?.s("country"),
                sourceId = o.s("osm_type")?.let { t -> "osm:${t.first().uppercaseChar()}${o.s("osm_id")}" }, attributionFr = ATTRIBUTION,
                explicitIds = listOfNotNull(extra?.s("wikidata")?.takeIf { Regex("^Q\\d+$").matches(it) }?.let { "wikidata" to it }, insee?.let { "insee" to it }).toMap())
        }
    }

    fun fromPhoton(text: String): List<Candidate> {
        InputLimits.json(text)
        val fs = json.parseToJsonElement(text).jsonObject["features"]?.jsonArray ?: return emptyList()
        return fs.mapIndexedNotNull { i, e ->
            val f = e.jsonObject; val pr = f["properties"]?.jsonObject ?: return@mapIndexedNotNull null
            val c = f["geometry"]?.jsonObject?.get("coordinates")?.jsonArray ?: return@mapIndexedNotNull null
            val p = GeoPoint(c[1].jsonPrimitive.doubleOrNull ?: return@mapIndexedNotNull null, c[0].jsonPrimitive.doubleOrNull ?: return@mapIndexedNotNull null)
            if (!p.valid()) return@mapIndexedNotNull null
            val name = pr.s("name") ?: listOfNotNull(pr.s("housenumber"), pr.s("street")).joinToString(" ").ifBlank { null } ?: return@mapIndexedNotNull null
            val (cat, prec) = categorize(pr.s("osm_key"), pr.s("osm_value"), pr.s("type"), pr.s("housenumber") != null)
            Candidate(name, cat, prec, p, pr.s("city") ?: name.takeIf { cat == Category.COMMUNE }, null, pr.s("postcode"), pr.s("countrycode")?.uppercase(),
                listOf("osm:${pr.s("osm_key")}=${pr.s("osm_value")}", labelFr(pr.s("osm_value"), cat)), "OpenStreetMap (Photon)",
                1.0 - i * 0.01,   // Photon ne donne pas de score : rang du fournisseur seulement
                regionName = pr.s("state") ?: pr.s("county"), countryName = pr.s("country"),
                sourceId = pr.s("osm_type")?.let { t -> "osm:$t${pr.s("osm_id")}" }, attributionFr = ATTRIBUTION)
        }
    }
}

/**
 * Fusion IGN + OSM. Règles : (1) jamais de fusion sur nom + proximité ; (2) identité seulement par identifiant explicite
 * partagé (code INSEE communal présent des deux côtés) ; (3) les homonymes proches de sources différentes restent deux
 * lignes, signalées « possible doublon, identité non prouvée » ; (4) attributions de toutes les sources affichées.
 */
object PlaceMerge {
    private fun ids(g: PlaceSearch.Group): Set<String> = g.members.flatMap { m ->
        m.explicitIds.map { (k, v) -> "$k:$v" } + listOfNotNull(m.communeCode?.takeIf { m.category == Category.COMMUNE }?.let { "insee:$it" }) }.toSet()

    /**
     * Fusion de groupes de SOURCES DIFFÉRENTES partageant un identifiant explicite (Wikidata, INSEE communal) ET de même
     * catégorie (garde-fou réel : sur OSM, la commune et le département de Paris portent tous deux Q90).
     */
    fun unionByExplicitIds(groups: List<PlaceSearch.Group>): List<PlaceSearch.Group> {
        val out = mutableListOf<PlaceSearch.Group>()
        groups.forEach { g ->
            val idx = out.indexOfFirst { o -> o.representative.category == g.representative.category && ids(o).intersect(ids(g)).isNotEmpty() }
            if (idx < 0) out += g else out[idx] = out[idx].copy(members = out[idx].members + g.members)
        }
        return out
    }

    data class PossibleDuplicate(val a: String, val b: String, val distanceM: Double, val noteFr: String)
    data class Result(val groups: List<PlaceSearch.Group>, val possibleDuplicates: List<PossibleDuplicate>, val attributionsFr: List<String>, val notesFr: List<String>)

    fun merge(query: String, ign: List<Candidate>, osm: List<Candidate>, around: GeoPoint? = null, geonames: List<Candidate> = emptyList()): Result {
        val all = ign + geonames + osm
        val groups = unionByExplicitIds(PlaceSearch.group(query, all, around))
        fun fam(g: PlaceSearch.Group) = g.members.map { it.source.substringBefore(' ') }.toSet()
        val dups = mutableListOf<PossibleDuplicate>()
        groups.forEachIndexed { i, a -> groups.drop(i + 1).forEach { b ->
            if (fam(a) != fam(b) && PlaceSearch.normalize(a.titleFr) == PlaceSearch.normalize(b.titleFr) && a.representative.category == b.representative.category) {
                val d = com.programmesport.RouteMath.distance(a.representative.point, b.representative.point)
                if (d <= 5_000) dups += PossibleDuplicate(a.id, b.id, d, "Même nom à ${d.toInt()} m dans deux sources : identité non prouvée, affichés séparément.")
            } } }
        val attributions = all.map { c -> c.attributionFr ?: if (c.source.startsWith("IGN")) "IGN Géoplateforme (Licence Ouverte 2.0)" else c.source }.distinct()
        val notes = buildList {
            if (osm.isNotEmpty()) add("Résultats OpenStreetMap : données collaboratives, précision et fraîcheur variables.")
            if (geonames.isNotEmpty()) add("Résultats GeoNames hors ligne : centre de localité, jamais un point de départ précis.")
            if (all.isEmpty()) add("Aucun résultat dans aucune source : placez le point sur la carte.")
        }
        return Result(groups, dups, attributions, notes)
    }
}
