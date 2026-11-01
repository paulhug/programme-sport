package com.programmesport

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.*
import kotlinx.serialization.json.*

/**
 * IA-6 (DIRECTION-IA §9) — préparer une sortie sur un parcours : lumière du jour, météo heure par heure sur la
 * durée de la sortie, points d'eau près du tracé. Tout est calculé ou lu par l'application ; l'IA ne fait que le dire.
 * Aucun réseau ici.
 */
object OutingPrep {

    /** Lever et coucher du soleil (équation de la NOAA, précision de l'ordre de la minute). null : soleil levé ou couché toute la journée. */
    data class Sun(val sunrise: ZonedDateTime, val sunset: ZonedDateTime)

    fun sun(date: LocalDate, at: GeoPoint, zone: ZoneId): Sun? {
        val n = date.dayOfYear
        val gamma = 2 * PI / 365 * (n - 1)
        val eqTime = 229.18 * (0.000075 + 0.001868 * cos(gamma) - 0.032077 * sin(gamma) - 0.014615 * cos(2 * gamma) - 0.040849 * sin(2 * gamma))
        val decl = 0.006918 - 0.399912 * cos(gamma) + 0.070257 * sin(gamma) - 0.006758 * cos(2 * gamma) + 0.000907 * sin(2 * gamma) -
            0.002697 * cos(3 * gamma) + 0.00148 * sin(3 * gamma)
        val lat = Math.toRadians(at.lat)
        val cosHa = cos(Math.toRadians(90.833)) / (cos(lat) * cos(decl)) - tan(lat) * tan(decl)
        if (cosHa !in -1.0..1.0) return null
        val ha = Math.toDegrees(acos(cosHa))
        fun utcMinutes(sign: Int) = 720 - 4 * (at.lon + sign * ha) - eqTime
        fun time(minutes: Double) = date.atStartOfDay(ZoneId.of("UTC")).plusSeconds((minutes * 60).roundToLong()).withZoneSameInstant(zone)
        return Sun(time(utcMinutes(1)), time(utcMinutes(-1)))
    }

    /** La marge de lumière : retour estimé comparé au coucher du soleil (minutes positives = avant la nuit). */
    fun daylightMarginMinutes(start: ZonedDateTime, durationMinutes: Int, sun: Sun): Long =
        java.time.Duration.between(start.plusMinutes(durationMinutes.toLong()), sun.sunset).toMinutes()

    // ── Météo heure par heure ──────────────────────────────────────────────────────────────────────────────────

    data class Hour(val at: LocalDateTime, val tempC: Double, val rainChance: Int?, val windKmh: Double?, val code: Int?)

    fun hourlyUrl(at: GeoPoint): String {
        require(at.valid())
        fun r(v: Double) = "%.1f".format(java.util.Locale.ROOT, Math.round(v * 10) / 10.0)
        return "https://api.open-meteo.com/v1/forecast?latitude=${r(at.lat)}&longitude=${r(at.lon)}" +
            "&hourly=temperature_2m,precipitation_probability,wind_speed_10m,weather_code&timezone=auto&forecast_days=2"
    }

    fun parseHourly(text: String): List<Hour> = runCatching {
        val h = Json.parseToJsonElement(text).jsonObject["hourly"]?.jsonObject ?: return emptyList()
        fun col(k: String) = (h[k] as? JsonArray)?.map { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
        val time = col("time"); val t = col("temperature_2m"); val p = col("precipitation_probability"); val w = col("wind_speed_10m"); val c = col("weather_code")
        time.indices.mapNotNull { i ->
            val at = time[i]?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() } ?: return@mapNotNull null
            val temp = t.getOrNull(i)?.toDoubleOrNull()?.takeIf { it in -60.0..60.0 } ?: return@mapNotNull null
            Hour(at, temp, p.getOrNull(i)?.toDoubleOrNull()?.toInt()?.coerceIn(0, 100), w.getOrNull(i)?.toDoubleOrNull(), c.getOrNull(i)?.toDoubleOrNull()?.toInt())
        }
    }.getOrDefault(emptyList())

    /** Les heures couvertes par la sortie (heure de départ arrondie à l'heure inférieure, jusqu'au retour estimé). */
    fun window(hours: List<Hour>, start: LocalDateTime, durationMinutes: Int): List<Hour> {
        val from = start.withMinute(0).withSecond(0).withNano(0)
        val until = start.plusMinutes(durationMinutes.toLong())
        return hours.filter { !it.at.isBefore(from) && !it.at.isAfter(until) }
    }

    fun weatherFr(window: List<Hour>): String {
        if (window.isEmpty()) return "Météo heure par heure indisponible pour ce créneau."
        val lo = window.minOf { it.tempC }.roundToInt(); val hi = window.maxOf { it.tempC }.roundToInt()
        val rain = window.mapNotNull { it.rainChance }.maxOrNull()
        val wind = window.mapNotNull { it.windKmh }.maxOrNull()
        val skies = window.map { DayWeather.sky(it.code) }.distinct().take(3).joinToString(", puis ")
        return "Météo pendant la sortie (${window.first().at.toLocalTime()}–${window.last().at.toLocalTime()}) : $skies, " +
            (if (lo == hi) "$lo °C" else "$lo à $hi °C") + (rain?.let { ", risque de pluie jusqu'à $it %" } ?: "") +
            (wind?.let { ", vent jusqu'à ${it.roundToInt()} km/h" } ?: "") + ". Source : Open-Meteo."
    }

    // ── Eau près du tracé ──────────────────────────────────────────────────────────────────────────────────────

    data class WaterStop(val name: String, val atKm: Double, val offsetM: Int, val waterFr: String)

    /** Les points d'eau à [maxOffsetM] au plus du tracé, rangés dans l'ordre du parcours, avec leur kilomètre. */
    fun waterAlong(points: List<GeoPoint>, places: List<OsmPlaces.Place>, maxOffsetM: Double = 300.0): List<WaterStop> {
        if (points.size < 2) return emptyList()
        val cumulative = DoubleArray(points.size)
        for (i in 1 until points.size) cumulative[i] = cumulative[i - 1] + RouteMath.distance(points[i - 1], points[i])
        return places.filter { it.kind == "WATER" }.mapNotNull { place ->
            val p = GeoPoint(place.lat, place.lon)
            val (index, d) = points.withIndex().map { (i, q) -> i to RouteMath.distance(p, q) }.minBy { it.second }
            if (d > maxOffsetM) null else WaterStop(place.name, cumulative[index] / 1000, d.roundToInt(), place.waterFr.ifBlank { "Potabilité inconnue." })
        }.sortedBy { it.atKm }.distinctBy { (it.atKm * 10).roundToInt() to it.name }
    }

    fun waterFr(stops: List<WaterStop>, failed: Boolean): String = when {
        failed -> "Points d'eau : ${OsmPlaces.FAILURE_FR}"
        stops.isEmpty() -> "Aucun point d'eau cartographié à moins de 300 m du tracé (cela ne prouve pas qu'il n'y en a pas) : prévois ton eau."
        else -> "Points d'eau cartographiés près du tracé : " + stops.take(6).joinToString(" ; ") {
            "km ${"%.1f".format(java.util.Locale.FRANCE, it.atKm)} · ${it.name} (à ${it.offsetM} m) · ${it.waterFr}"
        } + ". ${OsmPlaces.LICENCE}."
    }
}
