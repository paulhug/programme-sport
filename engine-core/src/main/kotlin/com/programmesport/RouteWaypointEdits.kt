package com.programmesport

import kotlinx.serialization.Serializable

@Serializable
data class RouteWaypointChange(val before: List<RouteWaypoint>, val after: List<RouteWaypoint>) {
    fun undo(current: List<RouteWaypoint>): List<RouteWaypoint> {
        RouteWaypointEdits.validate(before); RouteWaypointEdits.validate(after)
        require(current == after) { "Annulation périmée ; les étapes ont changé" }
        return before
    }
}

/** Atomic edits; no geometry is constructed or connected here. */
object RouteWaypointEdits {
    fun validate(stops: List<RouteWaypoint>) {
        require(stops.size <= 16)
        require(stops.all { it.id.isNotBlank() && it.id.length <= 100 && it.label.length <= 240 && it.point.valid() })
        require(stops.map { it.id }.distinct().size == stops.size)
    }
    fun change(before: List<RouteWaypoint>, after: List<RouteWaypoint>): RouteWaypointChange {
        validate(before); validate(after)
        return RouteWaypointChange(before.toList(), after.toList())
    }
    private fun index(stops: List<RouteWaypoint>, id: String): Int = stops.indexOfFirst { it.id == id }
        .also { require(it >= 0) { "Étape introuvable ; la modification n’est pas appliquée" } }
    fun insert(stops: List<RouteWaypoint>, at: Int, stop: RouteWaypoint): RouteWaypointChange {
        require(at in 0..stops.size)
        return change(stops, stops.toMutableList().also { it.add(at, stop) })
    }
    fun replace(stops: List<RouteWaypoint>, id: String, label: String, point: GeoPoint): RouteWaypointChange {
        val at = index(stops, id)
        return change(stops, stops.toMutableList().also { it[at] = it[at].copy(label = label, point = point) })
    }
    fun remove(stops: List<RouteWaypoint>, id: String): RouteWaypointChange =
        change(stops, stops.toMutableList().also { it.removeAt(index(stops, id)) })
    fun move(stops: List<RouteWaypoint>, id: String, to: Int): RouteWaypointChange {
        require(to in stops.indices)
        return change(stops, stops.toMutableList().also { it.add(to, it.removeAt(index(stops, id))) })
    }
}
