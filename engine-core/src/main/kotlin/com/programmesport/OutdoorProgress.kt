package com.programmesport

import kotlin.math.*

enum class OutdoorProgressReason {
    RELIABLE, NO_ROUTE, NO_FIX, STALE, APPROXIMATE, LOW_ACCURACY, OFF_ROUTE, AMBIGUOUS,
}

/**
 * Distances along the actual source geometry, not distance travelled by the user. The
 * accuracy bounds indicate the reported horizontal uncertainty, not guaranteed error limits.
 * No route matching result is written to the journal or exported.
 */
data class OutdoorRouteProgress(
    val distanceToTraceM: Double? = null,
    val distanceLowerBoundM: Double? = null,
    val distanceUpperBoundM: Double? = null,
    val routeDistanceM: Double? = null,
    val progressM: Double? = null,
    val progressFraction: Double? = null,
    val remainingM: Double? = null,
    val nextWaypoint: RouteWaypoint? = null,
    val nextWaypointIndex: Int? = null,
    val distanceToNextWaypointM: Double? = null,
    val snappedPoint: GeoPoint? = null,
    val segmentIndex: Int? = null,
    val reason: OutdoorProgressReason = OutdoorProgressReason.NO_FIX,
) {
    val reliable: Boolean get() = reason == OutdoorProgressReason.RELIABLE
}

/** Conservative foreground route matching. Separate source segments never gain a join. */
object OutdoorProgress {
    const val MAX_FIX_AGE_MILLIS = 30_000L
    const val MAX_PROGRESS_ACCURACY_M = 50.0

    /** Keep actual Android coordinates. A short-lived precise observation should not be
     * replaced by a much poorer provider callback merely because it arrived one second later.
     * After ten seconds without comparable precision, a newer coarse observation wins again;
     * its real age and uncertainty remain visible. No interpolation or route snapping. */
    fun acceptedFix(
        previous: OutdoorLocationFix?,
        incoming: OutdoorLocationFix,
        nowElapsedRealtimeNanos: Long,
    ): OutdoorLocationFix? {
        val old = previous?.takeIf { it.fresh(nowElapsedRealtimeNanos, MAX_FIX_AGE_MILLIS) }
        if (!incoming.fresh(nowElapsedRealtimeNanos, MAX_FIX_AGE_MILLIS)) return old
        if (old == null) return incoming
        if (incoming.elapsedRealtimeNanos < old.elapsedRealtimeNanos) return old
        val oldAccuracy = old.accuracyM
        val newAccuracy = incoming.accuracyM
        if (incoming.elapsedRealtimeNanos == old.elapsedRealtimeNanos)
            return if (newAccuracy != null && (oldAccuracy == null || newAccuracy < oldAccuracy)) incoming else old
        val recentPrecise = oldAccuracy != null && old.ageMillis(nowElapsedRealtimeNanos)!! <= 10_000L
        val muchWorse = newAccuracy == null || oldAccuracy != null && newAccuracy > max(50.0, oldAccuracy * 2)
        return if (recentPrecise && muchWorse) old else incoming
    }

    fun calculate(
        route: RunningRoute?,
        fix: OutdoorLocationFix?,
        nowElapsedRealtimeNanos: Long,
        permission: OutdoorLocationPermission,
    ): OutdoorRouteProgress {
        val edges = route?.let(::edges).orEmpty()
        if (edges.isEmpty()) return OutdoorRouteProgress(reason = OutdoorProgressReason.NO_ROUTE)
        val total = edges.last().startM + edges.last().lengthM
        val empty = OutdoorRouteProgress(routeDistanceM = total)
        if (permission == OutdoorLocationPermission.NONE || fix == null || !fix.valid()) return empty
        if (!fix.fresh(nowElapsedRealtimeNanos, MAX_FIX_AGE_MILLIS))
            return empty.copy(reason = OutdoorProgressReason.STALE)

        val matches = edges.map { project(fix.point, it) }
        val nearest = matches.minBy { it.distanceM }
        val accuracy = fix.accuracyM
        val distance = empty.copy(
            distanceToTraceM = nearest.distanceM,
            distanceLowerBoundM = accuracy?.let { max(0.0, nearest.distanceM - it) },
            distanceUpperBoundM = accuracy?.let { nearest.distanceM + it },
        )
        if (permission == OutdoorLocationPermission.APPROXIMATE)
            return distance.copy(reason = OutdoorProgressReason.APPROXIMATE)
        if (accuracy == null || accuracy > MAX_PROGRESS_ACCURACY_M)
            return distance.copy(reason = OutdoorProgressReason.LOW_ACCURACY)
        if (nearest.distanceM > max(25.0, accuracy))
            return distance.copy(reason = OutdoorProgressReason.OFF_ROUTE)

        // Two distant positions along the route inside the uncertainty corridor can describe
        // the same fix (crossing, parallel paths, loop start/end, outward/return leg). Do not
        // choose a branch by list order and pretend to know the user's progression.
        val corridor = nearest.distanceM + max(8.0, accuracy)
        val nearbyProgress = max(30.0, accuracy * 2)
        if (matches.any { it.distanceM <= corridor && abs(it.progressM - nearest.progressM) > nearbyProgress })
            return distance.copy(reason = OutdoorProgressReason.AMBIGUOUS)

        val next = nextWaypoint(route!!, edges, nearest, accuracy)
        // A later independent component is not a known reachable continuation. Its actual
        // edges remain counted in the geometry total, but no remaining journey is asserted.
        val remaining = if (hasGapAfter(route, nearest.edge.segmentIndex)) null else total - nearest.progressM
        return distance.copy(
            progressM = nearest.progressM,
            progressFraction = (nearest.progressM / total).coerceIn(0.0, 1.0),
            remainingM = remaining?.coerceAtLeast(0.0),
            nextWaypoint = next?.waypoint,
            nextWaypointIndex = next?.index,
            distanceToNextWaypointM = next?.let { max(0.0, it.match.progressM - nearest.progressM) },
            snappedPoint = nearest.point,
            segmentIndex = nearest.edge.segmentIndex,
            reason = OutdoorProgressReason.RELIABLE,
        )
    }

    private data class Edge(
        val segmentIndex: Int,
        val a: GeoPoint,
        val b: GeoPoint,
        val startM: Double,
        val lengthM: Double,
    )

    private data class Match(val edge: Edge, val point: GeoPoint, val distanceM: Double, val fraction: Double) {
        val progressM: Double get() = edge.startM + edge.lengthM * fraction
    }

    private fun edges(route: RunningRoute): List<Edge> {
        val segments = RouteMath.segments(route)
        if (route.points.size !in 2..20_000 || route.points.any { !it.valid() } ||
            segments.any { it.isEmpty() } || segments.flatten() != route.points) return emptyList()
        var start = 0.0
        return buildList {
            segments.forEachIndexed { index, points ->
                points.zipWithNext().forEach { (a, b) ->
                    val length = RouteMath.distance(a, b)
                    if (length > 0.01) {
                        add(Edge(index, a, b, start, length))
                        start += length
                    }
                }
            }
        }
    }

    private fun hasGapAfter(route: RunningRoute, segmentIndex: Int): Boolean =
        RouteMath.segments(route).drop(segmentIndex).zipWithNext().any { (a, b) ->
            RouteMath.distance(a.last(), b.first()) > 0.01
        }

    private data class Next(val waypoint: RouteWaypoint, val index: Int, val match: Match)
    private data class Milestone(val waypoint: RouteWaypoint, val terminal: Boolean = false)

    private fun nextWaypoint(route: RunningRoute, edges: List<Edge>, current: Match, accuracy: Double): Next? {
        val waypoints = buildList {
            addAll(route.waypoints)
            if (route.shape == RouteShape.OUT_AND_BACK && route.waypoints.isNotEmpty())
                addAll(route.waypoints.dropLast(1).reversed())
            if (isEmpty() || route.closed && lastOrNull()?.point?.let { RouteMath.distance(it, route.origin) > 5 } != false)
                add(RouteWaypoint("${route.id}:trace-end", "Arrivée du tracé", route.points.last()))
        }
        val milestones = waypoints.mapIndexed { index, waypoint ->
            Milestone(waypoint, index == waypoints.lastIndex &&
                RouteMath.distance(waypoint.point, route.points.last()) <= 25.0)
        }
        var earliest = 0.0
        for ((index, milestone) in milestones.withIndex()) {
            val waypoint = milestone.waypoint
            val candidates = if (milestone.terminal) {
                val last = edges.last()
                // On a closed loop the origin occurs both at progress zero and at arrival.
                // The terminal stop belongs to the actual final edge occurrence. A trailing
                // isolated source point is not connected to that edge and cannot become it.
                if (RouteMath.distance(last.b, route.points.last()) > 0.01) return null
                listOf(Match(last, last.b, RouteMath.distance(waypoint.point, last.b), 1.0))
            } else edges.map { project(waypoint.point, it) }
            val onward = candidates.filter { it.progressM >= earliest - 0.00001 }
            val closest = onward.minOfOrNull { it.distanceM } ?: return null
            // A geocoded village/lake centre is not the routed access. A gap to that stop must
            // not become an invented distance over an unvalidated straight connector.
            if (closest > 25.0) return null
            val target = onward.filter { it.distanceM <= closest + 0.1 }.minBy { it.progressM }
            // A repeated stop must be encountered later along the supplied geometry. Reusing
            // the previous occurrence would skip a required return or repeat at that place.
            earliest = target.progressM + 0.01
            if (target.edge.segmentIndex < current.edge.segmentIndex ||
                target.progressM + max(5.0, accuracy) < current.progressM) continue
            val between = RouteMath.segments(route).subList(
                current.edge.segmentIndex,
                target.edge.segmentIndex + 1,
            )
            if (between.zipWithNext().any { (a, b) -> RouteMath.distance(a.last(), b.first()) > 0.01 }) return null
            return Next(waypoint, index, target)
        }
        return null
    }

    /** Spherical projection on the source edge's minor arc; handles longitude ±180 correctly. */
    private fun project(point: GeoPoint, edge: Edge): Match {
        val p = Vector.of(point)
        val a = Vector.of(edge.a)
        val b = Vector.of(edge.b)
        val cross = a.cross(b)
        if (cross.length() > 1e-12) {
            val normal = cross.unit()
            val projected = (p - normal * p.dot(normal))
            if (projected.length() > 1e-12) {
                val q = projected.unit().let { if (it.dot(p) >= 0) it else it * -1.0 }
                val arc = a.angle(b)
                val fromStart = a.angle(q)
                val toEnd = q.angle(b)
                if (abs(fromStart + toEnd - arc) <= 1e-8) {
                    val snapped = q.point()
                    return Match(edge, snapped, RouteMath.distance(point, snapped), (fromStart / arc).coerceIn(0.0, 1.0))
                }
            }
        }
        val fromStart = RouteMath.distance(point, edge.a)
        val toEnd = RouteMath.distance(point, edge.b)
        return if (fromStart <= toEnd) Match(edge, edge.a, fromStart, 0.0)
        else Match(edge, edge.b, toEnd, 1.0)
    }

    private data class Vector(val x: Double, val y: Double, val z: Double) {
        operator fun minus(v: Vector) = Vector(x - v.x, y - v.y, z - v.z)
        operator fun times(scale: Double) = Vector(x * scale, y * scale, z * scale)
        fun dot(v: Vector) = x * v.x + y * v.y + z * v.z
        fun cross(v: Vector) = Vector(y * v.z - z * v.y, z * v.x - x * v.z, x * v.y - y * v.x)
        fun length() = sqrt(dot(this))
        fun unit() = this * (1.0 / length())
        fun angle(v: Vector) = atan2(cross(v).length(), dot(v))
        fun point() = GeoPoint(Math.toDegrees(asin(z.coerceIn(-1.0, 1.0))), Math.toDegrees(atan2(y, x)))
        companion object {
            fun of(point: GeoPoint): Vector {
                val lat = Math.toRadians(point.lat)
                val lon = Math.toRadians(point.lon)
                return Vector(cos(lat) * cos(lon), cos(lat) * sin(lon), sin(lat))
            }
        }
    }
}
