package com.programmesport

import kotlin.math.abs
import kotlin.math.max
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Recherche bornée de variantes déjà fournies par le service. Ce n'est pas un moteur :
 * aucune ligne n'est tracée entre les étapes, aucun paramètre IGN hors GetCapabilities du 12/10/2026
 * n'est envoyé, et [RouteNetworkRank] décide ensuite de l'ordre.
 *
 * Pour la marche et le trail en France : deux sondes au plus, la demande ordinaire (plus court, sans contrainte),
 * puis `prefer importance=6`. Les côtes restent sur une seule demande ordinaire : ce mode cherche un dénivelé,
 * pas un sentier, et l'importance 6 n'est pas envoyée aux courses urbaines. Les boucles générées non plus.
 * Hors de France, une seule demande BRouter hiking-beta. Ailleurs, une seule demande, celle que [RouteMath.routeUrl] envoie déjà.
 * L'accès réseau, le délai réel et MapLibre restent à Work.
 */
object RouteVariantSearch {
    const val MAX_PROBES = 2
    const val MAX_LEGS_FOR_PAIR = 4
    const val MAX_LEGS = 16
    const val ATTEMPT_TIMEOUT_MS = 12_000L
    const val BUDGET_MS = 20_000L

    /**
     * Limite dite quand le tracé qui serait affiché pour un trail a pour nature la plus longue une route.
     * La géométrie reste dans [Outcome.kept]. Elle n'est pas dessinée et aucune autre ligne n'est créée.
     */
    const val CARRIAGE_TRAIL_LIMIT =
        "La nature la plus longue est une route carrossable. Ce tracé n'est pas présenté comme un parcours de trail. Importez un tracé vérifié ; aucune ligne droite n'est ajoutée."

    /** Écart sous lequel deux géométries reçues sont le même tracé. Seuil d'affichage, pas de sécurité. */
    const val DUPLICATE_M = 20.0
    private const val DUPLICATE_LENGTH = 0.02

    enum class Kind { ORDINARY, IMPORTANCE_6, MODE_DEFAULT }

    enum class Stop {
        COMPLETE,
        CANCELLED,
        BUDGET,
        INTERRUPTED,
        UNSUPPORTED_CONSTRAINT,
        NO_PLAN,
    }

    enum class Verdict {
        RANKED,
        IDENTICAL,
        SINGLE,
        NONE,
        NOT_ALTERNATIVES,
        REFUSED,
    }

    data class Probe(val kind: Kind, val ordinal: Int, val url: String, val label: String)

    data class Plan(
        val probes: List<Probe>,
        /** Vrai seulement si la paire ordinaire + importance 6 est ouverte. */
        val pair: Boolean,
        val refusalFr: String?,
        val boundFr: String,
    )

    data class Raw(
        val probe: Kind,
        val httpStatus: Int?,
        val body: String?,
        val elapsedMs: Long,
        val interrupted: Boolean = false,
    )

    data class Kept(
        val probe: Kind,
        val label: String,
        val route: RunningRoute,
        val reading: RouteNetworkRank.Reading,
    )

    data class Discarded(val probe: Kind, val reasonFr: String)

    data class Outcome(
        val stop: Stop,
        val verdict: Verdict,
        val pair: Boolean,
        val kept: List<Kept>,
        val discarded: List<Discarded>,
        /** Libellés à présenter, dans l'ordre de [RouteNetworkRank.rank]. Vide si rien n'est montrable. */
        val order: List<String>,
        val display: Kept?,
        val rank: RouteNetworkRank.Report?,
        /**
         * Vrai seulement pour la géométrie [display], si le sentier est strictement la nature la plus longue
         * et qu'aucun accès restreint n'est indiqué. Même alors, ce n'est pas un sentier continu.
         */
        val mountainTrailTitleAllowed: Boolean,
        val linesFr: List<String>,
        val substitutes: Boolean = false,
    )

    private enum class ReplyClass { GEOMETRY, EMPTY, UNSUPPORTED, INTERRUPTED }

    fun plan(request: RouteRequest, points: List<GeoPoint>, legCount: Int = 1): Plan {
        val bound = boundText(legCount)
        val refusal = when {
            legCount !in 1..MAX_LEGS -> "Nombre de tronçons hors borne (1 à $MAX_LEGS). Aucune demande n'est envoyée."
            points.size !in 2..17 -> "Un calcul accepte de 2 à 17 points. Rien n'est tracé à la place."
            points.any { !it.valid() } -> "Point invalide. Aucune géométrie de remplacement."
            else -> null
        }
        if (refusal != null) return Plan(emptyList(), false, refusal, bound)
        val importance = documentedImportance()
        val own = RouteMath.footConstraints(request.mode, request.travel)
        val abroad = request.travel != TravelMode.BIKE && points.any { !FranceCoverage.contains(it.lat, it.lon) }
        // Côtes : footConstraints est vide. Ne pas ouvrir l'importance 6 : ce n'est pas une demande de sentier.
        val pair = !abroad && importance != null &&
            request.venue == null &&
            request.shape != RouteShape.GENERATED_LOOP &&
            legCount in 1..MAX_LEGS_FOR_PAIR &&
            request.travel != TravelMode.BIKE &&
            own == importance
        val probes = if (pair) {
            listOf(
                probe(Kind.ORDINARY, 1, points, request, emptyList()),
                probe(Kind.IMPORTANCE_6, 2, points, request, importance),
            )
        } else {
            listOf(probe(Kind.MODE_DEFAULT, 1, points, request, null))
        }
        return Plan(probes, pair, null, bound)
    }

    /**
     * Prochaine sonde, ou arrêt. N'ouvre pas de troisième clé, ne relance pas la même URL,
     * et ne continue pas après une interruption, un dépassement de délai ou une contrainte refusée.
     */
    fun next(plan: Plan, replies: List<Raw>, elapsedMs: Long, cancelled: Boolean): Next {
        if (cancelled) return Next.Halt(Stop.CANCELLED)
        if (plan.probes.isEmpty()) return Next.Halt(Stop.NO_PLAN)
        if (replies.size > plan.probes.size) return Next.Halt(Stop.COMPLETE)
        if (replies.zip(plan.probes).any { (raw, probe) -> raw.probe != probe.kind }) return Next.Halt(Stop.INTERRUPTED)
        if (replies.isNotEmpty()) {
            val last = replies.last()
            when (classify(last)) {
                ReplyClass.INTERRUPTED -> return Next.Halt(Stop.INTERRUPTED)
                ReplyClass.UNSUPPORTED -> return Next.Halt(Stop.UNSUPPORTED_CONSTRAINT)
                else -> {}
            }
            if (replies.size < plan.probes.size && last.elapsedMs > ATTEMPT_TIMEOUT_MS) return Next.Halt(Stop.INTERRUPTED)
        }
        if (replies.size == plan.probes.size) return Next.Halt(Stop.COMPLETE)
        if (elapsedMs >= BUDGET_MS) return Next.Halt(Stop.BUDGET)
        return Next.Ask(plan.probes[replies.size])
    }

    sealed class Next {
        data class Ask(val probe: Probe) : Next()
        data class Halt(val stop: Stop) : Next()
    }

    fun interpret(
        request: RouteRequest,
        plan: Plan,
        replies: List<Raw>,
        at: Long,
        stop: Stop,
    ): Outcome {
        if (plan.probes.isEmpty()) {
            return finish(
                stop = Stop.NO_PLAN,
                verdict = Verdict.REFUSED,
                plan = plan,
                kept = emptyList(),
                discarded = emptyList(),
                rank = null,
                lines = listOf(plan.refusalFr ?: "Aucune demande. Les points ne sont pas reliés."),
            )
        }
        val kept = mutableListOf<Kept>()
        val discarded = mutableListOf<Discarded>()
        val aligned = replies.take(plan.probes.size)
        aligned.forEachIndexed { index, raw ->
            val probe = plan.probes[index]
            if (raw.probe != probe.kind) {
                discarded += Discarded(probe.kind, "La réponse ne correspond pas à la sonde ${probe.label}.")
                return@forEachIndexed
            }
            when (classify(raw)) {
                ReplyClass.INTERRUPTED -> discarded += Discarded(probe.kind, "Demande interrompue ou sans réponse HTTP. Géométrie non conservée.")
                ReplyClass.UNSUPPORTED -> discarded += Discarded(
                    probe.kind,
                    "Contrainte non prise en charge (HTTP ${raw.httpStatus ?: "—"}). Aucune autre clé n'est essayée.",
                )
                ReplyClass.EMPTY -> discarded += Discarded(probe.kind, "Pas de géométrie (HTTP ${raw.httpStatus ?: "—"}).")
                ReplyClass.GEOMETRY -> accept(request, probe, raw.body!!, at, kept, discarded)
            }
        }
        if (replies.size > plan.probes.size) {
            discarded += Discarded(plan.probes.last().kind, "Réponse au-delà du plafond de $MAX_PROBES sondes : ignorée.")
        }
        val answered = aligned.size == plan.probes.size && aligned.zip(plan.probes).all { (raw, probe) -> raw.probe == probe.kind }
        val effective = when {
            stop == Stop.CANCELLED || stop == Stop.BUDGET || stop == Stop.NO_PLAN -> stop
            aligned.any { classify(it) == ReplyClass.UNSUPPORTED } -> Stop.UNSUPPORTED_CONSTRAINT
            !answered && aligned.any { classify(it) == ReplyClass.INTERRUPTED } -> Stop.INTERRUPTED
            answered -> Stop.COMPLETE
            stop == Stop.COMPLETE -> Stop.INTERRUPTED
            else -> stop
        }
        val (verdict, rank) = judge(request, kept)
        val lines = explain(plan, effective, verdict, kept, rank)
        return withholdCarriageTrail(request, finish(effective, verdict, plan, kept, discarded, rank, lines))
    }

    /** Même tracé reçu deux fois : sommets confondus, ou écart mutuel ≤ [DUPLICATE_M] et longueurs à 2 % près. */
    fun sameTrace(a: RunningRoute, b: RunningRoute): Boolean {
        if (RouteNetworkRank.sameGeometry(a, b)) return true
        val scale = max(a.distanceM, b.distanceM)
        if (scale <= 0.0 || !a.distanceM.isFinite() || !b.distanceM.isFinite()) return false
        if (abs(a.distanceM - b.distanceM) / scale > DUPLICATE_LENGTH) return false
        return deviation(a.points, b.points) <= DUPLICATE_M && deviation(b.points, a.points) <= DUPLICATE_M
    }

    private fun judge(request: RouteRequest, kept: List<Kept>): Pair<Verdict, RouteNetworkRank.Report?> {
        if (kept.isEmpty()) return Verdict.NONE to null
        val coarseDuplicate = kept.size > 1 &&
            sameTrace(kept[0].route, kept[1].route) &&
            !RouteNetworkRank.sameGeometry(kept[0].route, kept[1].route)
        if (kept.size == 1 || coarseDuplicate) {
            val one = RouteNetworkRank.rank(
                listOf(RouteNetworkRank.Named(kept[0].label, kept[0].route)),
                request.travel,
                request.mode,
            )
            return (if (kept.size == 1) Verdict.SINGLE else Verdict.IDENTICAL) to one
        }
        val rank = RouteNetworkRank.rank(
            kept.map { RouteNetworkRank.Named(it.label, it.route) },
            request.travel,
            request.mode,
        )
        val verdict = when (rank.case) {
            RouteNetworkRank.Case.IDENTICAL -> Verdict.IDENTICAL
            RouteNetworkRank.Case.NOT_SAME_CORRIDOR -> Verdict.NOT_ALTERNATIVES
            else -> Verdict.RANKED
        }
        return verdict to rank
    }

    private fun finish(
        stop: Stop,
        verdict: Verdict,
        plan: Plan,
        kept: List<Kept>,
        discarded: List<Discarded>,
        rank: RouteNetworkRank.Report?,
        lines: List<String>,
    ): Outcome {
        val display = when (verdict) {
            Verdict.RANKED, Verdict.IDENTICAL, Verdict.SINGLE -> {
                val label = if (verdict == Verdict.RANKED) rank?.order?.firstOrNull() else kept.firstOrNull()?.label
                kept.firstOrNull { it.label == label }
            }
            else -> null
        }
        val order = when (verdict) {
            Verdict.RANKED -> rank?.order.orEmpty()
            Verdict.IDENTICAL, Verdict.SINGLE -> listOfNotNull(display?.label)
            else -> emptyList()
        }
        val title = display?.reading?.sentierLeads == true &&
            (verdict == Verdict.RANKED || verdict == Verdict.IDENTICAL || verdict == Verdict.SINGLE)
        val said = if (title) {
            lines + "Le mot sentier n'est tenu que pour la géométrie mise devant, et seulement avec la voirie restante : ce n'est pas un sentier continu."
        } else {
            lines + "Ne pas présenter ce résultat comme un sentier de montagne."
        }
        return Outcome(stop, verdict, plan.pair, kept, discarded, order, display, rank, title, said.distinct(), false)
    }

    /** Vrai seulement pour un trail non vélo dont la classe la plus longue est déjà une route carrossable. */
    fun carriageTrailRefused(request: RouteRequest, route: RunningRoute): Boolean {
        if (request.mode != RunMode.TRAIL || request.travel == TravelMode.BIKE) return false
        val reading = RouteNetworkRank.read(route, request.travel, request.mode)
        return reading.relevance == RouteNetworkRank.Relevance.CARRIAGE_LEADING
    }

    /**
     * N'enlève pas la géométrie de [Outcome.kept]. Retire seulement l'affichage et l'ordre
     * quand le tracé mis devant est une route alors que le mode demandé est le trail.
     * Marche facile, course, vélo, chemin, piste et nature inconnue restent affichés.
     */
    private fun withholdCarriageTrail(request: RouteRequest, outcome: Outcome): Outcome {
        val display = outcome.display ?: return outcome
        if (request.mode != RunMode.TRAIL || request.travel == TravelMode.BIKE) return outcome
        if (display.reading.relevance != RouteNetworkRank.Relevance.CARRIAGE_LEADING) return outcome
        return outcome.copy(
            display = null,
            order = emptyList(),
            mountainTrailTitleAllowed = false,
            linesFr = (outcome.linesFr + CARRIAGE_TRAIL_LIMIT).distinct(),
        )
    }

    private fun explain(
        plan: Plan,
        stop: Stop,
        verdict: Verdict,
        kept: List<Kept>,
        rank: RouteNetworkRank.Report?,
    ): List<String> {
        val lines = mutableListOf<String>()
        lines += plan.boundFr
        if (!plan.pair) {
            lines += if (plan.probes.singleOrNull()?.kind == Kind.MODE_DEFAULT)
                "Une seule demande : la paire ordinaire / importance 6 n'est pas ouverte pour ce mode, cette boucle générée, cet accès au terrain, ou ce nombre de tronçons."
            else
                "Aucune paire de variantes n'est demandée."
        }
        if (stop != Stop.COMPLETE) {
            lines += "Recherche arrêtée (${stopFr(stop)}). La sonde non exécutée n'est pas remplacée par une ligne droite entre les étapes."
        }
        when (verdict) {
            Verdict.NONE, Verdict.REFUSED ->
                lines += "Aucune géométrie utilisable. Les points demandés ne sont pas reliés à vol d'oiseau."
            Verdict.SINGLE ->
                lines += "Une seule géométrie reçue. L'absence de l'autre ne prouve pas qu'un sentier parallèle existe, et aucun n'est dessiné."
            Verdict.IDENTICAL ->
                lines += if (kept.size > 1 && !RouteNetworkRank.sameGeometry(kept[0].route, kept[1].route))
                    "Deux réponses suivent le même tracé (écart au plus ${DUPLICATE_M.toInt()} m). Elles ne comptent pas comme deux variantes."
                else
                    "Les réponses décrivent le même tracé. La préférence n'a pas créé une autre géométrie."
            Verdict.NOT_ALTERNATIVES ->
                lines += "Les géométries reçues ne sont pas des variantes du même parcours. Aucune n'est choisie à la place de l'autre."
            Verdict.RANKED ->
                lines += "Deux géométries reçues, distinctes. L'ordre est celui de la pertinence déjà définie, sans substitution."
        }
        rank?.linesFr?.let { lines += it }
        lines += "Aucune géométrie n'a été créée ici. Difficulté technique non vérifiée."
        return lines
    }

    private fun accept(
        request: RouteRequest,
        probe: Probe,
        body: String,
        at: Long,
        kept: MutableList<Kept>,
        discarded: MutableList<Discarded>,
    ) {
        val ask = when (probe.kind) {
            Kind.ORDINARY -> RouteMath.IgnFootAsk.NONE
            Kind.IMPORTANCE_6 -> RouteMath.IgnFootAsk.IMPORTANCE_6
            Kind.MODE_DEFAULT -> RouteMath.IgnFootAsk.INFERRED
        }
        val parsed = try {
            RouteMath.parseRoute(body, request, at, ask)
        } catch (e: IllegalArgumentException) {
            discarded += Discarded(probe.kind, e.message ?: "Réponse refusée. Aucune liaison de remplacement.")
            return
        }
        if (parsed.travel != request.travel || parsed.mode != request.mode || parsed.shape != request.shape) {
            discarded += Discarded(probe.kind, "La géométrie ne correspond pas au mode ou à la forme demandés.")
            return
        }
        val annotated = annotate(parsed, body)
        if (annotated.refusal != null) {
            discarded += Discarded(probe.kind, annotated.refusal)
            return
        }
        val route = annotated.route
        kept += Kept(probe.kind, probe.label, route, RouteNetworkRank.read(route, request.travel, request.mode))
    }

    private class Annotated(val route: RunningRoute, val refusal: String?)

    private fun annotate(route: RunningRoute, body: String): Annotated {
        val root = runCatching { Codec.json.parseToJsonElement(body).jsonObject }.getOrNull()
            ?: return Annotated(route, null)
        val notes = route.notes.toMutableList()
        var points = route.points
        val coords = root["geometry"]?.jsonObject?.get("coordinates")?.jsonArray
        if (coords != null && coords.size == route.points.size) {
            val heights = coords.map { element ->
                val values = element.jsonArray
                if (values.size < 3) null
                else values[2].jsonPrimitive.doubleOrNull?.takeIf { it.isFinite() && it in -500.0..9000.0 }
            }
            if (heights.any { it != null }) {
                points = route.points.zip(heights).map { (point, height) -> point.copy(elevation = height) }
                notes += if (heights.any { it == null })
                    "Relief reçu sur une partie des sommets seulement. Les altitudes manquantes ne sont pas interpolées, y compris de part et d'autre d'une rupture."
                else
                    "Altitudes reçues dans la géométrie, conservées sur les sommets. Ce module n'en fait ni un dénivelé ni une durée."
            } else {
                notes += "Cette réponse d'itinéraire ne porte pas d'altitude. Aucun relief n'est ajouté."
            }
        }
        var offGround = 0
        var restrictions = 0
        var blocked = false
        portions(root).forEach { step ->
            val attrs = step["attributes"] as? JsonObject ?: return@forEach
            val position = attrs.str("position_par_rapport_au_sol")
            if (!position.isNullOrBlank() && position != "0") offGround++
            val restriction = attrs.str("nature_de_la_restriction")
            if (!restriction.isNullOrBlank()) {
                restrictions++
                if (RouteNetworkRank.restricted(restriction)) blocked = true
            }
        }
        if (blocked) {
            return Annotated(route, "Une nature de restriction indique un accès restreint. Le tracé n'est pas présenté et n'est pas raccourci.")
        }
        if (offGround > 0) {
            notes += "$offGround pas ne sont pas au niveau du sol (position_par_rapport_au_sol). Cet attribut n'est pas converti en altitude ni en liaison."
        }
        if (restrictions > 0) {
            notes += "$restrictions pas portent une nature de restriction. Elle est conservée comme limite et n'autorise pas un sentier."
        }
        return Annotated(route.copy(points = points, notes = notes), null)
    }

    private fun portions(root: JsonObject): List<JsonObject> =
        root["portions"]?.jsonArray.orEmpty().flatMap { portion ->
            portion.jsonObject["steps"]?.jsonArray.orEmpty().map { it.jsonObject }
        }

    private fun JsonObject.str(key: String) = this[key]?.jsonPrimitive?.contentOrNull

    private fun probe(kind: Kind, ordinal: Int, points: List<GeoPoint>, request: RouteRequest, constraints: List<String>?): Probe {
        val abroad = request.travel != TravelMode.BIKE && points.any { !FranceCoverage.contains(it.lat, it.lon) }
        val url = if (abroad) BicycleRoutes.hikingUrl(points) else RouteMath.routeUrl(points, request.mode, request.travel, constraints)
        return Probe(kind, ordinal, url, label(kind))
    }

    fun label(kind: Kind) = when (kind) {
        Kind.ORDINARY -> "demande ordinaire"
        Kind.IMPORTANCE_6 -> "importance 6"
        Kind.MODE_DEFAULT -> "demande du mode"
    }

    private fun documentedImportance(): List<String>? {
        val constraints = RouteMath.footConstraints(RunMode.TRAIL, TravelMode.WALK)
        val text = constraints.singleOrNull() ?: return null
        val supported = text.contains("\"constraintType\":\"prefer\"") &&
            text.contains("\"key\":\"importance\"") &&
            text.contains("\"value\":6") &&
            !text.contains("nature") &&
            !text.contains("chemin_rural") &&
            !text.contains("itineraire_vert")
        return if (supported) constraints else null
    }

    private fun classify(raw: Raw): ReplyClass {
        val body = raw.body.orEmpty()
        val lower = body.lowercase()
        return when {
            raw.interrupted || raw.httpStatus == null || raw.httpStatus == 0 -> ReplyClass.INTERRUPTED
            raw.httpStatus == 408 || raw.httpStatus == 429 || raw.httpStatus >= 500 -> ReplyClass.INTERRUPTED
            raw.httpStatus == 400 || lower.contains("is not available") -> ReplyClass.UNSUPPORTED
            raw.httpStatus == 404 || lower.contains("no path found") -> ReplyClass.EMPTY
            raw.httpStatus == 200 && body.isNotBlank() -> ReplyClass.GEOMETRY
            else -> ReplyClass.EMPTY
        }
    }

    private fun deviation(from: List<GeoPoint>, onto: List<GeoPoint>): Double {
        if (from.size < 2 || onto.size < 2) return Double.POSITIVE_INFINITY
        val samples = RouteMath.sampled(from, 80)
        val target = RouteMath.sampled(onto, 160)
        var worst = 0.0
        for (point in samples) {
            var nearest = Double.POSITIVE_INFINITY
            for (index in 0 until target.lastIndex) {
                val distance = RouteItinerary.segmentDistance(point, target[index], target[index + 1]).first
                if (distance < nearest) nearest = distance
            }
            if (nearest > worst) worst = nearest
            if (worst > DUPLICATE_M) return worst
        }
        return worst
    }

    private fun boundText(legCount: Int): String {
        val pair = if (legCount in 1..MAX_LEGS_FOR_PAIR) {
            "Paire ouverte seulement jusqu'à $MAX_LEGS_FOR_PAIR tronçons : au plus $MAX_PROBES demandes par corridor."
        } else {
            "Au-delà de $MAX_LEGS_FOR_PAIR tronçons, une seule demande par tronçon (celle du mode), jamais le double."
        }
        return "$pair Délai ${ATTEMPT_TIMEOUT_MS / 1000} s par demande, budget ${BUDGET_MS / 1000} s par corridor. Pas de second essai de la même URL. Pas d'autre paramètre IGN."
    }

    private fun stopFr(stop: Stop) = when (stop) {
        Stop.COMPLETE -> "terminée"
        Stop.CANCELLED -> "annulée"
        Stop.BUDGET -> "budget de ${BUDGET_MS / 1000} s atteint"
        Stop.INTERRUPTED -> "interruption ou délai dépassé"
        Stop.UNSUPPORTED_CONSTRAINT -> "contrainte non prise en charge"
        Stop.NO_PLAN -> "pas de demande"
    }
}

