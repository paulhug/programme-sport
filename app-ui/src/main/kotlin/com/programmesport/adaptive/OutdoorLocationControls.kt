package com.programmesport.adaptive

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.OutdoorLocationPermission
import com.programmesport.OutdoorLocationState
import com.programmesport.OutdoorLocationStatus
import com.programmesport.OutdoorProgressReason
import com.programmesport.OutdoorProgress
import com.programmesport.OutdoorRouteProgress
import com.programmesport.number
import kotlin.math.roundToInt

/** Consent is deliberately ephemeral: no saveable state, preference, service or restored GPS session. */
internal data class OutdoorLocationSession(
    val state: OutdoorLocationState,
    val requested: Boolean,
    val activate: () -> Unit,
    val stop: () -> Unit,
    val retry: () -> Unit,
    val openAppSettings: () -> Unit,
    val openLocationSettings: () -> Unit,
    val settingsError: String? = null,
    val acquisitionProbe: OutdoorLocationAcquisitionProbe? = null,
)

@Composable
internal fun rememberOutdoorLocationSession(): OutdoorLocationSession {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val controller = remember(context) { OutdoorLocationController(context.applicationContext) }
    val state by controller.state.collectAsStateWithLifecycle()
    var requested by remember { mutableStateOf(false) }
    var foreground by remember(lifecycle) {
        mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var settingsError by remember { mutableStateOf<String?>(null) }
    val latestRequested by rememberUpdatedState(requested)

    val permissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        // Recheck Android rather than inferring precise access from the requested permissions.
        // The pause caused by Android's permission dialog never erases the explicit consent.
        controller.setSession(requested, lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        controller.refresh()
    }
    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun activate() {
        requested = true
        settingsError = null
        controller.setSession(true, foreground)
        if (!hasLocationPermission()) {
            // Android requires coarse and fine together for the precise/approximate choice.
            permissions.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
            )
        } else controller.refresh()
    }
    fun settings(action: String, app: Boolean = false) {
        try {
            context.startActivity(
                Intent(action).apply {
                    if (app) data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
            settingsError = null
        } catch (_: ActivityNotFoundException) {
            settingsError = "Les réglages Android ne sont pas accessibles sur cet appareil."
        } catch (_: SecurityException) {
            settingsError = "L’accès aux réglages Android est restreint sur cet appareil."
        }
    }

    DisposableEffect(controller, lifecycle) {
        val observer = LifecycleEventObserver { _, _ ->
            val visible = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            foreground = visible
            // Stop synchronously on pause, without waiting for the next Compose frame.
            controller.setSession(latestRequested, visible)
            if (visible) controller.refresh()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            controller.close()
        }
    }
    SideEffect { controller.setSession(requested, foreground) }

    return OutdoorLocationSession(
        state = state,
        requested = requested,
        activate = ::activate,
        stop = {
            requested = false
            settingsError = null
            controller.setSession(false, false)
        },
        retry = {
            if (requested) {
                // An explicit retry starts a fresh provider session; ordinary recomposition
                // keeps the existing listener and never restarts location on its own.
                controller.setSession(false, false)
                activate()
            }
        },
        openAppSettings = { settings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app = true) },
        openLocationSettings = { settings(Settings.ACTION_LOCATION_SOURCE_SETTINGS) },
        settingsError = settingsError,
        acquisitionProbe = controller.acquisitionProbe,
    )
}

@Composable
internal fun OutdoorLocationControls(
    state: OutdoorLocationState,
    requested: Boolean,
    onActivate: () -> Unit,
    onStop: () -> Unit,
    onRetry: () -> Unit,
    progress: OutdoorRouteProgress? = null,
    onOpenAppSettings: () -> Unit = {},
    onOpenLocationSettings: () -> Unit = {},
    settingsError: String? = null,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current
    val allowHaptic = LocalSportHaptics.current
    fun act(action: () -> Unit) {
        if (allowHaptic) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        action()
    }
    val fix = state.fix
    val poorPrecision = state.permission == OutdoorLocationPermission.PRECISE &&
        (fix?.accuracyM?.let { it > OutdoorProgress.MAX_PROGRESS_ACCURACY_M } ?: true)
    val title = when (state.status) {
        OutdoorLocationStatus.INACTIVE -> if (requested) "Localisation en pause" else "Localisation inactive"
        OutdoorLocationStatus.WAITING -> "Recherche de ta position…"
        OutdoorLocationStatus.ACTIVE -> when {
            state.permission == OutdoorLocationPermission.APPROXIMATE -> "Position approximative"
            fix?.accuracyM == null -> "Précision de position inconnue"
            poorPrecision -> "Position imprécise"
            else -> "Position en direct"
        }
        OutdoorLocationStatus.DENIED -> "Autorisation de localisation refusée"
        OutdoorLocationStatus.DISABLED -> "Localisation désactivée sur l’appareil"
        OutdoorLocationStatus.UNAVAILABLE -> "Position temporairement indisponible"
        OutdoorLocationStatus.STALE -> "Dernière position trop ancienne"
    }
    val detail = when (state.status) {
        OutdoorLocationStatus.INACTIVE -> if (requested)
            "Le suivi reprend uniquement lorsque l’écran Outdoor est ouvert et actif."
        else "Active Ma position pour voir ta position et suivre un parcours."
        OutdoorLocationStatus.WAITING -> "En attente d’une nouvelle mesure Android ; aucune position n’est inventée."
        OutdoorLocationStatus.ACTIVE -> when {
            state.permission == OutdoorLocationPermission.APPROXIMATE ->
                "Android fournit une zone approximative et peut espacer les mises à jour. " +
                    "La mesure peut devenir temporairement trop ancienne ; progression précise et étape suivante restent indisponibles."
            fix?.accuracyM == null -> "Android n’a pas fourni de précision ; le suivi d’une étape reste indisponible."
            poorPrecision ->
                "La mesure actuelle est trop imprécise pour suivre une étape. En attente d’une meilleure précision."
            else -> "La position est actualisée tant que ce mode est actif dans Outdoor."
        }
        OutdoorLocationStatus.DENIED -> "Tu peux réessayer ou modifier l’autorisation dans les réglages de l’application."
        OutdoorLocationStatus.DISABLED -> "Active la localisation dans les réglages Android pour obtenir une mesure."
        OutdoorLocationStatus.UNAVAILABLE -> "Aucune mesure utilisable pour le moment. Déplace-toi à ciel ouvert puis réessaye."
        OutdoorLocationStatus.STALE -> if (state.permission == OutdoorLocationPermission.APPROXIMATE)
            "Android espace les positions approximatives. Attends une nouvelle mesure ou choisis " +
                "la position précise dans Réglages de précision ; aucune nouvelle demande automatique."
        else "Cette mesure ne permet plus un suivi fiable. En attente d’une position récente."
    }
    Card(
        modifier.fillMaxWidth().testTag("outdoor-location-controls"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (compact) {
                Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
                    Text("Ma position", Modifier.weight(1f), style=MaterialTheme.typography.titleMedium)
                    Switch(requested, { enabled -> act(if(enabled) onActivate else onStop) },
                        Modifier.testTag(if(requested) "outdoor-location-stop" else "outdoor-location-activate"))
                }
                Text("Utilisée seulement sur ce téléphone.", style=MaterialTheme.typography.bodySmall)
            } else Text("Ma position", style = MaterialTheme.typography.titleLarge)
            @Composable fun PositionDetails() {
            Text(
                title,
                Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("outdoor-location-status"),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(detail, style = MaterialTheme.typography.bodyMedium)
            settingsError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            if (requested && state.permission != OutdoorLocationPermission.NONE) {
                Text(
                    if (state.permission == OutdoorLocationPermission.PRECISE)
                        "Autorisation précise" else "Autorisation approximative",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            if (state.status == OutdoorLocationStatus.ACTIVE && fix != null) {
                val accuracy = fix.accuracyM?.takeIf { it.isFinite() && it >= 0 }
                Text(
                    accuracy?.let { "Rayon estimé par Android : ${outdoorDistance(it)} ; la position réelle peut être en dehors." }
                        ?: "Précision non fournie par Android",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (progress != null) OutdoorLiveRouteProgress(progress, state)
            Text(
                "Position utilisée localement, sans enregistrement automatique. " +
                    "Les fonds en ligne nécessitent un accord réseau distinct. " +
                    "Pas de suivi 24/7 : mise en pause hors Outdoor ou écran éteint.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!requested && !compact) {
                Button({ act(onActivate) }, Modifier.fillMaxWidth().testTag("outdoor-location-activate")) {
                    Text("Ma position")
                }
            } else if (requested) {
                if (state.status in setOf(OutdoorLocationStatus.DENIED, OutdoorLocationStatus.UNAVAILABLE,
                        OutdoorLocationStatus.STALE)) {
                    Button({ act(onRetry) }, Modifier.fillMaxWidth().testTag("outdoor-location-retry")) {
                        Text("Réessayer la localisation")
                    }
                }
                if (state.status == OutdoorLocationStatus.DENIED) {
                    TextButton({ act(onOpenAppSettings) }, Modifier.fillMaxWidth()) {
                        Text("Réglages de l’autorisation")
                    }
                } else if (state.permission == OutdoorLocationPermission.APPROXIMATE) {
                    TextButton({ act(onOpenAppSettings) }, Modifier.fillMaxWidth()) {
                        Text("Réglages de précision")
                    }
                }
                if (state.status == OutdoorLocationStatus.DISABLED) {
                    Button({ act(onOpenLocationSettings) }, Modifier.fillMaxWidth()) {
                        Text("Réglages de localisation Android")
                    }
                }
                if (!compact) OutlinedButton({ act(onStop) }, Modifier.fillMaxWidth().testTag("outdoor-location-stop")) {
                    Text("Arrêter la localisation")
                }
            }
            }
            if (compact) Disclosure("Détail de la position", tag="outdoor-location-detail") { PositionDetails() }
            else PositionDetails()
        }
    }
}

@Composable
private fun OutdoorLiveRouteProgress(progress: OutdoorRouteProgress, state: OutdoorLocationState) {
    val fix = state.fix
    val current = state.status == OutdoorLocationStatus.ACTIVE && fix != null
    val usableAccuracy = fix?.accuracyM?.takeIf {
        it.isFinite() && it in 0.0..OutdoorProgress.MAX_PROGRESS_ACCURACY_M
    }
    val distance = progress.distanceToTraceM?.takeIf { current && it.isFinite() && it >= 0 }
    distance?.let {
        Text("Distance au tracé : ≈${outdoorDistance(it)}", style = MaterialTheme.typography.titleSmall)
        val lower = progress.distanceLowerBoundM
        val upper = progress.distanceUpperBoundM
        if (lower != null && upper != null && lower.isFinite() && upper.isFinite()) {
            Text("Selon la précision : ${outdoorDistance(lower)} à ${outdoorDistance(upper)}",
                style = MaterialTheme.typography.bodySmall)
        }
    }
    if (current && usableAccuracy != null &&
        state.permission == OutdoorLocationPermission.PRECISE && progress.reliable) {
        progress.progressM?.let { travelled ->
            progress.routeDistanceM?.let { total ->
                Text("Progression : ≈${outdoorDistance(travelled)} sur ${outdoorDistance(total)}",
                    style = MaterialTheme.typography.titleSmall)
            }
        }
        progress.progressFraction?.takeIf { it.isFinite() }?.let {
            LinearProgressIndicator(progress = { it.toFloat().coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
        }
        progress.nextWaypoint?.let { next ->
            Text("Prochaine étape : ${next.label}", style = MaterialTheme.typography.titleSmall)
            progress.distanceToNextWaypointM?.let {
                Text("≈${outdoorDistance(it)} sur le tracé jusqu’à cette étape",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        Text("Estimation sur le tracé réel ; ne remplace pas une vérification du terrain.",
            style = MaterialTheme.typography.bodySmall)
    } else {
        val reason = when (progress.reason) {
            OutdoorProgressReason.RELIABLE -> "Une position récente et précise est nécessaire pour afficher la progression."
            OutdoorProgressReason.NO_ROUTE -> "Sélectionne un parcours réel pour suivre ta progression."
            OutdoorProgressReason.NO_FIX -> "Progression indisponible sans position récente."
            OutdoorProgressReason.STALE -> "Progression suspendue : position trop ancienne."
            OutdoorProgressReason.APPROXIMATE -> "Progression précise indisponible avec la localisation approximative."
            OutdoorProgressReason.LOW_ACCURACY -> "Progression indisponible : précision insuffisante ou inconnue."
            OutdoorProgressReason.OFF_ROUTE -> "Tu es éloigné du tracé ; aucune progression fiable n’est affichée."
            OutdoorProgressReason.AMBIGUOUS -> "Plusieurs portions du tracé sont proches ; progression ambiguë."
        }
        Text(reason, Modifier.testTag("outdoor-location-progress-unavailable"),
            style = MaterialTheme.typography.bodySmall)
    }
}

private fun outdoorDistance(metres: Double): String =
    if (metres >= 1000) "${number(metres / 1000)} km" else "${metres.roundToInt()} m"
