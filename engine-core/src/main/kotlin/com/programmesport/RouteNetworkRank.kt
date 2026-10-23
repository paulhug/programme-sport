package com.programmesport

import java.util.Locale
import kotlin.math.max

/**
 * Classement de variantes DÉJÀ calculées (IGN, BRouter ou import). Ce n'est pas un moteur de routage :
 * aucune géométrie n'est créée, aucune route n'est substituée, aucun attribut absent n'est inventé.
 *
 * Trois lectures, jamais confondues :
 * 1. [Case.FOOT_VARIANT_RANKED_FIRST] — une variante déjà reçue a plus de sentier démontré, le détour reste dans le plafond annoncé, l'accès indiqué n'est pas restreint, et le sentier est la nature la plus longue.
 * 2. [Case.FOOT_SHARE_UNKNOWN] ou [Case.FOOT_RESTRICTED] — les données ne prouvent pas qu'un passage à pied est utilisable.
 * 3. [Case.DETOUR_TOO_LONG] ou [Case.ROAD_MODE_KEEPS_CARRIAGEWAY] — le plus court, ou la voirie, reste devant pour une contrainte réelle du mode (détour, course ou vélo sur route).
 * 4. [Case.CHEMIN_NOT_SENTIER] ou [Case.NOT_A_MOUNTAIN_TRAIL] — une autre variante est moins routière, mais ce n'est pas un sentier. Ne pas l'intituler sentier de montagne.
 * 5. Les côtes ne sont pas réordonnées : un dénivelé n'est pas une demande de sentier.
 *
 * Une route carrossable majoritaire ne reste pas devant une variante déjà reçue qui, dans le plafond de détour,
 * fait passer la voie à pied devant cette voirie sans allonger la voirie, même si l'écart de part reste sous [MIN_FOOT_GAIN].
 * Ce n'est pas une substitution : les deux géométries restent. Au-delà du plafond, aucune n'est mise à la place de l'autre.
 *
 * [Ground] sépare sentier, chemin, voie piétonne non distinguée, route carrossable, route empierrée, escalier, autre et inconnu.
 * [WayClass.FOOT] reste sentier + chemin + voie non distinguée : [RunningRoute.trailShare] ne change pas de définition.
 * L'importance 6 n'est pas un sentier. [Report.substitutes] est toujours faux.
 * La difficulté technique n'est pas évaluée. La distance n'est ni un dénivelé ni une durée.
 */
object RouteNetworkRank {
    enum class Practice { HIKE, TRAIL_RUN, HILL, ROAD_RUN, ROAD_BIKE, OTHER_BIKE, OTHER_FOOT }

    enum class WayClass { FOOT, CARRIAGE, GRAVEL, STEPS, OTHER, UNKNOWN }

    /** Nature démontrée par le libellé reçu. N'ajoute aucune valeur absente. */
    enum class Ground {
        SENTIER,
        CHEMIN,
        FOOT_UNSPECIFIED,
        CARRIAGE,
        GRAVEL,
        STEPS,
        OTHER,
        UNKNOWN,
    }

    /**
     * Classe la plus longue parmi les natures connues, pour la marche et le trail.
     * Égalité : [TIED], pas un sentier. Moins de 80 % de nature connue : [NATURE_UNKNOWN].
     */
    enum class Relevance {
        SENTIER_LEADING,
        CHEMIN_LEADING,
        UNSPECIFIED_FOOT_LEADING,
        CARRIAGE_LEADING,
        /** Sentier + chemin + voie non distinguée dépassent la voirie, sans qu'une seule de ces natures soit la plus longue. */
        PATHS_BEFORE_CARRIAGE,
        GRAVEL_LEADING,
        STEPS_LEADING,
        OTHER_LEADING,
        TIED,
        NATURE_UNKNOWN,
        NOT_THIS_QUESTION,
    }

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
        CHEMIN_NOT_SENTIER,
        NOT_A_MOUNTAIN_TRAIL,
    }

    /** Gain minimal de part pour changer l'ordre de présentation. Ce n'est pas un seuil de sécurité. */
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
        mode == RunMode.HILLS -> Practice.HILL
        travel == TravelMode.WALK -> Practice.HIKE
        mode == RunMode.TRAIL -> Practice.TRAIL_RUN
        else -> Practice.OTHER_FOOT
    }

    private fun ranksFoot(practice: Practice) =
        practice == Practice.HIKE || practice == Practice.TRAIL_RUN

    /** Clé normalisée : espaces, casse, accents. N'ajoute aucune nature absente de [raw]. */
    fun ground(raw: String): Ground {
        val n = raw.trim().lowercase(Locale.ROOT).replace(' ', '_')
        val flat = n.replace("à", "a").replace("â", "a").replace("é", "e").replace("è", "e").replace("ê", "e")
        return when (flat) {
            "", "nature_non_renseignee" -> Ground.UNKNOWN
            "sentier" -> Ground.SENTIER
            "chemin" -> Ground.CHEMIN
            "path", "footway", "pedestrian" -> Ground.FOOT_UNSPECIFIED
            "escalier", "steps" -> Ground.STEPS
            "route_empierree", "track" -> Ground.GRAVEL
            else -> when {
                flat.startsWith("route_a_") || flat in setOf("bretelle", "rond-point", "rond_point", "type_autoroutier", "quasi_autoroute") -> Ground.CARRIAGE
                flat in osmCarriage -> Ground.CARRIAGE
                else -> Ground.OTHER
            }
        }
    }

    fun wayClass(raw: String): WayClass = when (ground(raw)) {
        Ground.SENTIER, Ground.CHEMIN, Ground.FOOT_UNSPECIFIED -> WayClass.FOOT
        Ground.CARRIAGE -> WayClass.CARRIAGE
        Ground.GRAVEL -> WayClass.GRAVEL
        Ground.STEPS -> WayClass.STEPS
        Ground.OTHER -> WayClass.OTHER
        Ground.UNKNOWN -> WayClass.UNKNOWN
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
        /** Part sentier+chemin+voie non distinguée sur la nature connue, null si moins de 80 % de la distance est qualifiée. */
        val footShare: Double?,
        val sentierM: Double = 0.0,
        val cheminM: Double = 0.0,
        val unspecifiedFootM: Double = 0.0,
    )

    fun shares(route: RunningRoute): Shares {
        var foot = 0.0; var carriage = 0.0; var gravel = 0.0; var steps = 0.0; var other = 0.0; var unknown = 0.0; var restricted = 0.0
        var sentier = 0.0; var chemin = 0.0; var unspecified = 0.0
        route.terrain.forEach { t ->
            val d = t.distanceM
            if (!d.isFinite() || d < 0) return@forEach
            when (ground(t.nature)) {
                Ground.SENTIER -> { foot += d; sentier += d }
                Ground.CHEMIN -> { foot += d; chemin += d }
                Ground.FOOT_UNSPECIFIED -> { foot += d; unspecified += d }
                Ground.CARRIAGE -> carriage += d
                Ground.GRAVEL -> gravel += d
                Ground.STEPS -> steps += d
                Ground.OTHER -> other += d
                Ground.UNKNOWN -> unknown += d
            }
            if (restricted(t.access)) restricted += d
        }
        val known = foot + carriage + gravel + steps + other
        val share = if (route.distanceM > 0 && known >= route.distanceM * 0.8) (foot / known).coerceIn(0.0, 1.0) else null
        return Shares(route.distanceM, foot, carriage, gravel, steps, other, unknown, restricted, share, sentier, chemin, unspecified)
    }

    /** Part de sentier IGN sur la nature connue. Null si [Shares.footShare] l'est. Un chemin n'y entre pas. */
    fun sentierFraction(s: Shares): Double? {
        if (s.footShare == null) return null
        val known = s.footM + s.carriageM + s.gravelM + s.stepsM + s.otherM
        if (known <= 0.0) return null
        return (s.sentierM / known).coerceIn(0.0, 1.0)
    }

    data class Reading(
        val practice: Practice,
        val relevance: Relevance,
        /** Vrai seulement si le sentier est strictement la nature la plus longue et qu'aucun accès restreint n'est indiqué. */
        val sentierLeads: Boolean,
        val shares: Shares,
        val linesFr: List<String>,
    )

    /**
     * Lecture d'un tracé déjà porté. Ne crée pas de géométrie, ne recalcule ni la durée ni le dénivelé.
     * [sentierLeads] faux : ne pas présenter le tracé comme un sentier de montagne.
     */
    fun read(route: RunningRoute, travel: TravelMode = route.travel, mode: RunMode = route.mode): Reading {
        val practice = practice(travel, mode)
        val s = shares(route)
        if (practice == Practice.HILL) {
            val known = s.footM + s.carriageM + s.gravelM + s.stepsM + s.otherM
            val lines = mutableListOf(
                "Mode côtes : le classement ne privilégie pas le sentier. Une route peut rester devant ; ce n'est pas un parcours de trail, ni un avis de sécurité. Distance ${m(s.distanceM)}.",
            )
            if (s.footShare == null) {
                lines += "Nature de voie renseignée sur ${m(known)} pour ${m(s.distanceM)}. Sentier et route ne sont pas établis."
            } else {
                lines += "Sentier ${m(s.sentierM)}, chemin ${m(s.cheminM)}, voirie ${m(s.carriageM)}, route empierrée ${m(s.gravelM)}."
                if (leadingRelevance(s) == Relevance.CARRIAGE_LEADING)
                    lines += "La nature la plus longue est une route carrossable. Le mode côtes ne la retire pas : il ne demande pas un sentier."
            }
            lines += "Difficulté technique non vérifiée. Cette lecture ne calcule ni durée ni dénivelé."
            return Reading(practice, Relevance.NOT_THIS_QUESTION, false, s, lines)
        }
        if (!ranksFoot(practice)) {
            return Reading(practice, Relevance.NOT_THIS_QUESTION, false, s, listOf(
                "Ce mode ne demande pas si le tracé est un sentier de montagne. Distance ${m(s.distanceM)}.",
            ))
        }
        val known = s.footM + s.carriageM + s.gravelM + s.stepsM + s.otherM
        if (s.footShare == null) {
            return Reading(practice, Relevance.NATURE_UNKNOWN, false, s, listOf(
                "Nature de voie renseignée sur ${m(known)} pour une distance de ${m(s.distanceM)} (seuil d'affichage 80 %). Sentier, chemin et route ne sont pas établis.",
                "Difficulté technique non vérifiée. Cette lecture ne calcule ni durée ni dénivelé.",
            ))
        }
        val relevance = leadingRelevance(s)
        val sentierLeads = relevance == Relevance.SENTIER_LEADING && s.restrictedM == 0.0
        val lines = mutableListOf(when (relevance) {
            Relevance.SENTIER_LEADING ->
                "Le sentier est la nature la plus longue (${m(s.sentierM)} sur ${m(known)} renseignés). Ce n'est pas un sentier continu : voirie carrossable restante ${m(s.carriageM)}, chemin ${m(s.cheminM)}."
            Relevance.CHEMIN_LEADING ->
                "Le chemin est la nature la plus longue (${m(s.cheminM)}). Un chemin n'est pas un sentier. Ne pas présenter ce tracé comme un sentier de montagne."
            Relevance.CARRIAGE_LEADING ->
                "La nature la plus longue est une route carrossable (${m(s.carriageM)} sur ${m(known)} renseignés). Ne pas présenter ce tracé comme un sentier de montagne."
            Relevance.PATHS_BEFORE_CARRIAGE ->
                "Sentier, chemin et voie non distinguée réunis (${m(s.sentierM + s.cheminM + s.unspecifiedFootM)}) dépassent la voirie carrossable (${m(s.carriageM)}). Aucune de ces natures n'est seule la plus longue : ne pas appeler ce tracé un sentier de montagne."
            Relevance.GRAVEL_LEADING ->
                "La nature la plus longue est une route empierrée ou une piste (${m(s.gravelM)}). Ni sentier ni chemin."
            Relevance.STEPS_LEADING ->
                "La nature la plus longue est un escalier (${m(s.stepsM)}). L'importance 6 peut désigner un escalier ; ce n'est pas un sentier."
            Relevance.UNSPECIFIED_FOOT_LEADING ->
                "La voie la plus longue (${m(s.unspecifiedFootM)}) ne distingue pas sentier et chemin. Ce n'est pas un sentier démontré."
            Relevance.OTHER_LEADING ->
                "La nature la plus longue (${m(s.otherM)}) n'est ni un sentier, ni un chemin, ni une route carrossable identifiée. L'importance 6 inclut aussi une piste cyclable ou un bac."
            Relevance.TIED ->
                "Deux natures font la même longueur. Le sentier n'est pas établi comme classe principale."
            else -> "Nature non conclue."
        })
        if (s.restrictedM > 0.0) {
            lines += "Accès restreint indiqué sur ${m(s.restrictedM)}. Ce n'est pas une autorisation de passage, ni la preuve qu'un autre sentier existe."
        }
        lines += "L'importance 6 ne garantit pas un sentier et n'exclut pas les routes."
        lines += "Difficulté technique non vérifiée. Cette lecture ne calcule ni durée ni dénivelé."
        return Reading(practice, relevance, sentierLeads, s, lines)
    }

    data class Named(val label: String, val route: RunningRoute)

    data class Report(
        val practice: Practice,
        val case: Case,
        val order: List<String>,
        val linesFr: List<String>,
        val substitutes: Boolean = false,
        /** Lecture de la première variante de [order]. */
        val relevance: Relevance = Relevance.NOT_THIS_QUESTION,
        val sentierLeads: Boolean = false,
    )

    fun rank(variants: List<Named>, travel: TravelMode, mode: RunMode): Report {
        require(variants.isNotEmpty()) { "aucune variante" }
        require(variants.map { it.label }.distinct().size == variants.size) { "libellés distincts" }
        val practice = practice(travel, mode)
        val facts = variants.map { it to shares(it.route) }
        fun line(n: Named, s: Shares): String {
            val part = s.footShare?.let { "part à pied ${pct(it)}" } ?: "part à pied inconnue"
            return "« ${n.label} » : ${m(s.distanceM)}, sentier ${m(s.sentierM)}, chemin ${m(s.cheminM)}, voie non distinguée ${m(s.unspecifiedFootM)}, voirie ${m(s.carriageM)}, route empierrée ou piste ${m(s.gravelM)}, $part" +
                (if (s.restrictedM > 0) ", ${m(s.restrictedM)} d'accès restreint indiqué" else "") + "."
        }
        val lines = facts.map { (n, s) -> line(n, s) }.toMutableList()
        fun emit(kase: Case, order: List<String>): Report {
            val focus = variants.first { it.label == order.first() }
            val reading = read(focus.route, travel, mode)
            return Report(practice, kase, order, (lines + reading.linesFr).distinct(), false, reading.relevance, reading.sentierLeads)
        }
        if (variants.size == 1) {
            lines += "Une seule géométrie : rien à départager. L'absence d'une autre variante ne prouve pas qu'un sentier parallèle existe."
            return emit(Case.ONLY_ONE, variants.map { it.label })
        }
        val ends = variants.map { it to ends(it.route) }
        val corridor = ends.all { (_, e) ->
            val (s0, e0) = ends.first().second
            RouteMath.distance(e.first, s0) <= ENDPOINT_M && RouteMath.distance(e.second, e0) <= ENDPOINT_M
        }
        if (!corridor) {
            lines += "Ces variantes ne relient pas les mêmes extrémités (écart > ${ENDPOINT_M.toInt()} m). Pas de classement de réseau."
            return emit(Case.NOT_SAME_CORRIDOR, variants.map { it.label })
        }
        if (variants.zipWithNext().all { (a, b) -> sameGeometry(a.route, b.route) }) {
            val s = facts.first().second
            lines += "Tracés identiques (${m(s.distanceM)}). La préférence demandée n'a pas produit une autre géométrie."
            if (s.carriageM > 0) lines += "${m(s.carriageM)} de voirie restent dans ce tracé. Ce n'est pas un jugement de sécurité, ni la preuve qu'un sentier parallèle a été écarté."
            return emit(Case.IDENTICAL, variants.map { it.label })
        }
        if (practice == Practice.ROAD_RUN || practice == Practice.ROAD_BIKE) {
            val order = facts.sortedWith(compareBy<Pair<Named, Shares>> { it.second.footShare ?: 2.0 }.thenBy { it.second.distanceM }).map { it.first.label }
            lines += "Mode route : la présentation met d'abord la variante la moins engagée sur sentier ou chemin. Les routes ne sont pas déclarées sûres ; les sentiers ne sont pas interdits après coup s'ils ont déjà été reçus."
            return emit(Case.ROAD_MODE_KEEPS_CARRIAGEWAY, order)
        }
        if (!ranksFoot(practice)) {
            val order = facts.sortedBy { it.second.distanceM }.map { it.first.label }
            lines += "Ce mode ne réordonne pas les variantes selon la nature de voie. Les longueurs ci-dessus sont seulement décrites."
            return emit(Case.SHARES_ONLY, order)
        }
        val reference = facts.minBy { it.second.distanceM }
        val eligible = facts.filter { it.second.footShare != null && it.second.restrictedM == 0.0 }
        if (eligible.none { it.first.label != reference.first.label }) {
            val others = facts.filter { it.first.label != reference.first.label }
            val kase = if (others.any { it.second.restrictedM > 0.0 }) Case.FOOT_RESTRICTED else Case.FOOT_SHARE_UNKNOWN
            lines += if (kase == Case.FOOT_RESTRICTED)
                "Aucune autre variante n'est à la fois renseignée et sans accès restreint indiqué. Un passage privé ou interdit n'est pas mis devant."
            else if (reference.second.footShare == null)
                "La variante la plus courte n'a pas une nature de voie assez renseignée, et aucune autre n'est qualifiée. Aucun ordre de préférence n'est appliqué."
            else
                "Aucune autre variante n'a une nature de voie assez renseignée pour prouver un sentier ou un chemin. Elle n'est pas présentée comme praticable."
            return emit(kase, facts.sortedBy { it.second.distanceM }.map { it.first.label })
        }
        val limit = max(MAX_DETOUR_FLOOR_M, MAX_DETOUR_RATIO * reference.second.distanceM)
        fun extraOf(s: Shares) = s.distanceM - reference.second.distanceM
        val inCap = eligible.filter { extraOf(it.second) <= limit }
        val outCap = eligible.filter { it.first.label != reference.first.label && extraOf(it.second) > limit }
        fun sentierGain(candidate: Pair<Named, Shares>) =
            (sentierFraction(candidate.second) ?: 0.0) - (sentierFraction(reference.second) ?: 0.0)
        fun betterSentier(pool: List<Pair<Named, Shares>>): Pair<Named, Shares>? {
            if (pool.isEmpty()) return null
            val best = pool.maxBy { sentierFraction(it.second) ?: -1.0 }
            if (best.first.label == reference.first.label || sentierGain(best) < MIN_FOOT_GAIN) return null
            return best
        }
        fun betterFoot(pool: List<Pair<Named, Shares>>): Pair<Named, Shares>? {
            if (pool.isEmpty()) return null
            val best = pool.maxBy { it.second.footShare ?: -1.0 }
            val share = best.second.footShare ?: return null
            val baseline = reference.second.footShare ?: 0.0
            if (best.first.label == reference.first.label || share - baseline < MIN_FOOT_GAIN) return null
            return best
        }
        // La part peut bouger de moins de 10 % alors que la route cesse d'être la nature la plus longue.
        // On ne retient ce basculement que s'il est net, sans voirie supplémentaire, et dans le plafond.
        fun clearlyPathLed(s: Shares): Boolean {
            if (s.footShare == null) return false
            val margin = max(100.0, 0.05 * s.distanceM)
            val paths = s.sentierM + s.cheminM + s.unspecifiedFootM
            return when (leadingRelevance(s)) {
                Relevance.SENTIER_LEADING -> s.sentierM >= s.carriageM + margin
                Relevance.CHEMIN_LEADING -> s.cheminM >= s.carriageM + margin
                Relevance.UNSPECIFIED_FOOT_LEADING -> s.unspecifiedFootM >= s.carriageM + margin
                Relevance.PATHS_BEFORE_CARRIAGE -> paths >= s.carriageM + margin
                else -> false
            }
        }
        fun leavesCarriage(candidate: Pair<Named, Shares>): Boolean {
            if (candidate.first.label == reference.first.label) return false
            if (reference.second.footShare == null) return false
            if (leadingRelevance(reference.second) != Relevance.CARRIAGE_LEADING) return false
            if (candidate.second.restrictedM > 0.0) return false
            if (!clearlyPathLed(candidate.second)) return false
            if (candidate.second.carriageM > reference.second.carriageM + 1.0) return false
            return candidate.second.footM > reference.second.footM + 1.0
        }
        fun bestLeaving(pool: List<Pair<Named, Shares>>): Pair<Named, Shares>? {
            val matches = pool.filter(::leavesCarriage)
            if (matches.isEmpty()) return null
            return matches.maxWith(
                compareBy<Pair<Named, Shares>> { sentierFraction(it.second) ?: -1.0 }
                    .thenBy { it.second.footShare ?: -1.0 },
            )
        }
        betterSentier(inCap)?.let { chosen ->
            if (reference.second.footShare == null)
                lines += "La plus courte n'a pas une nature assez renseignée pour être comparée. Elle n'est pas présentée comme une route sûre."
            return promote(chosen, reference, facts, extraOf(chosen.second), limit, lines, ::emit, sentier = true)
        }
        betterFoot(inCap)?.let { chosen ->
            if (reference.second.footShare == null)
                lines += "La plus courte n'a pas une nature assez renseignée pour être comparée. Elle n'est pas présentée comme une route sûre."
            return promote(chosen, reference, facts, extraOf(chosen.second), limit, lines, ::emit, sentier = false)
        }
        bestLeaving(inCap)?.let { chosen ->
            lines += "« ${reference.first.label} » a pour nature la plus longue une route carrossable. « ${chosen.first.label} » reste dans le plafond : la voie à pied y dépasse cette voirie, sans voirie supplémentaire. Ce n'est pas une preuve de sécurité."
            val asSentier = leadingRelevance(chosen.second) == Relevance.SENTIER_LEADING
            return promote(chosen, reference, facts, extraOf(chosen.second), limit, lines, ::emit, sentier = asSentier)
        }
        val declinedSentier = betterSentier(outCap)
        val declinedFoot = if (declinedSentier == null) betterFoot(outCap) else null
        val declinedRoad = if (declinedSentier == null && declinedFoot == null) bestLeaving(outCap) else null
        val declined = declinedSentier ?: declinedFoot ?: declinedRoad
        if (declined != null) {
            lines += if (declinedRoad != null && declinedSentier == null && declinedFoot == null)
                "« ${declined.first.label} » quitte la voirie majoritaire sans l'allonger, mais le détour est ${m(extraOf(declined.second))}, au-delà de ${m(limit)}. Il n'est pas mis devant. Aucune variante dans le plafond n'apporte ce gain."
            else
                "« ${declined.first.label} » a plus de sentier ou de voie à pied (${pct(maxOf(sentierGain(declined), (declined.second.footShare ?: 0.0) - (reference.second.footShare ?: 0.0)))} de plus) mais le détour est ${m(extraOf(declined.second))}, au-delà de ${m(limit)}. Il n'est pas mis devant. Aucune variante dans le plafond n'apporte ce gain."
            return emit(Case.DETOUR_TOO_LONG, facts.sortedBy { it.second.distanceM }.map { it.first.label })
        }
        lines += "L'écart de sentier ou de chemin reste sous ${pct(MIN_FOOT_GAIN)}, ou la plus courte est déjà devant. Ordre : la plus courte d'abord."
        return emit(Case.FOOT_GAIN_TOO_SMALL, facts.sortedBy { it.second.distanceM }.map { it.first.label })
    }

    private fun promote(
        winner: Pair<Named, Shares>,
        reference: Pair<Named, Shares>,
        facts: List<Pair<Named, Shares>>,
        extra: Double,
        limit: Double,
        lines: MutableList<String>,
        emit: (Case, List<String>) -> Report,
        sentier: Boolean,
    ): Report {
        val order = listOf(winner.first.label) + facts.filter { it.first.label != winner.first.label }
            .sortedByDescending { if (sentier) sentierFraction(it.second) ?: -1.0 else it.second.footShare ?: -1.0 }
            .map { it.first.label }
        val kind = relevanceOf(winner.second)
        val kase = when {
            kind == Relevance.SENTIER_LEADING && winner.second.restrictedM == 0.0 -> Case.FOOT_VARIANT_RANKED_FIRST
            kind == Relevance.CHEMIN_LEADING && winner.second.restrictedM == 0.0 -> Case.CHEMIN_NOT_SENTIER
            else -> Case.NOT_A_MOUNTAIN_TRAIL
        }
        lines += when {
            kase == Case.FOOT_VARIANT_RANKED_FIRST ->
                "« ${winner.first.label} » est présenté d'abord : sentier ${m(winner.second.sentierM)} contre ${m(reference.second.sentierM)} sur « ${reference.first.label} », détour ${m(extra)} (plafond ${m(limit)}). Le chemin (${m(winner.second.cheminM)}) n'est pas compté comme sentier. Aucune substitution. Difficulté technique non vérifiée."
            kase == Case.CHEMIN_NOT_SENTIER && sentier ->
                "« ${winner.first.label} » a plus de sentier (${m(winner.second.sentierM)} contre ${m(reference.second.sentierM)}) mais le chemin reste plus long (${m(winner.second.cheminM)}). Ce n'est pas un sentier de montagne."
            kase == Case.CHEMIN_NOT_SENTIER ->
                "« ${winner.first.label} » est devant pour le chemin démontré (${m(winner.second.cheminM)} ; sentier ${m(winner.second.sentierM)}), détour ${m(extra)} (plafond ${m(limit)}). Un chemin n'est pas un sentier."
            sentier ->
                "« ${winner.first.label} » a plus de sentier (${m(winner.second.sentierM)} contre ${m(reference.second.sentierM)}) mais la nature la plus longue n'est pas un sentier. Ne pas présenter ce tracé comme un sentier de montagne."
            else ->
                "« ${winner.first.label} » a plus de voie à pied, mais la nature la plus longue n'est pas un sentier. Ne pas présenter ce tracé comme un sentier de montagne."
        }
        return emit(kase, order)
    }

    private fun relevanceOf(s: Shares) = leadingRelevance(s)

    /** Classe la plus longue. Si la voirie gagne seule mais que les voies à pied réunies la dépassent, ce n'est pas une route. */
    private fun leadingRelevance(s: Shares): Relevance {
        if (s.footShare == null) return Relevance.NATURE_UNKNOWN
        val buckets = listOf(
            Relevance.SENTIER_LEADING to s.sentierM,
            Relevance.CHEMIN_LEADING to s.cheminM,
            Relevance.UNSPECIFIED_FOOT_LEADING to s.unspecifiedFootM,
            Relevance.CARRIAGE_LEADING to s.carriageM,
            Relevance.GRAVEL_LEADING to s.gravelM,
            Relevance.STEPS_LEADING to s.stepsM,
            Relevance.OTHER_LEADING to s.otherM,
        )
        val top = buckets.maxOf { it.second }
        val leaders = buckets.filter { it.second == top && top > 0.0 }
        val single = if (leaders.size == 1) leaders.single().first else Relevance.TIED
        val paths = s.sentierM + s.cheminM + s.unspecifiedFootM
        if (single == Relevance.CARRIAGE_LEADING && paths > s.carriageM) return Relevance.PATHS_BEFORE_CARRIAGE
        return single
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

