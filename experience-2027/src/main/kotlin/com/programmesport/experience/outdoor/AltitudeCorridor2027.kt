package com.programmesport.experience.outdoor

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RunningRoute
import java.security.MessageDigest
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.serialization.Serializable

/**
 * Emplacements à interroger le long du corridor d'un parcours déjà reçu.
 * L'altitude n'est jamais calculée ici : seule une réponse sourcée la remplit.
 * Les coupures entre segments ne reçoivent aucun point.
 */
@Serializable
data class AltitudeProbe(val lat: Double, val lon: Double, val alongM: Double, val offsetM: Double) {
    override fun toString() = "AltitudeProbe(alongM=$alongM, offsetM=$offsetM)"
}

@Serializable
data class AltitudeSample(
    val lat: Double,
    val lon: Double,
    val zM: Double? = null,
    val alongM: Double = 0.0,
    val offsetM: Double = 0.0,
    val sourceFr: String = "",
) {
    override fun toString() = if (zM == null) "AltitudeSample(trou)" else "AltitudeSample(z=$zM)"
}

@Serializable
data class AltitudeGrid(
    val routeId: String,
    val stamp: String,
    val fetchedAt: Long,
    val resource: String = "ign_rge_alti_wld",
    val sourceFr: String,
    val alongStepM: Double,
    val samples: List<AltitudeSample> = emptyList(),
) {
    val known: Int get() = samples.count { it.zM != null }
    val holes: Int get() = samples.size - known
    val summaryFr: String
        get() {
            val lines = samples.map { it.sourceFr.ifBlank { sourceFr } }.filter { it.isNotBlank() }.distinct()
            val ignOnly = lines.isNotEmpty() && lines.all { "IGN" in it && "Copernicus" !in it && "AWS Terrain" !in it }
            val head = if (ignOnly) "$known altitudes IGN reçues" else "$known altitudes reçues"
            val body = when {
                lines.isEmpty() -> sourceFr
                lines.size == 1 -> lines.single()
                else -> "Sources distinctes par cellule. " + lines.joinToString(" ")
            }
            return "$head, $holes manquantes laissées vides. $body"
        }
    override fun toString() = "AltitudeGrid(route=$routeId, known=$known, holes=$holes)"
}

data class SourcedAltitude(val lat: Double, val lon: Double, val zM: Double, val sourceFr: String)

data class ProbeLayout(val stepM: Double, val probes: List<AltitudeProbe>)

object AltitudeCorridor2027 {
    const val MAX_PROBES = 720
    private const val ALONG_M = 80.0
    private val OFFSETS_M = doubleArrayOf(-120.0, -40.0, 40.0, 120.0)
    const val SOURCE_FR = com.programmesport.IgnRelief.SOURCE_FR

    /**
     * Empreinte de toute la géométrie reçue. Un point intermédiaire modifié change l'empreinte :
     * une grille calculée sur l'ancien tracé n'est plus affichée.
     */
    fun stamp(route: RunningRoute): String {
        val digest = MessageDigest.getInstance("SHA-256")
        fun feed(text: String) = digest.update(text.toByteArray(Charsets.UTF_8))
        val segments = RouteMath.segments(route)
        feed("v2|${segments.size}|${route.points.size}|")
        segments.forEach { segment ->
            feed("s|${segment.size}|")
            segment.forEach { point -> feed("${point.lat.toBits()}|${point.lon.toBits()}|") }
        }
        route.points.forEach { point -> feed("p|${point.lat.toBits()}|${point.lon.toBits()}|") }
        return digest.digest().joinToString("") { "%02x".format(it) }.take(32)
    }

    fun fileId(routeId: String): String {
        val hex = MessageDigest.getInstance("SHA-256").digest(routeId.toByteArray()).joinToString("") { "%02x".format(it) }
        return "alti-" + hex.take(40)
    }

    /** Emplacements seulement. Le pas s'élargit pour rester sous le plafond, sans inventer d'altitude. */
    fun probes(route: RunningRoute): List<AltitudeProbe> = layout(route).probes

    fun layout(route: RunningRoute): ProbeLayout {
        val segments = RouteMath.segments(route).filter { it.size > 1 && it.all { point -> point.valid() } }
        if (segments.isEmpty()) return ProbeLayout(ALONG_M, emptyList())
        var step = ALONG_M
        var placed = place(segments, step)
        while (placed.size > MAX_PROBES && step < 640.0) {
            step *= 2
            placed = place(segments, step)
        }
        val kept = if (placed.size <= MAX_PROBES) placed else placed.filterIndexed { index, _ -> index % ((placed.size / MAX_PROBES) + 1) == 0 }.take(MAX_PROBES)
        return ProbeLayout(step, kept)
    }

    /** Une grille d'un autre tracé, ou sans échantillon, n'est pas affichée. */
    fun matching(route: RunningRoute, grid: AltitudeGrid?): AltitudeGrid? =
        grid?.takeIf { it.routeId == route.id && it.stamp == stamp(route) && it.samples.isNotEmpty() }

    /**
     * Enregistre seulement une réponse qui contient au moins une altitude.
     * Un échec du fournisseur doit remonter : il n'est pas transformé en trou.
     */
    fun record(route: RunningRoute, probes: List<AltitudeProbe>, values: List<Double?>, store: OfflineAltitudeStore, now: Long, stepM: Double = ALONG_M): String {
        if (probes.isEmpty()) return "Aucun emplacement à interroger sur ce parcours. Aucune grille n'est enregistrée."
        if (values.none { it != null }) return "Aucune altitude reçue. Aucune grille n'est enregistrée."
        val grid = grid(route.id, stamp(route), probes, values, now, stepM)
        store.save(grid)
        return grid.summaryFr
    }

    suspend fun prepare(
        route: RunningRoute,
        elevations: suspend (List<GeoPoint>) -> List<Double?>,
        store: OfflineAltitudeStore,
        now: Long,
    ): String {
        val planned = layout(route)
        val values = if (planned.probes.isEmpty()) emptyList() else elevations(planned.probes.map { GeoPoint(it.lat, it.lon) })
        return record(route, planned.probes, values, store, now, planned.stepM)
    }

    fun grid(routeId: String, stamp: String, probes: List<AltitudeProbe>, elevations: List<Double?>, fetchedAt: Long, alongStepM: Double = ALONG_M): AltitudeGrid {
        require(elevations.size == probes.size) { "Réponse d'altitude incomplète. Aucune grille n'est enregistrée." }
        val samples = probes.zip(elevations) { probe, z ->
            val kept = z?.takeIf { it.isFinite() && it in -500.0..9000.0 }
            AltitudeSample(probe.lat, probe.lon, kept, probe.alongM, probe.offsetM)
        }
        return AltitudeGrid(routeId, stamp, fetchedAt, sourceFr = SOURCE_FR, alongStepM = alongStepM, samples = samples)
    }

    fun sourced(grid: AltitudeGrid): List<SourcedAltitude> =
        grid.samples.mapNotNull { sample ->
            sample.zM?.let { SourcedAltitude(sample.lat, sample.lon, it, sample.sourceFr.ifBlank { grid.sourceFr }) }
        }

    /**
     * Enregistre une grille dont chaque cellule porte sa source.
     * Une valeur hors plage redevient un trou. Aucune altitude n'est inventée si tout est vide.
     */
    fun recordCells(
        route: RunningRoute,
        probes: List<AltitudeProbe>,
        cells: List<com.programmesport.CellAltitude>,
        store: OfflineAltitudeStore,
        now: Long,
        stepM: Double,
    ): String {
        if (probes.isEmpty()) return "Aucun emplacement à interroger sur ce parcours. Aucune grille n'est enregistrée."
        require(cells.size == probes.size) { "Réponse d'altitude incomplète. Aucune grille n'est enregistrée." }
        val samples = probes.zip(cells) { probe, cell ->
            val kept = cell.zM?.takeIf { it.isFinite() && it in -500.0..9000.0 }
            AltitudeSample(probe.lat, probe.lon, kept, probe.alongM, probe.offsetM, cell.sourceFr)
        }
        if (samples.none { it.zM != null }) return "Aucune altitude reçue. Aucune grille n'est enregistrée."
        val grid = AltitudeGrid(
            route.id,
            stamp(route),
            now,
            resource = "cellules",
            sourceFr = "Source indiquée sur chaque cellule.",
            alongStepM = stepM,
            samples = samples,
        )
        store.save(grid)
        return grid.summaryFr
    }

    suspend fun prepareWorld(
        route: RunningRoute,
        elevations: suspend (List<com.programmesport.GeoPoint>) -> List<com.programmesport.CellAltitude>,
        store: OfflineAltitudeStore,
        now: Long,
    ): String {
        val planned = layout(route)
        if (planned.probes.isEmpty()) return "Aucun emplacement à interroger sur ce parcours. Aucune grille n'est enregistrée."
        val cells = elevations(planned.probes.map { com.programmesport.GeoPoint(it.lat, it.lon) })
        return recordCells(route, planned.probes, cells, store, now, planned.stepM)
    }

    private fun place(segments: List<List<GeoPoint>>, step: Double): List<AltitudeProbe> {
        val out = ArrayList<AltitudeProbe>()
        segments.forEach { segment ->
            var travelled = 0.0
            var next = 0.0
            for (index in 0 until segment.lastIndex) {
                val start = segment[index]
                val end = segment[index + 1]
                val span = RouteMath.distance(start, end)
                if (!span.isFinite() || span <= 0.0) continue
                val heading = bearingDegrees(start, end)
                while (next <= travelled + span + 0.01 && out.size < MAX_PROBES * 4) {
                    val ratio = ((next - travelled) / span).coerceIn(0.0, 1.0)
                    val origin = GeoPoint(start.lat + (end.lat - start.lat) * ratio, start.lon + (end.lon - start.lon) * ratio)
                    OFFSETS_M.forEach { offset ->
                        val point = if (offset == 0.0) origin else RouteMath.destination(origin, kotlin.math.abs(offset), heading + if (offset > 0) 90.0 else -90.0)
                        if (point.valid()) out += AltitudeProbe(point.lat, point.lon, next, offset)
                    }
                    next += step
                    if (next > travelled + span + step) break
                }
                travelled += span
            }
        }
        return out
    }

    private fun bearingDegrees(start: GeoPoint, end: GeoPoint): Double {
        val lat1 = Math.toRadians(start.lat)
        val lat2 = Math.toRadians(end.lat)
        val dLon = Math.toRadians(end.lon - start.lon)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }
}
