package com.programmesport.nav

import com.programmesport.OfflineCoverage
import com.programmesport.RunningRoute
import java.util.Collections

/** One live guidance owner, never a route-ID cache or a persisted second trace. */
internal class GuidanceRouteGeometry(source:RunningRoute) {
    private fun <T> frozen(items:List<T>):List<T> = Collections.unmodifiableList(ArrayList(items))
    private val points=frozen(source.points)
    val route=source.copy(points=points,
        segments=frozen(source.segments.map {if(it===source.points)points else frozen(it)}),
        waypoints=frozen(source.waypoints))
    // Same canonical function as restore/coverage. Capturing first keeps the index and key
    // coherent even if an importer later replaces/mutates its working lists under the same ID.
    val key=OfflineCoverage.geometryKey(route)
}
