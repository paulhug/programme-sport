package com.programmesport.place

import com.programmesport.GeoPoint
import com.programmesport.place.PlaceSearch.Candidate
import com.programmesport.place.PlaceSearch.Category
import com.programmesport.place.PlaceSearch.Precision

/**
 * Pack d'adresses OSM régional hors ligne (candidat) : « numéro + rue » et rues seules, dérivé d'un extrait Geofabrik.
 * Ne prétend jamais à l'exhaustivité : OSM ne porte qu'une partie des numéros (mesuré : 206/1 594 bâtiments à Monaco).
 * Numéro absent du pack ⇒ on propose la RUE (précision rue, placement manuel requis), jamais un numéro voisin interpolé.
 */
class OsmAddressPack private constructor(private val rows: List<Row>, val countryCode: String) {
    data class Row(val id: String, val street: Boolean, val number: String?, val streetName: String, val postcode: String?, val city: String?, val point: GeoPoint, val key: String)
    companion object {
        const val ATTRIBUTION_FR = "© contributeurs OpenStreetMap (ODbL 1.0)"
        fun load(lines: Sequence<String>, countryCode: String): OsmAddressPack = OsmAddressPack(lines.filter { it.isNotBlank() }.mapNotNull { l ->
            val c = l.split('\t'); if (c.size < 8) return@mapNotNull null
            val p = GeoPoint(c[6].toDoubleOrNull() ?: return@mapNotNull null, c[7].toDoubleOrNull() ?: return@mapNotNull null)
            if (!p.valid() || c[3].isBlank()) null
            else Row(c[0], c[1] == "street", c[2].ifBlank { null }, c[3], c[4].ifBlank { null }, c[5].ifBlank { null }, p, PlaceSearch.normalize(c[3]))
        }.toList(), countryCode)
        private val NUM = Regex("^\\s*(\\d+\\s?(?:bis|ter|[a-z])?)\\b[\\s,]*(.+)$", RegexOption.IGNORE_CASE)
        // Numéro APRÈS la rue (usage es/ca/de/it…) ; « Quai Antoine 1er » n'est pas concerné (suffixe de 2 lettres).
        private val NUM_AFTER = Regex("^(.+?)[\\s,]+(\\d+\\s?(?:bis|ter|[a-z])?)\\s*$", RegexOption.IGNORE_CASE)
        // Abréviations de voie courantes (fr/ca/es) développées dans la REQUÊTE seulement.
        private val ABBR = mapOf("av" to "avenue", "bd" to "boulevard", "bld" to "boulevard", "boul" to "boulevard", "ch" to "chemin",
            "rte" to "route", "pl" to "place", "imp" to "impasse", "all" to "allee", "sq" to "square", "avda" to "avinguda", "c" to "carrer", "ctra" to "carretera")
    }
    val size get() = rows.size

    fun find(query: String, limit: Int = 10): List<Candidate> {
        val q = query.trim()
        val before = NUM.find(q); val after = if (before == null) NUM_AFTER.find(q) else null
        val number = (before?.groupValues?.get(1) ?: after?.groupValues?.get(2))?.replace(" ", "")?.lowercase()
        val rawStreet = before?.groupValues?.get(2) ?: after?.groupValues?.get(1) ?: q
        val streetQ = PlaceSearch.normalize(rawStreet.replace(".", " ").replace(",", " ")).split(' ').filter { it.isNotBlank() }
            .mapIndexed { i, w -> if (i == 0) ABBR[w] ?: w else w }.joinToString(" ")
        if (streetQ.length < 3 || PlaceSearch.normalize(rawStreet).replace(".", "").length < 3) return emptyList()
        fun streetMatch(r: Row) = r.key == streetQ || r.key.startsWith("$streetQ ") || r.key.contains(streetQ)
        val out = mutableListOf<Candidate>()
        if (number != null) rows.filter { !it.street && it.number?.replace(" ", "")?.lowercase() == number && streetMatch(it) }.forEach { out += cand(it) }
        rows.filter { it.street && streetMatch(it) }.sortedBy { if (it.key == streetQ) 0 else 1 }.forEach { out += cand(it) }
        if (number == null) rows.filter { !it.street && streetMatch(it) }.take(limit).forEach { out += cand(it) }
        return out.distinctBy { it.sourceId }.take(limit)
    }

    private fun cand(r: Row) = Candidate(
        name = if (r.street) r.streetName else "${r.number} ${r.streetName}",
        category = if (r.street) Category.STREET else Category.ADDRESS,
        precision = if (r.street) Precision.STREET else Precision.ADDRESS,
        point = r.point, communeName = r.city, communeCode = null, postcode = r.postcode, countryCode = countryCode,
        rawCategories = listOf(if (r.street) "osm:highway" else "osm:addr"), source = "OSM (pack régional hors ligne)", sourceScore = null,
        sourceId = "osm:${r.id}", attributionFr = ATTRIBUTION_FR)
}
