package com.programmesport.map

import com.programmesport.GeoPoint

/**
 * Longitudes autour de l'antiméridien (±180°). Un tracé qui traverse 180° (Fidji, Tchoukotka,
 * Aléoutiennes) est continu sur la Terre mais saute de 360° en coordonnées : l'interpolation, la
 * projection locale et la simplification travaillent donc sur l'écart de longitude le plus court.
 * Les distances (haversine) n'en ont pas besoin. Réponse à la revue Work du 7 octobre 2026.
 */
object GeoWrap {
    /** Écart de longitude le plus court de `from` vers `to`, dans ]-180 ; 180]. */
    fun deltaLon(from: Double, to: Double): Double {
        val d = (to - from) % 360.0
        return when {
            d > 180.0 -> d - 360.0
            d <= -180.0 -> d + 360.0
            else -> d
        }
    }

    /** Longitude ramenée dans [-180 ; 180[. */
    fun normalizeLon(lon: Double): Double {
        val l = ((lon + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
        return if (l == -0.0) 0.0 else l
    }

    /** Point à la fraction `f` du segment [a, b], par le plus court chemin en longitude. Altitude non interpolée. */
    fun interpolate(a: GeoPoint, b: GeoPoint, f: Double): GeoPoint {
        val lat = a.lat + (b.lat - a.lat) * f
        // Hors antiméridien, la formule directe : mêmes octets qu'avant, sommets restitués exactement.
        if (kotlin.math.abs(b.lon - a.lon) <= 180.0) return GeoPoint(lat, a.lon + (b.lon - a.lon) * f)
        return GeoPoint(lat, normalizeLon(a.lon + deltaLon(a.lon, b.lon) * f))
    }

    /** Longitudes « déroulées » : chaque point suit le précédent par l'écart le plus court (valeurs hors ±180 possibles). */
    fun unwrapped(points: List<GeoPoint>): DoubleArray {
        val out = DoubleArray(points.size)
        for (i in points.indices) out[i] = if (i == 0) points[0].lon else out[i - 1] + deltaLon(points[i - 1].lon, points[i].lon)
        return out
    }
}
