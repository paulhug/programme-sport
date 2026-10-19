package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.programmesport.experience.outdoor.*

/*
 * Guidage Outdoor actif (décisions PLANNING-GUIDANCE-EXPERIENCE-20261018 §B) : la carte reste au centre, le guidage
 * ajoute deux bandes fines à la page de sortie, rien d'autre. En haut, le pictogramme de la manœuvre, la phrase du
 * moteur telle quelle et ce qui suit ; le bouton voix, un toucher. En bas, la progression, le reste et l'arrivée avec sa
 * source. Hors tracé : la teinte de prudence de D3 (`tertiaryContainer`, jamais le rouge d'erreur), aucune flèche.
 *
 * Présentation pure : la scène vient de `GuidanceSession2027.scene` (experience-2027) ; chaque geste est une intention
 * ([GuidanceIntent2027]) que l'hôte applique à la session et que Codex exécute (moteur, voix, vibreur, persistance).
 * La carte est un slot : [OutdoorGuidanceFrame2027] pose les bandes au-dessus et en dessous de celle de l'hôte (par
 * exemple dans le slot `map` de `OutdoorOuting2027`, dont les commandes restent en dessous).
 */

/** Le bandeau discret du prototype : ce qui n'est pas encore raccordé. Jamais dans l'écran final (paramètre de l'hôte). */
internal const val GUIDANCE_PROTOTYPE_NOTICE_FR = "Prototype : sortie simulée. Voix, vibrations et GPS non raccordés ; réglages en mémoire."

/** Une manœuvre dessinée simplement, sur une grille de 24, trait épais et arrondi : lisible d'un coup d'œil au soleil. */
@Composable
internal fun ManeuverGlyph2027(p: ManeuverPictogram2027, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) { glyph(color) { maneuver(p) } }
}

/** Les signes des états sans manœuvre : attente, hors tracé (un signal, pas une direction), pause, signal perdu, arrêt. */
private enum class PhaseSign { WAITING, OFF_ROUTE, PAUSED, SIGNAL_LOST, STOPPED }

private class Grid(val scope: DrawScope, val color: Color) {
    val u = scope.size.minDimension / 24f
    private val dx = (scope.size.width - 24 * u) / 2
    private val dy = (scope.size.height - 24 * u) / 2
    val stroke = Stroke(width = 2.6f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun x(v: Float) = dx + v * u
    fun y(v: Float) = dy + v * u
    fun line(vararg xy: Float) = scope.drawPath(Path().apply {
        moveTo(x(xy[0]), y(xy[1])); var i = 2; while (i < xy.size) { lineTo(x(xy[i]), y(xy[i + 1])); i += 2 }
    }, color, style = stroke)
    fun path(block: Path.() -> Unit) = scope.drawPath(Path().apply(block), color, style = stroke)
    fun dot(cx: Float, cy: Float, r: Float) = scope.drawCircle(color, r * u, Offset(x(cx), y(cy)))
    fun ring(cx: Float, cy: Float, r: Float) = scope.drawCircle(color, r * u, Offset(x(cx), y(cy)), style = stroke)
    fun box(l: Float, t: Float, r: Float, b: Float) = scope.drawRect(color, Offset(x(l), y(t)), Size((r - l) * u, (b - t) * u))
}

private fun DrawScope.glyph(color: Color, block: Grid.() -> Unit) = Grid(this, color).block()

private fun Grid.turn(right: Boolean, kind: Int) {
    // kind : 0 léger (45°), 1 franc (90°), 2 serré (135°) ; dessiné vers la gauche, miroir pour la droite.
    fun mx(v: Float) = if (right) 24f - v else v
    when (kind) {
        0 -> { line(mx(14f), 21f, mx(14f), 13f, mx(8f), 7f); line(mx(8f), 12.5f, mx(8f), 7f, mx(13.5f), 7f) }
        1 -> {
            path { moveTo(x(mx(15f)), y(21f)); lineTo(x(mx(15f)), y(13f)); cubicTo(x(mx(15f)), y(11.3f), x(mx(13.7f)), y(10f), x(mx(12f)), y(10f)); lineTo(x(mx(6f)), y(10f)) }
            line(mx(10f), 6f, mx(6f), 10f, mx(10f), 14f)
        }
        else -> { line(mx(15f), 21f, mx(15f), 7f, mx(7f), 15f); line(mx(7f), 9.5f, mx(7f), 15f, mx(12.5f), 15f) }
    }
}

private fun Grid.maneuver(p: ManeuverPictogram2027) = when (p) {
    ManeuverPictogram2027.STRAIGHT -> { line(12f, 21f, 12f, 4f); line(6.5f, 9.5f, 12f, 4f, 17.5f, 9.5f) }
    ManeuverPictogram2027.SLIGHT_LEFT -> turn(false, 0)
    ManeuverPictogram2027.LEFT -> turn(false, 1)
    ManeuverPictogram2027.SHARP_LEFT -> turn(false, 2)
    ManeuverPictogram2027.SLIGHT_RIGHT -> turn(true, 0)
    ManeuverPictogram2027.RIGHT -> turn(true, 1)
    ManeuverPictogram2027.SHARP_RIGHT -> turn(true, 2)
    ManeuverPictogram2027.U_TURN -> {
        path { moveTo(x(16f), y(21f)); lineTo(x(16f), y(10f)); cubicTo(x(16f), y(4.7f), x(8f), y(4.7f), x(8f), y(10f)); lineTo(x(8f), y(17.5f)) }
        line(4.5f, 14f, 8f, 17.5f, 11.5f, 14f)
    }
    ManeuverPictogram2027.WAYPOINT -> { ring(12f, 9.5f, 5f); line(12f, 14.5f, 12f, 21f); dot(12f, 9.5f, 1.7f) }
    ManeuverPictogram2027.FINISH -> {
        line(6f, 22f, 6f, 3.5f); line(6f, 4f, 19f, 4f, 19f, 13f, 6f, 13f)
        box(6f, 4f, 9.25f, 8.5f); box(12.5f, 4f, 15.75f, 8.5f); box(9.25f, 8.5f, 12.5f, 13f); box(15.75f, 8.5f, 19f, 13f)
    }
    ManeuverPictogram2027.LEG_GAP -> { line(12f, 21f, 12f, 16f); line(12f, 8f, 12f, 3f); line(9.5f, 10.5f, 14.5f, 13.5f); line(14.5f, 10.5f, 9.5f, 13.5f) }
}

private fun Grid.drawSign(s: PhaseSign) = when (s) {
    PhaseSign.WAITING -> { ring(12f, 12f, 6f); dot(12f, 12f, 1.8f); line(12f, 2.5f, 12f, 5f); line(12f, 19f, 12f, 21.5f); line(2.5f, 12f, 5f, 12f); line(19f, 12f, 21.5f, 12f) }
    PhaseSign.OFF_ROUTE -> { line(12f, 5f, 12f, 14f); dot(12f, 19f, 1.8f) }
    PhaseSign.PAUSED -> { line(9f, 5f, 9f, 19f); line(15f, 5f, 15f, 19f) }
    PhaseSign.SIGNAL_LOST -> { ring(12f, 12f, 6f); dot(12f, 12f, 1.6f); line(4f, 20f, 20f, 4f) }
    PhaseSign.STOPPED -> line(7f, 7f, 17f, 7f, 17f, 17f, 7f, 17f, 7f, 7f)
}

/** Le haut-parleur du bouton voix : des ondes quand elle est active, une croix quand elle est coupée. */
@Composable
private fun VoiceGlyph(on: Boolean, color: Color, modifier: Modifier) = Canvas(modifier) {
    glyph(color) {
        line(3.5f, 9.5f, 7.5f, 9.5f, 12.5f, 5f, 12.5f, 19f, 7.5f, 14.5f, 3.5f, 14.5f, 3.5f, 9.5f)
        if (on) {
            scope.drawArc(color, -40f, 80f, false, Offset(x(12.5f - 4f), y(12f - 4f)), Size(8f * u, 8f * u), style = stroke)
            scope.drawArc(color, -45f, 90f, false, Offset(x(12.5f - 7.5f), y(12f - 7.5f)), Size(15f * u, 15f * u), style = stroke)
        } else { line(16f, 9f, 21f, 15f); line(21f, 9f, 16f, 15f) }
    }
}

private fun phaseSign(p: GuidancePhase2027): PhaseSign? = when (p) {
    GuidancePhase2027.WAITING -> PhaseSign.WAITING
    GuidancePhase2027.OFF_ROUTE -> PhaseSign.OFF_ROUTE
    GuidancePhase2027.PAUSED -> PhaseSign.PAUSED
    GuidancePhase2027.SIGNAL_LOST -> PhaseSign.SIGNAL_LOST
    GuidancePhase2027.STOPPED -> PhaseSign.STOPPED
    else -> null
}

/**
 * Bandeau haut (B.1, B.2) : deux lignes au plus. La phrase s'annonce poliment quand elle change (le hors-tracé, une
 * fois, avec insistance) ; la distance qui décroît sous le pictogramme ne s'annonce pas. Une position imprécise n'a ni
 * flèche ni distance. En pause, « Reprendre » en gros, sous le pouce.
 */
@Composable
internal fun GuidanceTopBand2027(scene: GuidanceScene2027, onIntent: (GuidanceIntent2027) -> Unit, modifier: Modifier = Modifier) {
    val top = scene.top
    val c = MaterialTheme.colorScheme
    val container = when (top.tone) {
        GuidanceTone2027.GUIDE -> c.surface; GuidanceTone2027.CAUTION -> c.tertiaryContainer
        GuidanceTone2027.QUIET -> c.surfaceContainerHigh; GuidanceTone2027.DONE -> c.secondaryContainer
    }
    val ink = when (top.tone) {
        GuidanceTone2027.GUIDE, GuidanceTone2027.QUIET -> c.onSurface; GuidanceTone2027.CAUTION -> c.onTertiaryContainer
        GuidanceTone2027.DONE -> c.onSecondaryContainer
    }
    val (tile, mark) = when (top.tone) {
        GuidanceTone2027.GUIDE -> c.primary to c.onPrimary
        GuidanceTone2027.CAUTION -> c.tertiary to c.onTertiary
        GuidanceTone2027.QUIET -> c.onSurfaceVariant.copy(alpha = .14f) to c.onSurfaceVariant
        GuidanceTone2027.DONE -> c.secondary to c.onSecondary
    }
    val large = largeText()
    val pictogram = top.pictogram
    val mark2 = if (pictogram == null) phaseSign(top.phase) else null
    val prominent = top.tone == GuidanceTone2027.GUIDE || top.tone == GuidanceTone2027.DONE
    val badge: @Composable () -> Unit = {
        val size = if (large) 48.dp else 56.dp
        Box(Modifier.size(size).clip(RoundedCornerShape(16.dp)).background(tile)
            .then(if (pictogram != null) Modifier.semantics { contentDescription = OutdoorGuidanceSession.pictogramFr(pictogram) }.testTag("guidance-pictogram")
                else Modifier.clearAndSetSemantics { testTag = "guidance-glyph" }),
            contentAlignment = Alignment.Center) {
            val inner = Modifier.size(size * .7f)
            if (pictogram != null) ManeuverGlyph2027(pictogram, mark, inner)
            else if (mark2 != null) Canvas(inner) { glyph(mark) { drawSign(mark2) } }
        }
    }
    val distance: @Composable () -> Unit = {
        top.distanceFr?.let {
            Text(it, style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("guidance-distance"))
        }
    }
    val words: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // Texte agrandi : la phrase passe sous le pictogramme, sur toute la largeur, un cran plus petite (jamais coupée).
            Text(top.lineFr, style = when {
                    large -> MaterialTheme.typography.titleMedium
                    prominent -> MaterialTheme.typography.headlineSmall
                    else -> MaterialTheme.typography.titleLarge
                }, fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics {
                    liveRegion = if (top.phase == GuidancePhase2027.OFF_ROUTE) LiveRegionMode.Assertive else LiveRegionMode.Polite
                }.testTag("guidance-line"))
            top.secondFr?.let {
                Text(it, style = if (large) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge, color = ink.copy(alpha = .82f),
                    modifier = Modifier.testTag("guidance-second"))
            }
        }
    }
    val hasBadge = pictogram != null || mark2 != null
    Surface(color = container, contentColor = ink, shadowElevation = 4.dp, modifier = modifier.fillMaxWidth().testTag("guidance-top")) {
        // Le bandeau défile s'il dépasse la place que la page lui laisse (texte agrandi sur petit écran).
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (large) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (hasBadge) badge()
                    Box(Modifier.weight(1f)) { distance() }
                    VoiceToggle(scene.voiceOn, scene.voiceAvailable, ink) { onIntent(GuidanceIntent2027.ToggleVoice) }
                }
                words()
            } else Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (hasBadge) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) { badge(); distance() }
                Box(Modifier.weight(1f).padding(top = 4.dp)) { words() }
                VoiceToggle(scene.voiceOn, scene.voiceAvailable, ink) { onIntent(GuidanceIntent2027.ToggleVoice) }
            }
            scene.voiceNoteFr?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = .82f), modifier = Modifier.testTag("guidance-voice-note"))
            }
            if (top.phase == GuidancePhase2027.PAUSED && scene.pauseAction == GuidancePauseAction2027.RESUME) {
                Button({ onIntent(GuidanceIntent2027.Resume) }, Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 64.dp).testTag("guidance-resume"),
                    shape = RoundedCornerShape(32.dp)) {
                    Icon(SportIcons.Resume, null, Modifier.size(26.dp)); Spacer(Modifier.width(10.dp))
                    Text(OutdoorGuidanceSession.RESUME_FR, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * La voix, coupée ou active, d'un seul toucher et à tout moment (B.1) ; TalkBack lit un interrupteur. Sans synthèse
 * vocale sur l'appareil, l'interrupteur est désactivé et dit « Indisponible » : la phrase sous le bandeau l'explique.
 */
@Composable
private fun VoiceToggle(on: Boolean, available: Boolean, ink: Color, onToggle: () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).background(ink.copy(alpha = if (on) .08f else .14f))
        .toggleable(on, enabled = available, role = Role.Switch) { onToggle() }
        .semantics { contentDescription = "Voix des annonces"; stateDescription = if (!available) "Indisponible" else if (on) "Active" else "Coupée" }
        .testTag("guidance-voice"), contentAlignment = Alignment.Center) {
        VoiceGlyph(on, if (on) ink else ink.copy(alpha = .7f), Modifier.size(26.dp))
    }
}

/**
 * Bande basse (B.1) : la progression le long du tracé, « Reste 4,3 km », puis l'arrivée avec sa source ou sa raison
 * d'absence, en petit. Hors tracé, le retour au départ du moteur. En pause ou sans signal, figée (atténuée, et dite).
 */
@Composable
internal fun GuidanceBottomBand2027(bottom: GuidanceBottom2027, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val frozen = bottom.frozen
    Surface(color = c.surfaceContainerLow, tonalElevation = 2.dp, shadowElevation = 2.dp, modifier = modifier.fillMaxWidth().testTag("guidance-bottom")) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).alpha(if (frozen) .62f else 1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val f = bottom.progress.toFloat()
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(c.surfaceVariant)
                .semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(f, 0f..1f)
                    if (frozen) stateDescription = "Progression figée"
                }.testTag("guidance-progress")) {
                if (f > 0f) Box(Modifier.fillMaxWidth(f).fillMaxHeight().clip(RoundedCornerShape(4.dp))
                    .background(if (frozen) c.onSurfaceVariant else c.primary))
            }
            val remaining = bottom.remainingFr
            val arrival = bottom.arrivalFr
            val arrivalText: @Composable () -> Unit = {
                if (arrival != null) Text(arrival, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.testTag("guidance-arrival"))
            }
            if (remaining != null) LabelAndTrailing(Modifier.fillMaxWidth(), spacing = 12.dp, stackedEnd = false, label = {
                Text(remaining, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("guidance-remaining"))
            }, trailing = arrivalText) else arrivalText()
            bottom.returnToStartFr?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.tertiary, modifier = Modifier.testTag("guidance-return"))
            }
        }
    }
}

/**
 * Les commandes du guidage, à poser parmi celles de la sortie (B.3) : « Pause » ↔ « Reprendre », « Arrêter le guidage »
 * (la sortie et son enregistrement continuent ; la question n'est posée que si l'enregistrement tourne), et
 * « Annonces » avant le départ ou en pause. « Terminer la sortie » reste la commande de l'enregistrement, ailleurs.
 */
@Composable
internal fun GuidanceCommands2027(scene: GuidanceScene2027?, onIntent: (GuidanceIntent2027) -> Unit, onAnnouncements: () -> Unit, modifier: Modifier = Modifier) {
    var asking by remember { mutableStateOf(false) }
    val confirmFr = scene?.stopConfirmFr
    val pause = scene?.pauseAction
    FlowRow(modifier.fillMaxWidth().testTag("guidance-commands"), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (pause != null) OutlinedButton({ onIntent(if (pause == GuidancePauseAction2027.PAUSE) GuidanceIntent2027.Pause else GuidanceIntent2027.Resume) },
            Modifier.heightIn(min = 48.dp).testTag("guidance-pause")) {
            Icon(if (pause == GuidancePauseAction2027.PAUSE) SportIcons.Pause else SportIcons.Resume, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
            Text(if (pause == GuidancePauseAction2027.PAUSE) OutdoorGuidanceSession.PAUSE_FR else OutdoorGuidanceSession.RESUME_FR)
        }
        if (scene?.canStop == true) OutlinedButton({ if (confirmFr != null) asking = true else onIntent(GuidanceIntent2027.StopGuidance) },
            Modifier.heightIn(min = 48.dp).testTag("guidance-stop")) { Text(OutdoorGuidanceSession.STOP_FR) }
        if (scene?.announcementsAvailable == true) TextButton(onAnnouncements, Modifier.heightIn(min = 48.dp).testTag("guidance-announcements")) { Text("Annonces") }
    }
    if (asking && confirmFr != null) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text("Arrêter le guidage ?") },
        text = { Text(confirmFr, modifier = Modifier.testTag("guidance-stop-question")) },
        confirmButton = { TextButton({ asking = false; onIntent(GuidanceIntent2027.StopGuidance) }, Modifier.testTag("guidance-stop-confirm")) { Text(OutdoorGuidanceSession.STOP_FR) } },
        dismissButton = { TextButton({ asking = false }, Modifier.testTag("guidance-stop-cancel")) { Text("Continuer le guidage") } },
    )
}

/** La feuille « Annonces » (B.3) : cinq interrupteurs, chacun dit ce qu'il change. L'hôte la pose en feuille basse. */
@Composable
internal fun GuidanceAnnouncementsSheet2027(prefs: AnnouncementPrefs2027, onPrefs: (AnnouncementPrefs2027) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), color = c.surface, shadowElevation = 12.dp, tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth().testTag("guidance-sheet")) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Annonces", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Surface(onClick = onClose, shape = CircleShape, color = c.surfaceVariant.copy(alpha = .7f),
                    modifier = Modifier.size(48.dp).semantics { contentDescription = "Fermer les annonces" }.testTag("guidance-sheet-close")) {
                    Box(contentAlignment = Alignment.Center) { Icon(SportIcons.Close, null, Modifier.size(22.dp)) }
                }
            }
            Text("La voix se coupe aussi d'un toucher, en haut de l'écran.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            OutdoorGuidanceSession.rows(prefs).forEach { r ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .toggleable(r.on, role = Role.Switch) { onPrefs(OutdoorGuidanceSession.toggle(prefs, r.id)) }
                    .padding(horizontal = 4.dp, vertical = 10.dp).testTag("announce-${r.id.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(r.labelFr, style = MaterialTheme.typography.titleMedium)
                        Text(r.detailFr, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    }
                    Switch(checked = r.on, onCheckedChange = null)
                }
            }
        }
    }
}

/**
 * La page de sortie guidée : le bandeau haut au-dessus de la carte de l'hôte ([map], son instance native et ses gestes
 * restent les siens), la bande basse en dessous. [scene] null : pas de guidage, la carte seule.
 */
@Composable
internal fun OutdoorGuidanceFrame2027(scene: GuidanceScene2027?, onIntent: (GuidanceIntent2027) -> Unit, modifier: Modifier = Modifier,
    map: @Composable (Modifier) -> Unit) {
    // Mesuré dans l'ordre de ce qui ne doit jamais disparaître : la bande basse, puis le bandeau haut (qui défile s'il
    // dépasse, texte agrandi sur petit écran), la carte gardant au moins un quart de la hauteur ; la carte prend le reste.
    Layout(content = {
        Box { scene?.let { GuidanceTopBand2027(it, onIntent) } }
        Box(Modifier.testTag("guidance-map")) { map(Modifier.fillMaxSize()) }
        Box { scene?.bottom?.let { GuidanceBottomBand2027(it) } }
    }, modifier = modifier.fillMaxSize().testTag("guidance-frame")) { ms, c ->
        val w = c.maxWidth
        val h = if (c.hasBoundedHeight) c.maxHeight else 640.dp.roundToPx()
        val minMap = minOf(96.dp.roundToPx(), h / 4)
        val bottom = ms[2].measure(Constraints(minWidth = w, maxWidth = w, maxHeight = (h - minMap).coerceAtLeast(0)))
        val top = ms[0].measure(Constraints(minWidth = w, maxWidth = w, maxHeight = (h - bottom.height - minMap).coerceAtLeast(0)))
        val mapH = (h - top.height - bottom.height).coerceAtLeast(0)
        val mapP = ms[1].measure(Constraints.fixed(w, mapH))
        layout(w, h) { mapP.place(0, top.height); bottom.place(0, top.height + mapH); top.place(0, 0) }
    }
}

/** À la place de la carte native quand elle n'est pas disponible (tests, banc) : un rectangle neutre, jamais une fausse carte. */
@Composable
internal fun GuidanceMapPlaceholder2027(modifier: Modifier = Modifier) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest).testTag("guidance-map-placeholder"), contentAlignment = Alignment.Center) {
        Text("Carte", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Hôte de PROTOTYPE : la sortie de démonstration ([OutdoorGuidanceDemo2027]) pas à pas — départ, virage, étape, hors
 * tracé, retour, pause, reprise, arrivée — autour d'un emplacement de carte. Les gestes s'appliquent à la session en
 * mémoire et sont transmis à [onIntent] ; rien n'est lu à voix haute, rien ne vibre, rien n'est enregistré.
 * [prototypeNoticeFr] dit ce qui n'est pas raccordé ; null pour une capture sans bandeau.
 */
@Composable
internal fun OutdoorGuidancePrototype2027(
    modifier: Modifier = Modifier,
    prototypeNoticeFr: String? = GUIDANCE_PROTOTYPE_NOTICE_FR,
    recording: Boolean = true,
    startAt: Int = 0,
    onIntent: (GuidanceIntent2027) -> Unit = {},
    onFinishOuting: () -> Unit = {},
    map: (@Composable (Modifier) -> Unit)? = null,
) {
    val steps = OutdoorGuidanceDemo2027.steps
    var index by remember { mutableIntStateOf(startAt.coerceIn(steps.indices)) }
    var session by remember { mutableStateOf(OutdoorGuidanceDemo2027.replay(index + 1)) }
    var sheet by remember { mutableStateOf(false) }
    val now = steps[index].nowMs
    fun go(k: Int) { index = k; session = OutdoorGuidanceDemo2027.replay(k + 1, session.prefs); sheet = false }
    val scene = session.scene(now, recording)
    val act: (GuidanceIntent2027) -> Unit = { i ->
        session = session.on(i, now)
        if (i == GuidanceIntent2027.StopGuidance || i == GuidanceIntent2027.Resume) sheet = false
        onIntent(i)
    }
    val c = MaterialTheme.colorScheme
    val large = largeText()
    val notice: @Composable () -> Unit = {
        prototypeNoticeFr?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().background(c.surfaceContainer).padding(horizontal = 16.dp, vertical = 6.dp).testTag("guidance-prototype-notice"))
        }
    }
    Column(modifier.fillMaxSize().background(c.surface).testTag("guidance-prototype")) {
        // Texte agrandi : le bandeau du prototype descend dans le panneau défilant ; la carte et le guidage gardent la place.
        if (!large) notice()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            OutdoorGuidanceFrame2027(scene, act, Modifier.fillMaxSize()) { m -> if (map != null) map(m) else GuidanceMapPlaceholder2027(m) }
            if (sheet) {
                Box(Modifier.fillMaxSize().background(c.scrim.copy(alpha = .32f))
                    .clickable(onClickLabel = "Fermer les annonces") { sheet = false })
                GuidanceAnnouncementsSheet2027(session.prefs, { p -> act(GuidanceIntent2027.SetPreferences(p)) }, { sheet = false },
                    Modifier.align(Alignment.BottomCenter))
            }
        }
        // Le panneau du prototype (commandes et pas de démonstration) défile au-delà d'un tiers de l'écran en texte agrandi.
        val cap = if (large) (LocalConfiguration.current.screenHeightDp * .3f).dp else Dp.Unspecified
        Surface(color = c.surface, tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth().heightIn(max = cap)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (large) notice()
                GuidanceCommands2027(scene, act, onAnnouncements = { sheet = true })
                Button(onFinishOuting, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("guidance-finish-outing")) { Text("Terminer la sortie") }
                HorizontalDivider(color = c.outlineVariant)
                Text("Démonstration · ${index + 1}/${steps.size} · ${steps[index].titleFr}", style = MaterialTheme.typography.labelLarge,
                    color = c.onSurfaceVariant, modifier = Modifier.testTag("guidance-demo-title"))
                ActionPair(Modifier.fillMaxWidth(), start = {
                    TextButton({ go(index - 1) }, Modifier.heightIn(min = 48.dp).testTag("guidance-demo-previous"), enabled = index > 0) { Text("‹ Précédent") }
                }, end = {
                    TextButton({ go(index + 1) }, Modifier.heightIn(min = 48.dp).testTag("guidance-demo-next"), enabled = index < steps.lastIndex) { Text("Suivant ›") }
                })
            }
        }
    }
}
