@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.visual.rig3d.Fault3
import com.programmesport.visual.rig3d.FaultStudies
import com.programmesport.visual.rig3d.FaultStudy
import com.programmesport.visual.rig3d.Figure3D
import com.programmesport.visual.rig3d.Hit3D
import com.programmesport.visual.rig3d.Motion3D
import com.programmesport.visual.rig3d.Motions3D
import com.programmesport.visual.rig3d.Muscle3
import com.programmesport.visual.rig3d.Muscles3D
import com.programmesport.visual.rig3d.NamedView
import com.programmesport.visual.rig3d.Orbit3D
import com.programmesport.visual.rig3d.ReadingCourse
import com.programmesport.visual.rig3d.Readings3D
import com.programmesport.visual.rig3d.Scene3D
import com.programmesport.visual.explorer.RepTimeline
import com.programmesport.visual.guide.Guides
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Peint une scène 3D (opérations neutres) dans un Canvas Compose : le pipeline natif
 * (`NativeDrawOps`) en production, un peintre de banc en test. Un seul format de scène, un seul
 * moteur de figure (`Figure3D`) : aucun rendu concurrent.
 */
internal fun interface Scene3DPainter { fun paint(scope: DrawScope, scene: Scene3D) }

/**
 * Un peintre qui prépare la scène hors du fil principal (le pipeline natif : idée adoptée de Work
 * `94bc84e`). `null` tant qu'aucune figure de cet exercice et de ce thème n'est prête.
 */
internal interface PreparedScene3DPainter : Scene3DPainter {
    @Composable fun rememberFor(scene: Scene3D): Scene3DPainter?
}

/** Une scène et ce qui a été préparé pour elle. */
internal class Prepared3D<T>(val scene: Scene3D, val value: T)

/**
 * Prépare toujours **la dernière** scène demandée, sans jamais annuler celle en cours : pendant une orbite
 * ou un glissé de phase, une nouvelle scène arrive à chaque image ; annuler à chaque fois affamerait le
 * dessin (figure figée ou vide jusqu'au lâcher). La dernière figure prête du **même exercice et du même
 * thème** reste peinte en attendant la suivante (une image de retard, jamais un écran qui clignote) ;
 * celle d'un autre exercice ou d'un autre thème ne l'est jamais.
 */
@Composable
internal fun <T> rememberPreparedScene(scene: Scene3D, prepare: (Scene3D) -> T): Prepared3D<T>? {
    val latest = rememberUpdatedState(scene)
    val work = rememberUpdatedState(prepare)
    var ready by remember { mutableStateOf<Prepared3D<T>?>(null) }
    LaunchedEffect(Unit) {
        snapshotFlow { latest.value }.conflate().collect { s ->
            ready = Prepared3D(s, withContext(Dispatchers.Default) { work.value(s) })
        }
    }
    return ready?.takeIf { it.scene.exerciseId == scene.exerciseId && it.scene.background == scene.background }
}

/** Transformation scène → écran : centrée, proportions gardées (la même que `NativeDrawOps.draw`). */
internal data class Fit3D(val scale: Float, val tx: Float, val ty: Float) {
    fun screen(x: Float, y: Float) = Offset(x * scale + tx, y * scale + ty)
    fun model(o: Offset) = Offset((o.x - tx) / scale, (o.y - ty) / scale)

    companion object {
        fun of(scene: Scene3D, w: Float, h: Float): Fit3D {
            val vb = scene.viewBox
            val s = minOf(w / vb.width, h / vb.height)
            return Fit3D(s, w / 2 - (vb.left + vb.right) / 2 * s, h / 2 - (vb.top + vb.bottom) / 2 * s)
        }
    }
}

/**
 * Entrée de la 3D dans la fiche d'un exercice guidé (EXERCISE-VISUALS-2027 §12, P1) : **fermée par
 * défaut**, dite prototype, ouverte à la demande. Rien ne tourne tant qu'elle est fermée.
 */
@Composable
internal fun Movement3DEntry2027(exerciseId: String, reducedMotion: Boolean, painter: Scene3DPainter) {
    val motion = remember(exerciseId) { Motions3D.of(exerciseId) } ?: return
    var open by rememberSaveable(exerciseId) { mutableStateOf(false) }
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .4f),
        modifier = Modifier.fillMaxWidth().testTag("m3d-entry")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LabelAndTrailing(Modifier.fillMaxWidth(), spacing = 12.dp, labelShare = .55f, stackedGap = 8.dp, label = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Overline("Le mouvement en 3D · prototype")
                    Text(if (open) "Tournez autour, choisissez une vue, lisez les angles vrais." else "Voir la largeur de prise, l'angle des coudes, l'axe des genoux.",
                        style = MaterialTheme.typography.bodyMedium)
                }
            }) {
                FilledTonalButton({ open = !open }, Modifier.heightIn(min = 48.dp).testTag("m3d-toggle")) { Text(if (open) "Fermer" else "Ouvrir") }
            }
            if (open) Movement3D2027(motion, reducedMotion, painter)
        }
    }
}

@Composable
internal fun Movement3D2027(motion: Motion3D, reducedMotion: Boolean, painter: Scene3DPainter) {
    val dark = MaterialTheme.colorScheme.background.luminance() < .2f
    val figure = remember(dark) { Figure3D(if (dark) AnatomyTheme.DARK else AnatomyTheme.LIGHT) }
    // Dans l'ordre du geste (le soulevé de terre part du sol) ; on ouvre sur la position la plus exigeante (phase 1).
    val phases = motion.motion.phases
    val forward = if (phases.last().at >= phases.first().at) 1f else -1f
    var phase by rememberSaveable(motion.exerciseId) { mutableStateOf(phases.maxOf { it.at }) }
    var yaw by rememberSaveable(motion.exerciseId) { mutableStateOf(NamedView.THREE_QUARTER.view.yawDeg) }
    var pitch by rememberSaveable(motion.exerciseId) { mutableStateOf(NamedView.THREE_QUARTER.view.pitchDeg) }
    var readingKey by rememberSaveable(motion.exerciseId) { mutableStateOf<String?>(null) }
    var faultName by rememberSaveable(motion.exerciseId) { mutableStateOf<String?>(null) }
    val fault = faultName?.let { n -> motion.faults.firstOrNull { it.name == n } }
    val scope = rememberCoroutineScope()
    val turn = remember(reducedMotion) { Animatable(0f) }
    // Une répétition au tempo du guide (repères, jamais une prescription) ; jamais en mouvement réduit.
    // Un guide illisible ne retire que la lecture au tempo, jamais la 3D.
    val timeline = remember(motion.exerciseId) { runCatching { Guides.of(motion.exerciseId)?.let { RepTimeline.of(it) } }.getOrNull() }
    var playing by remember(motion.exerciseId) { mutableStateOf(false) }
    var step by remember(motion.exerciseId) { mutableStateOf<RepTimeline.Sample?>(null) }
    LaunchedEffect(playing, reducedMotion, timeline) {
        val t = timeline
        if (!playing || reducedMotion || t == null) { if (reducedMotion) playing = false; step = null; return@LaunchedEffect }
        val start = withFrameNanos { it }
        while (isActive) {
            val now = withFrameNanos { it }
            val s = t.at((now - start) / 1e9f)
            step = s; phase = s.rigPhase
        }
    }

    fun goTo(v: NamedView) {
        val from = Orbit3D(yaw, pitch); val to = Orbit3D.of(v)
        if (reducedMotion) { yaw = to.yawDeg; pitch = to.pitchDeg; return }
        scope.launch {
            turn.snapTo(0f)
            if (!reducedMotion) turn.animateTo(1f, tween(420)) { val o = Orbit3D.between(from, to, value); yaw = o.yawDeg; pitch = o.pitchDeg }
        }
    }

    val readings = remember(motion, phase, fault) { Readings3D.of(motion, phase, fault) }
    val reading = readings.firstOrNull { it.key == readingKey }
    // La lecture choisie, suivie sur toute la répétition (33 postures, deux avec la faute) : calculée hors du fil principal.
    val course by produceState<ReadingCourse?>(null, motion, readingKey, fault) {
        val key = readingKey ?: run { value = null; return@produceState }
        value = withContext(Dispatchers.Default) { Readings3D.course(motion, key, fault) }
    }
    val orbit = Orbit3D(yaw, pitch)
    // Les muscles au travail sur les volumes (§12.9) : rôles du catalogue, mots du guide ; calculés hors du fil principal.
    var musclesOn by rememberSaveable(motion.exerciseId) { mutableStateOf(true) }
    var muscleKey by rememberSaveable(motion.exerciseId) { mutableStateOf<String?>(null) }
    // Un catalogue illisible retire la couche des muscles, jamais la 3D.
    val muscleList by produceState(emptyList<Muscle3>(), motion) {
        value = withContext(Dispatchers.Default) { runCatching { Muscles3D.of(motion) }.getOrDefault(emptyList()) }
    }
    // Pendant une faute, la figure montre la posture : les muscles se retirent.
    val shownMuscles = remember(muscleList, musclesOn, fault) { if (musclesOn && fault == null) muscleList.associate { it.structure to it.role } else emptyMap() }
    // Une lecture autre qu'une flexion s'écrit elle-même à l'articulation (jamais « N° de flexion » pour un écartement).
    val selectedText = reading?.takeIf { it.key !in setOf("elbow", "knee") }?.let { "${it.valueFr} · ${it.labelFr.lowercase()}" }
    val scene = remember(motion, phase, yaw, pitch, fault, reading?.joint, selectedText, figure, shownMuscles, muscleKey) {
        figure.render(motion, phase, orbit.view, Figure3D.Options(fault = fault, ghost = phases.first().at.takeIf { phase != it && fault == null },
            selected = reading?.joint, guideGhost = fault != null, selectedText = selectedText,
            muscles = shownMuscles, selectedMuscle = muscleKey?.takeIf { shownMuscles.isNotEmpty() }))
    }
    // La faute expliquée : texte du guide, moment, vue et mesure (calculés hors du fil principal).
    var study by remember(motion.exerciseId) { mutableStateOf<FaultStudy?>(null) }
    fun showFault(f: Fault3?) {
        faultName = f?.name
        if (f == null) return
        scope.launch {
            val s = withContext(Dispatchers.Default) { FaultStudies.of(motion, f) }
            if (faultName != f.name) return@launch
            study = s; playing = false; phase = s.phase; readingKey = s.readingKey; goTo(s.view)
        }
    }
    // Le peintre est fixe pour la vie du composant : l'appel conditionnel garde un ordre stable.
    val active: Scene3DPainter? = if (painter is PreparedScene3DPainter) painter.rememberFor(scene) else painter
    val named = NamedView.near(orbit.view, 1f)
    val phaseFr = phases.minBy { abs(it.at - phase) }.labelFr
    val text = rememberTextMeasurer()
    val ink = MaterialTheme.colorScheme.onSurface
    val halo = Color(scene.background.value.toInt())

    Column(Modifier.fillMaxWidth().testTag("m3d"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(20.dp)).background(halo)
            .semantics {
                contentDescription = scene.descriptionFr
                stateDescription = named?.labelFr ?: orbit.describeFr()
                customActions = listOf(
                    CustomAccessibilityAction("Vue suivante") { goTo(NamedView.entries[((named?.ordinal ?: -1) + 1) % NamedView.entries.size]); true },
                    CustomAccessibilityAction("Phase suivante") { playing = false; phase = phases.firstOrNull { (it.at - phase) * forward > 1e-3f }?.at ?: phase; true },
                    CustomAccessibilityAction("Phase précédente") { playing = false; phase = phases.lastOrNull { (it.at - phase) * forward < -1e-3f }?.at ?: phase; true },
                )
            }
            .testTag("m3d-canvas")) {
            Canvas(Modifier.fillMaxSize()
                // Un doigt à l'horizontale tourne autour de la figure ; un glissé vertical reste à la page.
                .pointerInput(reducedMotion) {
                    if (!reducedMotion) detectHorizontalDragGestures(onDragEnd = { Orbit3D(yaw, pitch).release().let { yaw = it.yawDeg; pitch = it.pitchDeg } }) { change, dx ->
                        change.consume()
                        Orbit3D(yaw, pitch).drag(dx / density, 0f, 1).let { yaw = it.yawDeg; pitch = it.pitchDeg }
                    }
                }
                .pointerInput(scene) {
                    detectTapGestures { at ->
                        val fit = Fit3D.of(scene, size.width.toFloat(), size.height.toFloat())
                        val m = fit.model(at)
                        val j = Hit3D.joint(motion.frame(phase, fault).pose, orbit.view, m.x, m.y, 28f / fit.scale * density)
                        // Une articulation d'abord ; sinon la zone musculaire visible sous le doigt (la plus proche de l'œil).
                        val spot = if (j == null) scene.muscles.filter { (it.at - com.programmesport.visual.Vec(m.x, m.y)).length <= it.radius }.maxByOrNull { it.depth } else null
                        if (spot != null) muscleKey = spot.structure.takeIf { it != muscleKey }
                        else readingKey = readings.firstOrNull { it.joint == j }?.key ?: readingKey.takeIf { j == null }
                    }
                }) {
                active?.paint(this, scene)
                val fit = Fit3D.of(scene, size.width, size.height)
                scene.labels.forEach { l ->
                    val layout = text.measure(l.text, TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ink))
                    val p = fit.screen(l.at.x, l.at.y)
                    val tl = Offset(p.x - layout.size.width / 2f, p.y - layout.size.height / 2f)
                    drawRoundRect(halo.copy(alpha = .82f), tl - Offset(6f, 3f), androidx.compose.ui.geometry.Size(layout.size.width + 12f, layout.size.height + 6f),
                        androidx.compose.ui.geometry.CornerRadius(8f, 8f))
                    drawText(layout, topLeft = tl)
                }
            }
            Text(named?.labelFr ?: orbit.describeFr(), Modifier.align(Alignment.TopStart).padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("m3d-view-label"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // Quatre vues, une seule ligne : un choix exclusif, pas des filtres. Texte agrandi : deux lignes de deux, aucun nom tronqué.
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .7f)).padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) { val large = largeText(); NamedView.entries.chunked(if (large) 2 else 4).forEach { line ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            line.forEach { v ->
                val on = named == v
                Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (on) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .clickable { goTo(v) }
                    .semantics { selected = on; contentDescription = "${v.labelFr} : ${v.whyFr}" }
                    .testTag("m3d-view-${v.name.lowercase()}"), contentAlignment = Alignment.Center) {
                    Text(v.labelFr, style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                        color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = if (large) 2 else 1,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        } } }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val phaseLabel: @Composable () -> Unit = {
                Text(step?.let { "${it.segment.phase.labelFr}" + (it.segment.breathing?.let { b -> " · ${b.labelFr.lowercase()}" } ?: "") } ?: "Phase : $phaseFr",
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("m3d-phase-label"),
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            if (timeline == null) phaseLabel()
            else LabelAndTrailing(Modifier.fillMaxWidth(), label = phaseLabel) {
                OutlinedButton({ playing = !playing }, Modifier.heightIn(min = 48.dp).testTag("m3d-play"), enabled = !reducedMotion) {
                    Text(if (reducedMotion) "Mouvement réduit" else if (playing) "Pause" else "Lire au tempo")
                }
            }
            Slider(phase, { playing = false; phase = it }, Modifier.fillMaxWidth().semantics { stateDescription = phaseFr }.testTag("m3d-phase"))
            // Les phases passent à la ligne plutôt que de s'écraser (texte agrandi).
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                phases.forEach { p ->
                    TextButton({ playing = false; phase = p.at }, Modifier.heightIn(min = 48.dp).testTag("m3d-phase-${phases.indexOf(p)}"),
                        contentPadding = PaddingValues(horizontal = 8.dp)) { Text(p.labelFr, fontWeight = if (abs(p.at - phase) < 1e-3f) FontWeight.Bold else FontWeight.Normal) }
                }
            }
        }
        if (reducedMotion && timeline != null) Text("Mouvement réduit : parcourez la répétition au curseur ou par phase.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.testTag("m3d-readings"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Overline("Ce que l'on lit sur le gréement")
            readings.forEach { r ->
                val on = r.key == readingKey
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(if (on) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .clickable { readingKey = if (on) null else r.key; if (!on) goTo(r.bestView) }
                    .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp)
                    .semantics(mergeDescendants = true) { selected = on }.testTag("m3d-reading-${r.key}"),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(r.labelFr, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(r.whereFr + (r.guideFr?.let { " · guide : $it" } ?: ""), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(r.valueFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        course?.takeIf { it.key == readingKey }?.let { c ->
            ReadingCourse2027(c, phase, ghost = fault != null) { playing = false; phase = it }
        }
        if (muscleList.isNotEmpty()) MuscleList2027(muscleList, musclesOn, muscleKey, faultShown = fault != null, dark = dark,
            onToggle = { musclesOn = it }) { mu ->
            if (muscleKey == mu.structure) muscleKey = null
            else { muscleKey = mu.structure; musclesOn = true; goTo(mu.bestView) }
        }
        if (motion.faults.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Overline("Les fautes du guide, sur le gréement")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                motion.faults.forEach { f ->
                    FilterChip(fault == f, { showFault(if (fault == f) null else f) }, label = { Text(f.titleFr, style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("m3d-fault-${f.name.lowercase()}"))
                }
            }
            val s = study?.takeIf { fault != null && it.fault == fault }
            if (s != null) FaultCard2027(s, beyondNow = remember(motion, fault, phase) { fault?.let { FaultStudies.beyondFr(motion, it, phase) } },
                atItsMoment = abs(phase - s.phase) < 1e-3f && named == s.view) {
                playing = false; phase = s.phase; readingKey = s.readingKey; goTo(s.view)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            motion.settings.forEach { s ->
                Text("${s.labelFr} : ${s.valueFr}. ${s.sourceFr}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("Positions et angles du gréement de démonstration, pas une mesure de vous. Les angles hors du plan attendent une relecture professionnelle.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("m3d-boundary"))
        }
    }
}

/**
 * Une lecture au fil de la répétition (EXERCISE-VISUALS-2027 §12.7) : la courbe du gréement juste, celle
 * de la faute en pointillés quand on la montre, la phase en cours en curseur. Toucher ou glisser à
 * l'horizontale amène la figure à ce moment du mouvement ; le curseur de phase reste la voie TalkBack.
 */
@Composable
internal fun ReadingCourse2027(course: ReadingCourse, phase: Float, ghost: Boolean, onPhase: (Float) -> Unit) {
    val line = MaterialTheme.colorScheme.primary
    val faultColor = MaterialTheme.colorScheme.error
    val ink = MaterialTheme.colorScheme.onSurface
    val grid = MaterialTheme.colorScheme.outlineVariant
    val text = rememberTextMeasurer()
    val label = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val all = course.values.filterNotNull() + course.faultValues.orEmpty().filterNotNull()
    val lo = all.minOrNull() ?: 0f
    val hi = (all.maxOrNull() ?: 1f).let { if (it - lo < 1f) lo + 1f else it }
    val phases = remember(course) { course.phases }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f))
        .padding(12.dp).testTag("m3d-course"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("${course.labelFr} au fil du mouvement", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        // La bande des phases suit la taille du texte : à 200 %, les noms ne mordent plus sur la courbe.
        val density = androidx.compose.ui.platform.LocalDensity.current
        val markH = with(density) { text.measure("Mg", label).size.height.toDp() }
        // Gouttière des valeurs extrêmes, mesurée : la courbe commence après elles (plus de chiffres posés sur le tracé).
        fun valueFr(v: Float) = if (course.key == "line") "${v.roundToInt()} mm" else "${v.roundToInt()}°"
        val gutter = with(density) { maxOf(text.measure(valueFr(hi), label).size.width, text.measure(valueFr(lo), label).size.width).toDp() } + 6.dp
        Canvas(Modifier.fillMaxWidth().height(92.dp + markH)
            .semantics { contentDescription = course.descriptionFr }
            .pointerInput(course, gutter) {
                val left = gutter.toPx()
                detectTapGestures { onPhase(course.phaseAt(((it.x - left) / (size.width - left)).coerceIn(0f, 1f))) }
            }
            .pointerInput(course, gutter) {
                val left = gutter.toPx()
                detectHorizontalDragGestures { change, _ -> change.consume(); onPhase(course.phaseAt(((change.position.x - left) / (size.width - left)).coerceIn(0f, 1f))) }
            }
            .testTag("m3d-course-canvas")) {
            val top = 6.dp.toPx(); val bottom = markH.toPx() + 4.dp.toPx(); val h = size.height - top - bottom
            val left = gutter.toPx(); val w = size.width - left
            fun x(i: Int) = left + w * i / (phases.size - 1f)
            fun y(v: Float) = top + h * (1f - (v - lo) / (hi - lo))
            drawLine(grid, Offset(left, top + h), Offset(size.width, top + h), 1.dp.toPx())
            fun curve(values: List<Float?>, color: Color, dashed: Boolean) {
                val path = Path(); var open = false
                values.forEachIndexed { i, v ->
                    if (v == null) { open = false; return@forEachIndexed }
                    if (open) path.lineTo(x(i), y(v)) else path.moveTo(x(i), y(v)); open = true
                }
                drawPath(path, color, style = Stroke(if (dashed) 2.dp.toPx() else 2.5.dp.toPx(),
                    pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())) else null))
            }
            if (ghost) course.faultValues?.let { curve(it, faultColor, dashed = true) }
            curve(course.values, line, dashed = false)
            // Valeurs extrêmes, à gauche, au bord de la zone tracée.
            listOf(hi to top, lo to top + h).forEach { (v, at) ->
                // Arrondi comme la lecture et la phrase : jamais « 66° » sur l'axe pour « 67° » dans le texte.
                val l = text.measure(valueFr(v), label)
                drawText(l, topLeft = Offset(left - 6.dp.toPx() - l.size.width, (at - l.size.height / 2f).coerceIn(0f, top + h - l.size.height)))
            }
            // Phases nommées du guide, à leur place le long du mouvement.
            // Texte agrandi : une marque qui chevaucherait la précédente est omise (son trait reste), jamais superposée.
            var free = 0f
            course.marks.forEach { (along, name) ->
                val l = text.measure(name, label)
                val px = left + along * w
                drawLine(grid, Offset(px, top + h), Offset(px, top + h + 3.dp.toPx()), 1.dp.toPx())
                val x0 = (px - l.size.width / 2f).coerceIn(0f, (size.width - l.size.width).coerceAtLeast(0f))
                if (x0 >= free) { drawText(l, topLeft = Offset(x0, size.height - l.size.height)); free = x0 + l.size.width + 6.dp.toPx() }
            }
            // Le moment montré par la figure.
            val cx = left + course.along(phase) * w
            drawLine(ink, Offset(cx, top), Offset(cx, top + h), 1.5.dp.toPx())
            val i = (course.along(phase) * (phases.size - 1)).let { kotlin.math.round(it).toInt() }
            course.values.getOrNull(i)?.let { drawCircle(line, 4.dp.toPx(), Offset(cx, y(it))) }
            if (ghost) course.faultValues?.getOrNull(i)?.let { drawCircle(faultColor, 4.dp.toPx(), Offset(cx, y(it))) }
        }
        Text(course.rangeFr + ".", style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("m3d-course-range"))
        course.gapFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("m3d-course-gap")) }
        if (ghost) course.faultRangeFr?.let { Text("$it (pointillés).", style = MaterialTheme.typography.bodySmall, color = faultColor) }
    }
}

/**
 * Une faute expliquée (EXERCISE-VISUALS-2027 §12.8) : ce que le guide dit (voir, risque, corriger), ce qui
 * change sur le gréement au moment où elle se lit, et une borne de plausibilité franchie, dite telle quelle.
 */
@Composable
internal fun FaultCard2027(study: FaultStudy, beyondNow: String?, atItsMoment: Boolean, backToIt: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.errorContainer.copy(alpha = .35f))
        .padding(14.dp).semantics(mergeDescendants = true) { }.testTag("m3d-fault-card"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(study.titleFr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        listOfNotNull("Ce qu'on voit" to study.seeFr, "Risque" to study.riskFr, "Corriger" to study.fixFr).forEach { (label, text) ->
            if (text != null) Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = muted)
                Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = if (label == "Corriger") FontWeight.Medium else FontWeight.Normal,
                    modifier = if (label == "Corriger") Modifier.testTag("m3d-fault-fix") else Modifier)
            }
        }
        Text(study.measureFr, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("m3d-fault-measure"))
        beyondNow?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("m3d-fault-beyond")) }
        Text("En transparence sur la figure : la posture du guide au même moment.", style = MaterialTheme.typography.bodySmall, color = muted)
        if (!atItsMoment) TextButton(backToIt, Modifier.heightIn(min = 48.dp).testTag("m3d-fault-back")) {
            Text("Revoir au moment de la faute (« ${study.phaseFr} », vue ${study.view.labelFr.lowercase()})")
        }
    }
}

/** La couleur d'un rôle musculaire, la même que sur les zones de la figure (palette d'anatomie). */
@Composable
internal fun muscleRoleColor(role: com.programmesport.anatomy.MuscleRole, dark: Boolean): Color {
    val palette = remember(dark) { com.programmesport.anatomy.AnatomyPalette2027.of(if (dark) AnatomyTheme.DARK else AnatomyTheme.LIGHT) }
    val h = when (role) {
        com.programmesport.anatomy.MuscleRole.PRIMARY -> com.programmesport.anatomy.HighlightRole.PRIMARY
        com.programmesport.anatomy.MuscleRole.SECONDARY -> com.programmesport.anatomy.HighlightRole.SECONDARY
        com.programmesport.anatomy.MuscleRole.STABILIZER -> com.programmesport.anatomy.HighlightRole.STABILIZER
    }
    return Color(palette.roles.getValue(h).base.value.toInt())
}

/**
 * Les muscles au travail (EXERCISE-VISUALS-2027 §12.9) : la couche se montre ou se cache ; chaque muscle se
 * choisit (au doigt sur la figure ou ici, la voie TalkBack), la figure se tourne vers le côté où il se voit et
 * le guide dit son rôle. Des zones de surface, pas des contours anatomiques.
 */
@Composable
internal fun MuscleList2027(muscles: List<Muscle3>, shown: Boolean, selected: String?, faultShown: Boolean, dark: Boolean,
                            onToggle: (Boolean) -> Unit, onSelect: (Muscle3) -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().testTag("m3d-muscles"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LabelAndTrailing(Modifier.fillMaxWidth(), label = { Overline("Muscles au travail") }) {
            FilterChip(shown, { onToggle(!shown) }, label = { Text("Sur la figure", style = MaterialTheme.typography.labelMedium) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("m3d-muscles-toggle"))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            com.programmesport.anatomy.MuscleRole.entries.forEach { r ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(muscleRoleColor(r, dark)))
                    Text(when (r) { com.programmesport.anatomy.MuscleRole.PRIMARY -> "Principal"; com.programmesport.anatomy.MuscleRole.SECONDARY -> "Secondaire"
                        com.programmesport.anatomy.MuscleRole.STABILIZER -> "Stabilisateur" }, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (faultShown) Text("Masqués pendant une faute : la figure montre la posture.", style = MaterialTheme.typography.bodySmall, color = muted)
        muscles.forEach { mu ->
            val on = mu.structure == selected
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(if (on) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                .clickable { onSelect(mu) }.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp)
                .semantics(mergeDescendants = true) { this.selected = on }.testTag("m3d-muscle-${mu.structure.removePrefix("muscle:")}"),
                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(12.dp).clip(RoundedCornerShape(6.dp)).background(muscleRoleColor(mu.role, dark)))
                    LabelAndTrailing(Modifier.weight(1f), labelShare = .55f, label = {
                        Text(mu.nameFr.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    }) { Text(mu.roleFr, style = MaterialTheme.typography.bodySmall, color = muted) }
                }
                if (on) {
                    mu.guideFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("m3d-muscle-guide")) }
                    Text("Se voit le mieux : vue ${mu.bestView.labelFr.lowercase()}. Zone de surface, pas un contour anatomique.",
                        style = MaterialTheme.typography.bodySmall, color = muted)
                }
            }
        }
    }
}
