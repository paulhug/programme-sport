package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.HumanDuration
import com.programmesport.RunningRoute
import com.programmesport.nav.LiveGuidance
import com.programmesport.outing.OutdoorKind
import com.programmesport.outing.Roadbook
import com.programmesport.outing.RoadbookFollow
import java.util.UUID

/**
 * Guidage actif (G52–G55) d'une sortie préparée en cours d'enregistrement.
 * Fonctionnel, sans système de design propre : composants Material du panneau d'enregistrement, balises de test
 * stables (`guidance-*`) pour que l'Experience (Claude) puisse le restyler. Chaque action appelle [OutdoorGuidanceRuntime].
 */
@Composable
internal fun OutdoorGuidancePanel(guidance: OutdoorGuidanceRuntime, route: RunningRoute, kind: OutdoorKind, here: com.programmesport.OutdoorLocationFix?,
    vibration: Boolean = true, onVibration: ((Boolean) -> Unit)? = null) {
    val view by guidance.state.collectAsStateWithLifecycle()
    val hostView = LocalView.current
    val hostOwner=remember(guidance,hostView) {Any()}
    DisposableEffect(hostOwner, view.active) {
        val out = guidance.output as? AndroidGuidanceOutput
        if (view.active)out?.attach(hostOwner,hostView)
        onDispose {out?.attach(hostOwner,null)}
    }
    Column(Modifier.fillMaxWidth().testTag("guidance-panel"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Guidage", style = MaterialTheme.typography.titleMedium)
        if (!view.active) {
            Text("Suit le tracé prévu avec la même position que l’enregistrement. Annonces vocales ; aucun recalcul.", style = MaterialTheme.typography.bodySmall)
            Button({ guidance.open(route, kind) }, Modifier.testTag("guidance-start")) { Text("Lancer le guidage") }
            view.message?.let { Text(it, Modifier.testTag("guidance-message")) }
            return@Column
        }
        if (view.resumed) Text("Guidage repris là où il en était ; les annonces déjà dites ne sont pas répétées.", style = MaterialTheme.typography.bodySmall)
        val u = view.update
        Text(headline(u), style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("guidance-next"))
        if (u != null) {
            val along = u.alongM; val left = u.remainingM
            if (along != null && left != null && along + left > 0) {
                LinearProgressIndicator({ (along / (along + left)).toFloat().coerceIn(0f, 1f) }, Modifier.fillMaxWidth().testTag("guidance-progress"))
                Text("Sur le tracé : ${OutdoorPresentation.distance(along)} · reste ${OutdoorPresentation.distance(left)}")
            }
            Text(u.eta?.let { "Arrivée dans ${HumanDuration.seconds(it.seconds)} · " + if (it.source == LiveGuidance.EtaSource.MEASURED) "allure mesurée" else "allure prévue" }
                ?: (u.etaWhyNotFr ?: "Arrivée non estimée"), Modifier.testTag("guidance-eta"))
            u.returnToStart?.takeIf { u.state == LiveGuidance.State.OFF_ROUTE }?.let { Text(it.recommendFr, Modifier.testTag("guidance-return")) }
        }
        view.lastCue?.let { Text("« ${it.textFr} »", Modifier.testTag("guidance-cue")) }
        val voice = (guidance.output as? AndroidGuidanceOutput)?.voice?.collectAsStateWithLifecycle()?.value
        Text(when {
            !view.announcing -> "Annonces coupées · guidage visuel seul"
            !view.voiceEnabled -> "Voix désactivée · les vibrations gardent leur propre réglage"
            voice == AndroidGuidanceOutput.Voice.UNAVAILABLE -> "Voix française indisponible sur cet appareil : annonces affichées seulement"
            voice == AndroidGuidanceOutput.Voice.STARTING -> "Préparation de la voix…"
            voice == AndroidGuidanceOutput.Voice.NOT_STARTED -> "Voix autorisée · préparation à la prochaine consigne"
            else -> "Annonces vocales actives"
        }, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("guidance-voice"))
        // Préférence du guidage, persistée dans les réglages chiffrés existants ; indépendante de la voix.
        Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("Vibrations du guidage (téléphone en poche)", Modifier.weight(1f))
            Switch(vibration, { onVibration?.invoke(it) }, Modifier.testTag("guidance-vibration"), enabled = onVibration != null)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (view.announcing) OutlinedButton({ guidance.stopAnnouncements() }, Modifier.testTag("guidance-mute")) { Text("Couper les annonces") }
            OutlinedButton({ guidance.close() }, Modifier.testTag("guidance-stop")) { Text("Arrêter le guidage") }
        }
        RoadbookSection(guidance, view, here, route, kind)
        view.message?.let { Text(it, Modifier.testTag("guidance-message")) }
    }
}

@Composable
internal fun RoadbookSection(guidance: OutdoorGuidanceRuntime, view: OutdoorGuidanceView, here: com.programmesport.OutdoorLocationFix?, route: RunningRoute, kind: OutdoorKind) {
    val sheet = view.sheet ?: return
    Text("Roadbook", style = MaterialTheme.typography.titleSmall, modifier = Modifier.testTag("roadbook"))
    sheet.points.forEach { p ->
        val stage = view.roadbook?.stages?.firstOrNull { it.id == p.id }
        Row(Modifier.fillMaxWidth().testTag("roadbook-point-${p.id}"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.bodyMedium)
                Text(listOfNotNull(p.alongM?.let { "à ${OutdoorPresentation.distance(it)}" }, p.arriveUtcMillis?.let { "arrivée prévue ${clock(it)}" }, p.attachFr.takeIf { p.attach != com.programmesport.outing.RoadbookSheet.Attach.ON_TRACE },
                    stage?.textFr, p.sunlightFr.takeIf { it.isNotBlank() }).joinToString(" · "), style = MaterialTheme.typography.bodySmall)
            }
            if (stage?.state == RoadbookFollow.State.REACHED) Text("Atteint", Modifier.testTag("roadbook-reached-${p.id}"))
            if (p.role != Roadbook.Role.START && p.role != Roadbook.Role.FINISH && guidance.roadbook?.points?.any { it.id == p.id } == true)
                TextButton({ guidance.remove(p.id) }, Modifier.testTag("roadbook-remove-${p.id}")) { Text("Retirer") }
        }
    }
    sheet.legs.forEach { l ->
        Text("${l.distanceM?.let(OutdoorPresentation::distance) ?: "distance inconnue"} · cumul ${l.cumulativeM?.let(OutdoorPresentation::distance) ?: "inconnu"} · ${l.moving.textFr}",
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("roadbook-leg-${l.toId}"))
    }
    view.roadbook?.let { Text(it.remainingFr + " " + it.balanceFr, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("roadbook-balance")) }
    Text(sheet.mapsFr, style = MaterialTheme.typography.bodySmall)
    sheet.refusedFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
    val fix = here?.takeIf { it.valid() }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton({ fix?.let { guidance.declare(Roadbook.Point("pause-" + UUID.randomUUID().toString().take(8), Roadbook.Role.PAUSE, "Pause", it.point.lat, it.point.lon, pauseSeconds = 600)) } },
            enabled = fix != null, modifier = Modifier.testTag("roadbook-add-pause")) { Text("Pause de 10 min ici") }
        OutlinedButton({ fix?.let { guidance.declare(Roadbook.Point("ravito-" + UUID.randomUUID().toString().take(8), Roadbook.Role.SUPPLY, "Ravitaillement", it.point.lat, it.point.lon, pauseSeconds = 300)) } },
            enabled = fix != null, modifier = Modifier.testTag("roadbook-add-supply")) { Text("Ravitaillement ici") }
    }
    if (fix == null) Text("Ajout d’étape : position actuelle nécessaire.", style = MaterialTheme.typography.bodySmall)
    Text("Étapes déclarées conservées chiffrées sur cet appareil pour ce parcours ; jamais envoyées.", style = MaterialTheme.typography.bodySmall)
    var confirm by remember { mutableStateOf(false) }
    TextButton({ confirm = true }, Modifier.testTag("roadbook-forget")) { Text("Effacer le roadbook de cet appareil") }
    if (confirm) AlertDialog({ confirm = false },
        confirmButton = { TextButton({ confirm = false; guidance.forgetRoadbook(route, kind) }, Modifier.testTag("roadbook-forget-confirm")) { Text("Effacer") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Annuler") } },
        text = { Text("Les étapes, pauses et ravitaillements déclarés pour ce parcours seront effacés. L’activité enregistrée est conservée.") })
}

internal fun headline(u: LiveGuidance.Update?): String = when {
    u == null -> "En attente d’une position sur le tracé…"
    u.state == LiveGuidance.State.WAITING_START -> "Rejoins le départ du tracé"
    u.state == LiveGuidance.State.OFF_ROUTE -> "Hors du tracé" + (u.offsetM?.let { " · écart ${OutdoorPresentation.distance(it)}" } ?: "")
    u.state == LiveGuidance.State.PAUSED -> "Guidage en pause"
    u.state == LiveGuidance.State.FINISHED -> "Arrivée"
    u.next != null && u.toNextM != null -> "${maneuver(u.next!!.kind)} dans ${OutdoorPresentation.distance(u.toNextM!!)}"
    else -> "Continue sur le tracé"
}

internal fun maneuver(k: LiveGuidance.ManeuverKind): String = when (k) {
    LiveGuidance.ManeuverKind.SLIGHT_LEFT -> "Légèrement à gauche"
    LiveGuidance.ManeuverKind.LEFT -> "À gauche"
    LiveGuidance.ManeuverKind.SHARP_LEFT -> "Franchement à gauche"
    LiveGuidance.ManeuverKind.SLIGHT_RIGHT -> "Légèrement à droite"
    LiveGuidance.ManeuverKind.RIGHT -> "À droite"
    LiveGuidance.ManeuverKind.SHARP_RIGHT -> "Franchement à droite"
    LiveGuidance.ManeuverKind.U_TURN -> "Demi-tour"
    LiveGuidance.ManeuverKind.WAYPOINT -> "Point de passage"
    LiveGuidance.ManeuverKind.LEG_GAP -> "Fin de tronçon, sans raccord"
    LiveGuidance.ManeuverKind.FINISH -> "Arrivée"
}

private val HM = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
internal fun clock(utcMs: Long): String = java.time.Instant.ofEpochMilli(utcMs).atZone(java.time.ZoneId.systemDefault()).format(HM)
