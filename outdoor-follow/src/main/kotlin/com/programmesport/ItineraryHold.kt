package com.programmesport

/**
 * Demande d'itinéraire tenue pendant qu'un calcul peut encore revenir.
 *
 * Les éditions passent par [RouteWaypointEdits]. La géométrie n'est pas fabriquée ici :
 * [RouteItinerary.points] sert seulement à savoir si une demande est calculable, jamais comme tracé.
 * Un résultat asynchrone n'est publié que s'il porte le [revision] capturé au lancement ET l'empreinte
 * de [RouteFreshness]. Une modification ou [cancel] invalide le jeton, même si l'empreinte redevient
 * identique après une annulation d'édition.
 *
 * Une géométrie déjà acceptée est conservée dans [archivedPoints]. Elle n'est le parcours courant
 * que lorsque [status] vaut [Status.CURRENT].
 */
class ItineraryHold(
    origin: GeoPoint,
    waypoints: List<RouteWaypoint>,
    shape: RouteShape,
    travel: TravelMode,
    route: RunningRoute? = null,
    sourceAvailable: Boolean = true,
) {
    enum class Status {
        /** La géométrie tenue correspond encore à la demande. */
        CURRENT,
        /** La demande a changé, elle est calculable, et une source est disponible. */
        NEEDS_RECALC,
        /** [RouteItinerary.points] refuse la demande. Aucune ligne n'est produite à la place. */
        RECALC_IMPOSSIBLE,
        /** Le fichier importé ne dessert plus les étapes. Sa géométrie n'est pas remplacée. */
        IMPORTED_NOT_RECALCULABLE,
        /** Demande calculable, mais l'appelant n'a pas de graphe. Rien n'est interpolé. */
        SOURCE_INSUFFICIENT,
    }

    private var originPoint = origin
    private var stops = waypoints.toList()
    private var routeShape = shape
    private var travelMode = travel
    private var held = route
    private var sourceKnown = sourceAvailable

    /** Incrémenté à chaque édition, changement de forme ou de mode, déplacement du départ, et [cancel]. */
    var revision: Long = 0
        private set

    init {
        require(origin.valid()) { "Départ invalide" }
        RouteWaypointEdits.validate(stops)
    }

    fun request(): RouteFreshness.Request = RouteFreshness.Request(originPoint, stops, routeShape, travelMode)

    fun status(): Status {
        val route = held
        if (route != null && !RouteFreshness.check(route, request()).stale) return Status.CURRENT
        if (!requestPossible()) return Status.RECALC_IMPOSSIBLE
        if (route?.imported == true) return Status.IMPORTED_NOT_RECALCULABLE
        if (!sourceKnown) return Status.SOURCE_INSUFFICIENT
        return Status.NEEDS_RECALC
    }

    /** Faux pour un import, une demande refusée, ou une source absente. Ne lance pas de calcul. */
    fun recalculable(): Boolean = held?.imported != true && sourceKnown && requestPossible()

    /** Parcours à présenter. Null tant que l'ancienne géométrie ne correspond plus. */
    fun current(): RunningRoute? = held?.takeIf { status() == Status.CURRENT }

    /** Dernière géométrie acceptée, y compris lorsqu'elle n'est plus le parcours courant. */
    val archivedPoints: List<GeoPoint>? get() = held?.points

    fun insert(at: Int, stop: RouteWaypoint): RouteWaypointChange = edit(RouteWaypointEdits.insert(stops, at, stop))

    fun remove(id: String): RouteWaypointChange = edit(RouteWaypointEdits.remove(stops, id))

    fun move(id: String, to: Int): RouteWaypointChange = edit(RouteWaypointEdits.move(stops, id, to))

    fun replace(id: String, label: String, point: GeoPoint): RouteWaypointChange =
        edit(RouteWaypointEdits.replace(stops, id, label, point))

    /** Restaure les étapes. Le jeton d'un calcul lancé avant cette annulation reste refusé. */
    fun undo(change: RouteWaypointChange) {
        stops = change.undo(stops)
        revision += 1
    }

    fun setShape(next: RouteShape) {
        if (next == routeShape) return
        routeShape = next
        revision += 1
    }

    fun setTravel(next: TravelMode) {
        if (next == travelMode) return
        travelMode = next
        revision += 1
    }

    fun setOrigin(next: GeoPoint) {
        require(next.valid()) { "Départ invalide" }
        if (RouteMath.distance(originPoint, next) <= RouteFreshness.MOVE_TOLERANCE_M) return
        originPoint = next
        revision += 1
    }

    /** L'appelant déclare s'il dispose d'un graphe. Cette méthode n'en cherche pas. */
    fun setSourceAvailable(available: Boolean) {
        sourceKnown = available
    }

    /** Abandonne le calcul en cours sans modifier les étapes. */
    fun cancel() {
        revision += 1
    }

    /**
     * Publie [result] seulement pour le jeton courant et la demande courante.
     * Ne remplace jamais une géométrie importée par un autre tracé.
     */
    fun offer(result: RunningRoute, token: Long): RunningRoute? {
        if (token != revision) return null
        if (held?.imported == true) return null
        val published = RouteFreshness.publishable(result, request()) ?: return null
        held = published
        return published
    }

    private fun edit(change: RouteWaypointChange): RouteWaypointChange {
        stops = change.after
        revision += 1
        return change
    }

    private fun requestPossible(): Boolean = try {
        RouteItinerary.points(routeRequest())
        true
    } catch (_: IllegalArgumentException) {
        false
    }

    private fun routeRequest(): RouteRequest = RouteRequest(
        origin = originPoint,
        travel = travelMode,
        shape = routeShape,
        waypoints = stops,
        mode = when (travelMode) {
            TravelMode.BIKE -> RunMode.ROAD
            TravelMode.WALK -> RunMode.TRAIL
            TravelMode.RUN -> RunMode.EASY
        },
    )
}
