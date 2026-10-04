package com.programmesport

import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class PlannerState(
    val loading: Boolean = false,
    val progress: String? = null,
    val error: String? = null,
    val notice: String? = null,
    val elapsedSeconds: Int = 0,
    val canRetry: Boolean = false,
    val places: List<PlaceResult> = emptyList(),
    val routes: List<RunningRoute> = emptyList(),
    val selected: RunningRoute? = null,
    val attempts: List<RouteAttempt> = emptyList(),
    val segments: List<RouteSegmentResult> = emptyList(),
)

/** Owned by the screen's model. No journal or activity is written by a search. */
class RouteController(private val scope: CoroutineScope, private val service: RouteService) {
    constructor(
        scope: CoroutineScope,
        cache: File,
    ) : this(
        scope,
        MapHttp(File(cache, "map-responses")).let { http -> RouteService { http.text(it) } },
    )

    private val mutableState = MutableStateFlow(PlannerState())
    val state = mutableState.asStateFlow()
    private var job: Job? = null
    private var generation = 0L
    private var retryAction: (() -> Unit)? = null
    private var lastRequest: RouteRequest? = null

    private fun stop() {
        generation++
        job?.cancel()
        job = null
    }

    fun invalidate() {
        stop()
        retryAction = null
        lastRequest = null
        mutableState.value = PlannerState()
    }

    fun select(route: RunningRoute) {
        mutableState.update { s ->
            s.routes.firstOrNull { it.id == route.id }?.let { s.copy(selected = it) } ?: s
        }
    }

    fun selectSegment(index:Int) {
        mutableState.update { s -> s.segments.firstOrNull { it.index==index }?.route?.let { s.copy(selected=it) } ?: s }
    }

    fun showImported(routes: List<RunningRoute>) {
        invalidate()
        mutableState.value = PlannerState(routes = routes, selected = routes.firstOrNull())
    }

    fun showSaved(route: RunningRoute) = showImported(listOf(route))

    private fun update(token: Long, change: (PlannerState) -> PlannerState) {
        if (token == generation) mutableState.update(change)
    }

    private fun results(token: Long, routes: List<RunningRoute>, request: RouteRequest) =
        update(token) { s ->
            val merged = if(request.shape!=RouteShape.GENERATED_LOOP) routes else RouteCollection.merge(s.routes, routes, request)
            s.copy(
                routes = merged,
                selected = merged.firstOrNull { it.id == s.selected?.id } ?: merged.firstOrNull(),
            )
        }

    private fun execute(action: suspend (Long) -> Unit) {
        stop()
        val token = generation
        mutableState.update {
            it.copy(
                loading = true,
                error = null,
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
        retryAction = { search(query, venue,around,autocomplete) }
        execute { token ->
            update(token) { it.copy(places = emptyList(), progress = "Recherche du lieu…") }
            val found = service.search(query, venue,around,autocomplete)
            update(token) {
                it.copy(
                    places = found,
                    error =
                        if (found.isEmpty())
                            "Aucun lieu trouvé. Précisez le nom et la commune, ou choisissez le point sur la carte."
                        else null,
                )
            }
        }
    }

    fun nearbyVenues(origin: GeoPoint) {
        retryAction = { nearbyVenues(origin) }
        execute { token ->
            update(token) { it.copy(places = emptyList(), progress = "Recherche de stades et salles dans un rayon de 5 km…") }
            val found = service.nearbyVenues(origin) { places ->
                update(token) { it.copy(places = places, notice = "Lieux recensés par l’IGN : accès et surface à vérifier sur place.") }
            }
            update(token) { it.copy(places = found,
                error = if (found.isEmpty()) "Aucun équipement sportif trouvé dans les résultats à moins de 5 km. Déplacez le départ ou choisissez un lieu sur la carte." else null) }
        }
    }

    fun calculate(request: RouteRequest) {
        val keepPrevious = lastRequest?.copy(seed = request.seed) == request
        lastRequest = request
        retryAction = { calculate(request) }
        execute { token ->
            val previous = if (keepPrevious) state.value.routes else emptyList()
            var latest: List<RunningRoute> = emptyList()
            update(token) {
                it.copy(
                    routes = if (keepPrevious) it.routes else emptyList(),
                    selected = if (keepPrevious) it.selected else null,
                    places = emptyList(),
                    segments = emptyList(),
                    attempts =
                        (0 until if (request.venue == null && request.shape==RouteShape.GENERATED_LOOP) 5 else 1).map { index ->
                            RouteAttempt(index, RouteAttemptStatus.WAITING)
                        },
                )
            }
            val routes =
                service.compute(
                    request,
                    onRoutes = {
                        latest = it
                        results(token, it, request)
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
            results(token, routes, request)
        }
    }

    fun retry() {
        if (!state.value.loading && state.value.canRetry) retryAction?.invoke()
    }

    fun cancel() {
        if (!state.value.loading) return
        stop()
        mutableState.update {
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
