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

/**
 * Ce qui se lit sans figure (CV-GUIDES-4), tiré de `Guides.of(id)` dès l'ouverture : le guide (étapes, erreurs,
 * sécurité, variantes, provenance), la frise de la répétition et le tempo prescrit lisible. Le même objet nourrit
 * ensuite l'explorateur : la frise lue avant la figure est exactement celle qu'il parcourt.
 */
private class GuideText(val guide: ExerciseGuide2027, val tempo: RepTimeline.Tempo?) {
    val timeline: RepTimeline = tempo?.let { RepTimeline.of(guide).withPrescription(it) } ?: RepTimeline.of(guide)
}

/**
 * Ratio définitif de la figure de chaque guide (largeur / hauteur de `ExerciseExplorer.prepareFrame()`), connu avant
 * la préparation : la place attendue est celle de la figure, rien ne saute à son arrivée. Vérifié contre
 * `prepareFrame` par `GuideFrameRatio2027Test` ; un guide hors table attend au 4:3 du cadre de référence.
 */
internal object GuideFrameRatio2027 {
    val TABLE: Map<String, Float> = mapOf(
        "bench" to 4f / 3f,
        "deadlift" to 4f / 3f,
        "pullup" to 4f / 3f,
        "pushup" to 4f / 3f,
        "back_squat" to 4f / 3f,
    )
    fun of(exerciseId: String): Float = TABLE[exerciseId] ?: (4f / 3f)
}

/** Préparé hors fil principal : explorateur, cadre stable, codec d'état sauvegardé (empreinte du guide). */
private class ExplorerKit(val explorer: ExerciseExplorer, val taxonomy: AnatomyTaxonomy, val frame: Bounds, val tempo: RepTimeline.Tempo?) {
    val codec = ClaudeExplorerSavedState(explorer, taxonomy, frame)
}

/** Image prête : opérations compilées, libellés en pinceaux natifs, zones de toucher de cet état exact. */
private class ExplorerFrame(val prepared: ClaudePreparedGuide, val labels: NativeLabels)

private fun ExplorerState.content() = copy(zoom = 1f, panX = 0f, panY = 0f, scrubbing = false)

/** La seule phrase d'un échec de préparation (CV-GUIDES-4) : jamais « Démonstration retirée », jamais en couleur d'erreur. */
internal const val GUIDE_FIGURE_FAILED_FR = "La figure n'a pas pu être préparée. Les consignes du guide restent ci-dessous."
internal const val GUIDE_FIGURE_PREPARING_FR = "Préparation de la figure…"

/** Passage obligé avant de préparer la figure, hors fil principal : rien en production ; les tests y attendent ou y échouent. */
internal fun interface GuidePreparationGate2027 {
    suspend fun pass()
    companion object { val OPEN = GuidePreparationGate2027 {} }
}

@Composable
internal fun ExerciseExplorer2027(exerciseId: String, tempo: String? = null, gate: GuidePreparationGate2027 = GuidePreparationGate2027.OPEN,
                                  fallback: @Composable () -> Unit) {
    // Le texte d'abord : lu tout de suite depuis le guide embarqué ; seule la figure attend.
    val text = remember(exerciseId, tempo) {
        runCatching { GuideText(requireNotNull(Guides.of(exerciseId)), RepTimeline.parseTempo(tempo)) }.getOrNull()
    }
    if (text == null || ExerciseMotions.of(exerciseId) == null) { fallback(); return }
    var attempt by remember(exerciseId, tempo) { mutableIntStateOf(0) }
    val loaded by produceState<Result<ExplorerKit>?>(null, exerciseId, tempo, attempt) {
        value = null
        val built = withContext(Dispatchers.Default) {
            try {
                gate.pass()
                val a = AnatomyV2.default
                val explorer = ExerciseExplorer(text.guide, requireNotNull(ExerciseMotions.of(exerciseId)), a.taxonomy, a.exercises, text.timeline)
                Result.success(ExplorerKit(explorer, a.taxonomy, explorer.prepareFrame(), text.tempo).also { it.codec.key })
            } catch (c: CancellationException) { throw c } catch (e: Exception) { Result.failure(e) }
        }
        // Une écriture d'état depuis un fil de travail y appliquerait la composition (LifecycleRegistry refuse alors
        // addObserver) : publiée sur le fil principal, même si ce producteur a repris en ligne (repris de Work).
        withContext(Dispatchers.Main.immediate) { value = built }
    }
    val ratio = GuideFrameRatio2027.of(exerciseId)
    val result = loaded
    val kit = result?.getOrNull()
    if (kit != null) key(kit.codec.key) { ExplorerHost(kit, text, ratio) }
    else {
        val reduced = !rememberSportMotion()
        GuideReading(text, ExplorerState(reducedMotion = reduced), ready = false, dispatch = {},
            figure = { GuideFigurePending(ratio, failed = result != null) { attempt++ } })
    }
}

/**
 * La place de la figure tant qu'elle n'est pas prête, au ratio définitif : la préparation, ou son échec avec
 * « Réessayer » ([Unavailable2027], sans couleur d'erreur). Les consignes, au-dessous, ne bougent pas.
 */
@Composable
private fun GuideFigurePending(ratio: Float, failed: Boolean, retry: () -> Unit) {
    Box(Modifier.fillMaxWidth().aspectRatio(ratio).testTag(if (failed) "exercise-explorer-failed" else "exercise-explorer-loading")
        .clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f)).padding(24.dp),
        contentAlignment = Alignment.Center) {
        if (failed) Unavailable2027(GUIDE_FIGURE_FAILED_FR, retry, tag = "exercise-explorer-unavailable")
        else Reading2027(GUIDE_FIGURE_PREPARING_FR, tag = "exercise-explorer-reading")
    }
}

@Composable
private fun ExplorerHost(kit: ExplorerKit, text: GuideText, ratio: Float) {
    val motion = rememberForegroundMotion()
    val ex = kit.explorer
    val runtime = rememberClaudeExplorerRuntime(ex, kit.taxonomy, preparedCodec = kit.codec)
    val state = runtime.state.value
    val dark = MaterialTheme.colorScheme.background.luminance() < .2f
    val theme = if (dark) AnatomyTheme.DARK else AnatomyTheme.LIGHT
    val frame = remember(ex, theme) { mutableStateOf<ExplorerFrame?>(null) }
    var failed by remember(ex, theme) { mutableStateOf(false) }
    var attempt by remember(ex, theme) { mutableIntStateOf(0) }
    LaunchedEffect(ex, theme, attempt) {
        // Conflation, pas annulation : pendant la lecture, l'image suit au rythme où elle se prépare.
        snapshotFlow { runtime.state.value.content() }.distinctUntilChanged().conflate().collect {
            try {
                // Après recréation : la sélection restaurée est vérifiée contre la scène exacte, hors fil
                // principal, et retirée sans annonce si elle n'est plus visible (jamais de scène dans Saver.restore).
                val restore = if (runtime.restorePending) prepareClaudeGuide(ex, runtime.state.value, theme, kit.frame, validateRestoredSelection = true) else null
                val prepared = prepareClaudeGuide(ex, runtime.state.value.content(), theme)
                val labels = withContext(Dispatchers.Default) { NativeLabels.compile(prepared.scene.scene.labels, kit.frame, dark) }
                // snapshotFlow peut reprendre sur le fil qui a validé l'instantané : l'image est publiée sur le fil
                // principal pour que la composition suivante y reste (repris de Work).
                withContext(Dispatchers.Main.immediate) {
                    restore?.let { runtime.acceptRestore(it) }
                    frame.value = ExplorerFrame(prepared, labels)
                }
            } catch (c: CancellationException) { throw c } catch (e: Exception) {
                withContext(Dispatchers.Main.immediate) { failed = true }
            }
        }
    }
    fun dispatch(event: ExplorerEvent) = runtime.dispatch(event)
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

    // Contrôles actifs seulement quand la figure est là : rien ne se règle sur une image absente.
    val ready = frame.value != null && !failed
    GuideReading(text, state, ready, ::dispatch, motion = motion,
        markers = frame.value?.prepared?.scene?.markers.orEmpty().map { it.number to it.titleFr to TouchTarget.Marker(it.anchor) },
        selected = { (state.selection as? Selection.Marker)?.anchor == it.anchor },
        selection = { state.selection?.let { selection -> SelectionCard(ex.info(selection), selection, { dispatch(ExplorerEvent.SelectError(it)) }) { dispatch(ExplorerEvent.ClearSelection) } } },
        setupAvailable = ex.motion.setupPose() != null,
        figure = {
            if (!ready) GuideFigurePending(ratio, failed) { failed = false; attempt++ }
            else {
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
                        stateDescription = if (state.playing) "Lecture" else "En pause"
                        customActions = buildList {
                            if (!state.reducedMotion) add(CustomAccessibilityAction(if (state.playing) "Pause" else "Lire") { dispatch(if (state.playing) ExplorerEvent.Pause else ExplorerEvent.Play); true })
                            add(CustomAccessibilityAction("Étape suivante") { dispatch(ExplorerEvent.NextStep); true })
                            add(CustomAccessibilityAction("Étape précédente") { dispatch(ExplorerEvent.PreviousStep); true })
                            frame.value?.prepared?.takeIf { it.state == state.content() }?.let { f ->
                                ex.accessibleTargets(f.scene).forEach { (target, label) ->
                                    add(CustomAccessibilityAction("Voir : $label") { dispatch(ExplorerEvent.SelectTarget(target)); true })
                                }
                            }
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
            }
        })
}

/**
 * La lecture d'un guide, la même avant et après la figure (CV-GUIDES-4) : figure (ou sa place), étape en cours, frise,
 * commandes, couches, pastilles, fiche de sélection, erreurs, sécurité, variantes, provenance. Tant que [ready] est
 * faux, tout se lit et rien ne se règle : « Lire », les étapes, les couches, les pastilles et les erreurs attendent.
 */
@Composable
private fun GuideReading(
    text: GuideText,
    state: ExplorerState,
    ready: Boolean,
    dispatch: (ExplorerEvent) -> Unit,
    motion: Boolean = false,
    markers: List<Pair<Pair<Int, String>, TouchTarget.Marker>> = emptyList(),
    selected: (TouchTarget.Marker) -> Boolean = { false },
    selection: @Composable () -> Unit = {},
    setupAvailable: Boolean = false,
    figure: @Composable () -> Unit,
) {
    val guide = text.guide
    val sample = text.timeline.at(state.t)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        figure()

        // Étape en cours : nom, consigne, respiration.
        Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.testTag("exercise-explorer-step"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(if (state.setup) "Installation" else listOfNotNull(sample.segment.phase.labelFr, sample.segment.breathing?.labelFr).joinToString(" · "),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            Text(if (state.setup) guide.phases.firstOrNull { it.stage == com.programmesport.visual.guide.Stage.SETUP }?.cueFr.orEmpty() else sample.segment.phase.cueFr,
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RepStrip(text, state, ready, dispatch)
        // Même ordre de commandes ; elles passent à la ligne au lieu d'écraser un bouton pondéré (repris de Work).
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ dispatch(ExplorerEvent.PreviousStep) }, Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("exercise-explorer-previous"),
                enabled = ready) { Text("‹ Étape") }
            FilledTonalButton({ dispatch(if (state.playing) ExplorerEvent.Pause else ExplorerEvent.Play) }, Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("exercise-explorer-play"),
                enabled = ready && !state.reducedMotion) { Text(if (state.reducedMotion) "Animation réduite" else if (state.playing) "Pause" else "Lire") }
            OutlinedButton({ dispatch(ExplorerEvent.NextStep) }, Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("exercise-explorer-next"),
                enabled = ready) { Text("Étape ›") }
        }
        if (state.reducedMotion) Text("Mouvement réduit : parcourez la répétition au doigt ou étape par étape.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (setupAvailable) FilterChip(state.setup, { dispatch(ExplorerEvent.ShowSetup(!state.setup)) }, label = { Text("Installation") },
                enabled = ready, modifier = Modifier.testTag("exercise-explorer-setup"))
            Layer.entries.forEach { layer ->
                FilterChip(layer in state.layers, { dispatch(ExplorerEvent.ToggleLayer(layer)) }, label = { Text(layer.labelFr) },
                    enabled = ready, modifier = Modifier.testTag("exercise-explorer-layer-${layer.name.lowercase()}"))
            }
        }
        if (Layer.MUSCLES in state.layers) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(MuscleRole.PRIMARY to "Principaux", MuscleRole.SECONDARY to "Secondaires", MuscleRole.STABILIZER to "Stabilisateurs").forEach { (role, label) ->
                FilterChip(role in state.roles, { dispatch(ExplorerEvent.ToggleRole(role)) }, label = { Text(label) }, enabled = ready)
            }
        }
        Text("Touchez une pastille, une articulation ou un muscle ; pincez pour zoomer, touchez deux fois pour revenir.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Légende des pastilles : mêmes cibles qu'au doigt, lisible en grands caractères et au lecteur d'écran.
        if (markers.isNotEmpty()) FlowRow(Modifier.testTag("exercise-explorer-markers"), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            markers.sortedBy { it.first.first }.forEach { (label, target) ->
                FilterChip(selected(target), { dispatch(ExplorerEvent.SelectTarget(target)) }, label = { Text("${label.first} · ${label.second}") }, enabled = ready)
            }
        }

        // Animations coupées quand le mouvement est réduit (repris de Work).
        AnimatedVisibility(state.selection != null,
            enter = if (motion) fadeIn() + expandVertically() else EnterTransition.None,
            exit = if (motion) shrinkVertically() + fadeOut() else ExitTransition.None) { selection() }
        ErrorList(guide.errors, (state.selection as? Selection.Error)?.id, ready) { dispatch(ExplorerEvent.SelectError(it)) }
        GuideExtras(guide)
    }
}

/** Frise d'une répétition : étapes en mouvement et tenues, à l'échelle du tempo du guide ; toucher ou glisser pour s'y placer. */
@Composable
private fun RepStrip(text: GuideText, state: ExplorerState, ready: Boolean, dispatch: (ExplorerEvent) -> Unit) {
    val tl = text.timeline
    val tempo = text.tempo
    val moving = MaterialTheme.colorScheme.primary
    val hold = MaterialTheme.colorScheme.tertiary
    val ink = MaterialTheme.colorScheme.onSurface
    val current = tl.at(state.t).index
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(10.dp)).testTag("exercise-explorer-timeline")
            .semantics {
                contentDescription = "Répétition : " + tl.segments.joinToString(", ") { "${it.phase.labelFr} ${seconds(it.seconds)}" } +
                    if (ready) ". Glisser pour parcourir." else "."
                progressBarRangeInfo = ProgressBarRangeInfo(state.t, 0f..tl.durationS)
                if (ready) setProgress { t -> if (t.isFinite()) { dispatch(ExplorerEvent.ScrubStart(t / tl.durationS)); dispatch(ExplorerEvent.ScrubEnd); true } else false }
            }
            .then(if (!ready) Modifier else Modifier
                .pointerInput(tl) { detectTapGestures { p -> dispatch(ExplorerEvent.ScrubStart(p.x / size.width)); dispatch(ExplorerEvent.ScrubEnd) } }
                .pointerInput(tl) {
                    detectHorizontalDragGestures(onDragStart = { p -> dispatch(ExplorerEvent.ScrubStart(p.x / size.width)) },
                        onDragEnd = { dispatch(ExplorerEvent.ScrubEnd) }, onDragCancel = { dispatch(ExplorerEvent.ScrubEnd) }) { change, _ ->
                        change.consume(); dispatch(ExplorerEvent.Scrub(change.position.x / size.width))
                    }
                })) {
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
        Text(tempo?.let { "Tempo de votre séance : ${it.textFr} (retour contrôlé / pause / effort, en secondes). La frise montre ce rythme ; elle ne compte pas vos répétitions." }
            ?: text.guide.tempo.noteFr, Modifier.testTag("exercise-explorer-tempo"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun seconds(s: Float): String = String.format(Locale.FRENCH, "%.1f", s).removeSuffix(",0") + " s"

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
                Column { Text(label, style = MaterialTheme.typography.labelLarge); Text(text, style = MaterialTheme.typography.bodyMedium) }
            }
            if (fault) Text("En rouge sur la figure : la posture fautive, à comparer à la posture juste.", style = MaterialTheme.typography.bodySmall)
            card.errors.forEach { e ->
                TextButton({ selectError(e.id) }, Modifier.fillMaxWidth()) { Text("Erreur liée : ${e.titleFr}", Modifier.fillMaxWidth()) }
            }
        }
    }
}

@Composable
private fun ErrorList(errors: List<CommonError>, selected: String?, enabled: Boolean, select: (String) -> Unit) {
    if (errors.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Overline("Erreurs fréquentes — toucher pour les voir sur la figure")
        errors.forEach { e ->
            Surface(onClick = { select(e.id) }, enabled = enabled, shape = RoundedCornerShape(12.dp),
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

/** Sensations attendues, sécurité sans partenaire, variantes : contenu du guide, affiché tel quel. */
@Composable
private fun GuideExtras(guide: ExerciseGuide2027) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (guide.sensations.expectedFr.isNotEmpty() || guide.sensations.mustNotHurtFr.isNotEmpty()) {
            Overline("Ce que vous devez sentir")
            guide.sensations.expectedFr.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
            guide.sensations.mustNotHurtFr.forEach { Text("✕ $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
        }
        val safety = guide.safety.setupFr + guide.safety.aloneFr + guide.safety.failureFr
        if (safety.isNotEmpty()) {
            Overline("Sécurité")
            safety.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        }
        if (guide.variants.isNotEmpty()) {
            Overline("Variantes")
            guide.variants.forEach { v ->
                Column { Text("${v.kind.labelFr} · ${v.nameFr}", style = MaterialTheme.typography.titleSmall); Text(v.whyFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        // La provenance du guide (sa note) est dite une fois, en pied de la fiche qui suit (CV-GUIDES-6).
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
