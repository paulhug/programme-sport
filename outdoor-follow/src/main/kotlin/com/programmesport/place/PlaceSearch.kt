package com.programmesport.place

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import java.text.Normalizer
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Normalisation, regroupement et classement de résultats géographiques (candidat pour `RouteService.search` de Work).
 * Ne fusionne jamais deux homonymes réellement distincts (code commune différent, ou entités de nature différente
 * comme la commune et le département de Paris). Indépendant du fournisseur : l'IGN n'est qu'un parseur parmi d'autres,
 * et l'absence de couverture IGN hors de France n'est jamais masquée.
 */
object PlaceSearch {
    enum class Category(val fr: String, val rank: Int) {
        COMMUNE("commune", 0), ADMIN_AREA("territoire administratif", 1), QUARTER("quartier", 2), LOCALITY("lieu-dit", 2), SPORT_SITE("site sportif", 3),
        NATURAL("relief", 4), WATER("plan d'eau", 4), STREET("voie", 5), ADDRESS("adresse", 6), POI("lieu", 7),
    }
    /** Précision du point : une commune n'est qu'un repère (centre), jamais un point de départ final. */
    enum class Precision(val approxRadiusM: Int?) { AREA(null), LOCALITY(500), STREET(300), ADDRESS(30), FEATURE(50) }

    data class Candidate(
        val name: String, val category: Category, val precision: Precision, val point: GeoPoint,
        val communeName: String?, val communeCode: String?, val postcode: String?, val countryCode: String?,
        val rawCategories: List<String>, val source: String, val sourceScore: Double?,
        /** Hors France : région / pays pour distinguer les homonymes (Springfield, San José). */
        val regionName: String? = null, val countryName: String? = null,
        /** Identifiant d'objet chez le fournisseur (ex. « osm:R71525 ») et attribution obligatoire à afficher. */
        val sourceId: String? = null, val attributionFr: String? = null,
        /** Identifiants EXPLICITES portés par la source (« wikidata », « insee ») : seuls autorisés pour fusionner des sources. */
        val explicitIds: Map<String, String> = emptyMap(),
        /** Nom alternatif par lequel la source a trouvé ce lieu (« Genf » → Genève) : compte pour la correspondance. */
        val matchedName: String? = null,
        /** Population si la source la donne (IGN « municipality », GeoNames) : sert à départager des communes exactes. */
        val population: Long? = null,
        /** Code de la commune qui CONTIENT ce lieu (GeoNames admin4 FR) — jamais une identité, seulement un lien de contenance. */
        val containingCommuneCode: String? = null,
    ) {
        val departmentCode: String? get() = communeCode?.let { c -> if (c.startsWith("97")) c.take(3) else c.take(2) }
    }

    data class Group(
        val id: String, val representative: Candidate, val members: List<Candidate>, val match: Match,
        val titleFr: String, val subtitleFr: String, val homonyms: Int,
    )
    /** TOKENS : tous les mots de la requête se retrouvent dans nom + commune + nature (« piscine Guillestre »). */
    enum class Match { EXACT, PREFIX, CONTAINS, TOKENS, OTHER }

    // ---------- Normalisation ----------
    /** Insensible à la casse, aux accents LATINS, tirets, apostrophes et espaces ; les autres écritures sont conservées. */
    fun normalize(s: String): String {
        val d = Normalizer.normalize(s.trim(), Normalizer.Form.NFKD)
        val sb = StringBuilder()
        var prevLatin = false
        for (ch in d) {
            if (Character.getType(ch) == Character.NON_SPACING_MARK.toInt() && prevLatin) continue
            prevLatin = Character.UnicodeScript.of(ch.code) == Character.UnicodeScript.LATIN
            sb.append(if (ch == '-' || ch == '\'' || ch == '’' || ch == '_' || ch.isWhitespace()) ' ' else ch)
        }
        return Normalizer.normalize(sb.toString(), Normalizer.Form.NFC).lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim()
            .replace(Regex("(^| )st(?= |$)"), "$1saint").replace(Regex("(^| )ste(?= |$)"), "$1sainte")
    }

    // ---------- Parseurs IGN (Géoplateforme, Licence Ouverte 2.0) ----------
    private fun categoryOf(type: String?, cats: List<String>): Pair<Category, Precision> {
        val c = cats.map { it.lowercase(Locale.ROOT) }
        return when {
            "commune" in c || type == "municipality" -> Category.COMMUNE to Precision.AREA
            "administratif" in c -> Category.ADMIN_AREA to Precision.AREA
            "quartier" in c -> Category.QUARTER to Precision.LOCALITY
            "lieu-dit habité" in c || "lieu-dit non habité" in c || type == "locality" -> Category.LOCALITY to Precision.LOCALITY
            c.any { it in SPORT } -> Category.SPORT_SITE to Precision.FEATURE
            // Un lac, un étang ou un cours d'eau est une étendue : le point IGN est un repère, pas une position précise.
            c.any { it in setOf("lac", "plan d'eau", "hydrographie", "cours d'eau", "étang", "réservoir") } -> Category.WATER to Precision.AREA
            c.any { it in setOf("sommet", "pic", "col", "détail orographique", "élément topographique ou forestier") } -> Category.NATURAL to Precision.FEATURE
            type == "street" -> Category.STREET to Precision.STREET
            type == "housenumber" -> Category.ADDRESS to Precision.ADDRESS
            else -> Category.POI to Precision.FEATURE
        }
    }
    /** Catégories IGN de lieux de pratique (liste fermée, extensible ; jamais déduite du nom). */
    val SPORT = setOf("site de vol libre", "stade", "terrain de sport", "équipement sportif", "complexe sportif couvert", "piscine",
        "golf", "hippodrome", "piste de ski", "remontée mécanique", "base nautique", "centre équestre", "patinoire", "parcours sportif", "vélodrome")

    private fun JsonObject.s(k: String): String? = when (val v = this[k]) {
        is JsonPrimitive -> v.contentOrNull; is JsonArray -> v.firstOrNull()?.let { (it as? JsonPrimitive)?.contentOrNull }; else -> null
    }?.trim()?.takeIf { it.isNotEmpty() }?.take(240)
    private fun JsonObject.list(k: String): List<String> = when (val v = this[k]) {
        is JsonArray -> v.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }; is JsonPrimitive -> listOfNotNull(v.contentOrNull); else -> emptyList()
    }

    /** `/geocodage/search` (GeoJSON) : `_type` poi|address, `category`, `citycode`, `postcode`. */
    fun fromIgnSearch(text: String): List<Candidate> {
        require(text.length <= 2_000_000)
        return Json.parseToJsonElement(text).jsonObject["features"]?.jsonArray.orEmpty().take(50).mapNotNull { f -> runCatching {
            val o = f.jsonObject; val p = o["properties"]!!.jsonObject; val c = o["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
            val pt = GeoPoint(c[1].jsonPrimitive.doubleOrNull!!, c[0].jsonPrimitive.doubleOrNull!!); require(pt.valid())
            val cats = p.list("category"); val (cat, prec) = categoryOf(p.s("type"), cats)
            val name = p.s("name") ?: p.s("label") ?: p.s("toponym") ?: return@runCatching null
            // Pour une commune « poi », le nom de commune est elle-même ; city est absent dans la réponse IGN.
            val code = p.s("citycode")
            Candidate(name, cat, prec, pt, p.s("city") ?: if (cat == Category.COMMUNE) name else null, code,
                p.s("postcode"), "FR", cats, "IGN Géoplateforme (géocodage)", p["score"]?.jsonPrimitive?.doubleOrNull,
                population = p["population"]?.jsonPrimitive?.longOrNull, attributionFr = "IGN Géoplateforme (Licence Ouverte 2.0)")
        }.getOrNull() }
    }

    /** `/geocodage/completion` : `kind`, `fulltext`, `poiType`, `zipcode`, `city`. Pas de code commune : regroupement plus prudent. */
    fun fromIgnCompletion(text: String): List<Candidate> {
        require(text.length <= 2_000_000)
        val root = Json.parseToJsonElement(text).jsonObject
        require(root.s("status") == "OK") { "La recherche géographique n'a pas abouti" }
        return root["results"]?.jsonArray.orEmpty().take(50).mapNotNull { r -> runCatching {
            val o = r.jsonObject
            val pt = GeoPoint(o["y"]!!.jsonPrimitive.doubleOrNull!!, o["x"]!!.jsonPrimitive.doubleOrNull!!); require(pt.valid())
            val cats = o.list("poiType"); val (cat, prec) = categoryOf(o.s("kind"), cats)
            val name = o.list("names").firstOrNull() ?: o.s("street") ?: o.s("fulltext")?.substringBefore(',') ?: return@runCatching null
            Candidate(name, cat, prec, pt, o.s("city") ?: if (cat == Category.COMMUNE) name else null, null, o.s("zipcode"), "FR", cats,
                "IGN Géoplateforme (autocomplétion)", null)
        }.getOrNull() }
    }

    // ---------- Regroupement et classement ----------
    private fun matchOf(q: String, c: Candidate): Match =
        listOfNotNull(c.matchedName?.let { m -> matchOf1(q, c.copy(name = m)) }, matchOf1(q, c)).minBy { it.ordinal }
    private fun matchOf1(q: String, c: Candidate): Match { val n = normalize(c.name)
        val hay = normalize(listOfNotNull(c.name, c.communeName).joinToString(" ") + " " + c.rawCategories.joinToString(" ")).split(' ').toSet()
        return when { n == q -> Match.EXACT; n.startsWith(q) -> Match.PREFIX; n.contains(q) -> Match.CONTAINS
            q.split(' ').filter { it.length > 1 }.let { t -> t.isNotEmpty() && t.all { w -> w in hay } } -> Match.TOKENS; else -> Match.OTHER } }

    /** Le fournisseur IGN ne couvre que la France : à afficher avec les résultats, toujours. */
    fun providerCoverageFr(source: String) = if (source.startsWith("IGN")) "Résultats limités à la France (IGN)." else null

    /** Aucun résultat exact : dit, jamais « corrigé » vers un nom absent de la réponse du fournisseur. */
    fun noExactNoteFr(query: String, groups: List<Group>) =
        if (groups.none { it.match == Match.EXACT }) "Aucun lieu ne s'appelle exactement « ${query.trim()} » : vérifiez l'orthographe ou un ancien nom." else null

    /**
     * Clé d'identité : nom normalisé + commune (code INSEE si connu, sinon nom de commune + code postal) + famille.
     * La commune, le lieu-dit homonyme de sa propre commune et l'adresse « municipality » forment UNE entité ;
     * un département homonyme, une rue ou un lieu-dit d'une autre commune restent distincts.
     */
    private fun key(c: Candidate): String {
        // Sans code commune explicite, le nom de commune ne vaut que DANS une même famille de fournisseurs : un résultat
        // IGN et un résultat OSM ne fusionnent jamais sur le seul nom + proximité (identité non prouvée).
        val where = c.communeCode ?: (c.source.substringBefore(' ') + "|" + (c.communeName?.let(::normalize) ?: "") + "|" + (c.countryCode ?: ""))
        val family = when {
            c.category == Category.COMMUNE -> "commune"
            c.category == Category.LOCALITY && c.communeName != null && normalize(c.communeName) == normalize(c.name) -> "commune"
            else -> c.category.name
        }
        return "${normalize(c.name)}|$where|$family"
    }

    fun group(query: String, candidates: List<Candidate>, around: GeoPoint? = null): List<Group> {
        val q = normalize(query)
        val groups = linkedMapOf<String, MutableList<Candidate>>()
        candidates.forEach { c ->
            // Garde-fou : même clé mais à plus de 20 km (centre de commune vs autre objet) → jamais fusionnés.
            val k = key(c); val existing = groups[k]
            // Sans code commune (autocomplétion), deux départements différents (code postal) ne fusionnent jamais.
            fun dept(x: Candidate) = x.departmentCode ?: x.postcode?.take(2)
            // Identifiants explicites contradictoires (Wikidata différents), ou deux territoires de types techniques
            // différents (département vs arrondissement de Paris sur OSM, ADM2 vs ADM3 GeoNames) : jamais la même entité.
            fun conflict(m: Candidate) = (m.explicitIds["wikidata"] != null && c.explicitIds["wikidata"] != null && m.explicitIds["wikidata"] != c.explicitIds["wikidata"]) ||
                (m.category == Category.ADMIN_AREA && m.sourceId != null && c.sourceId != null && m.rawCategories.firstOrNull() != c.rawCategories.firstOrNull())
            if (existing != null && existing.all { m -> !conflict(m) && RouteMath.distance(m.point, c.point) <= 20_000 && (dept(m) == null || dept(c) == null || dept(m) == dept(c)) }) existing += c
            else groups[if (existing == null) k else "$k#${groups.size}"] = mutableListOf(c)
        }
        val nameCount = groups.values.groupingBy { normalize(it.first().name) to it.first().category }.eachCount()
        val built = groups.map { (k, ms) ->
            val rep = ms.minWith(compareBy<Candidate>({ it.category.rank }, { -(it.sourceScore ?: 0.0) }))
            val h = nameCount[normalize(rep.name) to rep.category] ?: 1
            Group(k, rep, ms, ms.map { m -> matchOf(q, m) }.minBy { it.ordinal }, rep.name, subtitle(rep, h > 1), h)
        }.let { gs ->
            // Deux lignes identiques à l'écran (ex. Rue de Rivoli, Paris 1er et 4e) : code postal, puis code commune.
            gs.map { g -> val same = gs.count { o -> o.titleFr == g.titleFr && o.subtitleFr == g.subtitleFr }
                if (same > 1) g.copy(subtitleFr = g.subtitleFr + listOfNotNull(g.representative.postcode ?: g.representative.communeCode).joinToString { " · $it" }) else g }
                .let { g2 -> g2.map { g -> if (g2.count { o -> o.titleFr == g.titleFr && o.subtitleFr == g.subtitleFr } > 1)
                    // Dernier recours : coordonnées arrondies (deux localités homonymes du même comté existent).
                    g.copy(subtitleFr = g.subtitleFr + " · %.2f°, %.2f°".format(Locale.ROOT, g.representative.point.lat, g.representative.point.lon)) else g } }
        }
        val communeIntent = built.any { it.match == Match.EXACT && it.representative.category == Category.COMMUNE }
        // Proximité SEULEMENT si demandée : les correspondances à moins de 50 km passent devant, sans écarter les autres.
        fun near(g: Group) = if (around != null && g.match != Match.OTHER && RouteMath.distance(around, g.representative.point) <= 50_000) 0 else 1
        return built.sortedWith(compareBy<Group>(
            { near(it) },
            { it.match.ordinal },
            // Requête explicite d'une commune : la commune d'abord, puis le reste dans l'ordre des natures.
            { if (communeIntent) it.representative.category.rank else 0 },
            { g -> around?.let { a -> RouteMath.distance(a, g.representative.point) } ?: 0.0 },
            { -(it.representative.sourceScore ?: 0.0) },
            { it.representative.category.rank },
        ))
    }

    private fun subtitle(c0: Candidate, homonym: Boolean): String {
        // Étiquettes techniques (« osm:clé=valeur ») jamais montrées.
        val c = c0.copy(rawCategories = c0.rawCategories.filter { !it.startsWith("osm:") })
        val kind = when (c.category) {
            Category.ADMIN_AREA -> when (val t = c.rawCategories.lastOrNull { it != "administratif" }?.lowercase(Locale.ROOT)) {
                "epci" -> "intercommunalité"; null -> c.category.fr; else -> t }
            Category.SPORT_SITE, Category.NATURAL, Category.WATER, Category.POI -> c.rawCategories.firstOrNull() ?: c.category.fr
            else -> c.category.fr
        }
        val foreign = c.countryCode != null && !c.countryCode.equals("FR", true)
        val where = if (foreign) listOfNotNull(c.communeName?.takeIf { normalize(it) != normalize(c.name) }, c.regionName?.takeIf { normalize(it) != normalize(c.name) }, c.countryName ?: c.countryCode)
            .distinct().joinToString(", ").ifBlank { null } else when (c.category) {
            Category.COMMUNE, Category.ADMIN_AREA -> c.departmentCode?.let { "($it)" } ?: c.postcode?.let { "(${it.take(2)})" }
            else -> listOfNotNull(c.communeName, (c.departmentCode ?: c.postcode?.take(2))?.let { "($it)" }).joinToString(" ").ifBlank { null }
        } ?: c.regionName   // résultat français sans code (OSM) : la région plutôt que « homonyme »
        return listOfNotNull(kind.replaceFirstChar { it.uppercase() }, where).joinToString(" · ") + if (homonym && where == null) " · homonyme" else ""
    }

    /** Hors couverture du fournisseur : dit, jamais remplacé par un résultat français approchant. */
    fun coverageNoteFr(results: List<Group>, providerCountries: Set<String>, expectedCountry: String?): String? =
        if (expectedCountry != null && expectedCountry !in providerCountries) "Recherche non couverte pour ce pays par ${providerCountries.joinToString()} : placez le point sur la carte."
        else if (results.isEmpty()) "Aucun résultat : vérifiez l'orthographe ou placez le point sur la carte." else null
}
