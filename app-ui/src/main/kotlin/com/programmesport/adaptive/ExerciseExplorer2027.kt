@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.programmesport.anatomy.AnatomyTaxonomy
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.MuscleRole
import com.programmesport.anatomy.Point
import com.programmesport.visual.ExerciseMotions
import com.programmesport.visual.LabelStyle
import com.programmesport.visual.SceneLabel
import com.programmesport.visual.explorer.ExerciseExplorer
import com.programmesport.visual.explorer.ExplorerEvent
import com.programmesport.visual.explorer.ExplorerState
import com.programmesport.visual.explorer.InfoCard
import com.programmesport.visual.explorer.Layer
import com.programmesport.visual.explorer.RepTimeline
import com.programmesport.visual.explorer.Selection
import com.programmesport.visual.guide.CommonError
import com.programmesport.visual.guide.ExerciseGuide2027
import com.programmesport.visual.guide.GuideVisual2027
import com.programmesport.visual.guide.Guides
import com.programmesport.visual.guide.TouchTarget
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

/**
 * Explorateur 2027 dans la fiche exercice (cinq exercices guidés) : la figure de profil se lit au
 * doigt — lire, parcourir la répétition, toucher une pastille, une articulation ou un muscle,
 * choisir une erreur pour voir la posture fautive, pincer pour zoomer. Règles et textes viennent du
 * module pur `:exercise-visual-2027` (contrat EXERCISE-VISUALS-2027) ; état sauvegardé, cycle de vie
 * et retours natifs viennent du relais de Work (`rememberClaudeExplorerRuntime`).
 *
 * L'image est préparée hors fil principal pour l'état « contenu » (sans zoom ni décalage) : le zoom
 * et le décalage ne refont pas la scène, ils changent seulement la transformation, la même pour le
 * dessin et pour le toucher. Une scène qui ne correspond plus à l'état ne sert à aucun toucher.
 * La frise est un tempo de démonstration, jamais l'horloge ni la dose de la séance.
 */
internal object ExplorerGuides {
    fun has(exerciseId: String) = exerciseId in Guides.IDS && ExerciseMotions.of(exerciseId) != null
}

/** Préparé hors fil principal : explorateur, cadre stable, codec d'état sauvegardé (empreinte du guide). */
private class ExplorerKit(val explorer: ExerciseExplorer, val taxonomy: AnatomyTaxonomy, val frame: Bounds, val tempo: RepTimeline.Tempo?) {
    val codec = ClaudeExplorerSavedState(explorer, taxonomy, frame)
}

/** Image prête : opérations compilées, libellés en pinceaux natifs, zones de toucher de cet état exact. */
private class ExplorerFrame(val prepared: ClaudePreparedGuide, val labels: NativeLabels)

private fun ExplorerState.content() = copy(zoom = 1f, panX = 0f, panY = 0f, scrubbing = false)

@Composable
internal fun ExerciseExplorer2027(exerciseId: String, tempo: String? = null, fallback: @Composable () -> Unit) {
    val loaded by produceState<Result<ExplorerKit>?>(null, exerciseId, tempo) {
        withContext(Dispatchers.Main.immediate) {
            val built = withContext(Dispatchers.Default) {
                try {
                    val a = AnatomyV2.default
                    val guide = requireNotNull(Guides.of(exerciseId))
                    // Tempo prescrit par la séance (s'il est lisible sans deviner) ; sinon les repères du guide.
                    val prescribed = RepTimeline.parseTempo(tempo)
                    val explorer = ExerciseExplorer(guide, requireNotNull(ExerciseMotions.of(exerciseId)), a.taxonomy, a.exercises,
                        prescribed?.let { RepTimeline.of(guide).withPrescription(it) })
                    Result.success(ExplorerKit(explorer, a.taxonomy, explorer.prepareFrame(), prescribed).also { it.codec.key })
                } catch (c: CancellationException) { throw c } catch (e: Exception) { Result.failure(e) }
            }
            // Le producteur entier appartient à Main : sous le banc non confiné, un retour depuis
            // Default peut sinon appliquer une frame avant même une publication explicitement sur Main.
            value = built
        }
    }
    when (val result = loaded) {
        null -> Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f)).padding(24.dp).testTag("exercise-explorer-loading"),
            contentAlignment = Alignment.Center) {
            Reading2027("Préparation de la figure…", tag = "exercise-explorer-reading")
        }
        else -> result.getOrNull()?.let { kit -> key(kit.codec.key) { ExplorerHost(kit) } } ?: fallback()
    }
}

@Composable
private fun ExplorerHost(kit: ExplorerKit) {
    val motion = rememberForegroundMotion()
    val ex = kit.explorer
    val runtime = rememberClaudeExplorerRuntime(ex, kit.taxonomy, preparedCodec = kit.codec)
    val state = runtime.state.value
    val dark = MaterialTheme.colorScheme.background.luminance() < .2f
    val theme = if (dark) AnatomyTheme.DARK else AnatomyTheme.LIGHT
    val frame = remember(ex, theme) { mutableStateOf<ExplorerFrame?>(null) }
    var failed by remember(ex, theme) { mutableStateOf(false) }
    LaunchedEffect(ex, theme) {
        withContext(Dispatchers.Main.immediate) {
            // Conflation, pas annulation : pendant la lecture, l'image suit au rythme où elle se prépare.
            snapshotFlow { runtime.state.value.content() }.distinctUntilChanged().conflate().collect {
                try {
                    // Après recréation : la sélection restaurée est vérifiée contre la scène exacte, hors fil
                    // principal, et retirée sans annonce si elle n'est plus visible (jamais de scène dans Saver.restore).
                    val restore = if (runtime.restorePending) prepareClaudeGuide(ex, runtime.state.value, theme, kit.frame, validateRestoredSelection = true) else null
                    val prepared = prepareClaudeGuide(ex, runtime.state.value.content(), theme)
                    val labels = withContext(Dispatchers.Default) { NativeLabels.compile(prepared.scene.scene.labels, kit.frame, dark) }
                    // snapshotFlow can resume this collector on the thread that committed the snapshot.
                    // The image is published on the main thread so the next composition stays there.
                    withContext(Dispatchers.Main.immediate) {
                        restore?.let { runtime.acceptRestore(it) }
                        frame.value = ExplorerFrame(prepared, labels)
                    }
                } catch (c: CancellationException) { throw c } catch (e: Exception) {
                    withContext(Dispatchers.Main.immediate) { failed = true }
                }
            }
        }
    }
    fun dispatch(event: ExplorerEvent) = runtime.dispatch(event)
    val targets=frame.value?.prepared?.takeIf { it.state==state.content() }
        ?.let { ex.accessibleTargets(it.scene) }.orEmpty()
    // Android allocates only 32 custom action IDs per node. Keep room for all
    // playback/selection/zoom commands and both page actions without dropping targets.
    val targetPages=targets.chunked(24)
    var targetPage by remember(ex,targets.map { it.first }) { mutableIntStateOf(0) }
    fun viewport(size: IntSize): AndroidSceneViewport? {
        val vp = ex.viewport(runtime.state.value)
        return AndroidSceneViewport.create(vp.left, vp.top, vp.right, vp.bottom, size.width.toFloat(), size.height.toFloat())
    }
    fun model(p: Offset, size: IntSize): Point? = viewport(size)?.model(p.x, p.y)?.let { Point(it.first, it.second) }
    fun tap(p: Offset, size: IntSize) {
        val s = runtime.state.value
        if (s.playing) { dispatch(ExplorerEvent.Pause); return }
        val f = frame.value?.prepared ?: return
        if (f.owner !== ex || f.state != s.content()) return // image d'un autre état : aucun toucher
        val at = model(p, size) ?: return
        dispatch(ExplorerEvent.SelectTarget(f.scene.touch.firstOrNull { it.contains(at) }?.target))
    }

    val guide = ex.guide
    val sample = ex.timeline.at(state.t)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val background = frame.value?.prepared?.scene?.scene?.background?.let { Color(it.value.toInt()) } ?: MaterialTheme.colorScheme.surfaceContainerLow
        Canvas(Modifier.fillMaxWidth().aspectRatio(kit.frame.width / kit.frame.height).clip(RoundedCornerShape(22.dp)).background(background)
            .testTag("exercise-explorer")
            .pointerInput(ex) { detectTapGestures(onTap = { tap(it, size) }, onDoubleTap = { p -> model(p, size)?.let { dispatch(ExplorerEvent.DoubleTap(it)) } }) }
            .pointerInput(ex) {
                // Deux doigts : zoom et déplacement. Un doigt ne déplace l'image que zoomée ; sinon il fait défiler la fiche.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2 || runtime.state.value.zoom > 1.01f) {
                            val vp = viewport(size)
                            val zoom = event.calculateZoom()
                            if (fingers >= 2 && zoom != 1f && zoom.isFinite()) {
                                val c = event.calculateCentroid()
                                vp?.model(c.x, c.y)?.let { dispatch(ExplorerEvent.Pinch(zoom, Point(it.first, it.second))) }
                            }
                            val pan = event.calculatePan()
                            if (pan != Offset.Zero) vp?.delta(pan.x, pan.y)?.let {
                                val z = runtime.state.value.zoom
                                dispatch(ExplorerEvent.Pan(it.first * z, it.second * z))
                            }
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .semantics {
                contentDescription = ex.describe(state)
                stateDescription = (if (state.playing) "Lecture" else "En pause") +
                    if(targetPages.size>1) " · Repères ${targetPage+1} sur ${targetPages.size}" else ""
                customActions = buildList {
                    if (!state.reducedMotion) add(CustomAccessibilityAction(if (state.playing) "Pause" else "Lire") { dispatch(if (state.playing) ExplorerEvent.Pause else ExplorerEvent.Play); true })
                    add(CustomAccessibilityAction("Étape suivante") { dispatch(ExplorerEvent.NextStep); true })
                    add(CustomAccessibilityAction("Étape précédente") { dispatch(ExplorerEvent.PreviousStep); true })
                    targetPages.getOrNull(targetPage).orEmpty().forEach { (target,label) ->
                        add(CustomAccessibilityAction("Voir : $label") { dispatch(ExplorerEvent.SelectTarget(target)); true })
                    }
                    if(targetPage>0) add(CustomAccessibilityAction("Repères précédents (${targetPage} sur ${targetPages.size})") { targetPage=(targetPage-1).coerceAtLeast(0);true })
                    if(targetPage<targetPages.lastIndex) add(CustomAccessibilityAction("Autres repères (${targetPage+2} sur ${targetPages.size})") { targetPage=(targetPage+1).coerceAtMost(targetPages.lastIndex);true })
                    if (state.selection != null) add(CustomAccessibilityAction("Effacer la sélection") { dispatch(ExplorerEvent.ClearSelection); true })
                    val c = ex.viewport(state).let { Point((it.left + it.right) / 2, (it.top + it.bottom) / 2) }
                    add(CustomAccessibilityAction("Zoomer") { dispatch(ExplorerEvent.Pinch(1.5f, c)); true })
                    if (state.zoom > 1.01f) add(CustomAccessibilityAction("Vue entière") { dispatch(ExplorerEvent.DoubleTap(c)); true })
                }
            }) {
            val f = frame.value ?: return@Canvas
            val vp = ex.viewport(state)
            val viewport = AndroidSceneViewport.create(vp.left, vp.top, vp.right, vp.bottom, size.width, size.height) ?: return@Canvas
            drawIntoCanvas { canvas -> f.prepared.replay.draw(canvas.nativeCanvas, viewport) { f.labels.draw(it) } }
        }
        if (failed) Text("Cette image n'a pas pu être préparée ; les consignes restent ci-dessous.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)

        // Étape en cours : nom, consigne, respiration.
        Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(if (state.setup) "Installation" else listOfNotNull(sample.segment.phase.labelFr, sample.segment.breathing?.labelFr).joinToString(" · "),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            Text(if (state.setup) guide.phases.firstOrNull { it.stage == com.programmesport.visual.guide.Stage.SETUP }?.cueFr.orEmpty() else sample.segment.phase.cueFr,
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RepStrip(ex, state, kit.tempo, ::dispatch)
        // Keep the same command order; wrap instead of collapsing a weighted control on narrow/large-text layouts.
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ dispatch(ExplorerEvent.PreviousStep) }, Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("exercise-explorer-previous")) { Text("‹ Étape") }
            FilledTonalButton({ dispatch(if (state.playing) ExplorerEvent.Pause else ExplorerEvent.Play) }, Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("exercise-explorer-play"),
                enabled = !state.reducedMotion) { Text(if (state.reducedMotion) "Animation réduite" else if (state.playing) "Pause" else "Lire") }
            OutlinedButton({ dispatch(ExplorerEvent.NextStep) }, Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("exercise-explorer-next")) { Text("Étape ›") }
        }
        if (state.reducedMotion) Text("Mouvement réduit : parcourez la répétition au doigt ou étape par étape.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (ex.motion.setupPose() != null) FilterChip(state.setup, { dispatch(ExplorerEvent.ShowSetup(!state.setup)) }, label = { Text("Installation") },
                modifier = Modifier.testTag("exercise-explorer-setup"))
            Layer.entries.forEach { layer ->
                FilterChip(layer in state.layers, { dispatch(ExplorerEvent.ToggleLayer(layer)) }, label = { Text(layer.labelFr) },
                    modifier = Modifier.testTag("exercise-explorer-layer-${layer.name.lowercase()}"))
            }
        }
        if (Layer.MUSCLES in state.layers) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(MuscleRole.PRIMARY to "Principaux", MuscleRole.SECONDARY to "Secondaires", MuscleRole.STABILIZER to "Stabilisateurs").forEach { (role, label) ->
                FilterChip(role in state.roles, { dispatch(ExplorerEvent.ToggleRole(role)) }, label = { Text(label) })
            }
        }
        Text("Touchez une pastille, une articulation ou un muscle ; pincez pour zoomer, touchez deux fois pour revenir.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Légende des pastilles : mêmes cibles qu'au doigt, lisible en grands caractères et au lecteur d'écran.
        frame.value?.prepared?.scene?.markers?.takeIf { it.isNotEmpty() }?.let { markers ->
            FlowRow(Modifier.testTag("exercise-explorer-markers"), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                markers.sortedBy { it.number }.forEach { m ->
                    val target = TouchTarget.Marker(m.anchor)
                    FilterChip((state.selection as? Selection.Marker)?.anchor == m.anchor, { dispatch(ExplorerEvent.SelectTarget(target)) },
                        label = { Text("${m.number} · ${m.titleFr}") })
                }
            }
        }

        AnimatedVisibility(state.selection != null,
            enter = if (motion) fadeIn() + expandVertically() else EnterTransition.None,
            exit = if (motion) shrinkVertically() + fadeOut() else ExitTransition.None) {
            state.selection?.let { selection -> SelectionCard(ex.info(selection), selection, { dispatch(ExplorerEvent.SelectError(it)) }) { dispatch(ExplorerEvent.ClearSelection) } }
        }
        ErrorList(guide.errors, (state.selection as? Selection.Error)?.id) { dispatch(ExplorerEvent.SelectError(it)) }
        GuideExtras(guide)
    }
}

/** Frise d'une répétition : étapes en mouvement et tenues, à l'échelle du tempo du guide ; toucher ou glisser pour s'y placer. */
@Composable
private fun RepStrip(ex: ExerciseExplorer, state: ExplorerState, tempo: RepTimeline.Tempo?, dispatch: (ExplorerEvent) -> Unit) {
    val tl = ex.timeline
    val moving = MaterialTheme.colorScheme.primary
    val hold = MaterialTheme.colorScheme.tertiary
    val ink = MaterialTheme.colorScheme.onSurface
    val current = tl.at(state.t).index
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(10.dp)).testTag("exercise-explorer-timeline")
            .semantics {
                contentDescription = "Répétition : " + tl.segments.joinToString(", ") { "${it.phase.labelFr} ${seconds(it.seconds)}" } + ". Glisser pour parcourir."
                progressBarRangeInfo = ProgressBarRangeInfo(state.t, 0f..tl.durationS)
                setProgress { t -> if (t.isFinite()) { dispatch(ExplorerEvent.ScrubStart(t / tl.durationS)); dispatch(ExplorerEvent.ScrubEnd); true } else false }
            }
            .pointerInput(ex) { detectTapGestures { p -> dispatch(ExplorerEvent.ScrubStart(p.x / size.width)); dispatch(ExplorerEvent.ScrubEnd) } }
            .pointerInput(ex) {
                detectHorizontalDragGestures(onDragStart = { p -> dispatch(ExplorerEvent.ScrubStart(p.x / size.width)) },
                    onDragEnd = { dispatch(ExplorerEvent.ScrubEnd) }, onDragCancel = { dispatch(ExplorerEvent.ScrubEnd) }) { change, _ ->
                    change.consume(); dispatch(ExplorerEvent.Scrub(change.position.x / size.width))
                }
            }) {
            val w = size.width; val h = size.height
            tl.segments.forEachIndexed { i, s ->
                val x0 = s.startS / tl.durationS * w; val x1 = s.endS / tl.durationS * w
                val base = if (s.moving) moving else hold
                drawRect(base.copy(alpha = if (i == current) .55f else .2f), Offset(x0 + 1.5f, 0f), Size((x1 - x0 - 3f).coerceAtLeast(1f), h))
            }
            if (!state.setup) {
                val x = state.t / tl.durationS * w
                drawLine(ink, Offset(x, 0f), Offset(x, h), strokeWidth = 3.dp.toPx())
            }
        }
        Text(tl.segments.joinToString("  ·  ") { "${it.phase.labelFr} ${seconds(it.seconds)}" },
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(tempo?.let { "Tempo de ta séance : ${it.textFr} (retour contrôlé / pause / effort, en secondes). La frise montre ce rythme ; elle ne compte pas tes répétitions." }
            ?: ex.guide.tempo.noteFr, Modifier.testTag("exercise-explorer-tempo"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun seconds(s: Float): String = String.format(Locale.FRENCH, "%.1f", s).removeSuffix(",0") + " s"

/** Display only: the admitted guide resources retain their reviewed bytes. */
private fun guideDeliveryText(text: String): String = text
    .replace("Hauteur que vous recevez à deux pieds sans collapsus. La box du croquis est illustrative.",
        "Une hauteur où tu peux atterrir sur les deux pieds sans t'effondrer. La boîte du croquis est illustrative.")
    .replace("Vous pouvez lâcher la charge devant vous.", "Tu peux lâcher la charge devant toi.")
    .replace("Neutre, sans collapsus.", "Garde un alignement neutre, sans t’affaisser.")

@Composable
private fun SelectionCard(card: InfoCard, selection: Selection, selectError: (String) -> Unit, close: () -> Unit) {
    val fault = selection is Selection.Error
    Surface(shape = RoundedCornerShape(18.dp), color = if (fault) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth().testTag("exercise-explorer-card")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(card.titleFr, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    card.subtitleFr?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
                }
                TextButton(close) { Text("Fermer") }
            }
            card.lines.forEach { (label, text) ->
                Column { Text(label, style = MaterialTheme.typography.labelLarge); Text(guideDeliveryText(text), style = MaterialTheme.typography.bodyMedium) }
            }
            if (fault) Text("En rouge sur la figure : la posture fautive, à comparer à la posture juste.", style = MaterialTheme.typography.bodySmall)
            card.errors.forEach { e ->
                TextButton({ selectError(e.id) }, Modifier.fillMaxWidth()) { Text("Erreur liée : ${e.titleFr}", Modifier.fillMaxWidth()) }
            }
        }
    }
}

@Composable
private fun ErrorList(errors: List<CommonError>, selected: String?, select: (String) -> Unit) {
    if (errors.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Overline("Erreurs fréquentes — toucher pour les voir sur la figure")
        errors.forEach { e ->
            Surface(onClick = { select(e.id) }, shape = RoundedCornerShape(12.dp),
                color = if (e.id == selected) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth().testTag("exercise-explorer-error-${e.id}")) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(e.titleFr, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text(e.severity.labelFr, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Sensations attendues, sécurité sans partenaire, variantes : contenu du guide, provenance affichée telle quelle. */
@Composable
private fun GuideExtras(guide: ExerciseGuide2027) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (guide.sensations.expectedFr.isNotEmpty() || guide.sensations.mustNotHurtFr.isNotEmpty()) {
            Overline("Ce que tu dois sentir")
            guide.sensations.expectedFr.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
            guide.sensations.mustNotHurtFr.forEach { Text("✕ $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
        }
        val safety = guide.safety.setupFr + guide.safety.aloneFr + guide.safety.failureFr
        if (safety.isNotEmpty()) {
            Overline("Sécurité")
            safety.forEach { Text("• ${guideDeliveryText(it)}", style = MaterialTheme.typography.bodyMedium) }
        }
        if (guide.variants.isNotEmpty()) {
            Overline("Variantes")
            guide.variants.forEach { v ->
                Column { Text("${v.kind.labelFr} · ${v.nameFr}", style = MaterialTheme.typography.titleSmall); Text(v.whyFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        if (guide.exerciseId in setOf("burpee", "box_jump", "front_plank", "goblet_squat", "hip_thrust", "reverse_lunge")) {
            Disclosure("Comment c'est calculé", tag = "exercise-guide-calculation") {
                Text("Repères Programme Sport, non relus par un professionnel. Les indications de ta séance restent prioritaires.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else Text(guide.provenance.noteFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Libellés de scène en pinceaux natifs, préparés hors fil principal (même règle que le prototype :
 * pastilles en blanc, posture fautive en rouge, posture juste en vert d'eau, halo sous le texte).
 */
private class NativeLabels private constructor(private val items: List<Triple<String, Point, List<Paint>>>) {
    fun draw(canvas: android.graphics.Canvas) = items.forEach { (text, at, paints) -> paints.forEach { canvas.drawText(text, at.x, at.y, it) } }

    companion object {
        fun compile(labels: List<SceneLabel>, frame: Bounds, dark: Boolean): NativeLabels {
            val k = frame.width / 1000f
            val ink = if (dark) 0xFFE8ECF2.toInt() else 0xFF2A221D.toInt()
            val sub = if (dark) 0xFF9AA3B5.toInt() else 0xFF6B5E55.toInt()
            val halo = if (dark) 0xFF0E1116.toInt() else 0xFFF4F1ED.toInt()
            return NativeLabels(labels.filter { it.at.x.isFinite() && it.at.y.isFinite() && it.text.isNotBlank() }.map { l ->
                val badge = l.style == LabelStyle.BADGE
                val fill = when (l.style) {
                    LabelStyle.BADGE -> 0xFFFFFFFF.toInt()
                    LabelStyle.FAULT -> GuideVisual2027.FAULT_RED.value.toInt()
                    LabelStyle.OK -> 0xFF15928E.toInt()
                    LabelStyle.NORMAL -> if (l.emphasis) ink else sub
                }
                fun base() = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                    textSize = (if (badge) 15f else if (l.emphasis) 20f else 13f) * k
                    textAlign = if (l.anchorEnd) Paint.Align.RIGHT else if (l.centered) Paint.Align.CENTER else Paint.Align.LEFT
                    typeface = Typeface.create(Typeface.DEFAULT, if (l.emphasis) Typeface.BOLD else Typeface.NORMAL)
                }
                val paints = if (badge) listOf(base().apply { color = fill })
                else listOf(base().apply { style = Paint.Style.STROKE; strokeWidth = 3f * k; strokeJoin = Paint.Join.ROUND; color = halo }, base().apply { color = fill })
                Triple(l.text, l.at, paints)
            })
        }
    }
}

