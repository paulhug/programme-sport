package com.programmesport.experience.outdoor

import com.programmesport.GeoPoint
import kotlin.math.abs

/**
 * Longitudes déroulées pour dessiner le plus court arc.
 * Deux tronçons distincts ne sont pas réunis. Aucun point n'est créé.
 */
object GeoSpan2027 {
    fun crossesAntimeridian(a: GeoPoint, b: GeoPoint): Boolean = abs(a.lon - b.lon) > 180.0

    fun unwrapped(points: List<GeoPoint>): List<Double> {
        if (points.isEmpty()) return emptyList()
        val out = ArrayList<Double>(points.size)
        var cursor = points.first().lon
        out += cursor
        points.drop(1).forEach { point ->
            var lon = point.lon
            while (lon - cursor > 180.0) lon -= 360.0
            while (cursor - lon > 180.0) lon += 360.0
            cursor = lon
            out += lon
        }
        return out
    }
}
