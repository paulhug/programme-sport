package com.programmesport.navigation.work

import com.programmesport.OutdoorLocationFix
import com.programmesport.OutdoorLocationPermission
import com.programmesport.OutdoorProgressReason
import com.programmesport.OutdoorRouteProgress
import com.programmesport.RunningRoute
import com.programmesport.navigation.FixOutcome
import com.programmesport.navigation.FixSource
import com.programmesport.navigation.NavigationState
import com.programmesport.navigation.PositionFix
import com.programmesport.navigation.SignalState
import com.programmesport.navigation.TrackStatus

/**
 * ADAPTATEUR CANDIDAT (compilé par tools/v2/compat contre le HEAD Work, pas par le module) :
 * relie la localisation de Work (`OutdoorLocationFix`, `3d66b68`) au moteur `:navigation-v2`,
 * et rend le résultat dans le type que l'interface de Work affiche déjà (`OutdoorRouteProgress`).
 * Work garde son contrôleur Android, ses permissions, sa caméra et son écran ; seul le calcul change.
 */
fun OutdoorLocationFix.toPositionFix(permission: OutdoorLocationPermission): PositionFix = PositionFix(
    point = point,
    timeMillis = null, // Work ne transmet pas d'heure murale : aucune n'est inventée.
    accuracyM = accuracyM,
    monotonicNanos = elapsedRealtimeNanos,
    source = FixSource.DEVICE,
    approximate = permission == OutdoorLocationPermission.APPROXIMATE,
)

/** Projection de l'état du navigateur sur le modèle d'affichage de Work. */
fun NavigationState.toOutdoorRouteProgress(route: RunningRoute, accuracyM: Double?): OutdoorRouteProgress {
    val reason = when {
        status == TrackStatus.WAITING -> OutdoorProgressReason.NO_FIX
        signal == SignalState.STALE || signal == SignalState.LOST -> OutdoorProgressReason.STALE
        lastOutcome == FixOutcome.APPROXIMATE_ONLY -> OutdoorProgressReason.APPROXIMATE
        lastOutcome == FixOutcome.REJECTED_IMPRECISE || lastOutcome == FixOutcome.REJECTED_NO_ACCURACY -> OutdoorProgressReason.LOW_ACCURACY
        status == TrackStatus.OFF_ROUTE -> OutdoorProgressReason.OFF_ROUTE
        status == TrackStatus.REACQUIRING -> OutdoorProgressReason.AMBIGUOUS
        else -> OutdoorProgressReason.RELIABLE
    }
    val reliable = reason == OutdoorProgressReason.RELIABLE
    return OutdoorRouteProgress(
        distanceToTraceM = distanceToRouteM,
        distanceLowerBoundM = distanceToRouteM?.let { d -> accuracyM?.let { maxOf(0.0, d - it) } },
        distanceUpperBoundM = distanceToRouteM?.let { d -> accuracyM?.let { d + it } },
        routeDistanceM = routeLengthM,
        progressM = progressM.takeIf { reliable },
        progressFraction = fraction.takeIf { reliable },
        // Invariant Work : aucune distance restante ni étape suivante à travers un raccord non prouvé.
        remainingM = remainingProvenM.takeIf { reliable },
        nextWaypoint = next?.let { n -> route.waypoints.getOrNull(n.placement.order) }.takeIf { reliable && nextProvenM != null },
        nextWaypointIndex = next?.placement?.order.takeIf { reliable && nextProvenM != null },
        distanceToNextWaypointM = nextProvenM.takeIf { reliable },
        snappedPoint = match?.point.takeIf { reliable },
        segmentIndex = match?.leg.takeIf { reliable },
        reason = reason,
    )
}
