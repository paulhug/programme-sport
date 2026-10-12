package com.programmesport

import java.util.Locale
import kotlin.math.max

/**
 * Classement de variantes DÉJÀ calculées (IGN, BRouter ou import). Ce n'est pas un moteur de routage :
 * aucune géométrie n'est créée, aucune route n'est substituée, aucun attribut absent n'est inventé.
 *
 * Trois lectures, jamais confondues :
 * 1. [Case.FOOT_VARIANT_RANKED_FIRST] — une variante déjà reçue porte plus de sentier ou de chemin, le détour reste dans le plafond annoncé, et rien dans les attributs reçus ne la restreint.
 * 2. [Case.FOOT_SHARE_UNKNOWN] ou [Case.FOOT_RESTRICTED] — les données ne prouvent pas qu'un passage à pied est utilisable.
 * 3. [Case.DETOUR_TOO_LONG] ou [Case.ROAD_MODE_KEEPS_CARRIAGEWAY] — le plus court, ou la voirie, reste devant pour une contrainte réelle du mode (détour, course ou vélo sur route).
 *
 * [Report.substitutes] est toujours faux.
 */
object RouteNetworkRank {
    enum class Practice { HIKE, TRAIL_RUN, ROAD_RUN, ROAD_BIKE, OTHER_BIKE, OTHER_FOOT }

    enum class WayClass { FOOT, CARRIAGE, GRAVEL, STEPS, OTHER, UNKNOWN }

    enum class Case {
        ONLY_ONE,
        NOT_SAME_CORRIDOR,
        IDENTICAL,
        FOOT_VARIANT_RANKED_FIRST,
        DETOUR_TOO_LONG,
        FOOT_GAIN_TOO_SMALL,
        FOOT_SHARE_UNKNOWN,
        FOOT_RESTRICTED,
        ROAD_MODE_KEEPS_CARRIAGEWAY,
        SHARES_ONLY,
    }

    /** Gain minimal de part sentier+chemin pour changer l'ordre de présentation. Ce n'est pas un seuil de sécurité. */
    const val MIN_FOOT_GAIN = 0.10

    /** Détour relatif au-delà duquel la variante à pied n'est pas mise devant. */
    const val MAX_DETOUR_RATIO = 0.35

    /** Plancher du détour accepté pour la présentation (mètres). */
    const val MAX_DETOUR_FLOOR_M = 400.0

    const val ENDPOINT_M = 50.0

    private val osmCarriage = setOf(
        "motorway", "motorway_link", "trunk", "trunk_link", "primary", "primary_link",
        "secondary", "secondary_link", "tertiary", "tertiary_link", "unclassified",
        "residential", "living_street", "service", "road",
    )

    fun practice(travel: TravelMode, mode: RunMode): Practice = when {
        travel == TravelMode.BIKE && mode == RunMode.ROAD -> Practice.ROAD_BIKE
        travel == TravelMode.BIKE -> Practice.OTHER_BIKE
        mode == RunMode.ROAD -> Practice.ROAD_RUN
        travel == TravelMode.WALK -> Practice.HIKE
        mode == RunMode.TRAIL -> Practice.TRAIL_RUN
        else -> Practice.OTHER_FOOT
    }

    /** Clé normalisée : espaces, casse, accents. N'ajoute aucune nature absente de [raw]. */
    fun wayClass(raw: String): WayClass {
        val n = raw.trim().lowercase(Locale.ROOT).replace(' ', '_')
        val flat = n.replace("à", "a").replace("â", "a").replace("é", "e").replace("è", "e").replace("ê", "e")
        return when (flat) {
            "", "nature_non_renseignee" -> WayClass.UNKNOWN
            "sentier", "chemin", "path", "footway", "pedestrian" -> WayClass.FOOT
            "escalier", "steps" -> WayClass.STEPS
            "route_empierree", "track" -> WayClass.GRAVEL
            "bridleway", "cycleway" -> WayClass.OTHER
            else -> when {
                flat.startsWith("route_a_") || flat in setOf("bretelle", "rond-point", "rond_point", "type_autoroutier", "quasi_autoroute") -> WayClass.CARRIAGE
                flat in osmCarriage -> WayClass.CARRIAGE
                else -> WayClass.OTHER
            }
        }
    }

    /** Accès explicitement restreint dans le texte reçu. Vide = inconnu, pas restreint et pas libre. */
    fun restricted(access: String?): Boolean {
        if (access.isNullOrBlank()) return false
        val a = access.lowercase(Locale.ROOT)
        if (a in setOf("no", "private", "dismount")) return true
        return a.contains("priv") || a.contains("interdit") || a.contains("restreint") || a.contains("impossible")
    }

    data class Shares(
        val distanceM: Double,
        val footM: Double,
        val carriageM: Double,
        val gravelM: Double,
        val stepsM: Double,
        val otherM: Double,
        val unknownM: Double,
        val restrictedM: Double,
        /** Part sentier+chemin sur la nature connue, null si moins de 80 % de la distance est qualifiée. */
        val footShare: Double?,
    )

    fun shares(route: RunningRoute): Shares {
        var foot = 0.0; var carriage = 0.0; var gravel = 0.0; var steps = 0.0; var other = 0.0; var unknown = 0.0; var restricted = 0.0
        route.terrain.forEach { t ->
            val d = t.distanceM
            if (!d.isFinite() || d < 0) return@forEach
            when (wayClass(t.nature)) {
                WayClass.FOOT -> foot += d
                WayClass.CARRIAGE -> carriage += d
                WayClass.GRAVEL -> gravel += d
                WayClass.STEPS -> steps += d
                WayClass.OTHER -> other += d
                WayClass.UNKNOWN -> unknown += d
            }
            if (restricted(t.access)) restricted += d
        }
        val known = foot + carriage + gravel + steps + other
        val share = if (route.distanceM > 0 && known >= route.distanceM * 0.8) (foot / known).coerceIn(0.0, 1.0) else null
        return Shares(route.distanceM, foot, carriage, gravel, steps, other, unknown, restricted, share)
    }

    data class Named(val label: String, val route: RunningRoute)

    data class Report(
        val practice: Practice,
        val case: Case,
        val order: List<String>,
        val linesFr: List<String>,
        val substitutes: Boolean = false,
    )

    fun rank(variants: List<Named>, travel: TravelMode, mode: RunMode): Report {
        require(variants.isNotEmpty()) { "aucune variante" }
        require(variants.map { it.label }.distinct().size == variants.size) { "libellés distincts" }
        val practice = practice(travel, mode)
        val facts = variants.map { it to shares(it.route) }
        fun line(n: Named, s: Shares): String {
            val part = s.footShare?.let { "part sentier ou chemin ${pct(it)}" } ?: "part sentier ou chemin inconnue"
            return "« ${n.label} » : ${m(s.distanceM)}, voirie ${m(s.carriageM)}, sentier ou chemin ${m(s.footM)}, route empierrée ou piste ${m(s.gravelM)}, $part" +
                (if (s.restrictedM > 0) ", ${m(s.restrictedM)} d'accès restreint indiqué" else "") + "."
        }
        val lines = facts.map { (n, s) -> line(n, s) }.toMutableList()
        if (variants.size == 1) {
            lines += "Une seule géométrie : rien à départager. L'absence d'une autre variante ne prouve pas qu'un sentier parallèle existe."
            return Report(practice, Case.ONLY_ONE, variants.map { it.label }, lines)
        }
        val ends = variants.map { it to ends(it.route) }
        val corridor = ends.all { (n, e) ->
            val (s0, e0) = ends.first().second
            RouteMath.distance(e.first, s0) <= ENDPOINT_M && RouteMath.distance(e.second, e0) <= ENDPOINT_M
        }
        if (!corridor) {
            lines += "Ces variantes ne relient pas les mêmes extrémités (écart > ${ENDPOINT_M.toInt()} m). Pas de classement de réseau."
            return Report(practice, Case.NOT_SAME_CORRIDOR, variants.map { it.label }, lines)
        }
        if (variants.zipWithNext().all { (a, b) -> sameGeometry(a.route, b.route) }) {
            val s = facts.first().second
            lines += "Tracés identiques (${m(s.distanceM)}). La préférence demandée n'a pas produit une autre géométrie."
            if (s.carriageM > 0) lines += "${m(s.carriageM)} de voirie restent dans ce tracé. Ce n'est pas un jugement de sécurité, ni la preuve qu'un sentier parallèle a été écarté."
            return Report(practice, Case.IDENTICAL, variants.map { it.label }, lines)
        }
        if (practice == Practice.ROAD_RUN || practice == Practice.ROAD_BIKE) {
            val order = facts.sortedWith(compareBy<Pair<Named, Shares>> { it.second.footShare ?: 2.0 }.thenBy { it.second.distanceM }).map { it.first.label }
            lines += "Mode route : la présentation met d'abord la variante la moins engagée sur sentier ou chemin. Les routes ne sont pas déclarées sûres ; les sentiers ne sont pas interdits après coup s'ils ont déjà été reçus."
            return Report(practice, Case.ROAD_MODE_KEEPS_CARRIAGEWAY, order, lines)
        }
        if (practice != Practice.HIKE && practice != Practice.TRAIL_RUN) {
            val order = facts.sortedBy { it.second.distanceM }.map { it.first.label }
            lines += "Ce mode ne réordonne pas les variantes selon la nature de voie. Les longueurs ci-dessus sont seulement décrites."
            return Report(practice, Case.SHARES_ONLY, order, lines)
        }
        val reference = facts.minBy { it.second.distanceM }
        val eligible = facts.filter { it.second.footShare != null && it.second.restrictedM == 0.0 }
        if (reference.second.footShare == null) {
            lines += "La variante la plus courte n'a pas une nature de voie assez renseignée pour la comparer à un sentier. Aucun ordre de préférence n'est appliqué."
            return Report(practice, Case.FOOT_SHARE_UNKNOWN, facts.sortedBy { it.second.distanceM }.map { it.first.label }, lines)
        }
        if (eligible.none { it.first.label != reference.first.label }) {
            val others = facts.filter { it.first.label != reference.first.label }
            val kase = if (others.any { it.second.restrictedM > 0.0 }) Case.FOOT_RESTRICTED else Case.FOOT_SHARE_UNKNOWN
            lines += if (kase == Case.FOOT_RESTRICTED)
                "Aucune autre variante n'est à la fois renseignée et sans accès restreint indiqué. Un passage privé ou interdit n'est pas mis devant."
            else
                "Aucune autre variante n'a une nature de voie assez renseignée pour prouver un sentier ou un chemin. Elle n'est pas présentée comme praticable."
            return Report(practice, kase, facts.sortedBy { it.second.distanceM }.map { it.first.label }, lines)
        }
        val richest = eligible.maxBy { it.second.footShare!! }
        val gain = richest.second.footShare!! - reference.second.footShare!!
        val extra = richest.second.distanceM - reference.second.distanceM
        val limit = max(MAX_DETOUR_FLOOR_M, MAX_DETOUR_RATIO * reference.second.distanceM)
        if (richest.first.label == reference.first.label || gain < MIN_FOOT_GAIN) {
            lines += "L'écart de part sentier ou chemin (${pct(gain.coerceAtLeast(0.0))}) reste sous ${pct(MIN_FOOT_GAIN)}, ou la plus courte est déjà la plus à pied. Ordre : la plus courte d'abord."
            return Report(practice, Case.FOOT_GAIN_TOO_SMALL, facts.sortedBy { it.second.distanceM }.map { it.first.label }, lines)
        }
        if (extra > limit) {
            lines += "« ${richest.first.label} » a plus de sentier ou chemin (${pct(gain)} de plus) mais le détour est ${m(extra)}, au-delà de ${m(limit)}. Il n'est pas mis devant. Le plus court peut être nécessaire ; ce n'est pas une préférence de sécurité."
            return Report(practice, Case.DETOUR_TOO_LONG, facts.sortedBy { it.second.distanceM }.map { it.first.label }, lines)
        }
        val order = listOf(richest.first.label) + facts.filter { it.first.label != richest.first.label }
            .sortedByDescending { it.second.footShare ?: -1.0 }.map { it.first.label }
        lines += "« ${richest.first.label} » est présenté d'abord : +${pct(gain)} de sentier ou chemin, détour ${m(extra)} (plafond ${m(limit)}). La variante routière reste disponible. Aucune substitution automatique, aucune garantie de terrain."
        return Report(practice, Case.FOOT_VARIANT_RANKED_FIRST, order, lines)
    }

    private fun ends(route: RunningRoute): Pair<GeoPoint, GeoPoint> {
        val segs = RouteMath.segments(route)
        return segs.first().first() to segs.last().last()
    }

    fun sameGeometry(a: RunningRoute, b: RunningRoute): Boolean {
        if (a.points.size != b.points.size) return false
        return a.points.zip(b.points).all { (p, q) -> RouteMath.distance(p, q) < 1.0 }
    }

    private fun m(v: Double) = "${number(v)} m"
    private fun pct(v: Double) = "${number(v * 100)} %"
}
