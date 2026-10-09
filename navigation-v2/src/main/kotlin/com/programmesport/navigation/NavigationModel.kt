package com.programmesport.navigation

import com.programmesport.GeoPoint
import com.programmesport.TravelMode
import com.programmesport.map.RouteIndex

/**
 * Une position fournie par Work (contrat docs/contracts/NAVIGATION-V2.md). Le moteur ne lit
 * JAMAIS l'horloge ni le GPS : tout ce qu'il sait du temps vient de ces champs.
 *
 * Aligné sur `OutdoorLocationFix` de Work (`3d66b68`) : l'horloge monotone est la référence.
 * - [monotonicNanos] : horloge monotone de l'appareil au moment de la mesure
 *   (`Location.elapsedRealtimeNanos`) ; préférée pour les écarts de temps, car l'heure murale
 *   peut sauter (fuseau, synchronisation réseau).
 * - [timeMillis] : instant UTC de la MESURE si l'appelant le connaît, jamais l'instant de
 *   réception (règle Run50 : date de réalisation ≠ date de réception). Facultatif : Work ne le
 *   transmet pas, et le moteur ne l'invente pas.
 * - [accuracyM] : rayon de précision horizontale à 68 % ; `null` = inconnue (traitée comme
 *   médiocre, jamais comme parfaite).
 * - [approximate] : autorisation Android « approximative » : la distance au tracé est donnée,
 *   jamais une progression (même règle que `OutdoorProgress` de Work).
 */
class PositionFix(
    val point: GeoPoint,
    val timeMillis: Long? = null,
    val accuracyM: Double? = null,
    val monotonicNanos: Long? = null,
    val speedMps: Double? = null,
    val bearingDeg: Double? = null,
    val source: FixSource = FixSource.DEVICE,
    val approximate: Boolean = false,
) {
    init { require(timeMillis != null || monotonicNanos != null) { "une position sans horloge ne peut pas être ordonnée" } }

    /** Coordonnées masquées : une position est une donnée personnelle, elle ne part pas dans un journal. */
    override fun toString() = "PositionFix(t=${timeMillis ?: "-"}, mono=${monotonicNanos ?: "-"}, ±${accuracyM?.toInt() ?: "?"} m, $source, position masquée)"
}

/** Provenance d'une position. Une position simulée ou rejouée n'est jamais présentée comme vécue. */
enum class FixSource { DEVICE, REPLAY, SIMULATED }

/**
 * Seuils, tous explicables à l'écran (voir [StatusReason]). Les valeurs par défaut sont des choix
 * documentés, pas des mesures : à recalibrer après la recette Galaxy.
 */
data class NavigationConfig(
    /** Sur le tracé jusqu'à cet écart (m), augmenté de la précision annoncée dans la limite de [accuracyCreditM]. */
    val onRouteM: Double = 20.0,
    /** Au-delà : hors tracé (après [offRouteConfirmFixes] positions consécutives). Entre les deux : écart modéré. */
    val offRouteM: Double = 50.0,
    val accuracyCreditM: Double = 30.0,
    /**
     * Une position moins précise que cela n'est pas utilisée pour suivre (signalée, pas jetée en
     * silence). 50 m : `OutdoorProgress.MAX_PROGRESS_ACCURACY_M` de Work, repris après sa revue.
     */
    val rejectAccuracyM: Double = 50.0,
    /**
     * Précision supposée quand l'appareil n'en donne pas. `null` (défaut, règle de Work) : une
     * position sans précision annoncée est affichée mais ne fait pas avancer la progression.
     * Une valeur explicite ne sert qu'aux rejeux de traces anciennes sans précision.
     */
    val unknownAccuracyM: Double? = null,
    /**
     * Deux tronçons dont les extrémités sont plus éloignées que cela ne sont pas réputés reliés :
     * la distance restante qui traverse ce raccord n'est plus annoncée comme sûre (règle Work,
     * 0,01 m). « Une connexion n'est pas prouvée par un petit écart. »
     */
    val junctionToleranceM: Double = 0.01,
    val offRouteConfirmFixes: Int = 2,
    /** Positions concordantes exigées avant de « sauter » ailleurs sur l'itinéraire (raccourci, reprise lointaine). */
    val relocateConfirmFixes: Int = 3,
    /** Vitesse maximale plausible (m/s) : borne l'avancée possible entre deux positions. */
    val maxSpeedMps: Double = 4.5,
    /** Recul toléré le long du parcours sans confirmation (bruit) ; la précision annoncée l'élargit. */
    val backtrackM: Double = 15.0,
    /** Recherche des passages candidats autour d'une position. */
    val searchRadiusM: Double = 250.0,
    /** Une étape est franchie à moins de cette distance (le long du parcours). */
    val waypointReachedM: Double = 30.0,
    /** Une étape plus loin que cela du tracé n'est pas placée (jamais rattachée de force). */
    val waypointMaxOffsetM: Double = 150.0,
    val staleAfterMs: Long = 15_000,
    val lostAfterMs: Long = 60_000,
    /** Après une interruption plus longue, la position suivante peut être recherchée sur tout l'itinéraire. */
    val longGapMs: Long = 600_000,
) {
    init {
        require(onRouteM > 0 && offRouteM > onRouteM && rejectAccuracyM > 0 && maxSpeedMps > 0 && junctionToleranceM >= 0)
        require(unknownAccuracyM == null || unknownAccuracyM > 0)
        require(offRouteConfirmFixes >= 1 && relocateConfirmFixes >= 1 && staleAfterMs < lostAfterMs)
    }

    companion object {
        /** Vitesses plausibles par mode de déplacement du modèle de Work. */
        fun forTravel(travel: TravelMode) = when (travel) {
            TravelMode.WALK -> NavigationConfig(maxSpeedMps = 3.5)
            TravelMode.RUN -> NavigationConfig(maxSpeedMps = 7.0)
            TravelMode.BIKE -> NavigationConfig(maxSpeedMps = 18.0, onRouteM = 25.0, offRouteM = 60.0, waypointReachedM = 40.0)
        }
    }
}

/** Sur le tracé / écart modéré / hors tracé ; plus deux états d'attente honnêtes. */
enum class TrackStatus {
    /** Aucune position utilisable encore. */
    WAITING,
    ON_ROUTE,
    DRIFTING,
    OFF_ROUTE,
    /** Sur une AUTRE partie de l'itinéraire que celle suivie : confirmation en cours avant de s'y recaler. */
    REACQUIRING,
}

/** Qualité du signal, indépendante de la position sur le tracé. */
enum class SignalState { NONE, GOOD, IMPRECISE, STALE, LOST }

/** Ce que le moteur a fait de la dernière position reçue. */
enum class FixOutcome {
    USED, REJECTED_IMPRECISE,
    /** L'appareil n'annonce aucune précision : position affichée, progression inchangée (règle Work). */
    REJECTED_NO_ACCURACY,
    /** Autorisation approximative : position et distance au tracé affichables, progression non calculée. */
    APPROXIMATE_ONLY,
    REJECTED_INVALID, REJECTED_OUT_OF_ORDER, DUPLICATE,
    /** Deux positions sans horloge commune (l'une monotone seulement, l'autre murale seulement). */
    REJECTED_CLOCK_MISMATCH,
    NONE,
}

/** Pourquoi ce statut : les nombres exacts, pour une phrase à l'écran et pour les tests. */
data class StatusReason(val offsetM: Double?, val onThresholdM: Double, val offThresholdM: Double, val accuracyM: Double?) {
    fun describeFr(status: TrackStatus): String {
        val off = offsetM?.let { "à ${it.toInt()} m du tracé" } ?: "distance au tracé inconnue"
        val acc = accuracyM?.let { " (précision ±${it.toInt()} m)" } ?: " (précision inconnue)"
        return when (status) {
            TrackStatus.WAITING -> "En attente d'une position utilisable."
            TrackStatus.ON_ROUTE -> "Sur le tracé : $off, seuil ${onThresholdM.toInt()} m$acc."
            TrackStatus.DRIFTING -> "Écart modéré : $off, entre ${onThresholdM.toInt()} et ${offThresholdM.toInt()} m$acc."
            TrackStatus.OFF_ROUTE -> "Hors tracé : $off, au-delà de ${offThresholdM.toInt()} m$acc."
            TrackStatus.REACQUIRING -> "Position retrouvée sur une autre partie de l'itinéraire : confirmation en cours."
        }
    }
}

/** Une étape de l'itinéraire placée sur la géométrie réelle. */
data class WaypointPlacement(
    val order: Int,
    val id: String,
    val label: String,
    /** Distance depuis le départ, ou `null` si l'étape est trop loin du tracé pour y être rattachée. */
    val distanceM: Double?,
    val offsetM: Double?,
)

data class NextWaypoint(val placement: WaypointPlacement, val remainingM: Double)

/**
 * Indication pour revenir sur l'itinéraire : une DIRECTION et une distance à vol d'oiseau vers le
 * point du tracé visé. Ce n'est pas un chemin : aucun tracé n'est inventé entre la personne et le
 * parcours (le terrain entre les deux est inconnu).
 */
data class RejoinHint(val target: RouteIndex.RoutePosition, val straightLineM: Double, val bearingDeg: Double, val ahead: Boolean) {
    val isPath: Boolean get() = false
}

/**
 * Raccord non prouvé : le tronçon suivant ne commence pas exactement là où celui-ci finit (écart
 * au-delà de `junctionToleranceM`). Rien n'est tracé entre les deux, et aucun petit écart n'est
 * présenté comme une connexion.
 */
data class LegGap(val fromLeg: Int, val toLeg: Int, val gapM: Double, val remainingInLegM: Double)

/** Événements ponctuels, pour l'écran et l'accessibilité (une annonce, pas un état). */
sealed interface NavigationEvent {
    data class WaypointReached(val placement: WaypointPlacement) : NavigationEvent
    data object LeftRoute : NavigationEvent
    data object BackOnRoute : NavigationEvent
    /** Recalage confirmé sur une autre partie de l'itinéraire (raccourci, reprise ailleurs). */
    data class Relocated(val fromM: Double, val toM: Double) : NavigationEvent
    data object Finished : NavigationEvent
    data object SignalLost : NavigationEvent
    data object SignalBack : NavigationEvent
}

/**
 * Photographie de la navigation après une position (ou un `tick`). Immuable ; aucune coordonnée
 * dans [toString].
 */
data class NavigationState(
    val status: TrackStatus,
    val signal: SignalState,
    val lastOutcome: FixOutcome,
    /** Position retenue sur l'itinéraire (projection), ou `null` hors tracé / avant toute position. */
    val match: RouteIndex.RoutePosition?,
    /** Dernière position brute utilisée, pour dessiner « ma position » même hors tracé. */
    val lastFixPoint: GeoPoint?,
    val lastFixTimeMillis: Long?,
    val accuracyM: Double?,
    /** Distance le long de l'itinéraire jusqu'au point retenu. Ne progresse pas hors tracé. */
    val progressM: Double,
    val routeLengthM: Double,
    /** Distance réellement parcourue d'après les positions (hors bruit à l'arrêt), détours compris. */
    val travelledM: Double,
    val distanceToRouteM: Double?,
    val reason: StatusReason,
    val next: NextWaypoint?,
    val legIndex: Int?,
    /** Prochain raccord non prouvé, annoncé à l'approche de la fin du tronçon. */
    val legGap: LegGap?,
    /** Raccords non prouvés entre la position et l'arrivée (vide : le reste du tracé est continu). */
    val junctionsAhead: List<LegGap>,
    val rejoin: RejoinHint?,
    val events: List<NavigationEvent>,
    val finished: Boolean,
) {
    /** Longueur du tracé DESSINÉ restant, raccords non prouvés non comptés (l'écran doit le dire). */
    val remainingM: Double get() = (routeLengthM - progressM).coerceAtLeast(0.0)
    /** Distance restante annoncée comme sûre : seulement si aucun raccord non prouvé ne reste (règle Work). */
    val remainingProvenM: Double? get() = remainingM.takeIf { junctionsAhead.isEmpty() }
    /** Distance à la prochaine étape annoncée comme sûre : seulement sans raccord non prouvé avant elle. */
    val nextProvenM: Double? get() = next?.let { n -> n.remainingM.takeIf { junctionsAhead.none { j -> j.remainingInLegM < n.remainingM } } }
    val fraction: Double get() = if (routeLengthM <= 0) 0.0 else (progressM / routeLengthM).coerceIn(0.0, 1.0)

    override fun toString() =
        "NavigationState($status, $signal, $lastOutcome, progression=${progressM.toInt()}/${routeLengthM.toInt()} m, " +
            "écart=${distanceToRouteM?.toInt()} m, position masquée)"
}
