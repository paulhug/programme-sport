package com.programmesport.adaptive

import com.programmesport.*

/** Named places stay unresolved until the person chooses actual geocoder results. */
internal data class AssistantItineraryRequest(val departure: String, val arrival: String, val travel: TravelMode,
    val preferences: AssistantRoutePreferences = AssistantRoutePreferences(), val stops: List<String> = emptyList(),
    val shape: RouteShape = if (stops.isEmpty()) RouteShape.POINT_TO_POINT else RouteShape.ORDERED) {
    init { require((listOf(departure, arrival) + stops).all { it.isNotBlank() && it.length <= 200 } && stops.size <= 15) }
    val places: List<String> get() = listOf(departure) + stops + arrival
    val shapeFr: String get() = when (shape) {
        RouteShape.CIRCUIT -> "Circuit avec retour au départ"
        RouteShape.OUT_AND_BACK -> "Aller-retour par les mêmes étapes"
        RouteShape.ORDERED -> "Trajet par étapes ordonnées"
        else -> "Départ vers arrivée"
    }

    fun route(origin: PlaceResult, destination: PlaceResult, intermediate: List<PlaceResult> = emptyList()): RouteRequest {
        require(intermediate.size == stops.size) { "Choisis toutes les étapes demandées dans leur ordre." }
        require((listOf(origin, destination) + intermediate).all(AssistantPlaceAdmission::precise)) {
            AssistantPlaceAdmission.PRECISE_REQUIRED
        }
        val chosen = intermediate + destination
        return preferences.apply(RouteRequest(origin = origin.point, travel = travel, shape = shape,
            waypoints = chosen.mapIndexed { index, place -> RouteWaypoint("assistant-stop-$index", place.label, place.point) }))
            .also { RouteMath.pace(it); RouteItinerary.points(it) }
    }
}

internal object AssistantItineraries {
    private fun flat(value: String) = AssistantSignals.flatten(value)
    private val patterns = listOf(
        Regex("\\b(?:depuis|au départ de|au depart de|à partir de|a partir de|en partant de)\\s+(.+?)\\s+(?:vers|jusqu['’]?(?:à|a)|à|a)\\s+(.+)$", RegexOption.IGNORE_CASE),
        Regex("\\b(?:itinéraire|itineraire|parcours|trajet|route|aller)\\s+(?:de|depuis)\\s+(.+?)\\s+(?:vers|jusqu['’]?(?:à|a)|à|a)\\s+(.+)$", RegexOption.IGNORE_CASE),
    )

    fun candidate(original: String): Boolean {
        val clean = flat(original)
        return !Regex("^(?:pourquoi|explique|comment|combien|quel|quelle)\\b").containsMatchIn(clean) &&
            Regex("\\b(?:itineraire|parcours|trajet|sortie|route|aller|boucle|circuit)\\b").containsMatchIn(clean) &&
            (patterns.any { it.containsMatchIn(original) } || Regex("\\b(?:vers|jusqu)\\b").containsMatchIn(clean))
    }

    fun unknownPlace(value: String): Boolean = flat(value) in setOf("ici", "ma position", "chez moi", "mon domicile") ||
        Regex("\\s(?:avec|sans|pour|pendant|durant|evite|évite)\\s", RegexOption.IGNORE_CASE).containsMatchIn(value) ||
        value.any { it == ';' }

    fun parse(original: String): AssistantItineraryRequest? {
        val words = AssistantOutdoorLanguage.parse(original, travel(original))
        if (words.problem != null) return null
        return (resolve(original, words).intent as? AssistantExecutableIntent.Itinerary)?.request
    }

    fun resolve(original: String, words: AssistantOutdoorWords): AssistantIntentResolution {
        fun missing(message: String) = AssistantIntentResolution(null, message)
        if (words.problem != null) return missing(words.problem)
        if (words.distanceM != null || words.durationSeconds != null) return missing(
            "Entre des lieux imposés, le moteur calcule le trajet qui les relie ; il ne cherche pas une distance ou une durée cible. Choisis une boucle pour cette dose, ou retire explicitement la dose avant de préparer ce trajet.")
        if (words.preferences.desiredAscentM != null) return missing(
            "Le moteur ne pilote pas le dénivelé entre des lieux imposés. Choisis une boucle en mode côtes, ou retire explicitement le dénivelé souhaité de ce trajet.")
        val match = patterns.firstNotNullOfOrNull { it.find(words.remaining.trim()) }
            ?: return missing("Indique un départ et une arrivée nommés, par exemple « Prépare un trajet depuis Saint-Malo vers Rennes à pied ».")
        fun trim(value: String) = value.trim(' ', ',', ';', '.', '!', '?')
        val viaPattern = Regex("\\s+(?:via|en passant par)\\s+", RegexOption.IGNORE_CASE)
        val left = match.groupValues[1].split(viaPattern)
        val right = match.groupValues[2].split(viaPattern)
        if (left.size > 2 || right.size > 2 || left.size + right.size > 3)
            return missing("Décris les étapes dans l’ordre après « via », séparées par « puis ». Chaque lieu sera choisi explicitement.")
        val from = trim(left.first())
        val to = trim(right.first())
        val stops = (left.drop(1) + right.drop(1)).flatMap { it.split(Regex("\\s+puis\\s+", RegexOption.IGNORE_CASE)) }.map(::trim)
        if (stops.any { Regex("\\s+et\\s+", RegexOption.IGNORE_CASE).containsMatchIn(it) })
            return missing("Sépare les étapes par « puis » pour lever l’ambiguïté sur leurs noms et leur ordre.")
        if (stops.size > 15 || (listOf(from, to) + stops).any { it.length !in 3..200 || unknownPlace(it) })
            return missing("Précise chaque lieu nommé et son ordre. Les positions personnelles inconnues et les contraintes non comprises ne seront pas remplacées par des coordonnées supposées.")
        val clean = flat(original)
        val shape = when {
            Regex("\\baller[ -]retour\\b").containsMatchIn(clean) -> RouteShape.OUT_AND_BACK
            Regex("\\b(?:circuit|boucle)\\b").containsMatchIn(clean) -> RouteShape.CIRCUIT
            stops.isNotEmpty() -> RouteShape.ORDERED
            else -> RouteShape.POINT_TO_POINT
        }
        if (shape == RouteShape.CIRCUIT && stops.size > 14)
            return missing("Ce circuit demande trop d’étapes avec le retour au départ. Prépare plusieurs trajets pour conserver tous les points de passage.")
        if (shape == RouteShape.OUT_AND_BACK && stops.size > 7)
            return missing("Cet aller-retour demande trop d’étapes. Prépare plusieurs trajets pour conserver tous les points de passage.")
        return resolution(AssistantItineraryRequest(from, to, travel(original), words.preferences, stops, shape))
    }

    fun travel(original: String): TravelMode {
        val clean = flat(original)
        return when {
            Regex("\\b(?:velo|cyclisme|cyclable|pedaler)\\b").containsMatchIn(clean) -> TravelMode.BIKE
            Regex("\\b(?:pied|marche|marchant|randonnee)\\b").containsMatchIn(clean) -> TravelMode.WALK
            else -> TravelMode.RUN
        }
    }

    fun resolution(request: AssistantItineraryRequest) = AssistantIntentResolution(
        AssistantExecutableIntent.Itinerary(request), "Je peux rechercher chaque lieu puis calculer le trajet. Choisis le départ, chaque étape et l’arrivée exacts avant le calcul.",
        listOf("Départ déclaré : ${request.departure}.", "Arrivée déclarée : ${request.arrival}.",
            "Type de trajet : ${request.shapeFr}.",
            "La distance et la durée du trajet ne sont pas encore connues.") +
            request.stops.mapIndexed { index, name -> "Étape ${index + 1} obligatoire dans cet ordre : $name." } + request.preferences.facts(request.travel), "Préparer ce trajet")
}
