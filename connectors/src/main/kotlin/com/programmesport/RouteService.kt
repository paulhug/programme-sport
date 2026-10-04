package com.programmesport

import java.io.File
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.math.abs
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class MapServiceUnavailable(message: String) : java.io.IOException(message)

/** One computation was aborted. Other orientations may still be usable. */
class MapCandidateInterrupted(message: String) : java.io.IOException(message)

/** No account, GPS or health payloads. Calls are made only by a planner user action. */
class MapHttp(
    private val directory: File,
    private val callTimeoutMillis: Long = 75_000,
    private val minimumIntervalMillis: Long = 1000,
    private val open: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
) {
    private val gate = Mutex()
    private var lastCall = 0L

    companion object {
        const val USER_AGENT =
            "ProgrammeSport/0.5.0 (com.programmesport.adaptive; personal Android training app)"
    }

    suspend fun text(url: String, ttlSeconds: Long = 86400, cacheResponse: Boolean = true): String = gate.withLock {
        withContext(Dispatchers.IO) {
            val target = MapNetworkPolicy.url(url)
            if(cacheResponse)directory.mkdirs()
            val name =
                MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString("") {
                    "%02x".format(it)
                }
            val cache = File(directory, name)
            if (
                cacheResponse && cache.isFile &&
                    System.currentTimeMillis() - cache.lastModified() < ttlSeconds * 1000
            )
                return@withContext cache.inputStream().use {
                    InputLimits.utf8(InputLimits.read(it, InputLimits.NETWORK_BYTES))
                }
            val pause = minimumIntervalMillis.coerceAtLeast(200) - (System.nanoTime() / 1_000_000 - lastCall)
            if (pause > 0) delay(pause)
            lastCall = System.nanoTime() / 1_000_000
            val connection = open(target)
            val text =
                withTimeoutOrNull(callTimeoutMillis) { read(connection) }
                    ?: throw SocketTimeoutException("Map request exceeded its total deadline")
            coroutineContext.ensureActive()
            if(cacheResponse)MapDiskCache(directory, 32L * 1024 * 1024, 512).write(cache, text.toByteArray())
            text
        }
    }

    // HttpURLConnection reads are blocking. Suspending the caller separately lets cancellation
    // release the request gate immediately. Socket cleanup stays off the Android main thread.
    private suspend fun read(connection: HttpURLConnection): String =
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation {
                Dispatchers.IO.dispatch(EmptyCoroutineContext) {
                    runCatching { connection.disconnect() }
                }
            }
            Dispatchers.IO.dispatch(EmptyCoroutineContext) {
                fun checkActive() {
                    if (!continuation.isActive) throw CancellationException()
                }
                val result = runCatching {
                    checkActive()
                    connection.connectTimeout = 15000
                    connection.readTimeout =
                        if (connection.url.host == "brouter.de") 60000 else 25000
                    connection.instanceFollowRedirects = false
                    connection.setRequestProperty("User-Agent", USER_AGENT)
                    connection.setRequestProperty("Accept", "application/json")
                    val status = connection.responseCode
                    when (status) {
                        200 -> Unit
                        429 ->
                            throw MapServiceUnavailable(
                                "Le service cartographique reçoit trop de demandes. Réessayez plus tard."
                            )
                        in 500..599,
                        408 ->
                            throw MapServiceUnavailable(
                                "Le service cartographique est temporairement indisponible. Réessayez plus tard."
                            )
                        else -> {
                            // BRouter also uses HTTP 400 when its computation watchdog stops a
                            // request.
                            val detail =
                                if (status == 400)
                                    connection.errorStream
                                        ?.use {
                                            val out = java.io.ByteArrayOutputStream()
                                            val buffer = ByteArray(512)
                                            while (out.size() < 4096) {
                                                checkActive()
                                                val n =
                                                    it.read(
                                                        buffer,
                                                        0,
                                                        minOf(buffer.size, 4096 - out.size()),
                                                    )
                                                if (n < 0) break
                                                out.write(buffer, 0, n)
                                            }
                                            out.toByteArray().decodeToString()
                                        }
                                        .orEmpty()
                                else ""
                            if (
                                detail.contains("thread-priority-watchdog") ||
                                    detail.contains("operation killed")
                            )
                                throw MapCandidateInterrupted(
                                    "Le service vélo a interrompu cette tentative de calcul. Réessayez plus tard si aucune autre boucle n’aboutit."
                                )
                            error(
                                "Le service cartographique n’a pas pu calculer cette demande ($status)."
                            )
                        }
                    }
                    val bytes =
                        connection.inputStream.use { stream ->
                            val out = java.io.ByteArrayOutputStream()
                            val buffer = ByteArray(8192)
                            while (true) {
                                checkActive()
                                val n = stream.read(buffer)
                                if (n < 0) break
                                require(out.size() + n <= 4_000_000)
                                out.write(buffer, 0, n)
                            }
                            out.toByteArray()
                        }
                    checkActive()
                    InputLimits.utf8(bytes)
                }
                runCatching { connection.disconnect() }
                continuation.resumeWith(result)
            }
        }
}

class RouteService(private val get: suspend (String) -> String) {
    suspend fun search(query: String, placesOnly: Boolean = false,around:GeoPoint?=null,autocomplete:Boolean=false): List<PlaceResult> {
        require(query.trim().length in 3..200) { "Précisez une adresse ou un lieu et sa commune" }
        require(around==null || around.valid())
        if(autocomplete) {
            val params=linkedMapOf("text" to query.trim(),"type" to if(placesOnly)"PositionOfInterest" else "PositionOfInterest,StreetAddress","maximumResponses" to "15")
            around?.let { params["lonlat"]="${it.lon},${it.lat}" }
            return RouteGeography.completion(get("https://data.geopf.fr/geocodage/completion/?"+RouteMath.query(params)))
        }
        val params =
            linkedMapOf(
                "q" to query.trim(),
                "limit" to "15",
                "index" to if (placesOnly) "poi" else "address,poi",
                "autocomplete" to "0",
            )
        around?.let { params["lat"]=it.lat.toString();params["lon"]=it.lon.toString() }
        return RouteGeography.disambiguate(RouteMath.parsePlaces(
            get("https://data.geopf.fr/geocodage/search?" + RouteMath.query(params))
        ))
    }

    /** Nearby named sports facilities, never a certified or measured shuttle track. */
    suspend fun nearbyVenues(origin: GeoPoint, publish: (List<PlaceResult>) -> Unit = {}): List<PlaceResult> {
        require(origin.valid()) { "Choisissez un départ valide" }
        val found = mutableListOf<PlaceResult>()
        for ((query, category) in listOf("stade" to "stade", "sport" to "complexe sportif couvert")) {
            val params = linkedMapOf("q" to query, "index" to "poi", "category" to category,
                "lat" to origin.lat.toString(), "lon" to origin.lon.toString(), "limit" to "10", "autocomplete" to "0")
            found += RouteMath.parsePlaces(get("https://data.geopf.fr/geocodage/search?" + RouteMath.query(params)))
                .filter { RouteMath.distance(origin, it.point) <= 5000.0 }
            publish(found.distinctBy { it.label to it.point }.sortedBy { RouteMath.distance(origin, it.point) }.take(20))
        }
        return found.distinctBy { it.label to it.point }.sortedBy { RouteMath.distance(origin, it.point) }.take(20)
    }

    suspend fun compute(
        request: RouteRequest,
        onRoutes: (List<RunningRoute>) -> Unit = {},
        progress: (String) -> Unit = {},
        onNotice: (String) -> Unit = {},
        onAttempt: (RouteAttempt) -> Unit = {},
    ): List<RunningRoute> {
        require(request.origin.valid()) { "Choisissez le point de départ" }
        RouteMath.pace(request)
        require(
            request.travel == TravelMode.RUN ||
                request.mode !in setOf(RunMode.INTERVALS, RunMode.SHUTTLE)
        ) {
            "Le terrain de fractionné et le Luc Léger appartiennent au mode Course"
        }
        val venue = request.venue
        if (venue != null) {
            onAttempt(RouteAttempt(0, RouteAttemptStatus.RUNNING))
            require(venue.valid() && RouteMath.distance(request.origin, venue) in 50.0..20000.0) {
                "Choisissez un terrain situé entre 50 m et 20 km du départ"
            }
            progress("Calcul de l’accès piéton au terrain…")
            val route =
                RouteMath.parseRoute(
                    get(
                        RouteMath.routeUrl(
                            listOf(request.origin, venue, request.origin),
                            RunMode.EASY,
                            request.travel,
                        )
                    ),
                    request,
                    System.currentTimeMillis(),
                )
            return listOf(
                    route.copy(
                        notes =
                            route.notes +
                                "Ce trajet couvre l’accès au terrain et le retour ; les répétitions sur place n’y sont pas incluses."
                    )
                )
                .also {
                    currentCoroutineContext().ensureActive()
                    onRoutes(it)
                    onAttempt(RouteAttempt(0, RouteAttemptStatus.FOUND))
                }
        }
        if(request.shape!=RouteShape.GENERATED_LOOP) {
            val stops=RouteItinerary.points(request)
            onAttempt(RouteAttempt(0,RouteAttemptStatus.RUNNING))
            progress("Calcul des étapes dans l’ordre choisi…")
            var route=RouteMath.parseRoute(get(RouteMath.routeUrl(stops,request.mode,request.travel)),request,System.currentTimeMillis())
            try { route=withElevation(route) } catch(e:Exception) {
                if(e is CancellationException)throw e
                route=route.copy(notes=route.notes+"Profil altimétrique indisponible ; le tracé calculé est conservé.")
            }
            currentCoroutineContext().ensureActive()
            return listOf(route).also { onRoutes(it);onAttempt(RouteAttempt(0,RouteAttemptStatus.FOUND)) }
        }
        val target = RouteMath.target(request)
        val result = mutableListOf<RunningRoute>()
        var lastError: Exception? = null
        var interruptedCandidates = 0
        var serviceFailure: java.io.IOException? = null
        fun optionalFailure(error: Exception) {
            if (error is CancellationException) throw error
            if (error is MapCandidateInterrupted) {
                interruptedCandidates++
                lastError = error
            } else if (error is java.io.IOException) {
                serviceFailure = error
            }
        }
        for (variant in 0..4) {
            currentCoroutineContext().ensureActive()
            progress("Recherche du parcours ${variant+1} sur 5…")
            onAttempt(RouteAttempt(variant, RouteAttemptStatus.RUNNING))
            try {
                suspend fun compute(scale: Double): RunningRoute =
                    RouteMath.parseRoute(
                        get(
                            RouteMath.routeUrl(
                                RouteMath.waypoints(
                                    request.origin,
                                    target,
                                    request.seed,
                                    variant,
                                    scale,
                                ),
                                request.mode,
                                request.travel,
                            )
                        ),
                        request,
                        System.currentTimeMillis(),
                    )
                var route = compute(1.0)
                if (abs(route.distanceM - target) / target > .08) {
                    try {
                        val adjusted = compute((target / route.distanceM).coerceIn(.45, 1.65))
                        if (abs(adjusted.distanceM - target) < abs(route.distanceM - target))
                            route = adjusted
                    } catch (e: Exception) {
                        optionalFailure(e)
                    }
                }
                // The service route, never the triangle used to request it, is retained.
                if (request.mode == RunMode.HILLS) {
                    try {
                        serviceFailure?.let { throw it }
                        route = withElevation(route)
                    } catch (e: Exception) {
                        optionalFailure(e)
                        route =
                            route.copy(
                                notes = route.notes + "Dénivelé indisponible pour ce parcours."
                            )
                    }
                    if (
                        request.desiredAscentM != null &&
                            (route.ascentM == null || route.ascentM!! < request.desiredAscentM!!)
                    )
                        route =
                            route.copy(
                                notes =
                                    route.notes +
                                        "Le dénivelé demandé n’est pas confirmé ou n’est pas atteint."
                            )
                }
                route = route.copy(name = "Boucle ${variant+1}")
                if (result.none { similar(it, route) }) {
                    result += route
                    currentCoroutineContext().ensureActive()
                    onRoutes(sorted(result, request.mode, target))
                    onAttempt(RouteAttempt(variant, RouteAttemptStatus.FOUND))
                } else {
                    onAttempt(
                        RouteAttempt(
                            variant,
                            RouteAttemptStatus.DUPLICATE,
                            "Tracé identique à une autre proposition de cette recherche.",
                        )
                    )
                }
                if (serviceFailure != null) break
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (e is MapCandidateInterrupted) {
                    onAttempt(
                        RouteAttempt(
                            variant,
                            RouteAttemptStatus.INTERRUPTED,
                            "Cette tentative a été interrompue par le service vélo.",
                        )
                    )
                    // BRouter's watchdog stops one computation, not necessarily every direction.
                    // Keep the fixed five-orientation budget; never retry this candidate in a loop.
                    lastError = e
                    interruptedCandidates++
                    onNotice(
                        "Une tentative a été interrompue par le service vélo. La recherche continue dans les autres orientations."
                    )
                    continue
                }
                if (e is java.io.IOException || e.message?.contains("trop de demandes") == true) {
                    onAttempt(
                        RouteAttempt(
                            variant,
                            RouteAttemptStatus.INTERRUPTED,
                            "Le réseau ou le service n’a pas terminé ce calcul.",
                        )
                    )
                    serviceFailure = e as? java.io.IOException ?: java.io.IOException(e.message, e)
                    break
                }
                lastError = e
                onAttempt(
                    RouteAttempt(
                        variant,
                        RouteAttemptStatus.REJECTED,
                        e.message?.takeUnless { it.startsWith("Failed requirement") }?.take(180)
                            ?: "Aucun tracé compatible reçu pour cette orientation.",
                    )
                )
            }
        }
        if (result.isEmpty()) {
            serviceFailure?.let { throw it }
            throw IllegalStateException(
                lastError?.message
                    ?: "Aucune boucle trouvée autour de ce départ. Essayez une autre distance ou un point proche d’un chemin."
            )
        }
        if (serviceFailure != null) {
            for (i in result.indices) result[i] =
                result[i].copy(
                    notes =
                        result[i].notes +
                            "La recherche des autres boucles a été interrompue par le réseau ou le service. Ce tracé déjà calculé reste disponible."
                )
            onNotice(
                "Recherche incomplète : le réseau ou le service a interrompu le calcul. Les parcours déjà obtenus restent disponibles ; vous pouvez réessayer."
            )
        } else if (interruptedCandidates > 0) {
            val detail =
                if (interruptedCandidates == 1) "Une tentative interrompue"
                else "$interruptedCandidates tentatives interrompues"
            onNotice(
                "$detail par le service vélo. Les parcours valides sont conservés ; vous pouvez réessayer les mêmes paramètres."
            )
        }
        return sorted(result, request.mode, target).also {
            currentCoroutineContext().ensureActive()
            onRoutes(it)
        }
    }

    private fun sorted(
        result: List<RunningRoute>,
        mode: RunMode,
        target: Double,
    ): List<RunningRoute> =
        when (mode) {
            RunMode.HILLS ->
                result.sortedWith(
                    compareBy<RunningRoute> { it.ascentM == null }
                        .thenByDescending { it.ascentM ?: 0.0 }
                        .thenBy { abs(it.distanceM - target) }
                )
            RunMode.TRAIL ->
                result.sortedWith(
                    compareByDescending<RunningRoute> { it.trailShare ?: -1.0 }
                        .thenBy { abs(it.distanceM - target) }
                )
            else -> result.sortedBy { abs(it.distanceM - target) }
        }

    private fun similar(a: RunningRoute, b: RunningRoute) = RouteCollection.samePath(a, b)

    suspend fun withElevation(route: RunningRoute): RunningRoute {
        val samples = RouteMath.sampled(route.points)
        val params =
            linkedMapOf(
                "lon" to samples.joinToString("|") { "%.6f".format(java.util.Locale.ROOT, it.lon) },
                "lat" to samples.joinToString("|") { "%.6f".format(java.util.Locale.ROOT, it.lat) },
                "resource" to "ign_rge_alti_wld",
                "zonly" to "true",
                "indent" to "false",
                "delimiter" to "|",
            )
        val points =
            RouteMath.parseElevation(
                get(
                    "https://data.geopf.fr/altimetrie/1.0/calcul/alti/rest/elevation.json?" +
                        RouteMath.query(params)
                ),
                samples,
            )
        return route.copy(
            ascentM = points?.let(RouteMath::ascent),
            elevationProfile = points.orEmpty(),
            notes =
                route.notes +
                    if (points == null) "Altitude non renseignée sur une partie du trajet."
                    else
                        "Dénivelé estimé à partir du relief IGN ; les petites variations peuvent être lissées.",
        )
    }
}
