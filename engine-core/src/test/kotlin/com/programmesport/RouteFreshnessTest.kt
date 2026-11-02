package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteFreshnessTest {
    private val origin = GeoPoint(44.6567, 6.6500)
    private val a = RouteWaypoint("a", "Ceillac", GeoPoint(44.6669, 6.7790))
    private val b = RouteWaypoint("b", "Lac", GeoPoint(44.6420, 6.8080))
    private val c = RouteWaypoint("c", "Saint-Véran", GeoPoint(44.7010, 6.8680))
    private val stops = listOf(a, b, c)

    private fun route(w: List<RouteWaypoint> = stops, imported: Boolean = false) = RunningRoute(
        "r", "Trek", origin, listOf(origin, a.point, b.point, c.point), 1.0, null, null, mode = RunMode.TRAIL,
        computedAt = 0, waypoints = w, shape = RouteShape.ORDERED, travel = TravelMode.WALK, imported = imported,
    )
    private fun req(w: List<RouteWaypoint>, o: GeoPoint = origin) = RouteFreshness.Request(o, w, RouteShape.ORDERED, TravelMode.WALK)

    @Test
    fun `chaque edition atomique rend le trace perime, sauf renommer`() {
        val r = route()
        fun after(ch: RouteWaypointChange) = RouteFreshness.check(r, req(ch.after))
        assertEquals(setOf(RouteFreshness.Change.ADDED), after(RouteWaypointEdits.insert(stops, 1, RouteWaypoint("d", "Col", GeoPoint(44.65, 6.80)))).changes)
        assertEquals(setOf(RouteFreshness.Change.REMOVED), after(RouteWaypointEdits.remove(stops, "b")).changes)
        assertEquals(setOf(RouteFreshness.Change.REORDERED), after(RouteWaypointEdits.move(stops, "c", 0)).changes)
        val moved = after(RouteWaypointEdits.replace(stops, "b", "Lac", GeoPoint(44.6430, 6.8080)))
        assertEquals(setOf(RouteFreshness.Change.MOVED), moved.changes); assertEquals(setOf("b"), moved.waypointIds)
        assertTrue(moved.stale); assertNotNull(moved.noticeFr)
        val renamed = after(RouteWaypointEdits.replace(stops, "b", "Lac Miroir", b.point))
        assertEquals(setOf(RouteFreshness.Change.RENAMED), renamed.changes); assertFalse(renamed.stale); assertNull(renamed.noticeFr)
        // Un déplacement volontaire reste une modification, même sous le seuil de doublon.
        assertTrue(after(RouteWaypointEdits.replace(stops, "b", "Lac", GeoPoint(b.point.lat + 2e-5, b.point.lon))).stale)
        assertTrue(RouteFreshness.check(r, req(stops, GeoPoint(44.66, 6.65))).changes.contains(RouteFreshness.Change.ORIGIN_MOVED))
    }

    @Test
    fun `annuler rend le trace de nouveau valide`() {
        val ch = RouteWaypointEdits.move(stops, "a", 2)
        assertTrue(RouteFreshness.check(route(), req(ch.after)).stale)
        assertFalse(RouteFreshness.check(route(), req(ch.undo(ch.after))).stale)
    }

    @Test
    fun `barriere de publication - un resultat calcule pour d anciennes etapes est ecarte`() {
        val computed = route() // calcul lancé avant l'édition
        val edited = RouteWaypointEdits.remove(stops, "c").after
        assertNull(RouteFreshness.publishable(computed, req(edited)))
        assertNotNull(RouteFreshness.publishable(computed, req(stops)))
        // Les libellés n'entrent pas dans l'empreinte ; l'ordre et les positions oui.
        assertEquals(RouteFreshness.fingerprint(req(stops)), RouteFreshness.fingerprint(req(stops.map { it.copy(label = "x") })))
        assertTrue(RouteFreshness.fingerprint(req(stops)) != RouteFreshness.fingerprint(req(stops.reversed())))
        assertTrue(RouteFreshness.fingerprint(req(stops)) != RouteFreshness.fingerprint(RouteFreshness.Request(origin, stops, RouteShape.CIRCUIT, TravelMode.WALK)))
    }

    @Test
    fun `trace importe - signale, non recalculable, geometrie intacte`() {
        val r = route(imported = true)
        val v = RouteFreshness.check(r, req(RouteWaypointEdits.remove(stops, "a").after))
        assertTrue(v.stale); assertFalse(v.recalculable)
        assertTrue(v.noticeFr!!.contains("trace importée"))
        assertEquals(4, r.points.size)
    }

    @Test
    fun `editions concurrentes - seule la derniere demande publie`() {
        // Trois calculs lancés pour trois états successifs ; ils reviennent dans le désordre.
        val s1 = stops; val s2 = RouteWaypointEdits.remove(s1, "b").after; val s3 = RouteWaypointEdits.move(s2, "c", 0).after
        val results = listOf(route(s3), route(s1), route(s2))
        val current = req(s3)
        assertEquals(listOf(s3), results.mapNotNull { RouteFreshness.publishable(it, current) }.map { it.waypoints })
    }
    @Test fun aSmallConfirmedMapEditInvalidatesExactlyTheRequestUsedByPublication() {
        val edited = req(RouteWaypointEdits.replace(stops, "b", b.label,
            b.point.copy(lat = b.point.lat + 0.000005)).after)
        assertNull(RouteFreshness.publishable(route(), edited))
        assertTrue("A rejected old result must not still be called current", RouteFreshness.check(route(), edited).stale)
    }
}
