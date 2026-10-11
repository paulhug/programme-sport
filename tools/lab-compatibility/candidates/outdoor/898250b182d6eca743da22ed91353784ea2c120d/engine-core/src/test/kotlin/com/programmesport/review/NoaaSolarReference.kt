package com.programmesport.review

import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Référence INDÉPENDANTE pour la revue de `SunlightWindows` : équations du NOAA Solar Calculator
 * (feuille « NOAA_Solar_Calculations_day », https://gml.noaa.gov/grad/solcalc/calcdetails.html ;
 * travail du gouvernement fédéral américain, domaine public), réécrites ici à partir des formules
 * publiées. Élévation géométrique du centre du Soleil à un instant UTC ; les passages d'horizon
 * sont cherchés au pas d'UNE minute (pas de bissection, pas de balayage horaire).
 * Seuil : −0,833° (réfraction standard + demi-diamètre), comme `SunlightWindows.HORIZON_DEG`.
 */
object NoaaSolarReference {
    fun elevationDeg(lat: Double, lon: Double, utcMillis: Long): Double {
        val jd = utcMillis / 86_400_000.0 + 2440587.5
        val t = (jd - 2451545.0) / 36525.0
        val l0 = (280.46646 + t * (36000.76983 + t * 0.0003032)).mod(360.0)
        val m = 357.52911 + t * (35999.05029 - 0.0001537 * t)
        val e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
        val mr = Math.toRadians(m)
        val c = sin(mr) * (1.914602 - t * (0.004817 + 0.000014 * t)) + sin(2 * mr) * (0.019993 - 0.000101 * t) + sin(3 * mr) * 0.000289
        val trueLong = l0 + c
        val appLong = trueLong - 0.00569 - 0.00478 * sin(Math.toRadians(125.04 - 1934.136 * t))
        val obliqMean = 23 + (26 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60) / 60
        val obliqCorr = obliqMean + 0.00256 * cos(Math.toRadians(125.04 - 1934.136 * t))
        val decl = asin(sin(Math.toRadians(obliqCorr)) * sin(Math.toRadians(appLong)))
        val y = tan(Math.toRadians(obliqCorr / 2)).let { it * it }
        val l0r = Math.toRadians(l0)
        val eqTime = 4 * Math.toDegrees(y * sin(2 * l0r) - 2 * e * sin(mr) + 4 * e * y * sin(mr) * cos(2 * l0r) -
            0.5 * y * y * sin(4 * l0r) - 1.25 * e * e * sin(2 * mr))
        val minutesUtc = ((utcMillis.mod(86_400_000L)).toDouble()) / 60_000.0
        val trueSolarTime = (minutesUtc + eqTime + 4 * lon).mod(1440.0)
        val hourAngle = if (trueSolarTime / 4 < 0) trueSolarTime / 4 + 180 else trueSolarTime / 4 - 180
        val zen = acos((sin(Math.toRadians(lat)) * sin(decl) + cos(Math.toRadians(lat)) * cos(decl) * cos(Math.toRadians(hourAngle))).coerceIn(-1.0, 1.0))
        return 90 - Math.toDegrees(zen)
    }

    data class Crossing(val utcMillis: Long, val rising: Boolean)

    /** Tous les passages de −0,833° dans [from, to), pas d'une minute. */
    fun crossings(lat: Double, lon: Double, from: Long, to: Long): List<Crossing> {
        val out = mutableListOf<Crossing>()
        var prev = elevationDeg(lat, lon, from) + 0.833
        var t = from
        while (t < to) {
            val n = t + 60_000L
            val cur = elevationDeg(lat, lon, n) + 0.833
            if (prev < 0 && cur >= 0) out += Crossing(n, true)
            if (prev >= 0 && cur < 0) out += Crossing(n, false)
            prev = cur; t = n
        }
        return out
    }
}
