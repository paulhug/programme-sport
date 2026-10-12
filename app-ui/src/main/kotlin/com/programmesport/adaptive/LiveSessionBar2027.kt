package com.programmesport.adaptive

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
    val pulse = if (motion && badge.idle == LiveIdle.ACTIVE) {
        val t = rememberInfiniteTransition(label = "live-pulse")
        t.animateFloat(.35f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "live-pulse-alpha").value
    } else 1f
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
                drawCircle(accent.copy(alpha = pulse), 4.5.dp.toPx())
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
