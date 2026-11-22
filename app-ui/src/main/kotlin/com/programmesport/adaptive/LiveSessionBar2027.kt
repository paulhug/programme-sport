package com.programmesport.adaptive

import com.programmesport.experience.outdoor.*

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.programmesport.experience.training.LiveBadge
import com.programmesport.experience.training.LiveIdle
import kotlinx.coroutines.delay

/**
 * Barre de reprise d'une séance ouverte (recette Galaxy 0.46, WC-G46-TRAINING-01) : posée au-dessus
 * de la navigation sur toutes les pages, elle dit où en est la séance et y ramène d'un toucher.
 * La séance n'occupe plus la place d'Aujourd'hui ; elle reste à portée du pouce.
 *
 * [restRemainingSeconds] : lecture du minuteur de repos par l'hôte, avec sa propre horloge
 * (`null` = pas de repos minuté, ou origine inconnue : rien n'est affiché plutôt qu'un faux temps).
 */
@Composable
internal fun LiveSessionBar(badge: LiveBadge, restRemainingSeconds: () -> Long?, open: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val leftOpen = badge.idle == LiveIdle.LEFT_OPEN
    val motion = rememberForegroundMotion()
    var rest by remember(badge.restTimer) { mutableStateOf(restRemainingSeconds()) }
    LaunchedEffect(badge.restTimer) {
        if (badge.restTimer == null) { rest = null; return@LaunchedEffect }
        while (true) { rest = restRemainingSeconds(); delay(500) }
    }
    // Perf : la pulsation est lue au dessin seulement ; la barre ne se recompose pas à chaque image.
    val pulse: androidx.compose.runtime.State<Float> = if (motion && badge.idle == LiveIdle.ACTIVE) {
        val t = rememberInfiniteTransition(label = "live-pulse")
        t.animateFloat(.35f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "live-pulse-alpha")
    } else remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    val container = if (leftOpen) colors.tertiaryContainer else colors.primaryContainer
    val ink = if (leftOpen) colors.onTertiaryContainer else colors.onPrimaryContainer
    val accent = if (leftOpen) colors.tertiary else colors.primary
    // Texte agrandi : la barre garde l'essentiel (où en est la séance, le repos) sur deux lignes ; l'anneau et
    // « Reprendre » cèdent leur place (toute la barre se touche, et TalkBack lit la description complète).
    val large = largeText()
    Surface(onClick = open, shape = RoundedCornerShape(24.dp), color = container, shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 6.dp)
            .semantics(mergeDescendants = true) { contentDescription = badge.accessibilityFr; role = Role.Button }
            .testTag("live-session-bar")) {
        Row(Modifier.padding(start = 12.dp, end = 16.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Anneau d'avancement : séries enregistrées / prévues, rien d'autre. Point central : la séance vit.
            val track = ink.copy(alpha = .18f)
            if (!large) Canvas(Modifier.size(38.dp)) {
                val stroke = 4.dp.toPx()
                val inset = stroke / 2
                val arc = Size(size.width - stroke, size.height - stroke)
                drawArc(track, -90f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
                if (badge.progress > 0f) drawArc(accent, -90f, 360f * badge.progress, false, Offset(inset, inset), arc,
                    style = Stroke(stroke, cap = StrokeCap.Round))
                drawCircle(accent.copy(alpha = pulse.value), 4.5.dp.toPx())
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                // « Restée ouverte » est un état à dire, même en grand ; « En cours · commencée … » peut céder.
                if (!large || leftOpen) Text(if (leftOpen) "Restée ouverte · " + badge.startedFr.removePrefix("commencée ") else "En cours · " + badge.startedFr,
                    style = SportType.overline, color = ink.copy(alpha = .78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(badge.nowFr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = ink,
                    maxLines = if (large) 2 else 1, overflow = TextOverflow.Ellipsis)
                Text("${badge.titleFr} · ${badge.progressFr}", style = MaterialTheme.typography.labelSmall, color = ink.copy(alpha = .72f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val remaining = rest
            if (remaining != null) Column(horizontalAlignment = Alignment.End) {
                Text(if (remaining <= 0) "0:00" else "%d:%02d".format(remaining / 60, remaining % 60),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.Bold, color = ink,
                    modifier = Modifier.testTag("live-session-bar-rest"))
                Text(if (remaining <= 0) "repos fini" else "repos", style = MaterialTheme.typography.labelSmall, color = ink.copy(alpha = .72f))
            } else if (large) Icon(SportIcons.ChevronForward, null, Modifier.size(24.dp), accent)
            else Text("Reprendre", style = MaterialTheme.typography.labelLarge, color = accent, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/**
 * La barre de reprise d'une sortie ouverte (décision CV-OUTDOOR-3) : hors d'Outdoor, au-dessus de la navigation comme
 * celle d'une séance, elle dit « Sortie en cours · 2,4 km · 18 min », « Sortie en pause · touchez pour reprendre » ou
 * « Sortie interrompue · dernière mesure à 10:42 · reprendre ou terminer ». Un toucher ouvre la page sortie ([open]).
 *
 * Même forme que la barre d'une séance ; une séance et une sortie ouvertes ensemble donnent deux barres, l'une sur
 * l'autre. La sortie interrompue prend le ton de la séance restée ouverte (`tertiary`, à reprendre ou à terminer). Le
 * texte n'est jamais coupé : à texte agrandi, l'anneau cède sa place et la barre grandit.
 */
@Composable
internal fun LiveOutingBar(badge: OutingBadge2027, open: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val live = badge.phase == OutdoorRecordingPhase2027.RECORDING
    // Interrompue, ou en cours avec une trace trouée (signal, précision : #126) : le ton « à reprendre ou à vérifier ».
    val interrupted = badge.phase == OutdoorRecordingPhase2027.INTERRUPTED || badge.attention
    val container = when { interrupted -> colors.tertiaryContainer; live -> colors.primaryContainer; else -> colors.secondaryContainer }
    val ink = when { interrupted -> colors.onTertiaryContainer; live -> colors.onPrimaryContainer; else -> colors.onSecondaryContainer }
    val accent = when { interrupted -> colors.tertiary; live -> colors.primary; else -> colors.secondary }
    val pulse: androidx.compose.runtime.State<Float> = if (rememberForegroundMotion() && live) {
        val t = rememberInfiniteTransition(label = "outing-pulse")
        t.animateFloat(.35f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "outing-pulse-alpha")
    } else remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    val large = largeText()
    Surface(onClick = open, shape = RoundedCornerShape(24.dp), color = container, shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 6.dp)
            .semantics(mergeDescendants = true) { contentDescription = badge.accessibilityFr; role = Role.Button }
            .testTag("live-outing-bar")) {
        Row(Modifier.padding(start = 12.dp, end = 16.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Anneau sans avancement (une sortie n'a pas de « séries prévues ») : le point bat pendant l'enregistrement ;
            // en pause ou interrompue, le signe pause.
            if (!large) Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                val track = ink.copy(alpha = .18f)
                Canvas(Modifier.matchParentSize()) {
                    val stroke = 4.dp.toPx()
                    drawCircle(track, radius = size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
                    if (live) drawCircle(accent.copy(alpha = pulse.value), 6.dp.toPx())
                }
                if (!live) Icon(SportIcons.Pause, null, Modifier.size(18.dp), accent)
            }
            Text(badge.lineFr, Modifier.weight(1f).testTag("live-outing-bar-text"), style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold, color = ink)
            Icon(SportIcons.ChevronForward, null, Modifier.size(24.dp), accent)
        }
    }
}
