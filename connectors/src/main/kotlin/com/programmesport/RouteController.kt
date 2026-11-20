package com.programmesport

import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class RouteProposalKind { STORED, RETAINED, PARTIAL, CURRENT }

/** Controller-owned RAM proof. Old controls cannot act on a replacement operation, even with identical inputs. */
class RouteOperation internal constructor(val kind:Kind) {
    enum class Kind { IDLE, PLACES, CALCULATION, IMPORT }
}

data class PlannerState(
    val loading: Boolean = false,
    val progress: String? = null,
    val error: String? = null,
    val failureCode: RouteFailureCode? = null,
    val notice: String? = null,
    val elapsedSeconds: Int = 0,
    val canRetry: Boolean = false,
    val places: List<PlaceResult> = emptyList(),
    val routes: List<RunningRoute> = emptyList(),
    val selected: RunningRoute? = null,
    val attempts: List<RouteAttempt> = emptyList(),
    val segments: List<RouteSegmentResult> = emptyList(),
    val alternativesRemoved: Int = 0,
    val requestActive: Boolean = false,
    val currentRouteIds: Set<String> = emptySet(),
    val operation:RouteOperation?=null,
    /** Part de rues nouvelles (0.0..1.0) par identifiant de parcours, en mémoire seulement. */
    val noveltyReadings: Map<String, Double> = emptyMap(),
) {
    fun kind(route: RunningRoute): RouteProposalKind = when {
        route.id in currentRouteIds -> RouteProposalKind.CURRENT
        segments.any { it.route?.id == route.id } -> RouteProposalKind.PARTIAL
        requestActive -> RouteProposalKind.RETAINED
        else -> RouteProposalKind.STORED
    }
}

/** Owned by the screen's model. No journal or activity is written by a search. */
class RouteController(private val scope: CoroutineScope, private val service: RouteService) {
    constructor(
        scope: CoroutineScope,
        cache: File,
    ) : this(
        scope,
        MapHttp(File(cache, "map-responses")).let { http -> RouteService(get = { http.text(it) }, variantGet = { http.text(it, retryTransient = false) }) },
    )

    // Publication and invalidation share one boundary, including the proposal arrival metadata.
    private val publicationBoundary = Any()
    private val mutableState = MutableStateFlow(PlannerState())
    val state = mutableState.asStateFlow()
    /** Cause lisible du dernier échec de la recherche mondiale (Photon), pour l'écran de recherche. */
    val searchFailureFr: String? get() = service.lastSearchFailureFr
    private val atlasDesk = AtlasRun.Desk()
    private val mutableAtlas = MutableStateFlow<AtlasRun.Publication?>(null)
    /** Lecture Atlas de la dernière demande encore valable. Null tant qu'aucune intention n'a été posée. */
    val atlasPublication = mutableAtlas.asStateFlow()
    private var pendingAtlas: Long? = null
    private var job: Job? = null
    private var generation = 0L
    private var retryAction: (() -> Unit)? = null
    /**
     * Option « Nouveauté » de la session (mémoire seulement, jamais stockée) : 0.0 = « Mes classiques »,
     * valeur actuelle de l'application ; > 0 = « Découvrir ». Lue à chaque calcul.
     */
    @Volatile var noveltyPreference: Double = 0.0
        set(value) { field = value.takeIf { it.isFinite() }?.coerceIn(0.0, 1.0) ?: 0.0 }
    /** Préférence réellement appliquée au calcul en cours (0.0 sans historique exploitable). */
    @Volatile private var appliedNovelty: Double = 0.0
    /** Fournit l'index des traces déjà parcourues, hors du fil principal. Null : pas d'historique. */
    @Volatile var noveltyHistory: (suspend () -> NoveltyIndex?)? = null
    private var lastRequest: RouteRequest? = null
    // Arrival order is independent of the ranking used to display the proposals.
    private val alternativeOrder = linkedSetOf<String>()
    private val alternativeNames = mutableMapOf<String, String>()
    private var alternativeNumber = 0L
    /** Vrai seulement après un toucher sur un parcours déjà reçu. Une recherche ne l'invente pas. */
    private var explicitSelection = false
    private val currentRequestRoutes = hashSetOf<String>()

    private fun clearAlternatives() {
        alternativeOrder.clear(); alternativeNames.clear(); alternativeNumber = 0L; currentRequestRoutes.clear()
    }

    companion object { const val MAX_ALTERNATIVES = 12 }

    private fun stop(): Unit = synchronized(publicationBoundary) {
        generation++
        job?.cancel()
        job = null
    }

    fun invalidate():Unit=synchronized(publicationBoundary) {invalidate(mutableState.value.operation)}
    fun isCurrent(expected:RouteOperation?):Boolean=synchronized(publicationBoundary) {mutableState.value.operation===expected}
    fun invalidate(expected:RouteOperation?): Unit = synchronized(publicationBoundary) {
        if(mutableState.value.operation!==expected)return@synchronized
        stop()
        pendingAtlas=null
        mutableAtlas.value?.id?.let {atlasDesk.abandon(it)}
        mutableAtlas.value=null
        retryAction = null
        lastRequest = null
        clearAlternatives()
        explicitSelection = false
        mutate { PlannerState(operation=RouteOperation(RouteOperation.Kind.IDLE)) }
    }

    fun plannedRequest(): RouteRequest? = synchronized(publicationBoundary) {
        lastRequest?.takeIf { request ->
            mutableState.value.selected?.let { selected -> selected.mode==request.mode && selected.id in currentRequestRoutes && RouteFreshness.publishable(selected,
                RouteFreshness.Request(request.origin, request.waypoints, request.shape, request.travel)) != null } == true
        }?.let {it.copy(waypoints=it.waypoints.toList())}
    }

    /** Intent proof before selecting a candidate; a retained previous selection is not a request proof. */
    fun requestFor(expected:RouteOperation?):RouteRequest?=synchronized(publicationBoundary) {
        lastRequest?.takeIf {mutableState.value.operation===expected && expected?.kind==RouteOperation.Kind.CALCULATION}
            ?.let {it.copy(waypoints=it.waypoints.toList())}
    }

    /** G49 reads the selected immutable route off main; a stale read cannot replace current selection. */
    suspend fun selectedPlanReading(): Pair<RunningRoute, com.programmesport.outing.OutdoorUse.Plan>? {
        val route = synchronized(publicationBoundary) { mutableState.value.selected } ?: return null
        val reading = withContext(Dispatchers.Default) { com.programmesport.outing.OutdoorUse.plan(route) }
        return synchronized(publicationBoundary) { (route to reading).takeIf { mutableState.value.selected == route } }
    }

    fun select(route:RunningRoute)=select(route,state.value.operation)
    fun select(route:RunningRoute,expected:RouteOperation?) {
        mutate { s ->
            if(s.operation!==expected)return@mutate s
            s.routes.firstOrNull {it==route}?.let {explicitSelection=true;s.copy(selected=it)} ?: s
        }
    }
    fun selectSegment(index:Int)=selectSegment(index,state.value.operation,state.value.segments.firstOrNull {it.index==index}?.route)
    fun selectSegment(index:Int,expected:RouteOperation?,expectedRoute:RunningRoute?) {
        mutate {s ->
            if(s.operation!==expected || expectedRoute==null)return@mutate s
            s.segments.firstOrNull {it.index==index && it.route==expectedRoute}?.route?.let {
                explicitSelection=true;s.copy(selected=it)
            } ?: s
        }
    }

    fun showImported(routes: List<RunningRoute>): Unit = synchronized(publicationBoundary) {
        invalidate()
        explicitSelection = true
        mutate { PlannerState(routes = routes, selected = routes.firstOrNull(),operation=RouteOperation(RouteOperation.Kind.IMPORT)) }
    }

    fun showSaved(route: RunningRoute) = showImported(listOf(route))

    /** Lieux proposés par l'Assistant : ils s'affichent dans la liste du planificateur, un toucher les choisit comme départ. */
    fun showPlaces(places: List<PlaceResult>): Unit = synchronized(publicationBoundary) {
        if (places.isEmpty()) return
        invalidate()
        mutate { it.copy(places = places, loading = false, error = null, operation = RouteOperation(RouteOperation.Kind.IMPORT)) }
    }

    /** Saved-head loading shares the existing cancellation/publication owner. Callback runs
     * on the supplied scope (Android ViewModel Main), only for the accepted generation. */
    fun loadSaved(read: suspend () -> RunningRoute, loaded: (RunningRoute) -> Unit = {}) {
        loadImported(read = { listOf(read()) }, loaded = { loaded(it.single()) })
    }

    /** File reads share the planner's cancellation owner. An invalidation or a newer read
     * retires both their geometry and their completion callback, including slow providers. */
    fun loadImported(read: suspend () -> List<RunningRoute>, loaded: (List<RunningRoute>) -> Unit = {}): Unit = synchronized(publicationBoundary) {
        invalidate()
        explicitSelection = true
        execute(RouteOperation.Kind.IMPORT) { token ->
            val routes = withContext(Dispatchers.IO) { read() }
            update(token) {
                loaded(routes)
                PlannerState(loading = true, routes = routes, selected = routes.firstOrNull(),operation=it.operation)
            }
        }
    }

    private fun mutate(change: (PlannerState) -> PlannerState): Unit = synchronized(publicationBoundary) {
        mutableState.value = change(mutableState.value)
    }

    private fun update(token: Long, change: (PlannerState) -> PlannerState): Unit = synchronized(publicationBoundary) {
        if (token == generation) {
            val next = change(mutableState.value)
            // A callback may itself retire the request; do not overwrite that decision.
            if (token == generation) mutableState.value = next
        }
    }

    private fun analysisChoice(): String? {
        val publication = mutableAtlas.value ?: return null
        val id = publication.selectedId ?: return null
        return id.takeIf {
            !explicitSelection && publication.finished && publication.phase == AtlasRun.Phase.PUBLISHED
        }
    }

    private fun results(token: Long, routes: List<RunningRoute>, request: RouteRequest, published: MutableSet<String>, previous: RunningRoute? = null) =
        update(token) { s ->
            val current = RouteFreshness.Request(request.origin, request.waypoints, request.shape, request.travel)
            require(routes.all { route ->
                route.mode==request.mode && (RouteFreshness.publishable(route, current) != null ||
                    s.segments.any { segment ->
                        // A failed itinerary may publish its successful legs, each against its
                        // own current endpoints. Never relabel a leg as the complete itinerary.
                        val points = RouteItinerary.points(request)
                        segment.status == RouteSegmentStatus.READY && segment.route == route &&
                            segment.index in 0 until points.lastIndex &&
                            RouteFreshness.publishable(route, RouteFreshness.Request(
                                points[segment.index],
                                listOf(RouteWaypoint("arrival", segment.to, points[segment.index + 1])),
                                RouteShape.POINT_TO_POINT, request.travel,
                            )) != null
                    })
            }) {
                "Le résultat ne correspond plus au départ, aux étapes ou au mode demandés. Aucun ancien tracé n’est publié."
            }
            val merged = if(request.shape!=RouteShape.GENERATED_LOOP) routes else
                RouteCollection.merge(s.routes.filter { it.id in currentRequestRoutes }, routes, request)
            val retained = (s.selected?.takeIf { explicitSelection } ?: previous)?.takeIf(RouteMath::valid)
            val currentLimit = MAX_ALTERNATIVES - if (retained != null && merged.none { it.id == retained.id }) 1 else 0
            val bounded = if (request.shape == RouteShape.GENERATED_LOOP) {
                routes.filter { published.add(it.id) }.forEach { incoming ->
                    merged.firstOrNull { it.id == incoming.id || RouteCollection.samePath(it, incoming) }
                        ?.let {
                            if (alternativeOrder.add(it.id)) alternativeNames[it.id] = "Boucle ${++alternativeNumber}"
                        }
                }
                alternativeOrder.retainAll(merged.map { it.id }.toSet())
                while (alternativeOrder.size > currentLimit) alternativeOrder.remove(
                    alternativeOrder.firstOrNull { it != retained?.id } ?: alternativeOrder.first())
                alternativeNames.keys.retainAll(alternativeOrder)
                merged.filter { it.id in alternativeOrder }.map { it.copy(name = alternativeNames[it.id] ?: it.name) }
                    .let { named ->
                        // « Découvrir » : la fusion trie par écart de distance ; avec des lectures de nouveauté, le tri
                        // stable par score (écart + nouveauté) reprend la main. « Mes classiques » : rien ne change.
                        val preference = appliedNovelty
                        if (preference <= 0.0 || s.noveltyReadings.isEmpty()) named
                        else {
                            val target = RouteItinerary.target(request) ?: 0.0
                            named.sortedBy { RouteNovelty.score(preference, it.distanceM, target, s.noveltyReadings[it.id] ?: 0.0) }
                        }
                    }
            } else merged
            // A previous explicit choice stays a separate, honestly identified proposal.
            // Partial legs remain inspectable, but never silently replace that choice.
            val available = (bounded + listOfNotNull(retained)).distinctBy { it.id }
            currentRequestRoutes.addAll(routes.map { it.id })
            currentRequestRoutes.retainAll(available.map { it.id }.toSet())
            s.copy(
                currentRouteIds = available.filter { it.id in currentRequestRoutes && RouteFreshness.publishable(it, current) != null }.map { it.id }.toSet(),
                routes = available,
                selected = (if (explicitSelection) available.firstOrNull { it.id == s.selected?.id } else null)
                    ?: previous?.let { old -> available.firstOrNull { it.id == old.id } }
                    ?: bounded.firstOrNull { it.id == analysisChoice() }
                    ?: bounded.firstOrNull { it.id == s.selected?.id }
                    ?: bounded.firstOrNull(),
                alternativesRemoved = s.alternativesRemoved + merged.size - bounded.size,
            )
        }

    private fun execute(kind:RouteOperation.Kind,action: suspend (Long) -> Unit): Unit = synchronized(publicationBoundary) {
        stop()
        val token = generation
        mutate {
            it.copy(
                loading = true,
                operation=RouteOperation(kind),
                error = null,
                failureCode = null,
                notice = null,
                elapsedSeconds = 0,
                canRetry = false,
            )
        }
        job = scope.launch {
            val started = System.nanoTime()
            val ticker = launch {
                while (isActive) {
                    delay(1000)
                    update(token) {
                        it.copy(
                            elapsedSeconds = ((System.nanoTime() - started) / 1_000_000_000).toInt()
                        )
                    }
                }
            }
            try {
                action(token)
                update(token) { it.copy(canRetry = retryAction != null) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                update(token) {
                    it.copy(
                        failureCode = when(e) {
                            is RouteFailure, is MapServiceUnavailable, is IOException -> RouteFailure.codeOf(e)
                            else -> null
                        },
                        error =
                            when (e) {
                                is MapServiceUnavailable -> e.message
                                is SocketTimeoutException ->
                                    "Le service de carte n’a pas répondu à temps. Vous pouvez réessayer."
                                is IOException ->
                                    "Carte indisponible : vérifiez la connexion puis réessayez. Votre séance est conservée."
                                else ->
                                    e.message?.take(220) ?: "Demande cartographique non effectuée"
                            },
                        canRetry = retryAction != null,
                    )
                }
            } finally {
                ticker.cancel()
                update(token) {
                    it.copy(
                        loading = false,
                        progress = null,
                        attempts =
                            it.attempts.map { a ->
                                if (
                                    a.status in
                                        setOf(
                                            RouteAttemptStatus.RUNNING,
                                            RouteAttemptStatus.WAITING,
                                        )
                                )
                                    a.copy(status = RouteAttemptStatus.NOT_TRIED)
                                else a
                            },
                    )
                }
            }
        }
    }

    fun search(query: String, venue: Boolean,around:GeoPoint?=null,autocomplete:Boolean=false) {
        if (query.isBlank()) {
            synchronized(publicationBoundary) {
                stop()
                retryAction = null
                mutableState.value = mutableState.value.copy(
                    loading = false,
                    places = emptyList(),
                    error = "Recherche vide : aucun lieu n'est proposé.",
                    operation=RouteOperation(RouteOperation.Kind.PLACES),
                    progress = null,
                    notice = null,
                    canRetry = false,
                )
            }
            return
        }
        synchronized(publicationBoundary) {
            retryAction = { search(query, venue,around,autocomplete) }
            // Retire displayed hits synchronously: scope.launch may not start until a later frame.
            // During that interval no previous query may masquerade as the newly requested places.
            mutate { it.copy(places = emptyList(), progress = "Recherche du lieu…") }
            execute(RouteOperation.Kind.PLACES) { token ->
                val decision = try {
                    val found = service.search(query, venue, around, autocomplete)
                    PlaceGate.admit(query, offlineIndexPresent = false, onlineResponseReceived = true, found) {
                        it.label.isNotBlank() && it.point.valid()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IllegalArgumentException) {
                    if (e.message?.startsWith("Précise") == true) throw e
                    PlaceGate.admit(query, offlineIndexPresent = false, onlineResponseReceived = false, emptyList<PlaceResult>()) { false }
                } catch (_: Exception) {
                    PlaceGate.admit(query, offlineIndexPresent = false, onlineResponseReceived = false, emptyList<PlaceResult>()) { false }
                }
                update(token) {
                    it.copy(places = decision.places, error = decision.noticeFr, notice = null)
                }
            }
        }
    }

    fun nearbyVenues(origin: GeoPoint): Unit = synchronized(publicationBoundary) {
        retryAction = { nearbyVenues(origin) }
        mutate { it.copy(places = emptyList(), progress = "Recherche de stades et salles dans un rayon de 5 km…") }
        execute(RouteOperation.Kind.PLACES) { token ->
            val found = service.nearbyVenues(origin) { places ->
                update(token) { it.copy(places = places, notice = "Lieux recensés par l’IGN : accès et surface à vérifier sur place.") }
            }
            update(token) { it.copy(places = found,
                error = if (found.isEmpty()) "Aucun équipement sportif trouvé dans les résultats à moins de 5 km. Déplacez le départ ou choisissez un lieu sur la carte." else null) }
        }
    }

    /**
     * [noveltyPreference] : valeur propre à CE calcul (l'assistant, par exemple) ; null = le choix de la
     * session ([RouteController.noveltyPreference], « Mes classiques » par défaut).
     */
    fun calculate(request:RouteRequest, noveltyPreference: Double? = null)=
        calculateFrozen(request.copy(waypoints=request.waypoints.toList()), noveltyPreference?.takeIf { it.isFinite() }?.coerceIn(0.0, 1.0))
    private fun calculateFrozen(request: RouteRequest, novelty: Double? = null): Unit = synchronized(publicationBoundary) {
        val chosenNovelty = novelty ?: noveltyPreference
        val atlasId = pendingAtlas
        pendingAtlas = null
        if (atlasId == null) atlasDesk.current()?.id?.let { atlasDesk.abandon(it)?.let { publication -> mutableAtlas.value = publication } }
        val keepPrevious = lastRequest?.copy(seed = request.seed) == request
        val retained = mutableState.value.selected?.takeIf(RouteMath::valid)
        if (!keepPrevious) {
            clearAlternatives()
            explicitSelection = explicitSelection && mutableState.value.selected?.let(RouteMath::valid) == true
        }
        lastRequest = request
        retryAction = { calculate(request, novelty) }
        mutate {
                it.copy(
                    requestActive = true,
                    currentRouteIds = if (keepPrevious) it.currentRouteIds else emptySet(),
                    routes = if (keepPrevious) it.routes else listOfNotNull(retained),
                    alternativesRemoved = if (keepPrevious) it.alternativesRemoved else 0,
                    noveltyReadings = if (keepPrevious) it.noveltyReadings else emptyMap(),
                    selected = retained,
                    places = emptyList(),
                    segments = emptyList(),
                    attempts =
                        (0 until if (request.venue == null && request.shape==RouteShape.GENERATED_LOOP) 5 else 1).map { index ->
                            RouteAttempt(index, RouteAttemptStatus.WAITING)
                        },
                )
            }
        execute(RouteOperation.Kind.CALCULATION) { token ->
            val previous = if (keepPrevious) state.value.routes else emptyList()
            val published = hashSetOf<String>()
            var latest: List<RunningRoute> = emptyList()
            val preference = chosenNovelty
            // Lecture seule de l'historique, hors du fil principal ; un échec ne bloque pas le calcul.
            val history = if (preference > 0.0) {
                try { noveltyHistory?.invoke() } catch (c: CancellationException) { throw c } catch (_: Exception) { null }
            } else null
            appliedNovelty = if (history != null) preference else 0.0
            val routes =
                try {
                    service.compute(
                        request,
                        noveltyPreference = if (history != null) preference else 0.0,
                        noveltyHistory = history,
                        onNovelty = { readings ->
                            update(token) { s ->
                                s.copy(noveltyReadings = s.noveltyReadings + readings.associate { it.routeId to it.newShare })
                            }
                        },
                        onRoutes = {
                            latest = it
                            try {
                                results(token, it, request, published, retained.takeUnless { keepPrevious })
                            } catch (rejected: IllegalArgumentException) {
                                if (atlasId != null) {
                                    val failed = atlasDesk.receive(atlasId, AtlasRun.Reply.failed(rejected))
                                    if (failed.accepted) publishAtlas(token, failed.publication)
                                }
                                throw rejected
                            }
                            if (atlasId != null) {
                                val mid = atlasDesk.receive(atlasId, AtlasRun.Reply(routes = it, partial = true))
                                if (mid.accepted) publishAtlas(token, mid.publication)
                            }
                        },
                        progress = { label -> update(token) { it.copy(progress = label) } },
                        onNotice = { label -> update(token) { it.copy(notice = label) } },
                        onSegments = { segments -> update(token) { it.copy(segments=segments) } },
                        onAttempt = { attempt ->
                            val candidate = latest.firstOrNull {
                                it.name == "Boucle ${attempt.index + 1}"
                            }
                            val outcome =
                                if (
                                    attempt.status == RouteAttemptStatus.FOUND &&
                                        candidate != null &&
                                        previous.any { RouteCollection.samePath(it, candidate) }
                                )
                                    attempt.copy(
                                        status = RouteAttemptStatus.DUPLICATE,
                                        detail = "Déjà présent parmi les propositions conservées.",
                                    )
                                else attempt
                            update(token) { s ->
                                s.copy(
                                    attempts =
                                        s.attempts.map {
                                            if (it.index == outcome.index) outcome else it
                                        }
                                )
                            }
                        },
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (atlasId != null) {
                        val failed = atlasDesk.receive(atlasId, AtlasRun.Reply.failed(e, latest))
                        if (failed.accepted) publishAtlas(token, failed.publication)
                    }
                    throw e
                }
            if (atlasId != null) {
                val done = atlasDesk.receive(
                    atlasId,
                    AtlasRun.Reply(routes = routes, stop = RouteVariantSearch.Stop.COMPLETE),
                )
                if (done.accepted) publishAtlas(token, done.publication)
            }
            results(token, routes, request, published)
        }
    }

    /**
     * Intention sportive, puis la recherche déjà portée par [calculate].
     * Aucune sonde n'est ajoutée. Une réponse dont la demande a été remplacée n'est pas publiée.
     */
    fun inquire(
        intention: AtlasChoice.Intention,
        geometryOrigin: AtlasChoice.GeometryOrigin = AtlasChoice.GeometryOrigin.RECEIVED_GEOMETRY,
        elevationSource: String? = null,
    ): Long = synchronized(publicationBoundary) {
        val frozen=intention.copy(waypoints=intention.waypoints.toList(),history=intention.history.toList())
        val opened = atlasDesk.open(frozen, geometryOrigin, elevationSource)
        mutableAtlas.value = opened
        val request = opened.projection.request
        if (!opened.projection.searchable || request == null) {
            pendingAtlas = null
            stop();retryAction=null;lastRequest=null;clearAlternatives()
            mutate {it.copy(loading=false,progress=null,canRetry=false,requestActive=true,currentRouteIds=emptySet(),
                segments=emptyList(),attempts=emptyList(),operation=RouteOperation(RouteOperation.Kind.IDLE),
                notice=opened.projection.limits.filter{it.blocksSearch}.joinToString(" "){it.textFr}.ifBlank {
                    "Cette demande ne permet pas un calcul complet ; les tracés conservés restent distincts."})}
            opened.id
        } else {
            pendingAtlas = opened.id
            calculate(request)
            retryAction = { inquire(frozen, geometryOrigin, elevationSource) }
            opened.id
        }
    }

    private fun publishAtlas(token: Long, publication: AtlasRun.Publication): Unit = synchronized(publicationBoundary) {
        if (token == generation) mutableAtlas.value = publication
    }

    fun retry()=retry(state.value.operation)
    fun retry(expected:RouteOperation?):Unit=synchronized(publicationBoundary) {
        if(mutableState.value.operation===expected && !state.value.loading && state.value.canRetry)retryAction?.invoke()
    }

    /** Leaving a place lookup retires its destination, results and retry together,
     * while keeping the route already selected by the user. */
    fun dismissPlaces()=dismissPlaces(state.value.operation)
    fun dismissPlaces(expected:RouteOperation?): Unit = synchronized(publicationBoundary) {
        if(mutableState.value.operation!==expected || expected?.kind!=RouteOperation.Kind.PLACES)return@synchronized
        if (mutableState.value.loading) cancel(expected) else stop()
        retryAction = null
        mutate {
            it.copy(places = emptyList(), error = null, failureCode = null,
                notice = null, canRetry = false)
        }
    }

    fun cancel()=cancel(state.value.operation)
    fun cancel(expected:RouteOperation?): Unit = synchronized(publicationBoundary) {
        if(mutableState.value.operation!==expected || !state.value.loading)return@synchronized
        val atlasId = mutableAtlas.value?.id
        stop()
        if (atlasId != null) atlasDesk.cancel(atlasId)?.let { mutableAtlas.value = it }
        mutate {
            it.copy(
                loading = false,
                progress = null,
                canRetry = retryAction != null,
                notice =
                    if (it.routes.isEmpty()) "Recherche arrêtée."
                    else if (it.routes.size == 1)
                        "Recherche arrêtée. Le parcours déjà calculé reste disponible."
                    else
                        "Recherche arrêtée. Les ${it.routes.size} parcours déjà calculés restent disponibles.",
                attempts =
                    it.attempts.map { a ->
                        if (
                            a.status in
                                setOf(RouteAttemptStatus.RUNNING, RouteAttemptStatus.WAITING)
                        )
                            a.copy(status = RouteAttemptStatus.NOT_TRIED)
                        else a
                    },
            )
        }
    }
}
