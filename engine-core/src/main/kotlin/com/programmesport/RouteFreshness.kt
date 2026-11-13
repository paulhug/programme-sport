package com.programmesport

import java.security.MessageDigest

/**
 * Géométrie périmée après modification des étapes (mandat Grok Outdoor 2027, §3.C/§3.D).
 *
 * Une géométrie calculée vaut pour les étapes, le départ, la forme et le mode avec lesquels elle a été
 * calculée (`RunningRoute.waypoints`, `origin`, `shape`, `travel`). Dès qu'une étape est ajoutée,
 * retirée, déplacée ou réordonnée, ce tracé ne dessert plus la demande : il ne doit être ni publié comme
 * résultat courant, ni exporté comme l'itinéraire voulu. Un simple renommage ne change pas le tracé.
 *
 * Complète le jeton de génération de `RouteController` (qui écarte un calcul ancien) : ici on compare le
 * CONTENU, ce qui couvre aussi un résultat arrivé « à temps » mais pour des étapes déjà modifiées, une
 * annulation (`RouteWaypointChange.undo`) qui rend un tracé de nouveau valide, et une restauration.
 * Pur, sans horloge ni réseau ; aucun recalcul ni raccord n'est fait ici.
 */
object RouteFreshness {
    /** Legacy stop/hold proximity tolerance; not the identity of a calculated request. */
    const val MOVE_TOLERANCE_M = 5.0
    // Request identity, not the itinerary's tolerance for duplicate stops or GPS accuracy.
    // Freshness and late-result publication must agree even for a small deliberate map edit.
    private fun coordinate(point: GeoPoint) = Math.round(point.lat * 1e7) to Math.round(point.lon * 1e7)

    enum class Change { ADDED, REMOVED, MOVED, REORDERED, RENAMED, ORIGIN_MOVED, SHAPE_CHANGED, TRAVEL_CHANGED }

    data class Request(val origin: GeoPoint, val waypoints: List<RouteWaypoint>, val shape: RouteShape, val travel: TravelMode) {
        companion object {
            fun of(route: RunningRoute) = Request(route.origin, route.waypoints, route.shape, route.travel)
        }
    }

    data class Verdict(
        val changes: Set<Change>,
        /** Étapes concernées (identifiants), pour situer la différence. */
        val waypointIds: Set<String>,
        /** Faux pour un tracé importé : sa géométrie vient du fichier et n'est pas recalculable ici. */
        val recalculable: Boolean,
    ) {
        /** Le tracé ne correspond plus à la demande : ne pas le présenter ni l'exporter comme courant. */
        val stale: Boolean get() = (changes - Change.RENAMED).isNotEmpty()
        val noticeFr: String? get() = when {
            !stale -> null
            recalculable -> "Les étapes ont changé depuis le calcul : ce tracé ne les dessert plus. Recalculez avant de l’utiliser ou de l’exporter."
            else -> "Les étapes ne correspondent plus à la trace importée : la géométrie du fichier est inchangée et ne passe pas forcément par elles."
        }
    }

    fun compare(computedFor: Request, current: Request, imported: Boolean = false): Verdict {
        val changes = mutableSetOf<Change>()
        val ids = mutableSetOf<String>()
        if (coordinate(computedFor.origin) != coordinate(current.origin)) changes += Change.ORIGIN_MOVED
        if (computedFor.shape != current.shape) changes += Change.SHAPE_CHANGED
        if (computedFor.travel != current.travel) changes += Change.TRAVEL_CHANGED
        val before = computedFor.waypoints.associateBy { it.id }
        val after = current.waypoints.associateBy { it.id }
        (after.keys - before.keys).let { if (it.isNotEmpty()) { changes += Change.ADDED; ids += it } }
        (before.keys - after.keys).let { if (it.isNotEmpty()) { changes += Change.REMOVED; ids += it } }
        (before.keys intersect after.keys).forEach { id ->
            val a = before.getValue(id); val b = after.getValue(id)
            if (coordinate(a.point) != coordinate(b.point)) { changes += Change.MOVED; ids += id }
            if (a.label != b.label) { changes += Change.RENAMED; ids += id }
        }
        val common = before.keys intersect after.keys
        val orderBefore = computedFor.waypoints.map { it.id }.filter { it in common }
        val orderAfter = current.waypoints.map { it.id }.filter { it in common }
        if (orderBefore != orderAfter) {
            changes += Change.REORDERED
            ids += orderBefore.zip(orderAfter).filter { (x, y) -> x != y }.flatMap { listOf(it.first, it.second) }
        }
        return Verdict(changes, ids, recalculable = !imported)
    }

    fun check(route: RunningRoute, current: Request): Verdict = compare(Request.of(route), current, route.imported)

    /**
     * Empreinte canonique de la demande (SHA-256) : seuls comptent les éléments qui déterminent la
     * géométrie (pas les libellés). Coordonnées arrondies à 1e-7° (~1 cm), indépendantes de la locale.
     */
    fun fingerprint(request: Request): String {
        fun p(g: GeoPoint) = "%d,%d".format(java.util.Locale.ROOT, Math.round(g.lat * 1e7), Math.round(g.lon * 1e7))
        val canonical = buildString {
            append("v1|").append(request.shape.name).append('|').append(request.travel.name).append('|').append(p(request.origin))
            request.waypoints.forEach { append('|').append(it.id.length).append(':').append(it.id).append('@').append(p(it.point)) }
        }
        return MessageDigest.getInstance("SHA-256").digest(canonical.encodeToByteArray()).joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }
    }

    /**
     * Barrière de publication : un résultat n'est accepté que si sa demande d'origine a la même
     * empreinte que la demande courante. Sinon `null` : il ne remplace pas l'affichage.
     */
    fun publishable(result: RunningRoute, current: Request): RunningRoute? =
        result.takeIf { fingerprint(Request.of(it)) == fingerprint(current) }
}
