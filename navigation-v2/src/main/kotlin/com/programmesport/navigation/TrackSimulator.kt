package com.programmesport.navigation

import com.programmesport.GeoPoint
import com.programmesport.map.RouteIndex
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Déplacements SIMULÉS sur un itinéraire, pour les tests et la recette sans terrain. Chaque
 * position produite porte `FixSource.SIMULATED` : elle ne peut pas être confondue avec une sortie
 * réelle. Déterministe (graine fixe).
 *
 * Le scénario décrit, en distance le long du parcours, ce qui arrive : écart latéral (détour),
 * coupure du signal, précision dégradée, position aberrante isolée, raccourci (saut en avant).
 */
class TrackSimulator(private val index: RouteIndex, private val seed: Int = 7) {
    sealed interface Event {
        /** Marcher décalé de `offsetM` sur la gauche (négatif : droite) entre deux distances. */
        data class Detour(val fromM: Double, val toM: Double, val offsetM: Double) : Event
        /** Aucune position entre deux distances (tunnel, gorge, téléphone en poche). */
        data class Dropout(val fromM: Double, val toM: Double) : Event
        data class Imprecise(val fromM: Double, val toM: Double, val accuracyM: Double) : Event
        /** Une seule position fausse, à `offsetM` du tracé. */
        data class Outlier(val atM: Double, val offsetM: Double) : Event
        /** Arrivé à `atM`, la personne réapparaît à `toM` (raccourci hors itinéraire, transport). */
        data class Jump(val atM: Double, val toM: Double, val seconds: Long) : Event
        /** Arrêt sur place pendant `seconds`, positions continues (bruit à l'arrêt). */
        data class Pause(val atM: Double, val seconds: Long) : Event
    }

    data class Sample(val fix: PositionFix, val trueAlongM: Double, val trueOffsetM: Double)

    fun walk(
        speedMps: Double,
        intervalS: Double,
        noiseM: Double,
        accuracyM: Double,
        fromM: Double = 0.0,
        toM: Double = index.lengthM,
        events: List<Event> = emptyList(),
        startMillis: Long = 1_760_000_000_000,
    ): List<Sample> {
        val rnd = Random(seed)
        val out = mutableListOf<Sample>()
        var t = 0.0
        var d = fromM
        val jumps = events.filterIsInstance<Event.Jump>().sortedBy { it.atM }.toMutableList()
        val pauses = events.filterIsInstance<Event.Pause>().sortedBy { it.atM }.toMutableList()
        fun gauss() = rnd.nextDouble().let { u -> kotlin.math.sqrt(-2 * kotlin.math.ln(1 - u)) * cos(2 * PI * rnd.nextDouble()) }
        fun emit(at: Double) {
            if (events.any { it is Event.Dropout && at in it.fromM..it.toM }) return
            val detour = events.filterIsInstance<Event.Detour>().firstOrNull { at in it.fromM..it.toM }?.offsetM ?: 0.0
            val outlier = events.filterIsInstance<Event.Outlier>().firstOrNull { kotlin.math.abs(at - it.atM) < speedMps * intervalS / 2 }?.offsetM ?: 0.0
            val acc = events.filterIsInstance<Event.Imprecise>().firstOrNull { at in it.fromM..it.toM }?.accuracyM ?: accuracyM
            val base = offset(at, detour + outlier) ?: return
            val noise = if (acc > accuracyM) noiseM * acc / accuracyM else noiseM
            val p = shift(base, gauss() * noise, gauss() * noise)
            val millis = startMillis + (t * 1000).toLong()
            out += Sample(PositionFix(p, millis, acc, monotonicNanos = (t * 1e9).toLong(), source = FixSource.SIMULATED), at, detour + outlier)
        }
        while (d <= toM) {
            emit(d)
            pauses.firstOrNull()?.let { pause ->
                if (d >= pause.atM) {
                    pauses.removeAt(0)
                    var s = 0.0
                    while (s < pause.seconds) { t += intervalS; s += intervalS; emit(d) }
                }
            }
            jumps.firstOrNull()?.let { jump ->
                if (d >= jump.atM) { jumps.removeAt(0); d = jump.toM; t += jump.seconds }
            }
            t += intervalS
            d += speedMps * intervalS
        }
        return out
    }

    /** Point situé `lateralM` à gauche du tracé à la distance `alongM` (normale locale au tracé). */
    fun offset(alongM: Double, lateralM: Double): GeoPoint? {
        val here = index.pointAt(alongM.coerceIn(0.0, index.lengthM)) ?: return null
        if (lateralM == 0.0) return here.point
        val a = index.pointAt((alongM - 5).coerceAtLeast(0.0))?.point ?: here.point
        val b = index.pointAt((alongM + 5).coerceAtMost(index.lengthM))?.point ?: here.point
        val heading = RouteNavigator.bearing(a, b) * PI / 180
        // Cap θ (0 = nord, sens horaire) : avant = (sin θ, cos θ) en (est, nord) ; gauche = (−cos θ, sin θ).
        return shift(here.point, -lateralM * cos(heading), lateralM * sin(heading))
    }

    companion object {
        /** Décale un point de `eastM` vers l'est et `northM` vers le nord (approximation locale). */
        fun shift(p: GeoPoint, eastM: Double, northM: Double): GeoPoint {
            val dLat = northM / RouteIndex.EARTH_M * 180 / PI
            val dLon = eastM / (RouteIndex.EARTH_M * cos(p.lat * PI / 180)) * 180 / PI
            return GeoPoint(p.lat + dLat, p.lon + dLon, p.elevation)
        }
    }
}
