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

class MapRequestRejected(message: String, val httpStatus: Int) : IllegalStateException(message)

class MapServiceUnavailable(message: String, val httpStatus: Int = 0) : java.io.IOException(message)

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

    suspend fun text(
        url: String,
        ttlSeconds: Long = 86400,
        cacheResponse: Boolean = true,
        retryTransient: Boolean = true,
        channel: MapChannel = MapChannel.ROUTING,
    ): String = gate.withLock {
        withContext(Dispatchers.IO) {
            val target = MapNetworkPolicy.url(url, channel)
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
            suspend fun fetch(): String {
                val pause = minimumIntervalMillis.coerceAtLeast(200) - (System.nanoTime() / 1_000_000 - lastCall)
                if (pause > 0) delay(pause)
                lastCall = System.nanoTime() / 1_000_000
                val connection = open(target)
                return withTimeoutOrNull(callTimeoutMillis) { read(connection) }
                    ?: throw SocketTimeoutException("Map request exceeded its total deadline")
            }
            // One extra call after 408/5xx. A transient gateway failure can still return a real
            // itinerary. 429 is not retried. Nothing is cached unless a body is actually read.
            val text = try {
                fetch()
            } catch (e: MapServiceUnavailable) {
                if (!retryTransient || (e.httpStatus != 408 && e.httpStatus !in 500..599)) throw e
                try {
                    fetch()
                } catch (again: MapServiceUnavailable) {
                    if (again.httpStatus != 408 && again.httpStatus !in 500..599) throw again
                    throw MapServiceUnavailable(
                        again.message.orEmpty() +
                            " Un second essai du même service a reçu la même indisponibilité.",
                        again.httpStatus,
                    )
                }
            }
            coroutineContext.ensureActive()
            if(cacheResponse)MapDiskCache(directory, 32L * 1024 * 1024, 512).write(cache, text.toByteArray())
            text
        }
    }

    private fun mapServiceLabel(url: java.net.URL): String = when {
        url.host == "brouter.de" -> "L’itinéraire (BRouter)"
        url.host == "data.geopf.fr" && "/navigation/" in url.path -> "L’itinéraire piéton (IGN Géoportail)"
        url.host == "data.geopf.fr" && "/geocodage/" in url.path -> "La recherche de lieux (IGN Géoportail)"
        url.host == "data.geopf.fr" && "/altimetrie/" in url.path -> "L’altitude (IGN Géoportail)"
        url.host in OsmPlaces.HOSTS -> "La recherche de lieux (Overpass, OpenStreetMap)"
        url.host == CopernicusDem.HOST -> "Le relief Copernicus (AWS Open Data)"
        url.host == Terrarium.HOST -> "Le relief des tuiles terrain AWS"
        else -> "Le service cartographique"
    }

    /**
     * Octets d'une tuile ou d'une réponse déjà autorisée. Pas de cache en clair : l'URL contient la zone.
     * 404 et 403 sont une absence de tuile. 200 et 206 sont un corps. Le reste remonte.
     */
    suspend fun binary(url: String, channel: MapChannel, range: String?, accept: String, maxBytes: Int): ReliefBlob =
        gate.withLock {
            withContext(Dispatchers.IO) {
                val target = MapNetworkPolicy.url(url, channel)
                val pause = minimumIntervalMillis.coerceAtLeast(200) - (System.nanoTime() / 1_000_000 - lastCall)
                if (pause > 0) delay(pause)
                lastCall = System.nanoTime() / 1_000_000
                val connection = open(target)
                withTimeoutOrNull(callTimeoutMillis) { readBinary(connection, range, accept, maxBytes) }
                    ?: throw SocketTimeoutException("Map request exceeded its total deadline")
            }
        }

    private suspend fun readBinary(connection: HttpURLConnection, range: String?, accept: String, maxBytes: Int): ReliefBlob =
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation {
                Dispatchers.IO.dispatch(EmptyCoroutineContext) { runCatching { connection.disconnect() } }
            }
            Dispatchers.IO.dispatch(EmptyCoroutineContext) {
                fun checkActive() {
                    if (!continuation.isActive) throw CancellationException()
                }
                val result = runCatching {
                    checkActive()
                    // Overpass : une instance injoignable se sait en 5 s, pour passer vite à la suivante.
                    connection.connectTimeout = if (connection.url.host in OsmPlaces.HOSTS) 5000 else 15000
                    connection.readTimeout = 25000
                    connection.instanceFollowRedirects = false
                    connection.setRequestProperty("User-Agent", USER_AGENT)
                    connection.setRequestProperty("Accept", accept)
                    if (range != null) connection.setRequestProperty("Range", range)
                    val status = connection.responseCode
                    val headers = listOf("Last-Modified", "Content-Type", "x-amz-meta-x-imagery-sources")
                        .mapNotNull { name -> connection.getHeaderField(name)?.let { name to it.take(180) } }
                        .toMap()
                    val service = mapServiceLabel(connection.url)
                    when (status) {
                        200, 206 -> Unit
                        404, 403 -> return@runCatching ReliefBlob(status, ByteArray(0), headers["Last-Modified"], headers["x-amz-meta-x-imagery-sources"])
                        429 -> throw MapServiceUnavailable("$service a répondu 429 : trop de demandes. Réessaie plus tard.", 429)
                        in 500..599, 408 -> throw MapServiceUnavailable("$service a répondu $status. Le service est temporairement indisponible.", status)
                        else -> throw MapRequestRejected("$service n’a pas pu répondre ($status).", status)
                    }
                    val bytes = connection.inputStream.use { stream ->
                        val out = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        while (true) {
                            checkActive()
                            val n = stream.read(buffer)
                            if (n < 0) break
                            require(out.size() + n <= maxBytes) { "Tuile trop volumineuse. Aucune altitude inventée." }
                            out.write(buffer, 0, n)
                        }
                        out.toByteArray()
                    }
                    ReliefBlob(status, bytes, headers["Last-Modified"], headers["x-amz-meta-x-imagery-sources"])
                }
                runCatching { connection.disconnect() }
                continuation.resumeWith(result)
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
                    val service = mapServiceLabel(connection.url)
                    when (status) {
                        200 -> Unit
                        429 ->
                            throw MapServiceUnavailable(
                                "$service a répondu 429 : trop de demandes. Réessaie plus tard.",
                                429,
                            )
                        in 500..599,
                        408 ->
                            throw MapServiceUnavailable(
                                "$service a répondu $status. Le service est temporairement indisponible. " +
                                    "La connexion a abouti : ce n’est ni un délai local, ni une adresse refusée, ni une redirection. Réessaie plus tard.",
                                status,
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
                                    "Le service vélo a interrompu cette tentative de calcul. Réessaie plus tard si aucune autre boucle n’aboutit."
                                )
                            throw MapRequestRejected("$service n’a pas pu calculer cette demande ($status).", status)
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
    private var variantGet: (suspend (String) -> String)? = null
    constructor(get: suspend (String) -> String, variantGet: suspend (String) -> String) : this(get) {
        this.variantGet = variantGet
    }
    // Session-only validated legs. Editing a neighbour never destroys unrelated good geometry.
    private data class CachedLeg(val route: RunningRoute, val alternatives: List<RunningRoute>)
    private val legs = linkedMapOf<RouteRequest, CachedLeg>()

    suspend fun search(query: String, placesOnly: Boolean = false,around:GeoPoint?=null,autocomplete:Boolean=false): List<PlaceResult> {
        require(query.trim().length in 3..200) { "Précise une adresse ou un lieu et sa commune" }
        require(around==null || around.valid())
        if(autocomplete) {
            val params=linkedMapOf("text" to query.trim(),"type" to if(placesOnly)"PositionOfInterest" else "PositionOfInterest,StreetAddress","maximumResponses" to "15")
            around?.let { params["lonlat"]="${it.lon},${it.lat}" }
            // V1.1 : une complétion IGN refusée ou illisible (hors France, service en panne) n'arrête pas la
            // recherche : le géocodeur mondial répond comme pour une liste vide.
            return kotlinx.coroutines.coroutineScope {
                val world = async { worldwide(query, around) }
                val french=try { RouteGeography.completion(get("https://data.geopf.fr/geocodage/completion/?"+RouteMath.query(params))) }
                    catch (c: CancellationException) { throw c } catch (_: Exception) { emptyList() }
                mergeRanked(query, french, world.await(), around)
            }
        }
        val params =
            linkedMapOf(
                "q" to query.trim(),
                "limit" to "15",
                "index" to if (placesOnly) "poi" else "address,poi",
                "autocomplete" to "0",
            )
        around?.let { params["lat"]=it.lat.toString();params["lon"]=it.lon.toString() }
        return kotlinx.coroutines.coroutineScope {
            // Recherche mondiale en parallèle de l'IGN : « New York » ou « Moscou » ne deviennent jamais un hôtel de Chessy.
            val world = async { worldwide(query, around) }
            val french=RouteGeography.disambiguate(RouteMath.parsePlaces(
                get("https://data.geopf.fr/geocodage/search?" + RouteMath.query(params))
            ))
            mergeRanked(query, french, world.await(), around)
        }.let { villageCentres(it) }
    }

    /**
     * Fusion des réponses IGN (France) et Photon (monde) : le nom exact d'abord, puis l'importance du lieu (pays, capitale,
     * ville, village…), puis la proximité de la carte. L'IGN passe devant pour une adresse (un numéro dans la demande) ou
     * quand son lieu porte exactement le nom demandé. Un même lieu reçu des deux côtés n'apparaît qu'une fois.
     */
    internal fun mergeRanked(query: String, french: List<PlaceResult>, world: List<PlaceResult>, around: GeoPoint?): List<PlaceResult> {
        fun norm(t: String) = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
            .lowercase().replace(Regex("[’'`-]"), " ").replace(Regex("\\s+"), " ").trim()
        val q = norm(query).removeSuffix(" city").trim()
        val address = query.any { it.isDigit() }
        fun name(p: PlaceResult) = norm(p.label.substringBefore(","))
        fun exact(p: PlaceResult) = name(p) == q
        val fr = french.map { it.copy(countryCode = it.countryCode ?: "FR") }
        if (address) return dedupe(fr + world, ::name)
        // Devant l'IGN : un lieu mondial au nom exact (village et plus), ou une grande ville dont le nom commence par la demande.
        val front = world.filter { val imp = it.importance ?: 1.0; (exact(it) && imp >= 4) || (imp >= 6 && name(it).startsWith(q)) }
            .sortedWith(compareByDescending<PlaceResult> { if (exact(it)) 1 else 0 }.thenByDescending { it.importance ?: 1.0 }
                .thenBy { p -> around?.let { RouteMath.distance(it, p.point) } ?: 0.0 })
        val leadingCommune = fr.firstOrNull()?.takeIf { exact(it) && it.ignType == "municipality" && front.none { f -> (f.importance ?: 0.0) >= 8 } }
        val ordered = if (leadingCommune != null) listOf(leadingCommune) + front + fr.drop(1) + world else front + fr + world
        return dedupe(ordered, ::name)
    }

    private fun dedupe(list: List<PlaceResult>, name: (PlaceResult) -> String): List<PlaceResult> {
        val kept = mutableListOf<PlaceResult>()
        // Recette S21+ : « New York, United States » arrivait deux fois (la ville et l'État, à 200 km l'un de l'autre). Deux lignes
        // au libellé identique ne se distinguent pas à l'écran : seule la première, la mieux classée, reste.
        fun label(p: PlaceResult) = java.text.Normalizer.normalize(p.label, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase().trim()
        for (p in list) if (kept.none { it === p || label(it) == label(p) || (name(it) == name(p) && RouteMath.distance(it.point, p.point) < 3_000) }) kept += p
        return kept.take(15)
    }

    /**
     * V1.1 : l'IGN place une commune au centre de son territoire. En montagne (Ceillac), ce point tombe
     * dans une vallée, loin du village. Le lieu habité d'OpenStreetMap du même nom, à moins de 20 km,
     * donne le centre du village. Sans réponse, le point IGN reste.
     */
    private suspend fun villageCentres(places: List<PlaceResult>): List<PlaceResult> {
        var asked = 0
        return places.map { place ->
            if (place.ignType != "municipality" || asked >= 2) return@map place
            asked++
            val name = place.label.substringBefore(" — ").substringBefore(",").trim()
            val village = worldwide(name, place.point).firstOrNull { candidate ->
                candidate.kind in setOf("city", "town", "village", "hamlet", "suburb") &&
                    candidate.label.substringBefore(",").trim().equals(name, ignoreCase = true) &&
                    RouteMath.distance(place.point, candidate.point) <= 20_000.0
            }
            if (village == null) place else place.copy(point = village.point)
        }
    }

    /**
     * V1.1 : le géocodeur IGN ne couvre que la France. Hors de France, Photon (OpenStreetMap,
     * sans clé) répond. Une panne du repli rend une liste vide, jamais une erreur de plus.
     */
    private suspend fun worldwide(query: String, around: GeoPoint?): List<PlaceResult> = try {
        val params=linkedMapOf("q" to query.trim(),"limit" to "10","lang" to "fr")
        around?.let { params["lat"]=it.lat.toString();params["lon"]=it.lon.toString() }
        parsePhoton(get("https://photon.komoot.io/api/?"+RouteMath.query(params))).also { lastSearchFailureFr = null }
    } catch (c: CancellationException) { throw c } catch (e: Exception) {
        // Jamais muet : la cause lisible reste disponible pour le diagnostic (recette du 20/11).
        lastSearchFailureFr = "Recherche mondiale (Photon) indisponible : " + (if (e is IllegalArgumentException) "adresse refusée par la politique réseau" else e.javaClass.simpleName)
        emptyList()
    }

    /** La dernière cause d'échec de la recherche mondiale, pour le diagnostic de la carte et du tour ; null après un succès. */
    @Volatile var lastSearchFailureFr: String? = null
        private set

    /**
     * Un lieu nommé pour l'Assistant, partout dans le monde : Photon (OpenStreetMap) d'abord, qui classe les villes par
     * importance (Kehl en Allemagne, pas un lieu-dit mosellan) ; l'IGN ensuite, seulement si le nom reçu correspond à la
     * demande (« Durrës » ne devient jamais « les Dures Terres »). Null plutôt qu'un lieu deviné.
     */
    suspend fun resolvePlace(query: String, around: GeoPoint? = null, country: String? = null): PlaceResult? {
        val wantedCountry = country?.trim()?.uppercase()?.takeIf { it.length == 2 }
        if (wantedCountry != null) {
            // Un pays demandé : seul un lieu de ce pays convient ; l'IGN ne sert que pour la France.
            val world = worldwide(query.trim(), around).filter { it.countryCode == wantedCountry }
            fun n(t: String) = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()
            return world.firstOrNull { n(it.label).startsWith(n(query.trim()).substringBefore(",")) } ?: world.firstOrNull()
                ?: if (wantedCountry == "FR") resolvePlace(query, around) else null
        }
        val q = query.trim(); if (q.length !in 2..200) return null
        fun norm(t: String) = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
            .lowercase().replace(Regex("[’'`-]"), " ").replace(Regex("\\s+"), " ").trim()
        val wanted = norm(q).substringBefore(",").trim()
        fun matches(p: PlaceResult) = norm(p.label).startsWith(wanted)
        val world = worldwide(q, around)
        world.firstOrNull(::matches)?.let { return it }
        val french = if (q.length < 3) emptyList() else try {
            RouteMath.parsePlaces(get("https://data.geopf.fr/geocodage/search?" + RouteMath.query(linkedMapOf("q" to q, "limit" to "5", "index" to "poi", "autocomplete" to "0"))))
        } catch (c: CancellationException) { throw c } catch (_: Exception) { emptyList() }
        return french.firstOrNull(::matches)?.copy(countryCode = "FR") ?: world.firstOrNull()
    }

    /** Rang d'importance d'un résultat Photon d'après son type OSM : pays > capitale/ville > village > lieu ponctuel. */
    internal fun photonRank(type: String?, osmValue: String?): Double = when {
        type == "country" -> 10.0
        osmValue == "city" || type == "city" && osmValue in setOf(null, "administrative") -> 8.0
        osmValue == "town" -> 6.0
        type == "state" || type == "county" -> 5.0
        osmValue == "village" || osmValue == "suburb" -> 4.0
        osmValue == "hamlet" || type == "district" || type == "locality" -> 3.0
        type == "street" -> 2.0
        else -> 1.0
    }

    internal fun parsePhoton(raw: String): List<PlaceResult> {
        val root = kotlinx.serialization.json.Json.parseToJsonElement(raw) as? kotlinx.serialization.json.JsonObject ?: return emptyList()
        val features = root["features"] as? kotlinx.serialization.json.JsonArray ?: return emptyList()
        fun str(o: kotlinx.serialization.json.JsonObject, k: String) = (o[k] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content
        return features.mapNotNull { f ->
            val obj = f as? kotlinx.serialization.json.JsonObject ?: return@mapNotNull null
            val props = obj["properties"] as? kotlinx.serialization.json.JsonObject ?: return@mapNotNull null
            val coords = ((obj["geometry"] as? kotlinx.serialization.json.JsonObject)?.get("coordinates") as? kotlinx.serialization.json.JsonArray)
                ?.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content?.toDoubleOrNull() } ?: return@mapNotNull null
            if (coords.size < 2) return@mapNotNull null
            val point = GeoPoint(coords[1], coords[0]).takeIf { it.valid() } ?: return@mapNotNull null
            val name = str(props, "name") ?: listOfNotNull(str(props, "street"), str(props, "housenumber")).joinToString(" ").ifBlank { null } ?: return@mapNotNull null
            val city = str(props, "city") ?: str(props, "county")
            val country = str(props, "country")
            val type = when (str(props, "type")) {
                "house" -> "housenumber"; "street" -> "street"
                "city", "district", "locality", "county", "state", "country" -> "municipality"
                else -> null
            }
            val label = listOfNotNull(name, city?.takeIf { it != name }, country).joinToString(", ")
            PlaceResult(label.take(200), point, city, str(props, "osm_value"), emptyList(), type,
                countryCode = str(props, "countrycode")?.uppercase()?.takeIf { it.length == 2 }, importance = photonRank(str(props, "type"), str(props, "osm_value")))
        }.distinctBy { it.label to it.point }
    }

    /** Nearby named sports facilities, never a certified or measured shuttle track. */
    suspend fun nearbyVenues(origin: GeoPoint, publish: (List<PlaceResult>) -> Unit = {}): List<PlaceResult> {
        require(origin.valid()) { "Choisis un départ valide" }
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
        onlineAllowed: Boolean = true,
        onRoutes: (List<RunningRoute>) -> Unit = {},
        progress: (String) -> Unit = {},
        onNotice: (String) -> Unit = {},
        onAttempt: (RouteAttempt) -> Unit = {},
        onSegments: (List<RouteSegmentResult>) -> Unit = {},
        /**
         * Option « Nouveauté » : 0.0 = comportement historique, strictement inchangé ; 1.0 = priorité
         * aux rues jamais parcourues d'après [noveltyHistory]. Sans historique, aucun effet.
         */
        noveltyPreference: Double = 0.0,
        noveltyHistory: NoveltyIndex? = null,
        /** Lectures « X % de rues nouvelles », appelées avec chaque présentation (non persistées). */
        onNovelty: (List<NoveltyReading>) -> Unit = {},
    ): List<RunningRoute> {
        require(noveltyPreference.isFinite() && noveltyPreference in 0.0..1.0) {
            "La préférence de nouveauté doit être comprise entre 0 et 1"
        }
        require(request.origin.valid()) { "Choisis le point de départ" }
        if (!onlineAllowed) {
            throw RouteFailure(
                RouteFailureCode.CONSENTEMENT_ABSENT,
                "Le calcul d'itinéraire attend le consentement des fonds en ligne. Aucune demande n'est partie.",
            )
        }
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
                "Choisis un terrain situé entre 50 m et 20 km du départ"
            }
            progress("Calcul de l’accès piéton au terrain…")
            val venueLeg = listOf(request.origin, venue, request.origin)
            val route =
                RouteMath.parseRoute(
                    get(
                        RouteMath.routeUrl(
                            venueLeg,
                            RunMode.EASY,
                            request.travel,
                            abroadOnFoot = request.travel != TravelMode.BIKE &&
                                venueLeg.any { !FranceCoverage.contains(it.lat, it.lon) },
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
        val alternativeBudget = RouteAlternativeSearch.Budget()
        if(request.shape!=RouteShape.GENERATED_LOOP)
            return computeItinerary(request,onRoutes,progress,onAttempt,onSegments,alternativeBudget)
        val target = RouteMath.target(request)
        val novelty = noveltyHistory?.takeIf { noveltyPreference > 0.0 }?.let { Novelty(it, noveltyPreference) }
        // Nouveauté > 0 : on explore d'autres directions (graine) ; sinon la graine demandée, inchangée.
        val seed =
            novelty?.let { RouteNovelty.explorationSeed(request.origin, target, request.seed, it.index) }
                ?: request.seed
        val result = mutableListOf<RunningRoute>()
        var lastError: Exception? = null
        var interruptedCandidates = 0
        var serviceFailure: java.io.IOException? = null
        fun abandonUnrequested(after: Int) {
            val detail =
                "Cette orientation n’a pas été demandée : la recherche s’est arrêtée après une réponse indisponible du service d’itinéraire."
            for (index in after + 1..4)
                onAttempt(RouteAttempt(index, RouteAttemptStatus.NOT_TRIED, detail))
        }
        fun optionalFailure(error: Exception) {
            if (error is CancellationException) throw error
            if (error is MapCandidateInterrupted) {
                interruptedCandidates++
                lastError = error
            } else if (error is java.io.IOException) {
                serviceFailure = error
            }
        }
        var nearMiss: RunningRoute? = null
        for (variant in 0..4) {
            currentCoroutineContext().ensureActive()
            progress("Recherche d'une boucle, essai ${variant + 1}…")
            onAttempt(RouteAttempt(variant, RouteAttemptStatus.RUNNING))
            try {
                suspend fun compute(scale: Double): RunningRoute {
                    val shape = RouteMath.waypoints(request.origin, target, seed, variant, scale)
                    val abroad = request.travel != TravelMode.BIKE && shape.any { !FranceCoverage.contains(it.lat, it.lon) }
                    if (alternativeBudget.stopped) throw MapServiceUnavailable("Recherche interrompue après une indisponibilité du service.")
                    val primary = RouteMath.routeUrl(shape, request.mode, request.travel, abroadOnFoot = abroad)
                    var ignAbsent: Int? = null
                    var fetched = primary
                    val text = try {
                        get(primary)
                    } catch (e: MapRequestRejected) {
                        // data.geopf.fr/navigation/itineraire answered 404 on 2026-10-25, including
                        // the documented example. A closed loop is the same point list, asked of
                        // the hiking profile this engine already uses outside France. No segment
                        // is drawn by hand, and an open leg is not redirected.
                        if (abroad || request.travel == TravelMode.BIKE || e.httpStatus !in setOf(403, 404)) throw e
                        ignAbsent = e.httpStatus
                        fetched = BicycleRoutes.hikingUrl(shape)
                        get(fetched)
                    }
                    val now = System.currentTimeMillis()
                    val parsed = try {
                        RouteMath.parseRoute(text, request, now)
                    } catch (e: IllegalArgumentException) {
                        when (val alternative = seekAlternative(request, shape, text, fetched, now, alternativeBudget)) {
                            is RouteAlternativeSearch.Result.Found -> alternative.route
                            is RouteAlternativeSearch.Result.Denied -> {
                                if (alternativeBudget.stopped) throw MapServiceUnavailable(alternative.message)
                                throw IllegalArgumentException(alternative.message)
                            }
                            RouteAlternativeSearch.Result.NotThis -> throw e
                        }
                    }
                    return if (ignAbsent == null) parsed else parsed.copy(
                        notes = parsed.notes +
                            "Le calcul IGN de cette boucle a répondu $ignAbsent. Les mêmes points sont demandés au profil de marche déjà utilisé hors de France. Aucun segment n'est ajouté.",
                    )
                }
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
                        route = withElevation(route, request)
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
                route = route.copy(name = "Boucle ${variant + 1}")
                if (RouteVariantSearch.carriageTrailRefused(request, route)) {
                    throw IllegalArgumentException(RouteVariantSearch.CARRIAGE_TRAIL_LIMIT)
                }
                if (RouteMath.distance(route.points.first(), route.points.last()) > 30.0) {
                    throw RouteFailure(
                        RouteFailureCode.PAS_DE_CHEMIN_PROCHE,
                        "Le service n'a pas ramené la boucle au départ. Aucun segment droit n'est ajouté.",
                    )
                }
                val withinTolerance = abs(route.distanceM - target) / target <= 0.10
                if (!withinTolerance && serviceFailure == null) {
                    nearMiss = route
                    onAttempt(
                        RouteAttempt(
                            variant,
                            RouteAttemptStatus.REJECTED,
                            "Distance hors de la tolérance de ±10 %.",
                        )
                    )
                    continue
                }
                if (withinTolerance) {
                    route =
                        route.copy(
                            notes =
                                route.notes +
                                    "Distance retenue dans une tolérance de ±10 % autour de la demande. Le retour suit le réseau calculé, sans segment droit.",
                        )
                }
                if (result.none { similar(it, route) }) {
                    result += route
                    currentCoroutineContext().ensureActive()
                    onRoutes(present(result, request, target, novelty, onNovelty))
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
                if (serviceFailure != null) {
                    abandonUnrequested(variant)
                    break
                }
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
                            (e as? MapServiceUnavailable)?.message?.take(220)
                                ?: "Le réseau ou le service n’a pas terminé ce calcul.",
                        )
                    )
                    serviceFailure = e as? java.io.IOException ?: java.io.IOException(e.message, e)
                    abandonUnrequested(variant)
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
            val error = lastError
            if (error is RouteFailure) throw error
            val rejected = error as? MapRequestRejected
            val footAbroad =
                request.travel != TravelMode.BIKE &&
                    !FranceCoverage.contains(request.origin.lat, request.origin.lon)
            when {
                error?.message?.contains("n'est pas fermé") == true ||
                    error?.message?.contains("n’est pas fermé") == true ->
                    throw RouteFailure(
                        RouteFailureCode.PAS_DE_CHEMIN_PROCHE,
                        "Le service n'a pas ramené la boucle au départ. Aucun segment droit n'est ajouté.",
                    )
                rejected != null && footAbroad && rejected.httpStatus == 404 ->
                    throw RouteFailure(
                        RouteFailureCode.HORS_COUVERTURE,
                        "Ce départ est hors de la couverture IGN. Le profil de marche n'a pas trouvé de chemin (404). Aucun segment droit n'est ajouté.",
                    )
                rejected != null && rejected.httpStatus in setOf(403, 404) ->
                    throw RouteFailure(
                        RouteFailureCode.SERVICE_INDISPONIBLE,
                        "Le service d'itinéraire a répondu ${rejected.httpStatus} pour cette boucle, y compris le profil de repli. Aucun segment droit n'est ajouté.",
                    )
                rejected != null ->
                    throw RouteFailure(
                        RouteFailureCode.PAS_DE_CHEMIN_PROCHE,
                        rejected.message?.take(240) ?: "Aucun chemin proche n'a été calculé.",
                    )
                error is MapCandidateInterrupted ->
                    throw RouteFailure(
                        RouteFailureCode.SERVICE_INDISPONIBLE,
                        error.message ?: "Le service a interrompu chaque tentative.",
                    )
                nearMiss != null && error == null ->
                    throw RouteFailure(
                        RouteFailureCode.DISTANCE_INATTEIGNABLE,
                        "Aucune boucle ne reste dans ±10 % de la distance demandée. La plus proche fait ${nearMiss.distanceM.toInt()} m. Aucun segment droit n'est ajouté.",
                    )
                else ->
                    throw RouteFailure(
                        RouteFailureCode.PAS_DE_CHEMIN_PROCHE,
                        error?.message?.takeUnless { it.startsWith("Failed requirement") }?.take(480)
                            ?: "Aucune boucle trouvée autour de ce départ. Essayez une autre distance ou un point proche d'un chemin.",
                    )
            }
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
        if (serviceFailure == null && result.size < 3) {
            for (i in result.indices) result[i] =
                result[i].copy(
                    notes =
                        result[i].notes +
                            "Moins de trois boucles distinctes restent dans ±10 % de la distance demandée. Aucune n'est inventée.",
                )
        }
        return present(result, request, target, novelty, onNovelty).also {
            currentCoroutineContext().ensureActive()
            onRoutes(it)
        }
    }

    /** Présente une variante déjà reçue plus à pied devant, sans en retirer ni en fabriquer. */
    private class Novelty(val index: NoveltyIndex, val preference: Double)

    /**
     * Sans [novelty] : ordre historique, strictement inchangé. Avec : tri stable par score
     * (écart de distance + nouveauté) appliqué à l'ordre historique, qui sert de départage, puis
     * lecture « X % de rues nouvelles » remise à [onNovelty].
     */
    private fun present(
        result: List<RunningRoute>,
        request: RouteRequest,
        target: Double,
        novelty: Novelty?,
        onNovelty: (List<NoveltyReading>) -> Unit,
    ): List<RunningRoute> {
        val ordered = presentByHistoricalOrder(result, request, target)
        if (novelty == null) return ordered
        val ranked = RouteNovelty.rank(ordered, target, novelty.preference, novelty.index)
        onNovelty(RouteNovelty.readings(ranked, novelty.index))
        return ranked
    }

    private fun presentByHistoricalOrder(result: List<RunningRoute>, request: RouteRequest, target: Double): List<RunningRoute> {
        val base = sorted(result, request.mode, target)
        val practice = RouteNetworkRank.practice(request.travel, request.mode)
        if (base.size < 2 || (practice != RouteNetworkRank.Practice.HIKE && practice != RouteNetworkRank.Practice.TRAIL_RUN))
            return base
        val named = base.map { RouteNetworkRank.Named(it.id, it) }
        val report = RouteNetworkRank.rank(named, request.travel, request.mode)
        if (report.case !in setOf(RouteNetworkRank.Case.FOOT_VARIANT_RANKED_FIRST,
                RouteNetworkRank.Case.CHEMIN_NOT_SENTIER, RouteNetworkRank.Case.NOT_A_MOUNTAIN_TRAIL) || report.substitutes) return base
        val byId = base.associateBy { it.id }
        val ordered = report.order.mapNotNull { byId[it] }
        return if (ordered.size == base.size) ordered else base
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

    private suspend fun computeItinerary(request: RouteRequest, onRoutes: (List<RunningRoute>) -> Unit,
        progress: (String) -> Unit, onAttempt: (RouteAttempt) -> Unit,
        onSegments: (List<RouteSegmentResult>) -> Unit,
        alternativeBudget: RouteAlternativeSearch.Budget): List<RunningRoute> {
        val points = RouteItinerary.points(request)
        var alternatives = emptyList<RunningRoute>()
        val outward = listOf("Départ") + request.waypoints.map { it.label }
        val labels = when(request.shape) {
            RouteShape.CIRCUIT -> if (points.size == outward.size) outward else outward + "Départ"
            RouteShape.OUT_AND_BACK -> outward + outward.dropLast(1).reversed()
            else -> outward
        }
        val results = points.zipWithNext().mapIndexed { i, _ -> RouteSegmentResult(i, labels[i], labels[i+1]) }.toMutableList()
        onSegments(results.toList())
        onAttempt(RouteAttempt(0, RouteAttemptStatus.RUNNING))
        for (i in results.indices) {
            currentCoroutineContext().ensureActive()
            // Each leg owns its primary request. A previous leg's unavailable answer stops the
            // alternative search, not this leg.
            alternativeBudget.beginLeg()
            progress("Tronçon ${i+1}/${results.size} · ${labels[i]} → ${labels[i+1]}")
            results[i] = results[i].copy(status = RouteSegmentStatus.RUNNING)
            onSegments(results.toList())
            val legRequest = request.copy(origin=points[i], shape=RouteShape.POINT_TO_POINT,
                waypoints=listOf(RouteWaypoint("arrival", "Arrivée", points[i+1])), seed=0,
                distanceM=null, durationSeconds=null)
            try {
                val now = System.currentTimeMillis()
                val cached = legs[legRequest]?.takeIf { now-it.route.computedAt in 0..3_600_000L }
                var route = cached?.route
                val reused = route != null
                if (results.size == 1) alternatives = cached?.alternatives.orEmpty()
                if (route == null) {
                    val outcome = variants(legRequest, listOf(points[i], points[i+1]), results.size, now, alternativeBudget)
                    route = outcome.display?.route?.let { it.copy(notes = (it.notes + outcome.linesFr).distinct()) }
                        ?: error(outcome.discarded.map { it.reasonFr }.distinct().takeIf { it.isNotEmpty() }?.joinToString(" ")
                            ?: "Aucun itinéraire utilisable reçu. Les étapes restent disponibles pour réessayer.")
                    if (results.size == 1) alternatives = outcome.order.mapNotNull { label ->
                        outcome.kept.firstOrNull { it.label == label }?.let { kept ->
                            kept.route.copy(name = kept.label, notes = (kept.route.notes + outcome.linesFr).distinct())
                        }
                    }
                    try { route=withElevation(route, request) } catch(e:Exception) {
                        if(e is CancellationException)throw e
                        route=route.copy(
                            points = route.points.map { it.copy(elevation = null) },
                            ascentM = null,
                            elevationProfile = emptyList(),
                            notes = route.notes.filterNot { "profil de routage" in it } +
                                "Profil altimétrique indisponible ; le tracé calculé est conservé. L'altitude du profil de routage n'est pas publiée comme relief.",
                        )
                    }
                    currentCoroutineContext().ensureActive()
                    legs[legRequest] = CachedLeg(route, if (results.size == 1) alternatives else emptyList())
                    while (legs.size>32 || legs.values.sumOf { saved ->
                        (saved.alternatives + saved.route).distinctBy { it.id }.sumOf { it.points.size }
                    }>40000) legs.remove(legs.keys.first())
                }
                results[i] = results[i].copy(status=RouteSegmentStatus.READY, reused=reused,
                    route=route.copy(name="Tronçon ${i+1} · ${labels[i]} → ${labels[i+1]}",
                        waypoints=listOf(RouteWaypoint("arrival",labels[i+1],points[i+1]))))
            } catch(e:Exception) {
                if(e is CancellationException)throw e
                results[i] = results[i].copy(status=RouteSegmentStatus.FAILED,
                    error=if(e is java.io.IOException) "Service cartographique indisponible ; réessayez ce calcul." else e.message?.take(480) ?: "Tracé non validé")
            }
            onSegments(results.toList())
        }
        val good = results.mapNotNull { it.route }
        if (good.size != results.size) {
            currentCoroutineContext().ensureActive()
            onRoutes(good)
            val failed=results.filter { it.status==RouteSegmentStatus.FAILED }.joinToString { (it.index+1).toString() }
            val reasons = results.filter { it.status == RouteSegmentStatus.FAILED }.mapNotNull { it.error }.distinct().joinToString(" ")
            error("$reasons Tronçons $failed non validés. ${good.size}/${results.size} conservés ; corrigez les étapes indiquées ou réessayez.")
        }
        val joined=RouteSegments.join(request,good)
        // For one real leg both received geometries remain selectable in the existing controller/MapLibre.
        // Multi-leg routes retain the selected real geometry for each leg, without combinatorial routes.
        if (alternatives.size > 1) {
            val routes = alternatives.map { alternative ->
                val enriched = if (alternative.id == good.single().id) good.single() else alternative
                enriched.copy(shape = request.shape, waypoints = request.waypoints)
            }
            onRoutes(routes)
            onAttempt(RouteAttempt(0, RouteAttemptStatus.FOUND))
            return routes
        }
        currentCoroutineContext().ensureActive()
        onRoutes(listOf(joined))
        onAttempt(RouteAttempt(0,RouteAttemptStatus.FOUND))
        return listOf(joined)
    }

    /** Two probes at most, including queue/network time; cancellation disconnects MapHttp sockets. */
    internal suspend fun variants(
        request: RouteRequest,
        points: List<GeoPoint>,
        legCount: Int,
        at: Long,
        alternativeBudget: RouteAlternativeSearch.Budget = RouteAlternativeSearch.Budget(),
    ): RouteVariantSearch.Outcome {
        val plan = RouteVariantSearch.plan(request, points, legCount)
        // A hostile answer refuses the leg that observed it, never another leg of the same
        // itinerary: a successful later leg stays a partial route with its own origin. The
        // shared follow-up budget (number of extra calls, shared deadline) still applies.
        if (alternativeBudget.legRefused) return RouteVariantSearch.interpret(
            request, plan, emptyList(), at, RouteVariantSearch.Stop.INTERRUPTED,
        )
        val replies = mutableListOf<RouteVariantSearch.Raw>()
        val started = System.nanoTime()
        fun elapsed() = (System.nanoTime() - started) / 1_000_000
        var ignAbsent: Int? = null
        fun finish(stop: RouteVariantSearch.Stop): RouteVariantSearch.Outcome {
            val outcome = RouteVariantSearch.interpret(request, plan, replies, at, stop)
            val status = ignAbsent ?: return outcome
            val note =
                "Le calcul IGN de cet itinéraire a répondu $status. Les mêmes points sont demandés au profil de marche déjà utilisé hors de France. Aucun segment droit n'est ajouté."
            fun tag(route: RunningRoute) =
                if (note in route.notes) route else route.copy(notes = route.notes + note)
            return outcome.copy(
                kept = outcome.kept.map { it.copy(route = tag(it.route)) },
                display = outcome.display?.let { it.copy(route = tag(it.route)) },
            )
        }
        while (true) {
            currentCoroutineContext().ensureActive()
            when (val next = RouteVariantSearch.next(plan, replies, elapsed(), false)) {
                is RouteVariantSearch.Next.Halt -> {
                    val outcome = finish(next.stop)
                    if (next.stop == RouteVariantSearch.Stop.INTERRUPTED) alternativeBudget.stop()
                    if (outcome.display != null || next.stop != RouteVariantSearch.Stop.COMPLETE) return outcome
                    val hit = replies.zip(plan.probes).firstOrNull { (raw, probe) ->
                        raw.probe == probe.kind && raw.httpStatus == 200 && !raw.body.isNullOrBlank() &&
                            runCatching { BicycleRoutes.accessBan(raw.body!!, request) }.getOrNull() != null
                    } ?: return outcome
                    val (raw, probe) = hit
                    return when (val alternative = seekAlternative(request, points, raw.body!!, probe.url, at, alternativeBudget)) {
                        is RouteAlternativeSearch.Result.Found -> {
                            val kept = RouteVariantSearch.Kept(
                                probe.kind, probe.label, alternative.route,
                                RouteNetworkRank.read(alternative.route, request.travel, request.mode),
                            )
                            outcome.copy(
                                verdict = RouteVariantSearch.Verdict.SINGLE,
                                kept = listOf(kept), display = kept,
                                order = listOf(probe.label),
                                linesFr = (outcome.linesFr.map { "Calcul initial : $it" } + alternative.route.notes).distinct(),
                            )
                        }
                        is RouteAlternativeSearch.Result.Denied ->
                            outcome.copy(
                                discarded = listOf(RouteVariantSearch.Discarded(probe.kind, alternative.message)) + outcome.discarded,
                                linesFr = (outcome.linesFr + alternative.message).distinct(),
                            )
                        RouteAlternativeSearch.Result.NotThis -> outcome
                    }
                }
                is RouteVariantSearch.Next.Ask -> {
                    val before = elapsed()
                    val remaining = minOf(RouteVariantSearch.ATTEMPT_TIMEOUT_MS, RouteVariantSearch.BUDGET_MS - before)
                    if (remaining <= 0) return finish(RouteVariantSearch.Stop.BUDGET)
                    val url = next.probe.url
                    val raw = if (ignAbsent != null && "data.geopf.fr" in url && "/navigation/" in url) {
                        // The paired IGN probe would hit the same absent endpoint. Do not call it.
                        RouteVariantSearch.Raw(next.probe.kind, ignAbsent, null, 0)
                    } else try {
                        val body = withTimeout(remaining) { (variantGet ?: get)(url) }
                        RouteVariantSearch.Raw(next.probe.kind, 200, body, elapsed() - before)
                    } catch (e: TimeoutCancellationException) {
                        currentCoroutineContext().ensureActive()
                        RouteVariantSearch.Raw(next.probe.kind, null, null, elapsed() - before, interrupted = true)
                    } catch (e: CancellationException) { throw e
                    } catch (e: MapRequestRejected) {
                        val ignDown = e.httpStatus in setOf(403, 404) &&
                            "data.geopf.fr" in url && "/navigation/" in url &&
                            request.travel != TravelMode.BIKE
                        if (!ignDown) {
                            RouteVariantSearch.Raw(next.probe.kind, e.httpStatus, null, elapsed() - before)
                        } else {
                            ignAbsent = e.httpStatus
                            try {
                                val body = withTimeout(remaining) {
                                    (variantGet ?: get)(BicycleRoutes.hikingUrl(points))
                                }
                                RouteVariantSearch.Raw(next.probe.kind, 200, body, elapsed() - before)
                            } catch (t: TimeoutCancellationException) {
                                currentCoroutineContext().ensureActive()
                                RouteVariantSearch.Raw(next.probe.kind, null, null, elapsed() - before, interrupted = true)
                            } catch (t: CancellationException) { throw t
                            } catch (h: MapRequestRejected) {
                                RouteVariantSearch.Raw(next.probe.kind, h.httpStatus, null, elapsed() - before)
                            } catch (h: MapServiceUnavailable) {
                                RouteVariantSearch.Raw(next.probe.kind, h.httpStatus.takeIf { it > 0 }, null, elapsed() - before, interrupted = true)
                            } catch (h: java.io.IOException) {
                                RouteVariantSearch.Raw(next.probe.kind, null, null, elapsed() - before, interrupted = true)
                            }
                        }
                    } catch (e: MapServiceUnavailable) {
                        RouteVariantSearch.Raw(next.probe.kind, e.httpStatus.takeIf { it > 0 }, null, elapsed() - before, interrupted = true)
                    } catch (e: java.io.IOException) {
                        RouteVariantSearch.Raw(next.probe.kind, null, null, elapsed() - before, interrupted = true)
                    }
                    replies += raw
                }
            }
        }
    }

    /**
     * Runs only after a demonstrated access ban. At most [RouteAlternativeSearch.MAX_FOLLOW_UPS]
     * extra calls for the whole [compute], 12 s each, inside a 20 s follow-up budget.
     * A timeout, 429 or 5xx stops the search. The refused geometry is never published.
     */
    private suspend fun seekAlternative(
        request: RouteRequest,
        points: List<GeoPoint>,
        body: String,
        fetchedUrl: String,
        at: Long,
        budget: RouteAlternativeSearch.Budget,
    ): RouteAlternativeSearch.Result {
        val opened = RouteAlternativeSearch.open(request, points, body, fetchedUrl, at)
        val session = (opened as? RouteAlternativeSearch.Open.Begin)?.session ?: return RouteAlternativeSearch.Result.NotThis
        if (budget.left <= 0 || budget.stopped) {
            return RouteAlternativeSearch.Result.Denied(
                RouteAlternativeSearch.message(
                    RouteAlternativeSearch.stop(
                        session,
                        "Recherche arrêtée ou plafond de ${RouteAlternativeSearch.MAX_FOLLOW_UPS} demandes d'alternative atteint.",
                    ).session,
                ),
            )
        }
        var step: RouteAlternativeSearch.Step = RouteAlternativeSearch.first(session)
        while (step is RouteAlternativeSearch.Step.Ask) {
            val ask = step
            val remaining = minOf(RouteVariantSearch.ATTEMPT_TIMEOUT_MS, budget.remainingMs())
            if (budget.left <= 0 || remaining <= 0) {
                step = RouteAlternativeSearch.stop(
                    ask.session,
                    "Budget de recherche d'alternative atteint. Les demandes restantes ne sont pas envoyées.",
                )
                break
            }
            budget.left -= 1
            val follow = ask.followUp
            val reply = try {
                val text = withTimeout(remaining) { (variantGet ?: get)(follow.url) }
                RouteAlternativeSearch.Reply(200, text, false)
            } catch (timeout: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                RouteAlternativeSearch.Reply(null, null, true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (rejected: MapRequestRejected) {
                RouteAlternativeSearch.Reply(rejected.httpStatus, null, false)
            } catch (unavailable: MapServiceUnavailable) {
                RouteAlternativeSearch.Reply(unavailable.httpStatus.takeIf { it > 0 }, null, true)
            } catch (io: java.io.IOException) {
                RouteAlternativeSearch.Reply(null, null, true)
            }
            currentCoroutineContext().ensureActive()
            if (RouteAlternativeSearch.hostile(reply)) budget.stop()
            step = if (!budget.stopped && budget.remainingMs() <= 0) {
                RouteAlternativeSearch.stop(ask.session, "Budget de recherche d'alternative atteint ; réponse tardive non retenue.")
            } else RouteAlternativeSearch.receive(ask.session, follow, reply, at)
        }
        return when (val done = step) {
            is RouteAlternativeSearch.Step.Publish -> RouteAlternativeSearch.Result.Found(done.route)
            is RouteAlternativeSearch.Step.Exhausted -> RouteAlternativeSearch.Result.Denied(RouteAlternativeSearch.message(done.session))
            is RouteAlternativeSearch.Step.Ask -> RouteAlternativeSearch.Result.Denied(RouteAlternativeSearch.message(done.session))
        }
    }

    suspend fun withElevation(route: RunningRoute, request: RouteRequest? = null): RunningRoute {
        val samples = RouteMath.sampled(route.points)
        if (samples.any { !FranceCoverage.contains(it.lat, it.lon) }) {
            return route.copy(
                notes = route.notes +
                    "Profil altimétrique IGN non demandé : au moins un point est hors de France. Le relief du corridor, s'il est préparé, interroge Copernicus ou les tuiles terrain AWS.",
            )
        }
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
        val enriched = route.copy(
            ascentM = points?.let(RouteMath::ascent),
            elevationProfile = points.orEmpty(),
            notes =
                route.notes +
                    if (points == null) "Altitude non renseignée sur une partie du trajet."
                    else
                        IgnRelief.PROFILE_NOTE_FR,
        )
        return if (request == null) enriched else RouteDuration.apply(enriched, request)
    }

    /**
     * Altitudes IGN RGE ALTI aux emplacements déjà choisis. Même hôte et même ressource que le profil.
     * Un lot illisible ou une valeur absente laisse un trou, sans altitude de remplacement.
     * L'échec réseau n'est pas transformé en trou : il remonte, pour ne pas enregistrer une grille vide.
     */
    suspend fun sourcedElevations(points: List<GeoPoint>): List<Double?> {
        require(points.size <= 2_000 && points.all { it.valid() }) {
            "Demande d'altitude refusée. Aucune grille n'est enregistrée."
        }
        if (points.isEmpty()) return emptyList()
        val result = ArrayList<Double?>(points.size)
        points.chunked(60).forEach { batch ->
            val params = linkedMapOf(
                "lon" to batch.joinToString("|") { "%.6f".format(java.util.Locale.ROOT, it.lon) },
                "lat" to batch.joinToString("|") { "%.6f".format(java.util.Locale.ROOT, it.lat) },
                "resource" to "ign_rge_alti_wld",
                "zonly" to "true",
                "indent" to "false",
                "delimiter" to "|",
            )
            val text = get(
                "https://data.geopf.fr/altimetrie/1.0/calcul/alti/rest/elevation.json?" + RouteMath.query(params),
            )
            val parsed = RouteMath.parseSourcedElevations(text, batch.size)
                ?: error("Réponse d'altitude inexploitable. Aucune grille n'est enregistrée.")
            result += parsed
        }
        return result
    }
}

