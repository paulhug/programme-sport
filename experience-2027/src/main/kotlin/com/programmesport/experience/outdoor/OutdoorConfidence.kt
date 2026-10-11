package com.programmesport.experience.outdoor

import com.programmesport.GeoPoint
import com.programmesport.RunningRoute
import com.programmesport.map.RouteIndex
import com.programmesport.safety.EvidenceSource
import com.programmesport.safety.EvidenceSources
import com.programmesport.safety.GeometryStatus
import com.programmesport.safety.Reason
import com.programmesport.safety.RouteAssessment
import com.programmesport.safety.SafetyMode
import com.programmesport.safety.SegmentConfidence
import com.programmesport.safety.SegmentFeedback
import com.programmesport.safety.SegmentRules
import com.programmesport.safety.SegmentVerdict
import kotlin.math.roundToInt

/**
 * Praticabilité lisible (recette Galaxy 0.46, OUTDOOR-2027 §8) : la confiance par segment
 * (route-safety-v2, ROUTE-SAFETY-V2) devient enfin visible — un ruban sous le profil, les passages à
 * regarder, ce que les données ne disent pas.
 *
 * Doctrine : un verdict n'est jamais une garantie. « Sans obstacle connu » est le mieux qu'on puisse
 * dire ; un sentier n'est jamais présumé sûr (sa difficulté non renseignée est dite) et une route
 * n'est jamais présumée impraticable (trafic et trottoir inconnus sont dits, pas punis). Sans donnée
 * de voie, le parcours est « inconnu », pas « dangereux ». Les données qui n'ont pas pu être placées
 * le long du tracé ne donnent que des proportions, sans ruban.
 */
enum class ConfidenceTone { CLEAR, UNKNOWN, CAUTION, BLOCKED }

/** Un intervalle du ruban, sur l'axe du profil (mètres depuis le départ). */
data class ConfidenceBand(val fromM: Double, val toM: Double, val verdict: SegmentVerdict, val tone: ConfidenceTone, val labelFr: String)

data class ConfidenceShare(val verdict: SegmentVerdict, val tone: ConfidenceTone, val labelFr: String, val lengthM: Double, val fraction: Double)

/** Un passage à regarder avant de partir : où, pourquoi, quoi vérifier sur place, d'après quelle source. */
data class Passage(
    val index: Int,
    val fromM: Double,
    val toM: Double,
    val verdict: SegmentVerdict,
    val tone: ConfidenceTone,
    val titleFr: String,
    val whereFr: String,
    val whyFr: List<String>,
    val checkFr: String?,
    /** Source lisible, puis les attributs bruts qui fondent le verdict (preuve, jamais le titre). */
    val evidenceFr: String,
) {
    val midM: Double get() = (fromM + toM) / 2
}

/** Ce que les données ne disent pas, cumulé par longueur. */
data class Unknown(val textFr: String, val lengthM: Double)

data class ConfidenceScene(
    /** « pour la marche » */
    val modeFr: String,
    val headlineFr: String,
    val bodyFr: String,
    /** Faux : données non placées le long du tracé — proportions seulement, aucun ruban. */
    val placed: Boolean,
    val bands: List<ConfidenceBand>,
    val shares: List<ConfidenceShare>,
    val passages: List<Passage>,
    val unknowns: List<Unknown>,
    val geometryFr: String?,
    val sourcesFr: String,
    val disclaimerFr: String,
    val totalM: Double,
) {
    fun at(m: Double): ConfidenceBand? = bands.firstOrNull { m >= it.fromM && m <= it.toM }
    val worst: ConfidenceTone get() = shares.filter { it.lengthM > 0.5 }.maxByOrNull { it.tone.ordinal }?.tone ?: ConfidenceTone.UNKNOWN
}

object OutdoorConfidence {
    fun tone(v: SegmentVerdict) = when (v) {
        SegmentVerdict.LIKELY_SUITABLE -> ConfidenceTone.CLEAR
        SegmentVerdict.INSUFFICIENT_DATA -> ConfidenceTone.UNKNOWN
        SegmentVerdict.ATYPICAL_OR_DIFFICULT -> ConfidenceTone.CAUTION
        SegmentVerdict.INCOMPATIBLE, SegmentVerdict.RESTRICTED -> ConfidenceTone.BLOCKED
    }

    /** Libellés courts : jamais « sûr », jamais « adapté » sans réserve. */
    fun labelFr(v: SegmentVerdict, mode: SafetyMode? = null) = when (v) {
        SegmentVerdict.LIKELY_SUITABLE -> "Sans obstacle connu"
        SegmentVerdict.INSUFFICIENT_DATA -> "Inconnu"
        SegmentVerdict.ATYPICAL_OR_DIFFICULT -> "Difficile ou atypique"
        SegmentVerdict.INCOMPATIBLE -> "Incompatible" + (mode?.let { " ${it.forFr}" } ?: "")
        SegmentVerdict.RESTRICTED -> "Restreint ou interdit"
    }

    /**
     * Évalue le parcours avec ce que l'application possède déjà — le résumé de terrain reçu avec
     * l'itinéraire — et ce que l'hôte peut ajouter ([extra] : tronçons d'une carte hors ligne,
     * topologie OSM ; [feedback] : signalements locaux). [totalM] : longueur de l'axe du profil.
     * `null` si la géométrie ne permet aucune lecture.
     */
    fun scene(
        route: RunningRoute,
        totalM: Double = route.distanceM,
        extra: List<EvidenceSources.Placed> = emptyList(),
        feedback: List<SegmentFeedback> = emptyList(),
        nowMillis: Long? = null,
    ): ConfidenceScene? {
        if (route.points.size < 2 && route.segments.none { it.size >= 2 }) return null
        val sources = listOfNotNull(EvidenceSources.terrain(route).takeIf { route.terrain.isNotEmpty() }) + extra
        val mode = SafetyMode(route.travel, route.mode)
        val a = SegmentConfidence().assess(SegmentConfidence.Input(route, mode, sources, feedback, nowMillis))
        return scene(a, sources, if (totalM > 0) totalM else a.segments.lastOrNull()?.toM ?: 0.0)
    }

    internal fun scene(a: RouteAssessment, sources: List<EvidenceSources.Placed>, totalM: Double): ConfidenceScene? {
        val length = a.segments.lastOrNull()?.toM ?: return null
        if (length <= 0) return null
        val k = totalM / length
        val mode = a.mode
        val anyData = sources.any { it.evidence.isNotEmpty() }
        val placed = a.positional
        fun share(v: SegmentVerdict, m: Double) = ConfidenceShare(v, tone(v), labelFr(v, mode), m * k, m / length)
        val shares = if (placed) SegmentVerdict.entries.mapNotNull { v -> a.lengthByVerdict[v]?.takeIf { it > 0.5 }?.let { share(v, it) } }
            else unplacedShares(a, sources, length).map { (v, m) -> share(v, m) }
        val bands = if (!placed) emptyList() else a.segments.map { s -> ConfidenceBand(s.fromM * k, s.toM * k, s.verdict, tone(s.verdict), labelFr(s.verdict, mode)) }
        val passages = if (!placed) emptyList() else a.segments.filter { it.verdict.severity >= SegmentVerdict.ATYPICAL_OR_DIFFICULT.severity }
            .mapIndexed { i, s ->
                val decisive = s.reasons.filter { it.impact == s.verdict }
                // Les silences des données accompagnent le verdict ; une pente sans alerte (« slope_ok ») n'est pas une raison.
                val notes = s.reasons.filter { it.code in SILENCES && it !in decisive }
                val why = (decisive + notes).map { plain(it.textFr) }.distinct()
                val raw = (decisive + notes).flatMap { attributes(it.textFr) }.distinct()
                val srcs = (s.reasons.map { it.source } + s.sources).distinct().filter { it != EvidenceSource.GEOMETRY }
                Passage(i, s.fromM * k, s.toM * k, s.verdict, tone(s.verdict), labelFr(s.verdict, mode),
                    "${OutdoorRelief.span(s.fromM * k, s.toM * k)} · ${OutdoorScenes.km(s.lengthM * k)}", why,
                    decisive.firstNotNullOfOrNull { check(it.code) } ?: notes.firstNotNullOfOrNull { check(it.code) },
                    (srcs.map { it.labelFr } + raw).joinToString(" · ").ifEmpty { "Source non précisée" })
            }
        val unknowns = if (!placed) emptyList() else a.segments.flatMap { s ->
            val causes = s.reasons.filter { it.impact == SegmentVerdict.INSUFFICIENT_DATA || it.code in SILENCES }
            if (s.verdict == SegmentVerdict.INSUFFICIENT_DATA && causes.none { it.impact == SegmentVerdict.INSUFFICIENT_DATA })
                (causes + Reason("no_data", "Aucune donnée de voie", EvidenceSource.GEOMETRY, null)).map { plain(it.textFr) to s.lengthM * k }
            else causes.map { plain(it.textFr) to s.lengthM * k }
        }.groupBy({ it.first }, { it.second }).map { (t, l) -> Unknown(t, l.sum()) }.sortedByDescending { it.lengthM }

        val pct = { v: SegmentVerdict -> ((shares.firstOrNull { it.verdict == v }?.fraction ?: 0.0) * 100).roundToInt() }
        val blocked = passages.filter { it.tone == ConfidenceTone.BLOCKED }
        val caution = passages.filter { it.tone == ConfidenceTone.CAUTION }
        val unknownPct = pct(SegmentVerdict.INSUFFICIENT_DATA)
        fun n(c: Int, one: String, many: String) = if (c > 1) "$c $many" else "$c $one"
        val headline = when {
            a.geometry == GeometryStatus.INVALID -> "Géométrie invalide : aucune lecture de praticabilité possible."
            !anyData -> "Aucune donnée de voie pour ce tracé : on ne sait pas s’il est praticable." +
                if (caution.isNotEmpty()) " Le relief signale " + n(caution.size, "passage très raide.", "passages très raides.") else ""
            !placed -> "Données de voie non situées le long du tracé : seules des proportions sont connues."
            blocked.isNotEmpty() -> n(blocked.size, "passage restreint ou incompatible", "passages restreints ou incompatibles") + " selon les données : à regarder avant de partir."
            caution.isNotEmpty() -> n(caution.size, "passage difficile ou atypique", "passages difficiles ou atypiques") + " à connaître avant de partir."
            unknownPct > 50 -> "Praticabilité surtout inconnue : les données ne disent rien de net sur $unknownPct % du tracé."
            unknownPct >= 2 -> "Aucun obstacle connu sur ${pct(SegmentVerdict.LIKELY_SUITABLE)} % du tracé ; le reste est inconnu."
            else -> "Aucun obstacle connu dans les données — ce n’est pas une garantie."
        }
        val sourceKinds = sources.flatMap { p -> p.evidence.map { it.source } }.distinct()
        val sourceLabels = sourceKinds.map { it.labelFr }
        val sourcePhrase = sourceKinds.map(::inSentence).joinToString(" et ")
        val coverage = (a.coverage * 100).roundToInt()
        val body = "Lecture ${mode.forFr}" + when {
            !anyData -> ". Ce tracé n’apporte ni type de voie, ni accès, ni revêtement : seule la pente, si le relief est connu, peut alerter."
            !placed -> ", d’après $sourcePhrase. Leur longueur ne retombe pas sur celle du tracé : impossible de dire où se trouve chaque passage."
            else -> ", d’après $sourcePhrase · données de voie sur $coverage % du parcours."
        }
        val geometry = when (a.geometry) {
            GeometryStatus.VALID -> null
            GeometryStatus.UNPROVEN_JUNCTION -> n(a.junctionGapsM.size, "raccord non prouvé", "raccords non prouvés") + " entre tronçons : rien n’est tracé entre eux."
            GeometryStatus.INVALID -> "Géométrie invalide : aucun jugement de praticabilité possible."
        }
        return ConfidenceScene(mode.forFr, headline, body, placed, bands, shares, passages, unknowns, geometry,
            sourceLabels.joinToString(" · ").ifEmpty { "Aucune source de voie" }, RouteAssessment.DISCLAIMER_FR, totalM)
    }

    /** Données non placées : proportions par verdict, le reste du tracé restant inconnu. */
    private fun unplacedShares(a: RouteAssessment, sources: List<EvidenceSources.Placed>, length: Double): List<Pair<SegmentVerdict, Double>> {
        val engine = SegmentConfidence()
        val evaluated = sources.filterNot { it.positional }.flatMap { it.evidence }
            .map { e -> engine.verdictOf(SegmentRules.evaluate(e.tags, e.source, a.mode)) to (e.toM - e.fromM).coerceAtLeast(0.0) }
        val known = evaluated.sumOf { it.second }.coerceAtMost(length)
        val byVerdict = evaluated.groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }.toMutableMap()
        // Les longueurs fournies dépassent ou manquent la géométrie : ramenées à la longueur réelle, le reste inconnu.
        val scale = if (evaluated.sumOf { it.second } > length) length / evaluated.sumOf { it.second } else 1.0
        byVerdict.replaceAll { _, m -> m * scale }
        byVerdict.merge(SegmentVerdict.INSUFFICIENT_DATA, (length - known).coerceAtLeast(0.0), Double::plus)
        return SegmentVerdict.entries.mapNotNull { v -> byVerdict[v]?.takeIf { it > 0.5 }?.let { v to it } }
    }

    /**
     * Dehors : le prochain passage à regarder devant soi, depuis une position FIABLE sur l'axe
     * ([OutingScene.hereM]) ; sans elle, rien n'est annoncé.
     */
    fun ahead(c: ConfidenceScene, hereM: Double): String? {
        val p = c.passages.firstOrNull { it.toM > hereM } ?: return null
        val what = p.whyFr.firstOrNull() ?: p.titleFr
        return if (p.fromM <= hereM) "Passage en cours jusqu’à ${OutdoorRelief.at(p.toM)} — $what."
            else "Dans ${OutdoorScenes.km(p.fromM - hereM)} — $what."
    }

    /** Un point du tracé à une distance de l'axe du profil, quand le profil manque (curseur de carte). */
    fun pointAt(route: RunningRoute, m: Double, totalM: Double = route.distanceM): GeoPoint? {
        val index = RouteIndex(route)
        if (index.lengthM <= 0) return null
        return index.pointAt(if (totalM > 0) m * index.lengthM / totalM else m)?.point
    }

    /** Notes qui disent un silence des données (sans changer le verdict) : un sentier sans cotation, une route sans trottoir connu. */
    private val SILENCES = setOf("ign_road_traffic", "ign_trail_grade", "barrier_gate")

    /** Une source dans une phrase : « d’après le résumé de terrain reçu avec l’itinéraire ». */
    private fun inSentence(s: EvidenceSource) = when (s) {
        EvidenceSource.IGN -> "l’IGN (BD TOPO)"
        EvidenceSource.OSM -> "OpenStreetMap (via BRouter)"
        EvidenceSource.WORK_TERRAIN -> "le résumé de terrain reçu avec l’itinéraire"
        EvidenceSource.OFFLINE_MAP -> "la carte hors ligne IGN (tronçon voisin)"
        EvidenceSource.ELEVATION -> "le relief"
        EvidenceSource.USER -> "vos signalements"
        EvidenceSource.GEOMETRY -> "la géométrie"
    }

    // Les attributs bruts (« highway=steps », « sand ») sont la preuve, pas la phrase ; guillemets français insécables.
    private val ATTRIBUTE = Regex("""\s*\(([a-z_:]+(=[^)]*)?)\)""")
    internal fun plain(text: String) = text.replace(ATTRIBUTE, "").trim().replace("« ", "«\u00A0").replace(" »", "\u00A0»").replace("'", "’")
    private fun attributes(text: String) = ATTRIBUTE.findAll(text).map { it.groupValues[1] }.toList()

    /** Ce qu'il faut regarder sur place, quand la raison le permet. */
    private fun check(code: String): String? = when {
        code == "ford" -> "renoncez au gué si l’eau est haute ou rapide."
        code.startsWith("barrier") -> "vérifiez que le passage est ouvert."
        code == "ign_access" || code.endsWith("_no") || code == "osm_access_no" || code == "user_closed" || code == "user_private" ->
            "la signalisation fait foi ; prévoyez un autre passage."
        code == "slope_steep" -> "prévoyez de marcher ; appuis prudents en descente."
        code in setOf("sac_t3", "sac_t4", "sac_t56", "osm_via_ferrata", "mtb_hard", "mtb_medium") -> "vérifiez votre niveau et votre équipement."
        code == "osm_main_road_no_sidewalk" || code == "osm_traffic" -> "soyez visible ; à pied, marchez face aux voitures."
        code == "surface_soft" -> "comptez une allure plus lente."
        code == "trail_visibility" -> "gardez la carte hors ligne à portée."
        code.startsWith("smoothness") -> "attention aux appuis."
        code in setOf("ign_motorway", "osm_motorway", "ign_ferry") -> "ce tronçon n’est pas praticable dans ce mode : modifiez les étapes ou recalculez."
        code in setOf("ign_steps", "osm_steps") -> "vélo à porter."
        code.endsWith("road_run") || code.endsWith("road_bike") || code == "surface_unpaved_road_bike" -> "adaptez allure et matériel au revêtement."
        code.startsWith("user_") -> "vérifiez si votre signalement est toujours d’actualité."
        else -> null
    }
}
