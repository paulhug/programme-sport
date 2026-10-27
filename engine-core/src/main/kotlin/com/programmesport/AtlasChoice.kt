package com.programmesport

import com.programmesport.outing.OutdoorKind
import kotlin.math.abs

/**
 * Choix parmi des itinéraires déjà calculés.
 *
 * L'intention sportive n'est pas la requête fournisseur. Aucune géométrie n'est créée,
 * aucun second routeur n'est ouvert, et [RouteNetworkRank] n'est pas contredit :
 * son rapport est recopié. Une demande que les services existants ne savent pas
 * exprimer devient une limite, pas une recherche réussie.
 *
 * Pas de score unique. Pas d'écriture de journal.
 */
object AtlasChoice {
    enum class Discipline { ROAD_RUN, TRAIL, HILLS, WALK, BIKE }

    enum class SurfaceWish { UNSPECIFIED, PATHS, ROADS }

    enum class GeometryOrigin { SYNTHETIC, RECORDED_PROVIDER_FIXTURE, RECEIVED_GEOMETRY }

    enum class Decision {
        /** Une seule géométrie reçue satisfait chaque critère exprimable. */
        CHOSEN,
        /** Plusieurs satisfont. Aucun score ne les départage. */
        SEVERAL,
        /** Lecture seule : rien de demandé ne sélectionne, ou une seule géométrie est décrite. */
        DESCRIBED,
        REFUSED,
        NOT_COMPARABLE,
        IDENTICAL,
        /** Recherche annulée, interrompue ou incomplète. Rien n'est inventé pour la finir. */
        INCOMPLETE,
    }

    enum class Status { MET, MISSED, UNKNOWN, NOT_AVAILABLE }

    enum class Code {
        DISTANCE,
        DURATION,
        ASCENT,
        CLIMBS,
        PATHS,
        ROADS,
        ACCESS,
        LOOP,
        CONTINUITY,
        HISTORY,
        PRACTICE,
        DIFFICULTY,
    }

    enum class RefusalCode {
        NONE_RECEIVED,
        PROVIDER_UNAVAILABLE,
        CANCELLED,
        INTERRUPTED,
        DISTANCE,
        DURATION,
        ASCENT,
        CLIMBS,
        PATHS,
        ROADS,
        ACCESS,
        LOOP,
        CONTINUITY,
        IDENTICAL,
        NOT_ALTERNATIVES,
        DUPLICATE,
        DIFFICULTY,
        HISTORY,
        NETWORK_UNKNOWN,
        INTENTION_NOT_SEARCHABLE,
        VARIANT_DISCARDED,
        PRACTICE,
    }

    data class Intention(
        val discipline: Discipline,
        val origin: GeoPoint,
        val shape: RouteShape = RouteShape.GENERATED_LOOP,
        val waypoints: List<RouteWaypoint> = emptyList(),
        val distanceM: Double? = null,
        val durationSeconds: Int? = null,
        /** Écart relatif accepté autour de la distance. Le service de boucles retient déjà ±10 %. */
        val distanceTolerance: Double = 0.10,
        /** Écart relatif accepté autour d'une durée estimée. Ce n'est pas une heure d'arrivée. */
        val durationTolerance: Double = 0.15,
        val desiredAscentM: Double? = null,
        /** Écart absolu accepté autour du dénivelé demandé, jamais en dessous de 50 m. */
        val ascentToleranceM: Double = 50.0,
        val surfaceWish: SurfaceWish = SurfaceWish.UNSPECIFIED,
        val wantsMoreClimb: Boolean = false,
        /** Vrai seulement si l'utilisateur demande un rapprochement avec ses sorties. */
        val preferUsual: Boolean = false,
        /**
         * Difficulté technique demandée en toutes lettres. Elle n'est pas un paramètre fournisseur
         * et [RouteNetworkRank] ne l'évalue pas. Elle ne devient jamais un critère satisfait.
         */
        val technicalDifficulty: String? = null,
        val enteredPaceSecondsPerKm: Int? = null,
        val enteredSpeedKmh: Double? = null,
        val history: List<AtlasActivity.PaceEvidence> = emptyList(),
        val seed: Int = 0,
    )

    data class Limit(
        val code: RefusalCode,
        val textFr: String,
        /** Vrai si aucune requête fournisseur existante ne peut être formée. */
        val blocksSearch: Boolean,
    )

    data class Projection(
        val request: RouteRequest?,
        val limits: List<Limit>,
        val searchable: Boolean,
        /** Paramètres que les services actuels envoient ou lisent déjà. */
        val providerParamsUsed: List<String>,
        /** Demandes qui ne deviennent pas un paramètre. */
        val providerParamsRefused: List<String>,
        val maxProbes: Int,
        val attemptPolicyFr: String,
    )

    data class Offer(
        /** Identité stable. En pratique l'identifiant déjà porté par la géométrie reçue. */
        val id: String,
        val label: String,
        val route: RunningRoute,
        /** Phrase de relief, ou nom de fichier. Un fichier n'établit pas l'altitude. */
        val elevationSource: String? = null,
        val geometryOrigin: GeometryOrigin,
    )

    data class SearchFacts(
        val providerAvailable: Boolean = true,
        val cancelled: Boolean = false,
        val interrupted: Boolean = false,
        val variantStop: RouteVariantSearch.Stop? = null,
        val discarded: List<String> = emptyList(),
    )

    data class Criterion(
        val code: Code,
        val asked: Boolean,
        /** Vrai si un statut autre que [Status.MET] empêche de retenir l'itinéraire. */
        val gates: Boolean,
        val status: Status,
        val textFr: String,
    )

    data class OptionReading(
        val id: String,
        val label: String,
        val geometryOrigin: GeometryOrigin,
        val measuredDistanceM: Double,
        val statedDistanceM: Double,
        val distanceGapM: Double?,
        val ascentM: Double?,
        val descentM: Double?,
        val slopeBins: List<AtlasCharacter.Bin>,
        val unknownGradeM: Double,
        val surfaces: List<String>,
        val networkRelevance: RouteNetworkRank.Relevance,
        val sentierLeads: Boolean,
        val footShare: Double?,
        val sentierM: Double,
        val cheminM: Double,
        val carriageM: Double,
        val restrictedM: Double,
        val detourM: Double?,
        val detourBeyondCap: Boolean,
        val durationSeconds: Double?,
        val durationKind: OutingFigures.Kind?,
        val durationFormulaFr: String?,
        /** Toujours faux : une durée d'itinéraire non couru n'est pas une mesure. */
        val durationIsMeasurement: Boolean,
        val history: AtlasActivity.History,
        val criteria: List<Criterion>,
        val missing: List<String>,
        val altitude: AtlasProvenance.Altitude,
        val pointsUnchanged: Boolean,
        val readable: Boolean,
    ) {
        init {
            require(!durationIsMeasurement)
            require(pointsUnchanged)
        }
    }

    data class Tradeoff(
        val leftId: String,
        val rightId: String,
        val dimensionFr: String,
        val textFr: String,
    )

    data class Refusal(val code: RefusalCode, val textFr: String, val blocking: Boolean)

    data class Costs(
        val geometryMs: Long,
        val reliefMs: Long,
        val selectionMs: Long,
        val historyMs: Long,
        val profileHits: Int,
        val profileMisses: Int,
        /** Les temps viennent de l'hôte qui exécute le test. Ce n'est pas un S21+. */
        val hostNoteFr: String,
    )

    data class Report(
        val decision: Decision,
        val chosenId: String?,
        val retainedIds: List<String>,
        val options: List<OptionReading>,
        val duplicates: List<Refusal>,
        val droppedIds: List<String>,
        val projection: Projection,
        val network: RouteNetworkRank.Report?,
        val tradeoffs: List<Tradeoff>,
        val refusals: List<Refusal>,
        val linesFr: List<String>,
        val historicalRecordingIds: List<String>,
        val costs: Costs,
        val writesJournal: Boolean,
        val geometryInvented: Boolean,
    ) {
        init {
            require(!writesJournal)
            require(!geometryInvented)
            require(chosenId == null || chosenId in retainedIds)
        }
    }

    /**
     * Ce que l'Experience peut afficher sans recalculer.
     * Les estimations restent distinctes des mesures. La géométrie d'origine n'est pas recopiée ici.
     */
    data class Experience(
        val decision: Decision,
        val chosenId: String?,
        val retainedIds: List<String>,
        val droppedIds: List<String>,
        val satisfied: List<Pair<String, List<Code>>>,
        val unsatisfied: List<Pair<String, List<Code>>>,
        val unknown: List<Pair<String, List<Code>>>,
        val tradeoffs: List<String>,
        val refusals: List<String>,
        val networkOrder: List<String>,
        val networkCase: RouteNetworkRank.Case?,
        val provenance: List<String>,
        val estimates: List<String>,
        val historicalRecordingIds: List<String>,
        val limits: List<String>,
        val writesJournal: Boolean,
        val geometryInvented: Boolean,
    )

    /** Profils déjà lus. Deux variantes de mêmes sommets et de même source ne sont pas recalculées. */
    class Memory {
        private val profiles = HashMap<String, AtlasSegmentEffort.Profile>()
        var profileHits: Int = 0
            private set
        var profileMisses: Int = 0
            private set

        internal fun profile(key: String, build: () -> AtlasSegmentEffort.Profile): AtlasSegmentEffort.Profile {
            val cached = profiles[key]
            if (cached != null) {
                profileHits += 1
                return cached
            }
            val built = build()
            profiles[key] = built
            profileMisses += 1
            return built
        }
    }

    private const val HOST_NOTE = "Temps mesuré sur l'hôte d'exécution du test. Ce n'est pas une mesure sur S21+."
    private const val LOOP_CLOSE_M = 30.0
    private const val GAP_M = 10.0

    fun project(intention: Intention): Projection {
        val limits = mutableListOf<Limit>()
        val used = mutableListOf<String>()
        val refused = mutableListOf<String>()
        val (travel, mode) = practiceOf(intention.discipline)
        used += when (travel) {
            TravelMode.BIKE -> "profil vélo déjà utilisé par BicycleRoutes"
            else -> "profil piéton, optimisation shortest, déjà envoyés par RouteMath.routeUrl"
        }
        val constraints = RouteMath.footConstraints(mode, travel)
        if (constraints.any { it.contains("\"importance\"") && it.contains("\"value\":6") }) {
            used += "prefer importance=6, contrainte déjà documentée. Ce n'est pas nature=sentier."
        }
        if (constraints.any { it.contains("\"banned\"") && it.contains("sentier") }) {
            used += "interdiction déjà envoyée de sentier, chemin et escalier pour la course ou le vélo sur route"
        }
        when (intention.surfaceWish) {
            SurfaceWish.PATHS -> if (constraints.none { it.contains("\"importance\"") }) {
                refused += "préférence de sentier ou de chemin"
                limits += Limit(
                    RefusalCode.PATHS,
                    "Cette pratique n'envoie pas de préférence de chemin. Le mode n'est pas changé pour en inventer une, et nature=sentier n'est pas un paramètre accepté.",
                    false,
                )
            } else {
                used += "la préférence de chemin reste la contrainte importance=6 déjà ouverte pour ce mode"
            }
            SurfaceWish.ROADS -> if (constraints.none { it.contains("sentier") && it.contains("banned") }) {
                refused += "préférence de route comme interdiction de sentier"
                limits += Limit(
                    RefusalCode.ROADS,
                    "Cette pratique n'interdit pas le sentier chez le fournisseur. Le mode n'est pas basculé en course route pour le faire.",
                    false,
                )
            }
            SurfaceWish.UNSPECIFIED -> Unit
        }
        if (!intention.technicalDifficulty.isNullOrBlank()) {
            refused += "difficulté technique « ${intention.technicalDifficulty.trim()} »"
            limits += Limit(
                RefusalCode.DIFFICULTY,
                "La difficulté technique n'est pas un paramètre fournisseur et n'est pas évaluée. Elle ne sera pas présentée comme satisfaite.",
                false,
            )
        }
        val ascent = intention.desiredAscentM
        if (ascent != null) {
            refused += "dénivelé comme contrainte de calcul"
            limits += Limit(
                RefusalCode.ASCENT,
                "Le dénivelé souhaité n'est pas envoyé au fournisseur. " +
                    if (intention.discipline == Discipline.HILLS && intention.shape == RouteShape.GENERATED_LOOP)
                        "Le service de boucles en côtes note seulement, après coup, s'il n'est pas atteint."
                    else
                        "Il sera comparé au relief des géométries reçues, lorsqu'une provenance d'altitude l'établit.",
                false,
            )
        }
        val distance = intention.distanceM
        val duration = intention.durationSeconds
        var requestDistance: Double? = null
        var requestDuration: Int? = null
        var blocks = false
        when {
            distance != null && duration != null -> {
                blocks = true
                limits += Limit(
                    RefusalCode.INTENTION_NOT_SEARCHABLE,
                    "Une demande existante choisit une distance ou une durée, pas les deux. Aucune recherche n'est lancée.",
                    true,
                )
            }
            distance == null && duration == null && intention.shape == RouteShape.GENERATED_LOOP -> {
                blocks = true
                limits += Limit(
                    RefusalCode.INTENTION_NOT_SEARCHABLE,
                    "Une boucle générée a besoin d'une distance ou d'une durée. Rien n'est tracé à la place.",
                    true,
                )
            }
            distance != null && intention.shape == RouteShape.GENERATED_LOOP -> {
                val cap = RouteMath.maxTargetDistanceM(travel)
                if (!distance.isFinite() || distance !in 500.0..cap) {
                    blocks = true
                    limits += Limit(
                        RefusalCode.DISTANCE,
                        "Distance hors de la plage déjà acceptée (0,5 à ${number(cap / 1000)} km). Aucune boucle n'est demandée.",
                        true,
                    )
                } else {
                    requestDistance = distance
                    used += "distance de boucle, lue par RouteMath.target"
                }
            }
            distance != null -> {
                limits += Limit(
                    RefusalCode.DISTANCE,
                    "Entre des étapes, la distance n'est pas un paramètre du calcul. Elle sera comparée aux géométries reçues.",
                    false,
                )
            }
            duration != null && intention.shape == RouteShape.GENERATED_LOOP -> {
                val paceOk = paceUsable(travel, intention)
                val cap = RouteMath.maxTargetDurationSeconds(travel)
                if (duration !in 60..cap || !paceOk) {
                    blocks = true
                    limits += Limit(
                        RefusalCode.DURATION,
                        "Une durée de boucle n'est envoyée qu'avec une allure ou une vitesse déjà acceptée. La règle de marche de 4 km/h n'est pas convertie en distance de recherche.",
                        true,
                    )
                } else {
                    requestDuration = duration
                    used += "durée de boucle traduite par l'allure déjà saisie, via RouteMath.target"
                }
            }
            duration != null -> {
                limits += Limit(
                    RefusalCode.DURATION,
                    "La durée n'est pas envoyée au calcul entre étapes. Elle sera comparée seulement si une estimation est justifiable.",
                    false,
                )
            }
        }
        if (intention.shape != RouteShape.GENERATED_LOOP && intention.waypoints.isEmpty()) {
            blocks = true
            limits += Limit(
                RefusalCode.INTENTION_NOT_SEARCHABLE,
                "Un parcours par étapes a besoin d'une arrivée. Aucune ligne droite n'est ajoutée.",
                true,
            )
        }
        if (!intention.origin.valid()) {
            blocks = true
            limits += Limit(RefusalCode.INTENTION_NOT_SEARCHABLE, "Départ invalide. Aucune géométrie de remplacement.", true)
        }
        val request = if (blocks) null else RouteRequest(
            origin = intention.origin,
            mode = mode,
            distanceM = requestDistance,
            durationSeconds = requestDuration,
            paceSecondsPerKm = if (travel == TravelMode.BIKE) null else intention.enteredPaceSecondsPerKm,
            desiredAscentM = if (intention.discipline == Discipline.HILLS && intention.shape == RouteShape.GENERATED_LOOP) ascent else null,
            seed = intention.seed,
            travel = travel,
            speedKmh = if (travel == TravelMode.BIKE) intention.enteredSpeedKmh else null,
            shape = intention.shape,
            waypoints = intention.waypoints,
        )
        return Projection(
            request = request,
            limits = limits,
            searchable = request != null,
            providerParamsUsed = used.distinct(),
            providerParamsRefused = refused.distinct(),
            maxProbes = RouteVariantSearch.MAX_PROBES,
            attemptPolicyFr = "Au plus ${RouteVariantSearch.MAX_PROBES} sondes par corridor, délai ${RouteVariantSearch.ATTEMPT_TIMEOUT_MS / 1000} s, budget ${RouteVariantSearch.BUDGET_MS / 1000} s. Pas de troisième clé, pas de second essai de la même URL.",
        )
    }

    fun assess(
        intention: Intention,
        offers: List<Offer>,
        facts: SearchFacts = SearchFacts(),
        memory: Memory = Memory(),
    ): Report {
        require(offers.map { it.id }.distinct().size == offers.size) { "Identifiants d'itinéraires non distincts." }
        val projection = project(intention)
        val hitsBefore = memory.profileHits
        val missesBefore = memory.profileMisses
        val geometryStarted = System.nanoTime()
        val measured = offers.associate { it.id to measure(it.route) }
        val geometryNs = System.nanoTime() - geometryStarted

        val reliefStarted = System.nanoTime()
        val prepared = offers.associate { offer ->
            offer.id to prepare(offer, memory)
        }
        val reliefNs = System.nanoTime() - reliefStarted

        val historyStarted = System.nanoTime()
        val activities = offers.associate { offer ->
            val prep = prepared.getValue(offer.id)
            offer.id to if (prep.profile == null) null else AtlasActivity.read(prep.profile, lens(intention))
        }
        val historyNs = System.nanoTime() - historyStarted

        val selectionStarted = System.nanoTime()
        val (travel, mode) = practiceOf(intention.discipline)
        val kept = mutableListOf<Offer>()
        val duplicates = mutableListOf<Refusal>()
        val droppedIds = mutableListOf<String>()
        for (offer in offers) {
            val prior = kept.firstOrNull { RouteVariantSearch.sameTrace(it.route, offer.route) }
            if (prior != null) {
                droppedIds += offer.id
                duplicates += Refusal(
                    RefusalCode.DUPLICATE,
                    "« ${offer.label} » suit le même tracé que « ${prior.label} » (écart au plus ${RouteVariantSearch.DUPLICATE_M.toInt()} m, ou sommets confondus). Ce n'est pas une autre variante.",
                    false,
                )
            } else {
                kept += offer
            }
        }
        val draft = kept.map { offer ->
            draft(
                offer,
                measured.getValue(offer.id),
                prepared.getValue(offer.id),
                activities[offer.id],
                intention,
                travel,
                mode,
            )
        }
        val networkOffers = kept.filter { offer ->
            val route = offer.route
            route.travel == travel && route.mode == mode && route.points.size >= 2 && route.points.all { it.valid() } &&
                route.segments.all { it.size >= 2 }
        }
        val network = if (networkOffers.isEmpty()) null else rankOf(networkOffers, travel, mode)
        val shortest = shortestSameCorridor(draft, network)
        val options = draft.map { option ->
            val detour = shortest?.let { option.measuredDistanceM - it }
            val cap = shortest?.let { maxOf(RouteNetworkRank.MAX_DETOUR_FLOOR_M, RouteNetworkRank.MAX_DETOUR_RATIO * it) }
            option.copy(
                detourM = detour,
                detourBeyondCap = detour != null && cap != null && detour > cap + 1.0,
            )
        }
        val refusals = mutableListOf<Refusal>()
        duplicates.forEach { refusals += it }
        projection.limits.forEach { refusals += Refusal(it.code, it.textFr, it.blocksSearch) }
        facts.discarded.forEach { refusals += Refusal(RefusalCode.VARIANT_DISCARDED, it, false) }
        val incomplete = incompleteOf(facts)
        if (incomplete != null) refusals += incomplete
        if (!facts.providerAvailable && offers.isEmpty()) {
            refusals += Refusal(RefusalCode.PROVIDER_UNAVAILABLE, "Fournisseur indisponible. Aucun itinéraire n'est inventé.", true)
        }
        val decision = decide(intention, options, network, offers, facts, projection, refusals)
        val tradeoffs = tradeoffs(options, decision)
        val lines = explain(intention, decision, options, network, tradeoffs, refusals, projection)
        val selectionNs = System.nanoTime() - selectionStarted
        val historyIds = options.flatMap { it.history.uses.map { use -> use.recordingId } }.distinct()
        return Report(
            decision = decision.kind,
            chosenId = decision.chosenId,
            retainedIds = options.map { it.id },
            options = options,
            duplicates = duplicates,
            droppedIds = droppedIds,
            projection = projection,
            network = network,
            tradeoffs = tradeoffs,
            refusals = refusals.distinctBy { it.code to it.textFr },
            linesFr = lines,
            historicalRecordingIds = historyIds,
            costs = Costs(
                geometryMs = geometryNs / 1_000_000,
                reliefMs = reliefNs / 1_000_000,
                selectionMs = selectionNs / 1_000_000,
                historyMs = historyNs / 1_000_000,
                profileHits = memory.profileHits - hitsBefore,
                profileMisses = memory.profileMisses - missesBefore,
                hostNoteFr = HOST_NOTE,
            ),
            writesJournal = false,
            geometryInvented = false,
        )
    }

    /** Lit un résultat de [RouteVariantSearch] sans ouvrir de sonde supplémentaire. */
    fun assessReceived(
        intention: Intention,
        outcome: RouteVariantSearch.Outcome,
        geometryOrigin: GeometryOrigin,
        elevationSource: String?,
        memory: Memory = Memory(),
    ): Report {
        val seen = HashSet<String>()
        val offers = outcome.kept.mapIndexed { index, kept ->
            var id = kept.route.id
            if (!seen.add(id)) id = "$id#$index"
            Offer(id, kept.label, if (id == kept.route.id) kept.route else kept.route.copy(id = id), elevationSource, geometryOrigin)
        }
        val stop = outcome.stop
        val facts = SearchFacts(
            providerAvailable = stop != RouteVariantSearch.Stop.INTERRUPTED || outcome.kept.isNotEmpty(),
            cancelled = stop == RouteVariantSearch.Stop.CANCELLED,
            interrupted = stop == RouteVariantSearch.Stop.INTERRUPTED || stop == RouteVariantSearch.Stop.BUDGET ||
                stop == RouteVariantSearch.Stop.UNSUPPORTED_CONSTRAINT,
            variantStop = stop,
            discarded = outcome.discarded.map { "${RouteVariantSearch.label(it.probe)} : ${it.reasonFr}" },
        )
        return assess(intention, offers, facts, memory)
    }

    fun experience(report: Report): Experience {
        fun codes(predicate: (Criterion) -> Boolean) = report.options.map { option ->
            option.id to option.criteria.filter(predicate).map { it.code }
        }
        return Experience(
            decision = report.decision,
            chosenId = report.chosenId,
            retainedIds = report.retainedIds,
            droppedIds = report.droppedIds,
            satisfied = codes { (it.asked || it.gates) && it.status == Status.MET },
            unsatisfied = codes { (it.asked || it.gates) && (it.status == Status.MISSED || it.status == Status.NOT_AVAILABLE) },
            unknown = codes { (it.asked || it.gates) && it.status == Status.UNKNOWN },
            tradeoffs = report.tradeoffs.map { it.textFr },
            refusals = report.refusals.map { it.textFr },
            networkOrder = report.network?.order.orEmpty(),
            networkCase = report.network?.case,
            provenance = report.options.map { "${it.id} : ${it.altitude.reasonFr} (${it.geometryOrigin.name})" },
            estimates = report.options.map { option ->
                val duration = option.durationSeconds?.let { "${it.toInt()} s estimées" } ?: "durée non estimée"
                "${option.id} : $duration. ${option.durationFormulaFr ?: "Pas une mesure."}"
            },
            historicalRecordingIds = report.historicalRecordingIds,
            limits = report.projection.limits.map { it.textFr },
            writesJournal = false,
            geometryInvented = false,
        )
    }

    private data class GeometryMeasure(val distanceM: Double, val gapM: Double, val closes: Boolean, val brokenEdge: Boolean)

    private data class Prep(
        val profile: AtlasSegmentEffort.Profile?,
        val portrait: AtlasCharacter.Portrait?,
        val altitude: AtlasProvenance.Altitude,
        val failureFr: String?,
    )

    private data class Decided(val kind: Decision, val chosenId: String?)

    private fun practiceOf(discipline: Discipline): Pair<TravelMode, RunMode> = when (discipline) {
        Discipline.ROAD_RUN -> TravelMode.RUN to RunMode.ROAD
        Discipline.TRAIL -> TravelMode.RUN to RunMode.TRAIL
        Discipline.HILLS -> TravelMode.RUN to RunMode.HILLS
        Discipline.WALK -> TravelMode.WALK to RunMode.EASY
        Discipline.BIKE -> TravelMode.BIKE to RunMode.EASY
    }

    private fun paceUsable(travel: TravelMode, intention: Intention): Boolean = when (travel) {
        TravelMode.BIKE -> intention.enteredSpeedKmh?.let { it.isFinite() && it in 3.0..60.0 } == true
        else -> intention.enteredPaceSecondsPerKm?.let { pace ->
            val range = PaceInput.range(travel)
            pace in range
        } == true
    }

    private fun lens(intention: Intention): AtlasActivity.Lens {
        val (travel, _) = practiceOf(intention.discipline)
        val outdoor = when (intention.discipline) {
            Discipline.ROAD_RUN -> OutdoorKind.RUN
            Discipline.TRAIL, Discipline.HILLS -> OutdoorKind.TRAIL
            Discipline.WALK -> OutdoorKind.WALK
            Discipline.BIKE -> OutdoorKind.BIKE
        }
        return AtlasActivity.Lens(
            travel = travel,
            outdoor = outdoor,
            enteredPaceSecondsPerKm = intention.enteredPaceSecondsPerKm,
            enteredSpeedKmh = intention.enteredSpeedKmh,
            evidence = intention.history,
        )
    }

    private fun measure(route: RunningRoute): GeometryMeasure {
        val legs = RouteMath.segments(route)
        var distance = 0.0
        var broken = false
        for (leg in legs) {
            for ((a, b) in leg.zipWithNext()) {
                val step = RouteMath.distance(a, b)
                distance += step
                if (step > OutingFigures.BROKEN_M) broken = true
            }
        }
        val gap = legs.zipWithNext().maxOfOrNull { (a, b) ->
            if (a.isEmpty() || b.isEmpty()) Double.POSITIVE_INFINITY else RouteMath.distance(a.last(), b.first())
        } ?: 0.0
        val closes = route.points.size >= 2 && RouteMath.distance(route.points.first(), route.points.last()) <= LOOP_CLOSE_M
        return GeometryMeasure(distance, gap, closes, broken)
    }

    private fun fingerprint(offer: Offer): String {
        val route = offer.route
        val builder = StringBuilder()
        builder.append(offer.elevationSource).append('|').append(route.points.size).append('|').append(route.segments.size).append('|')
        route.points.forEach { point ->
            builder.append((point.lat * 1e5).toLong()).append(',')
            builder.append((point.lon * 1e5).toLong()).append(',')
            builder.append(point.elevation?.let { (it * 10).toLong() } ?: "n").append(';')
        }
        route.segments.forEach { builder.append(it.size).append('.') }
        return builder.toString()
    }

    private fun prepare(offer: Offer, memory: Memory): Prep {
        val route = offer.route
        if (route.points.size !in 2..20_000 || route.points.any { !it.valid() }) {
            return Prep(null, null, AtlasProvenance.altitudeOf(emptyList()), "Géométrie illisible. Aucun point n'est ajouté.")
        }
        val source = offer.elevationSource?.trim()?.takeIf { it.isNotEmpty() }
        val altitude = AtlasProvenance.altitudeOf(listOfNotNull(source))
        return try {
            val profile = memory.profile(fingerprint(offer)) {
                val legs = RouteMath.segments(route)
                if (route.segments.isNotEmpty() && legs.flatten() != route.points) {
                    error("Les tronçons ne recomposent pas la trace.")
                }
                AtlasSegmentEffort.ofRoute(route, provenance = source)
            }
            val portrait = AtlasCharacter.portrait(offer.id, profile, route.terrain)
            Prep(profile, portrait, altitude, null)
        } catch (error: IllegalArgumentException) {
            Prep(null, null, altitude, error.message ?: "Lecture impossible. Aucune géométrie de remplacement.")
        }
    }

    private fun rankOf(offers: List<Offer>, travel: TravelMode, mode: RunMode): RouteNetworkRank.Report {
        val seen = HashSet<String>()
        val named = offers.map { offer ->
            var label = offer.label.ifBlank { offer.id }
            if (!seen.add(label)) label = "$label · ${offer.id}"
            label to RouteNetworkRank.Named(label, offer.route)
        }
        return RouteNetworkRank.rank(named.map { it.second }, travel, mode)
    }

    private fun shortestSameCorridor(options: List<OptionReading>, network: RouteNetworkRank.Report?): Double? {
        if (network == null || network.case == RouteNetworkRank.Case.NOT_SAME_CORRIDOR) return null
        if (options.isEmpty()) return null
        return options.minOf { it.measuredDistanceM }
    }

    private fun draft(
        offer: Offer,
        measure: GeometryMeasure,
        prep: Prep,
        activity: AtlasActivity.Report?,
        intention: Intention,
        travel: TravelMode,
        mode: RunMode,
    ): OptionReading {
        val route = offer.route
        val reading = if (route.points.size >= 2 && route.points.all { it.valid() }) {
            RouteNetworkRank.read(route, travel, mode)
        } else {
            null
        }
        val shares = reading?.shares
        val profile = prep.profile
        val ascent = profile?.ascentM
        val missing = mutableListOf<String>()
        prep.failureFr?.let { missing += it }
        if (prep.altitude.standing != AtlasProvenance.Standing.ESTABLISHED) {
            missing += prep.altitude.reasonFr
            if (route.ascentM != null) {
                missing += "Le dénivelé annoncé par l'itinéraire n'est pas repris : il n'a pas de provenance d'altitude. Le parcours n'est pas déclaré plat."
            }
        }
        if (profile?.ascentM == null && prep.failureFr == null) {
            missing += "Dénivelé non établi sur toute la géométrie."
        }
        val stated = route.distanceM
        if (measure.distanceM > 0.0 && stated.isFinite() && abs(stated - measure.distanceM) / measure.distanceM > 0.15) {
            missing += "La distance annoncée (${stated.toInt()} m) et la géométrie mesurée (${measure.distanceM.toInt()} m) divergent. La mesure de la géométrie est retenue."
        }
        if (route.terrain.isEmpty()) missing += "Nature de voie non fournie."
        val target = intention.distanceM
        val gap = if (target != null && target > 0.0) measure.distanceM - target else null
        val history = activity?.history ?: emptyHistory()
        val criteria = criteria(intention, offer, measure, reading, ascent, activity, history, travel, mode)
        return OptionReading(
            id = offer.id,
            label = offer.label,
            geometryOrigin = offer.geometryOrigin,
            measuredDistanceM = measure.distanceM,
            statedDistanceM = stated,
            distanceGapM = gap,
            ascentM = ascent,
            descentM = profile?.descentM,
            slopeBins = prep.portrait?.bins.orEmpty(),
            unknownGradeM = prep.portrait?.unknownGradeM ?: measure.distanceM,
            surfaces = prep.portrait?.surfaces.orEmpty(),
            networkRelevance = reading?.relevance ?: RouteNetworkRank.Relevance.NATURE_UNKNOWN,
            sentierLeads = reading?.sentierLeads == true,
            footShare = shares?.footShare,
            sentierM = shares?.sentierM ?: 0.0,
            cheminM = shares?.cheminM ?: 0.0,
            carriageM = shares?.carriageM ?: 0.0,
            restrictedM = shares?.restrictedM ?: 0.0,
            detourM = null,
            detourBeyondCap = false,
            durationSeconds = activity?.duration?.value,
            durationKind = activity?.duration?.kind,
            durationFormulaFr = activity?.duration?.formulaFr,
            durationIsMeasurement = false,
            history = history,
            criteria = criteria,
            missing = missing.distinct(),
            altitude = prep.altitude,
            pointsUnchanged = true,
            readable = profile != null,
        )
    }

    private fun emptyHistory() = AtlasActivity.History(
        examined = 0,
        accepted = 0,
        dates = emptyList(),
        uses = emptyList(),
        stableCapacity = false,
        limits = listOf(
            "Pas une VO2max.",
            "Aucune puissance cycliste n'est estimée.",
            "Pas une prédiction précise de performance.",
            "Aucune sortie historique n'a été fournie.",
        ),
    )

    private fun criteria(
        intention: Intention,
        offer: Offer,
        measure: GeometryMeasure,
        reading: RouteNetworkRank.Reading?,
        ascent: Double?,
        activity: AtlasActivity.Report?,
        history: AtlasActivity.History,
        travel: TravelMode,
        mode: RunMode,
    ): List<Criterion> {
        val out = mutableListOf<Criterion>()
        val route = offer.route
        val practiceOk = route.travel == travel && route.mode == mode
        out += Criterion(
            Code.PRACTICE,
            asked = true,
            gates = true,
            status = if (practiceOk) Status.MET else Status.MISSED,
            textFr = if (practiceOk) "Même pratique que l'intention." else "La géométrie n'est pas de la pratique demandée. Elle n'est pas reclassée.",
        )
        intention.distanceM?.let { target ->
            val gap = measure.distanceM - target
            val status = when {
                !measure.distanceM.isFinite() || measure.distanceM <= 0.0 -> Status.UNKNOWN
                abs(gap) / target <= intention.distanceTolerance -> Status.MET
                else -> Status.MISSED
            }
            out += Criterion(
                Code.DISTANCE,
                true,
                true,
                status,
                "Distance mesurée ${measure.distanceM.toInt()} m, cible ${target.toInt()} m, écart ${gap.toInt()} m (tolérance ±${(intention.distanceTolerance * 100).toInt()} %).",
            )
        }
        if (intention.durationSeconds != null) {
            val estimate = activity?.duration?.value
            val target = intention.durationSeconds.toDouble()
            val status = when {
                estimate == null -> Status.UNKNOWN
                abs(estimate - target) / target <= intention.durationTolerance -> Status.MET
                else -> Status.MISSED
            }
            out += Criterion(
                Code.DURATION,
                true,
                true,
                status,
                if (estimate == null) activity?.duration?.formulaFr ?: "Durée non estimée. Elle n'est pas remplacée par une mesure imaginaire."
                else "Durée estimée ${estimate.toInt()} s, cible ${intention.durationSeconds} s. Ce n'est pas un temps mesuré.",
            )
        }
        intention.desiredAscentM?.let { target ->
            val tolerance = maxOf(50.0, intention.ascentToleranceM, target * 0.20)
            val status = when {
                ascent == null -> Status.UNKNOWN
                abs(ascent - target) <= tolerance -> Status.MET
                else -> Status.MISSED
            }
            out += Criterion(
                Code.ASCENT,
                true,
                true,
                status,
                if (ascent == null) "Dénivelé inconnu. Le parcours n'est pas traité comme plat."
                else "Dénivelé ${ascent.toInt()} m, demandé ${target.toInt()} m, tolérance ${tolerance.toInt()} m.",
            )
        }
        if (intention.wantsMoreClimb) {
            val climbs = climbStatus(ascent, measure.distanceM)
            out += Criterion(Code.CLIMBS, true, true, climbs.first, climbs.second)
        }
        if (intention.surfaceWish == SurfaceWish.PATHS) {
            out += Criterion(Code.PATHS, true, true, pathsStatus(reading), pathsText(reading))
        }
        if (intention.surfaceWish == SurfaceWish.ROADS) {
            out += Criterion(Code.ROADS, true, true, roadsStatus(reading), roadsText(reading))
        }
        val restricted = (reading?.shares?.restrictedM ?: 0.0) > 0.0
        out += Criterion(
            Code.ACCESS,
            true,
            true,
            if (reading == null) Status.UNKNOWN else if (restricted) Status.MISSED else Status.MET,
            if (restricted) "Accès restreint indiqué sur ${reading!!.shares.restrictedM.toInt()} m. Le tracé n'est pas retenu et n'est pas raccourci."
            else "Aucun accès restreint indiqué. Ce n'est pas une preuve que le passage est libre.",
        )
        val loopAsked = intention.shape in setOf(RouteShape.GENERATED_LOOP, RouteShape.CIRCUIT, RouteShape.OUT_AND_BACK)
        if (loopAsked) {
            val closed = measure.closes
            out += Criterion(
                Code.LOOP,
                true,
                true,
                if (route.points.size < 2) Status.UNKNOWN else if (closed) Status.MET else Status.MISSED,
                if (closed) "La géométrie reçue revient à ${LOOP_CLOSE_M.toInt()} m du départ."
                else "La géométrie reçue ne revient pas au départ. Aucun segment droit n'est ajouté.",
            )
        }
        val gap = measure.gapM > GAP_M || measure.brokenEdge
        out += Criterion(
            Code.CONTINUITY,
            true,
            true,
            if (route.points.size < 2) Status.UNKNOWN else if (gap) Status.MISSED else Status.MET,
            if (measure.gapM > GAP_M) "Des étapes sont séparées de ${measure.gapM.toInt()} m. Aucune liaison n'est dessinée."
            else if (measure.brokenEdge) "Une corde dépasse ${OutingFigures.BROKEN_M.toInt()} m. Elle n'est pas déclarée parcourue."
            else "Les tronçons reçus se suivent.",
        )
        if (intention.preferUsual || intention.history.isNotEmpty()) {
            val accepted = history.accepted
            val status = when {
                !intention.preferUsual -> if (accepted > 0) Status.MET else Status.UNKNOWN
                accepted > 0 -> Status.MET
                history.examined == 0 -> Status.UNKNOWN
                else -> Status.MISSED
            }
            out += Criterion(
                Code.HISTORY,
                asked = intention.preferUsual,
                gates = intention.preferUsual,
                status = status,
                textFr = historyText(history),
            )
        }
        if (!intention.technicalDifficulty.isNullOrBlank()) {
            out += Criterion(
                Code.DIFFICULTY,
                true,
                gates = geographicAsks(intention) == 0,
                status = Status.NOT_AVAILABLE,
                textFr = "Difficulté « ${intention.technicalDifficulty.trim()} » non évaluée. Elle ne compte pas comme satisfaite.",
            )
        }
        return out
    }

    private fun geographicAsks(intention: Intention): Int {
        var count = 0
        if (intention.distanceM != null) count++
        if (intention.durationSeconds != null) count++
        if (intention.desiredAscentM != null) count++
        if (intention.wantsMoreClimb) count++
        if (intention.surfaceWish != SurfaceWish.UNSPECIFIED) count++
        if (intention.preferUsual) count++
        return count
    }

    private fun climbStatus(ascent: Double?, distanceM: Double): Pair<Status, String> {
        if (ascent == null || distanceM <= 0.0) {
            return Status.UNKNOWN to "On ne peut pas dire si la sortie est exigeante : le dénivelé n'est pas établi."
        }
        val ratio = ascent / distanceM
        return if (ratio >= 0.04) {
            Status.MET to "Dénivelé positif ${ascent.toInt()} m sur ${distanceM.toInt()} m. Ce n'est pas une difficulté technique."
        } else {
            Status.MISSED to "Dénivelé positif ${ascent.toInt()} m, sans part suffisante pour répondre à une demande de montée. Aucun relief n'est ajouté."
        }
    }

    /** Même lecture des parts que [RouteNetworkRank], sans réordonner les variantes. */
    private fun shareRelevance(shares: RouteNetworkRank.Shares): RouteNetworkRank.Relevance {
        if (shares.footShare == null) return RouteNetworkRank.Relevance.NATURE_UNKNOWN
        val buckets = listOf(
            RouteNetworkRank.Relevance.SENTIER_LEADING to shares.sentierM,
            RouteNetworkRank.Relevance.CHEMIN_LEADING to shares.cheminM,
            RouteNetworkRank.Relevance.UNSPECIFIED_FOOT_LEADING to shares.unspecifiedFootM,
            RouteNetworkRank.Relevance.CARRIAGE_LEADING to shares.carriageM,
            RouteNetworkRank.Relevance.GRAVEL_LEADING to shares.gravelM,
            RouteNetworkRank.Relevance.STEPS_LEADING to shares.stepsM,
            RouteNetworkRank.Relevance.OTHER_LEADING to shares.otherM,
        )
        val top = buckets.maxOf { it.second }
        val leaders = buckets.filter { it.second == top && top > 0.0 }
        val single = if (leaders.size == 1) leaders.single().first else RouteNetworkRank.Relevance.TIED
        val paths = shares.sentierM + shares.cheminM + shares.unspecifiedFootM
        if (single == RouteNetworkRank.Relevance.CARRIAGE_LEADING && paths > shares.carriageM) {
            return RouteNetworkRank.Relevance.PATHS_BEFORE_CARRIAGE
        }
        return single
    }

    private fun pathsStatus(reading: RouteNetworkRank.Reading?): Status {
        if (reading == null) return Status.UNKNOWN
        val shares = reading.shares
        if (shares.restrictedM > 0.0) return Status.MISSED
        return when (shareRelevance(shares)) {
            RouteNetworkRank.Relevance.SENTIER_LEADING,
            RouteNetworkRank.Relevance.CHEMIN_LEADING,
            RouteNetworkRank.Relevance.PATHS_BEFORE_CARRIAGE,
            -> Status.MET
            RouteNetworkRank.Relevance.UNSPECIFIED_FOOT_LEADING,
            RouteNetworkRank.Relevance.NATURE_UNKNOWN,
            RouteNetworkRank.Relevance.TIED,
            -> Status.UNKNOWN
            else -> Status.MISSED
        }
    }

    private fun pathsText(reading: RouteNetworkRank.Reading?): String {
        if (reading == null) return "Nature de voie illisible."
        val shares = reading.shares
        val practice = if (reading.relevance == RouteNetworkRank.Relevance.NOT_THIS_QUESTION) {
            " Le classement de réseau de cette pratique ne départage pas le sentier. Les parts reçues sont seulement lues."
        } else {
            ""
        }
        return when (pathsStatus(reading)) {
            Status.MET -> "Chemin ou sentier démontré (sentier ${shares.sentierM.toInt()} m, chemin ${shares.cheminM.toInt()} m). Ce n'est pas un sentier continu.$practice"
            Status.UNKNOWN -> "La préférence de chemin n'est pas démontrée : nature insuffisante ou non départagée.$practice"
            Status.MISSED -> if (shares.restrictedM > 0.0) {
                "Accès restreint indiqué sur ${shares.restrictedM.toInt()} m. Un chemin soumis à restriction n'est pas retenu."
            } else {
                "La nature la plus longue n'est pas un chemin ou un sentier (voirie ${shares.carriageM.toInt()} m).$practice"
            }
            Status.NOT_AVAILABLE -> "Préférence de chemin non disponible."
        }
    }

    private fun roadsStatus(reading: RouteNetworkRank.Reading?): Status {
        if (reading == null) return Status.UNKNOWN
        if (reading.shares.footShare == null) return Status.UNKNOWN
        return if (shareRelevance(reading.shares) == RouteNetworkRank.Relevance.CARRIAGE_LEADING) Status.MET else Status.MISSED
    }

    private fun roadsText(reading: RouteNetworkRank.Reading?): String =
        if (roadsStatus(reading) == Status.MET) "La nature la plus longue est une route carrossable. Ce n'est pas un avis de sécurité."
        else "La préférence de route n'est pas démontrée sur cette géométrie."

    private fun historyText(history: AtlasActivity.History): String {
        val dates = if (history.dates.isEmpty()) "sans date" else history.dates.joinToString(", ")
        val stable = if (history.stableCapacity) "Au moins deux sorties comparables." else "Une seule sortie, ou aucune, ne prouve pas une capacité stable."
        return "${history.accepted} sortie(s) retenue(s) sur ${history.examined} examinées ($dates). $stable ${history.limits.joinToString(" ")}"
    }

    private fun fits(option: OptionReading): Boolean =
        structural(option) && option.criteria.filter { it.gates }.all { it.status == Status.MET }

    private fun structural(option: OptionReading): Boolean {
        if (!option.readable) return false
        val structural = setOf(Code.ACCESS, Code.LOOP, Code.CONTINUITY, Code.PRACTICE)
        return option.criteria.filter { it.code in structural && it.gates }.all { it.status == Status.MET }
    }

    private fun incompleteOf(facts: SearchFacts): Refusal? = when {
        facts.cancelled || facts.variantStop == RouteVariantSearch.Stop.CANCELLED ->
            Refusal(RefusalCode.CANCELLED, "Opération annulée. Les géométries déjà reçues sont lues, aucune n'est complétée.", true)
        facts.interrupted || facts.variantStop == RouteVariantSearch.Stop.INTERRUPTED || facts.variantStop == RouteVariantSearch.Stop.BUDGET ->
            Refusal(
                RefusalCode.INTERRUPTED,
                "Recherche interrompue ou budget atteint. La politique existante s'arrête (${RouteVariantSearch.MAX_PROBES} sondes, ${RouteVariantSearch.BUDGET_MS / 1000} s). Aucune autre requête n'est ouverte ici.",
                true,
            )
        facts.variantStop == RouteVariantSearch.Stop.UNSUPPORTED_CONSTRAINT ->
            Refusal(RefusalCode.INTERRUPTED, "Contrainte non prise en charge. Aucune autre clé n'est essayée.", true)
        facts.variantStop == RouteVariantSearch.Stop.NO_PLAN ->
            Refusal(RefusalCode.INTENTION_NOT_SEARCHABLE, "Aucune demande fournisseur n'a été formée.", true)
        else -> null
    }

    private fun decide(
        intention: Intention,
        options: List<OptionReading>,
        network: RouteNetworkRank.Report?,
        offers: List<Offer>,
        facts: SearchFacts,
        projection: Projection,
        refusals: MutableList<Refusal>,
    ): Decided {
        if (offers.isEmpty()) {
            val code = when {
                !facts.providerAvailable -> RefusalCode.PROVIDER_UNAVAILABLE
                facts.cancelled -> RefusalCode.CANCELLED
                facts.interrupted -> RefusalCode.INTERRUPTED
                !projection.searchable -> RefusalCode.INTENTION_NOT_SEARCHABLE
                else -> RefusalCode.NONE_RECEIVED
            }
            if (refusals.none { it.code == code }) {
                refusals += Refusal(code, "Aucun des itinéraires réellement calculés n'est disponible. Rien n'est tracé à la place.", true)
            }
            return Decided(Decision.REFUSED, null)
        }
        if (facts.cancelled || facts.interrupted || incompleteOf(facts)?.blocking == true) {
            return Decided(Decision.INCOMPLETE, null)
        }
        if (offers.size > 1 && options.size == 1) {
            return Decided(Decision.IDENTICAL, null)
        }
        if (options.size > 1 && network?.case == RouteNetworkRank.Case.NOT_SAME_CORRIDOR) {
            refusals += Refusal(
                RefusalCode.NOT_ALTERNATIVES,
                "Ces itinéraires ne relient pas les mêmes extrémités. Aucun n'est choisi à la place de l'autre.",
                true,
            )
            return Decided(Decision.NOT_COMPARABLE, null)
        }
        if (options.size > 1 && network?.case == RouteNetworkRank.Case.IDENTICAL) {
            refusals += Refusal(RefusalCode.IDENTICAL, "Les géométries reçues décrivent le même tracé. Il n'y a pas deux choix.", true)
            return Decided(Decision.IDENTICAL, null)
        }
        val fitting = options.filter(::fits)
        if (geographicAsks(intention) == 0 && intention.technicalDifficulty.isNullOrBlank()) {
            val sound = options.filter { structural(it) }
            if (sound.isEmpty()) {
                refusals += refusalFor(options)
                return Decided(Decision.REFUSED, null)
            }
            return if (options.size == 1) Decided(Decision.DESCRIBED, null) else Decided(Decision.SEVERAL, null)
        }
        when (fitting.size) {
            0 -> {
                refusals += refusalFor(options)
                return Decided(Decision.REFUSED, null)
            }
            1 -> return Decided(Decision.CHOSEN, fitting.single().id)
            else -> return Decided(Decision.SEVERAL, null)
        }
    }

    private fun refusalFor(options: List<OptionReading>): Refusal {
        val order = listOf(
            Code.DISTANCE, Code.DURATION, Code.ASCENT, Code.CLIMBS, Code.PATHS, Code.ROADS,
            Code.ACCESS, Code.LOOP, Code.CONTINUITY, Code.HISTORY, Code.PRACTICE, Code.DIFFICULTY,
        )
        val failed = order.mapNotNull { code ->
            val rows = options.mapNotNull { option -> option.criteria.firstOrNull { it.code == code && it.gates } }
            if (rows.isEmpty() || rows.any { it.status == Status.MET }) null
            else code to rows
        }
        val (code, rows) = failed.firstOrNull() ?: return Refusal(
            RefusalCode.NONE_RECEIVED,
            "Aucun des itinéraires réellement calculés ne satisfait suffisamment cette demande. " +
                options.joinToString(" ") { option ->
                    val miss = option.criteria.firstOrNull { it.gates && it.status != Status.MET }
                    "« ${option.label} » : ${miss?.textFr ?: "illisible"}."
                },
            true,
        )
        val refusal = when (code) {
            Code.DISTANCE -> RefusalCode.DISTANCE
            Code.DURATION -> RefusalCode.DURATION
            Code.ASCENT -> RefusalCode.ASCENT
            Code.CLIMBS -> RefusalCode.CLIMBS
            Code.PATHS -> RefusalCode.PATHS
            Code.ROADS -> RefusalCode.ROADS
            Code.ACCESS -> RefusalCode.ACCESS
            Code.LOOP -> RefusalCode.LOOP
            Code.CONTINUITY -> RefusalCode.CONTINUITY
            Code.HISTORY -> RefusalCode.HISTORY
            Code.PRACTICE -> RefusalCode.PRACTICE
            Code.DIFFICULTY -> RefusalCode.DIFFICULTY
        }
        val detail = rows.first().textFr
        val unknown = rows.all { it.status == Status.UNKNOWN || it.status == Status.NOT_AVAILABLE }
        val lead = if (unknown) "La contrainte ne peut pas être vérifiée sur les itinéraires reçus."
        else "Aucun des itinéraires réellement calculés ne satisfait suffisamment cette demande."
        return Refusal(refusal, "$lead $detail", true)
    }

    private fun tradeoffs(options: List<OptionReading>, decision: Decided): List<Tradeoff> {
        val focus = when (decision.kind) {
            Decision.CHOSEN -> {
                val chosen = options.first { it.id == decision.chosenId }
                listOf(chosen) + options.filter { it.id != chosen.id }.take(3)
            }
            Decision.SEVERAL -> options.filter(::fits).ifEmpty { options }.take(4)
            else -> options.take(3)
        }
        val out = mutableListOf<Tradeoff>()
        for (i in focus.indices) {
            for (j in i + 1 until focus.size) {
                val left = focus[i]
                val right = focus[j]
                val distance = "« ${left.label} » ${left.measuredDistanceM.toInt()} m, « ${right.label} » ${right.measuredDistanceM.toInt()} m."
                out += Tradeoff(left.id, right.id, "Distance", distance)
                val ascent = when {
                    left.ascentM != null && right.ascentM != null ->
                        "Dénivelé ${left.ascentM.toInt()} m contre ${right.ascentM.toInt()} m."
                    else -> "Dénivelé non comparé : au moins un relief n'est pas établi. La valeur connue n'est pas recopiée."
                }
                out += Tradeoff(left.id, right.id, "Dénivelé", "« ${left.label} » / « ${right.label} » : $ascent")
                out += Tradeoff(
                    left.id,
                    right.id,
                    "Voie",
                    "« ${left.label} » : sentier ${left.sentierM.toInt()} m, chemin ${left.cheminM.toInt()} m, voirie ${left.carriageM.toInt()} m. " +
                        "« ${right.label} » : sentier ${right.sentierM.toInt()} m, chemin ${right.cheminM.toInt()} m, voirie ${right.carriageM.toInt()} m.",
                )
                if (left.detourM != null && right.detourM != null) {
                    val beyond = listOf(left, right).filter { it.detourBeyondCap }.joinToString { "« ${it.label} »" }
                    val note = if (beyond.isBlank()) "Les deux restent sous le plafond de détour déjà utilisé par le classement de réseau."
                    else "$beyond dépasse le plafond de détour du classement de réseau et n'est pas mis devant par ce classement."
                    out += Tradeoff(left.id, right.id, "Détour", note)
                }
            }
        }
        return out
    }

    private fun explain(
        intention: Intention,
        decision: Decided,
        options: List<OptionReading>,
        network: RouteNetworkRank.Report?,
        tradeoffs: List<Tradeoff>,
        refusals: List<Refusal>,
        projection: Projection,
    ): List<String> {
        val lines = mutableListOf<String>()
        lines += when (decision.kind) {
            Decision.CHOSEN -> {
                val chosen = options.first { it.id == decision.chosenId }
                "« ${chosen.label} » est retenu : c'est le seul itinéraire reçu qui répond aux critères exprimables."
            }
            Decision.SEVERAL ->
                "Plusieurs itinéraires reçus répondent aux critères exprimables. Aucun score unique ne les départage."
            Decision.DESCRIBED ->
                "Les itinéraires reçus sont décrits. Aucun critère de sélection n'a été demandé."
            Decision.REFUSED ->
                "Aucun des itinéraires réellement calculés ne satisfait suffisamment cette demande."
            Decision.NOT_COMPARABLE ->
                "Ces géométries ne sont pas des variantes du même parcours. Aucune n'est choisie à la place de l'autre."
            Decision.IDENTICAL ->
                "Les réponses décrivent le même tracé. Elles ne comptent pas comme deux variantes."
            Decision.INCOMPLETE ->
                "La recherche n'est pas allée à son terme. Seules les géométries déjà reçues sont lues."
        }
        if (decision.kind == Decision.CHOSEN && network != null && network.order.isNotEmpty()) {
            val chosen = options.first { it.id == decision.chosenId }
            val first = network.order.first()
            if (first != chosen.label && !first.startsWith(chosen.label)) {
                lines += "Le classement de réseau met « $first » devant (${network.case.name}). L'intention retient « ${chosen.label} » pour un autre critère. Les deux lectures restent ; l'une ne remplace pas l'autre."
            } else {
                lines += "Le classement de réseau existant place aussi « ${chosen.label} » devant (${network.case.name}). Ce n'est pas un second ordre."
            }
        }
        if (decision.kind == Decision.SEVERAL && network != null) {
            lines += "Ordre de réseau déjà calculé : ${network.order.joinToString(" · ")} (${network.case.name}). Il n'est pas réécrit."
        }
        projection.limits.forEach { lines += it.textFr }
        refusals.filter { it.blocking && it.code != RefusalCode.DUPLICATE }.forEach { lines += it.textFr }
        tradeoffs.filter { it.dimensionFr == "Dénivelé" || it.dimensionFr == "Détour" }.take(6).forEach { lines += it.textFr }
        if (intention.history.isNotEmpty()) {
            lines += "Les sorties historiques ne deviennent ni une VO2max, ni une puissance, ni une heure d'arrivée."
        }
        if (options.size == 1 && decision.kind != Decision.IDENTICAL) {
            lines += "Une seule géométrie reçue. L'absence d'une autre ne prouve pas qu'un sentier parallèle existe."
        }
        lines += "Aucune géométrie n'a été créée. Ce choix n'écrit pas le journal."
        lines += projection.attemptPolicyFr
        return lines.distinct()
    }
}
