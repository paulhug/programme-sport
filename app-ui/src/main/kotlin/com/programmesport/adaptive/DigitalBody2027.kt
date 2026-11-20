@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmesport.anatomy.AnatomyTaxonomy
import com.programmesport.anatomy.BodySide
import com.programmesport.anatomy.BodySite
import com.programmesport.anatomy.Highlight
import com.programmesport.anatomy.HighlightRole
import com.programmesport.anatomy.StructureId
import com.programmesport.experience.body.*
import com.programmesport.experience.copilot.AskAction
import com.programmesport.experience.copilot.SelfNode
import com.programmesport.experience.copilot.SelfWorld
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

/**
 * P7 — LE CORPS NUMÉRIQUE (écran). Un instrument sombre : la figure face et dos, une **couche** (sollicitation, charges,
 * mobilité, douleurs) et une **fenêtre de temps** qu'on fait glisser vers le passé. Chaque couche dit sa nature
 * (estimation, déclaré, pratique) ; une estimation est **hachurée**, jamais présentée comme une mesure. La comparaison
 * avec la fenêtre d'avant s'affiche en flèches sur la liste des régions, sans second corps qui encombrerait l'écran.
 * Toucher une région ouvre son histoire ; ce qui s'y ouvre (exercice, séance, objectif, séance à venir) ramène à la région.
 */
internal val LocalOpenDigitalBody = staticCompositionLocalOf<(() -> Unit)?> { null }

private data class BodyJournalStart(val day: LocalDate?)
private data class BodyTouchContext(val taxonomy: AnatomyTaxonomy?, val layer: BodyLayer, val window: BodyWindow)

/** Emitted by the actual drawing pass, before the deferred content is composed. */
internal data class BodyFirstImage(val region: String?, val frame: BodyImageFrame, val detailsComposed: Boolean)

private data class BodyFigureResult(val figure: NativeDrawOps?, val raster: BodyFigureRaster?)
private data class PendingBodyTouch(val figure: NativeDrawOps, val point: Offset, val size: IntSize)

private val Ink = Color(0xFF0C0810)
private val Ember = Color(0xFFFF4D6D)
private val Amber = Color(0xFFB7A6FF)
private val Gold = Color(0xFFE9B865)
private val Scan = Color(0xFF8C7BFF)

private fun layerColor(l: BodyLayer) = when (l) { BodyLayer.LOAD -> Ember; BodyLayer.LOADS -> Gold; BodyLayer.MOBILITY -> Scan; BodyLayer.PAIN -> Color(0xFFFF4D6D); BodyLayer.DEMANDS -> Gold }
private fun changeColor(c: Change) = when (c) { Change.UP, Change.NEW -> Gold; Change.DOWN, Change.GONE -> Scan; Change.SAME -> Color.White.copy(alpha = .6f) }

/**
 * Les états de la lecture du Corps numérique : en cours, lisible, ou impossible.
 *
 * L'absence de données est un état lisible (la phrase d'absence du moteur : rien n'est estimé) ;
 * un échec de lecture est un état à part : il est dit, et aucune lecture n'est montrée.
 */
internal sealed interface BodySceneState {
    /** Lecture en cours : rien n'est encore connu, donc rien n'est dessiné. */
    data object Reading : BodySceneState

    /**
     * La lecture a réussi. [figure] peut être absent : les LECTURES restent vraies et affichées
     * (elles viennent du journal), seule la figure n'a pas pu être dessinée.
     */
    data class Read(val scene: BodyLayerScene, val figure: NativeDrawOps?) : BodySceneState

    /** La lecture a échoué : aucune lecture n'est montrée, l'échec est dit. */
    data class Failed(val reason: String) : BodySceneState
}

/** Hôte : la couche, la fenêtre, la comparaison et la région ouverte vivent au-dessus du calcul et survivent au retour. */
@Composable
internal fun DigitalBody2027(world: SelfWorld?, region: String?, openRegion: (String?) -> Unit, act: (AskAction) -> Unit,
    ambitions: BodyAmbitionState = BodyAmbitionState.Unavailable, navigation: BodyAmbitionNavigation? = null,
    openAmbition: (String) -> Unit = { act(AskAction.Open(SelfNode.Goal(it))) },
    readRegion: (SelfWorld, String) -> RegionStory? = DigitalBody::story,
    prepareFigure: (List<Highlight>) -> NativeDrawOps? = { compileHolo(it) },
    readPeriods: (SelfWorld, VoyageUnit) -> List<VoyagePeriod> = BodyVoyage::periods,
    readFirstDay: (SelfWorld) -> LocalDate? = DigitalBody::firstDay,
    prepareGeometry: (AnatomyTaxonomy, com.programmesport.anatomy.Bounds) -> BodyFigureGeometry = ::compileBodyFigureGeometry,
    storyWorld: SelfWorld? = world,
    contentPadding: PaddingValues = PaddingValues(), onFirstImage: (BodyFirstImage) -> Unit = {}, openPlan: (String) -> Unit) {
    // The host intentionally exposes no old world during its minute/revision refresh.
    // Keep only navigation/control state across that gap; readings remain snapshot-scoped.
    val bodyNavigation = navigation ?: rememberBodyAmbitionNavigation()
    // Recette 17/11 : fermer la fiche garde la région choisie (sa surbrillance reste) ; un nouveau geste la rouvre.
    var closedFor by remember { mutableStateOf<String?>(null) }
    val chooseRegion = openRegion
    @Suppress("NAME_SHADOWING") val openRegion: (String?) -> Unit = { id -> closedFor = null; chooseRegion(id) }
    val closeSheet: () -> Unit = { closedFor = region }
    val sceneReader = LocalBodySceneReader.current
    val geometryScope = rememberCoroutineScope()
    val geometryMemory = remember(geometryScope, prepareGeometry) { BodyFigureGeometryMemory(geometryScope, prepareGeometry) }
    DisposableEffect(geometryMemory) { onDispose { geometryMemory.close() } }
    var geometryRetry by remember { mutableIntStateOf(0) }
    val bodyListState = androidx.compose.foundation.lazy.rememberLazyListState()
    var layerName by bodyNavigation::layerName
    var spanName by rememberSaveable { mutableStateOf(BodySpan.WEEK.name) }
    var untilDay by rememberSaveable { mutableStateOf<String?>(null) }
    var compare by rememberSaveable { mutableStateOf(false) }
    var voyageUnitName by rememberSaveable { mutableStateOf<String?>(null) }
    var voyageKey by rememberSaveable { mutableStateOf<String?>(null) }
    val detailsState = rememberSaveableStateHolder()
    var sharing by rememberSaveable { mutableStateOf(false) }
    // A refresh hides the old readings and temporarily removes the detailed list items.
    // Retain only their UI position; an explicit selection still starts at the figure.
    val viewportBookmark = rememberSaveable(layerName, spanName, untilDay, compare, voyageUnitName, voyageKey, region) {
        mutableStateOf(listOf(0, 0))
    }
    // Keep the visual gesture through the host's brief null-world minute refresh.
    var touchedSite by remember { mutableStateOf<BodySite?>(null) }
    var touchContext by remember { mutableStateOf<BodyTouchContext?>(null) }
    if (world == null) {
        Box(Modifier.fillMaxWidth().padding(contentPadding).padding(32.dp), contentAlignment = Alignment.Center) { Text("Lecture du corps…", Modifier.testTag("digital-body-loading")) }
        return
    }
    if(world.anatomy==null && LocalBodyAnatomyPending.current) {
        Column(Modifier.fillMaxWidth().padding(contentPadding).padding(24.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            BodyKnownFacts2027(world)
            Text("Préparation du catalogue anatomique…",Modifier.testTag("body-anatomy-preparing"))
        }
        return
    }
    val sourceOwner=BodySourceOwner(world)
    val qualifiedStoryWorld=currentBodyStoryWorld(world,storyWorld)
    // Results belong to this exact immutable world and this composition only. No global journal cache.
    val regionStories = remember(sourceOwner, BodySourceOwner(qualifiedStoryWorld), readRegion) { java.util.Collections.synchronizedMap(object : LinkedHashMap<String, RegionStory>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, RegionStory>?) = size > 12
    }) }
    val layer = BodyLayer.valueOf(layerName); val span = BodySpan.valueOf(spanName)
    if (layer == BodyLayer.DEMANDS) {
        LaunchedEffect(Unit) { touchedSite = null; touchContext = null }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).testTag("digital-body"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BodyLayer.entries.forEach { item -> FilterChip(item == layer, { layerName = item.name }, { Text(item.labelFr) }, Modifier.heightIn(min = 48.dp).testTag("body-layer-${item.name}")) }
            }
            val taxonomy = world.anatomy?.taxonomy
            if (taxonomy != null) BodyAmbition2027(ambitions, bodyNavigation, taxonomy, openRegion, openAmbition)
            else Text("La carte du corps n'est pas encore prête.")
        }
        region?.takeIf { it != closedFor }?.let { id -> RegionStoryHost(world, qualifiedStoryWorld, id, regionStories, readRegion, closeSheet, act, openPlan,
            ambitions, bodyNavigation.goalId, openAmbition) }
        return
    }
    // Fixed spans do not need a scan of every date in the journal.
    val firstState = if (span == BodySpan.ALL) computed(sourceOwner, readFirstDay) {
        BodyJournalStart(readFirstDay(world))
    } else Computed<BodyJournalStart>()
    val first = firstState.value?.day
    val firstDayReady = span != BodySpan.ALL || firstState.value != null || firstState.error != null
    // Journal vide : aucune période à parcourir, aucune comparaison possible. Les commandes de temps se taisent ;
    // deux gestes réels les remplacent (revue des états vides, 30/10).
    val emptyJournal = remember(sourceOwner) {
        world.sessions.isEmpty() && world.pains.isEmpty() &&
            world.activities.none(com.programmesport.ActivityFacts::isObserved)
    }
    // Le voyage dans le temps : des périodes civiles réelles ; il ne choisit qu'une fenêtre pour le même moteur.

    val voyageUnit = voyageUnitName?.let(VoyageUnit::valueOf)
    val periodState = if (voyageUnit == null) Computed(emptyList<VoyagePeriod>()) else
        computed(sourceOwner, voyageUnit, readPeriods) { readPeriods(world, voyageUnit) }
    val periods = periodState.value.orEmpty()
    val voyage = periods.firstOrNull { it.key == voyageKey }
        ?: if (voyageKey == null && voyageUnit != null) periods.lastOrNull() else null
    val periodError = periodState.error ?: if (voyageUnit != null && periodState.value != null && voyage == null)
        "Cette période n'est plus disponible dans ton journal." else null
    val windowReady = firstDayReady && (voyageUnit == null || voyage != null)
    val window = remember(sourceOwner, span, untilDay, voyage, first) {
        voyage?.window ?: run {
            val base = BodyWindow.ending(span, world.today, first)
            untilDay?.let { u -> span.days?.let { d -> val until = LocalDate.parse(u); BodyWindow(span, until, until.minusDays(d)) } } ?: base
        }
    }
    // The canonical history remains region-based; only this transient visual gesture carries a side.
    val currentTouchContext = BodyTouchContext(world.anatomy?.taxonomy, layer, window)
    LaunchedEffect(currentTouchContext, region) {
        if (touchContext != currentTouchContext || touchedSite?.structure?.value != region) touchedSite = null
        touchContext = currentTouchContext
    }
    val selectedSite = touchedSite?.takeIf { touchContext == currentTouchContext && it.structure.value == region }
    val selectedSide = selectedSite?.side
    var readingState by remember(sourceOwner, layer, window, compare, sceneReader) { mutableStateOf<BodySceneState>(BodySceneState.Reading) }
    LaunchedEffect(sourceOwner, layer, window, compare, windowReady, periodError, sceneReader) {
        if (periodError != null) {
            readingState = BodySceneState.Failed(periodError)
            return@LaunchedEffect
        }
        if (!windowReady) return@LaunchedEffect
        if (span == BodySpan.ALL && firstState.error != null) {
            readingState = BodySceneState.Failed(requireNotNull(firstState.error))
            return@LaunchedEffect
        }
        withContext(Dispatchers.Main.immediate) {
            readingState = try {
                // Publish exact journal readings before preparing the expensive two-view anatomy.
                BodySceneState.Read(withContext(Dispatchers.Default) {
                    sceneReader(world, layer, window, compare && layer != BodyLayer.PAIN)
                }, null)
            } catch (cancelled: CancellationException) { throw cancelled }
              catch (_: Exception) { BodySceneState.Failed("Lecture du corps impossible. Tes données sont conservées ; reviens dans cette vue pour réessayer.") }
        }
    }
    // A pending first selection may still show the explicitly dated facts already read
    // from this same world. A refreshed world owns a fresh Reading slot, never that scene.
    val reading: BodySceneState = if (periodError != null) BodySceneState.Failed(periodError) else readingState
    val scene = (reading as? BodySceneState.Read)?.scene
    var figureSize by remember { mutableStateOf(IntSize.Zero) }
    val rasterSize = figureSize
    fun preparePicture(selection: String?, side: BodySide? = null): BodyFigureResult? =
        scene?.takeIf { rasterSize.width > 0 && rasterSize.height > 0 }?.let { s ->
            val role = when (s.layer) { BodyLayer.PAIN -> HighlightRole.SYMPTOM_ACTIVE; BodyLayer.LOADS -> HighlightRole.STABILIZER; else -> null }
            val highs = s.highlights.map { (id, v) -> Highlight(StructureId(id), role = if (s.layer == BodyLayer.PAIN && v < .5f) HighlightRole.SYMPTOM_HISTORY else role ?: when { v >= .6f -> HighlightRole.PRIMARY; v >= .3f -> HighlightRole.SECONDARY; else -> HighlightRole.STABILIZER }, intensity = v.coerceIn(.15f, 1f)) } +
                selection?.let { r -> world.anatomy?.taxonomy?.let { t -> runCatching { t.structuresIn(StructureId(r)) }.getOrDefault(emptyList()) }.orEmpty()
                    .filter { it.id.value.startsWith("muscle:") }.map { Highlight(it.id, sides = side?.takeIf { it != BodySide.MIDLINE }?.let { setOf(it) }.orEmpty(), role = HighlightRole.SELECTED, intensity = 1f) } }.orEmpty()
            val prepared = prepareFigure(highs)
            val picture = prepared?.let {
                try { rasterBodyFigure(it, rasterSize.width, rasterSize.height) }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { null } // Keep the compiled figure available for sharing, as before.
            }
            // Raster readiness does not depend on compiling every selectable region/side.
            BodyFigureResult(prepared, picture)
        }
    // The exact unselected scene is always prepared, including when navigation restores an
    // open region. Its immutable raster never contains the previously selected highlight.
    val baseFigureState = computed(sourceOwner, scene, prepareFigure, rasterSize) { preparePicture(null) }
    val readyFigure = baseFigureState.value
    val geometryState = rememberBodyFigureGeometry(geometryMemory, world.anatomy?.taxonomy, readyFigure?.figure?.viewBox, geometryRetry)
    val geometry = geometryState.value
    val geometryNeeded = world.anatomy?.taxonomy != null && readyFigure?.figure != null
    val interactionReady = !geometryNeeded || geometry != null || geometryState.error != null
    var pendingTouch by remember(sourceOwner, layer, window, compare, region, prepareFigure, rasterSize) { mutableStateOf<PendingBodyTouch?>(null) }
    fun selectSite(site: BodySite) {
        pendingTouch = null
        touchContext = currentTouchContext
        touchedSite = site
        openRegion(site.structure.value)
    }
    LaunchedEffect(pendingTouch, geometry, geometryState.error, readyFigure?.figure) {
        val pending = pendingTouch ?: return@LaunchedEffect
        if (geometryState.error != null || pending.figure !== readyFigure?.figure) { pendingTouch = null; return@LaunchedEffect }
        val ready = geometry ?: return@LaunchedEffect
        pendingTouch = null
        ready.touches.hit(pending.point.x, pending.point.y, pending.size.width.toFloat(), pending.size.height.toFloat())?.let(::selectSite)
    }
    val figureState = if (region == null || readyFigure == null) baseFigureState else
        computed(sourceOwner, scene, region, selectedSide, prepareFigure, rasterSize) { preparePicture(region, selectedSide) }
    val immediateSelection = region?.let { id ->
        selectedSite?.takeIf { it.structure.value == id }?.let { geometry?.touches?.selection(it) }
            ?: geometry?.selections?.get(id)
    }
        // A skin/zone selection is absent from the muscle renderer, even when it finishes.
        ?.takeIf { figureState.value == null || it.regionSurface }?.figure
    val displayedFigure: Computed<BodyFigureResult?> = if (figureState.value == null && readyFigure != null && (region == null || immediateSelection != null))
        Computed(readyFigure, figureState.error) else figureState
    val figure = figureState.value?.figure
    val motion = rememberSportMotion()
    val s = scene?.takeIf { it.layer == layer && it.window == window }
    val shareText = s?.let { reading -> voyage?.let { BodyVoyage.shareFr(it, reading) } }
    // Each selection owns its first image. No sheet, history, selector or legend is
    // composed until the ready silhouette (or explicit fallback) has had its own frame.
    var imagePrepared by remember(sourceOwner, layer, window, compare, region) { mutableStateOf(false) }
    var imageWitnessed by remember(sourceOwner, layer, window, compare, region) { mutableStateOf(false) }
    var details by remember(sourceOwner, layer, window, compare, region) { mutableStateOf(false) }
    val detailsOpacity = remember(sourceOwner, layer, window, compare, region) { Animatable(0f) }
    val imageObserver by rememberUpdatedState(onFirstImage)
    DisposableEffect(details, windowReady, viewportBookmark) {
        val capturePositionOnExit = details && windowReady
        onDispose {
            // Capture before the minimal list can clamp its state to the first item.
            if (capturePositionOnExit) viewportBookmark.value = listOf(bodyListState.firstVisibleItemIndex, bodyListState.firstVisibleItemScrollOffset)
        }
    }
    LaunchedEffect(details, windowReady, viewportBookmark) {
        if (details && interactionReady && windowReady) {
            val (index, offset) = viewportBookmark.value
            bodyListState.scrollToItem(index, offset)
        }
    }
    LaunchedEffect(imagePrepared, interactionReady) {
        if (!interactionReady) { details = false; return@LaunchedEffect }
        if (imagePrepared) {
            // A complete minimal frame separates readiness from the next composition.
            // Two boundaries also cover readiness arriving during the current frame's apply pass.
            withFrameNanos { }
            withFrameNanos { }
            details = true
            detailsOpacity.animateTo(1f, tween(if (motion) 180 else 0))
        }
    }
    // Keep the minimal figure in view; restore the user's reading position once fresh details return.
    LaunchedEffect(sourceOwner, layer, window, compare, region) { bodyListState.scrollToItem(0) }
    val knownRegion = remember(sourceOwner, region) {
        region?.let { world.anatomy?.taxonomy?.find(StructureId(it))?.let { node -> node.commonFr ?: node.labelFr } ?: it }
    }
    val selectedReading = s?.readings?.firstOrNull { it.id == region }
    LazyColumn(Modifier.fillMaxSize().testTag("digital-body"), state = bodyListState, contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item(key = "instrument") {
            Surface(shape = RoundedCornerShape(32.dp), color = Ink, contentColor = Color.White, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // La couche et sa provenance restent accessibles dans le détail.
                    Text("Ton corps cette semaine", style = SportType.overline,
                        color = Color.White.copy(alpha = .72f), modifier = Modifier.testTag("body-layer-title"))
                    // The exact known reading is useful before the large figure and its controls.
                    // Keep one canonical text/tag, including an honest empty journal.
                    if (s == null || world.anatomy == null) BodyKnownFacts2027(world, Color.White)
                    if (s != null) {
                        if (s.summaryFr != s.emptyFr) Text(s.summaryFr, style = MaterialTheme.typography.bodyMedium,
                            color = Color.White, modifier = Modifier.testTag("body-summary"))
                        s.emptyFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = .86f), modifier = Modifier.testTag("body-empty")) }
                    }
                    if (!windowReady && s != null) Text(s.window.labelFr, style = MaterialTheme.typography.titleSmall,
                        color = Color.White, modifier = Modifier.testTag("body-window-label"))
                    if (knownRegion != null) {
                        Text(knownRegion, style = MaterialTheme.typography.titleLarge, color = Color.White,
                            modifier = Modifier.testTag("body-region-first-title"))
                        selectedReading?.let { Text(it.valueFr, color = Color.White, modifier = Modifier.testTag("body-region-first-value")) }
                    }
                    BodyFigureView(displayedFigure, reading, scene, layer, window, frameOwner = sourceOwner, selectionOverlay = immediateSelection,
                        touches = geometry?.touches, onTouch = ::selectSite,
                        onPendingTouch = { point, size ->
                            val base = readyFigure?.figure
                            if (base != null && geometryNeeded && geometryState.error == null) pendingTouch = PendingBodyTouch(base, point, size)
                        }, onSizeChanged = { figureSize = it },
                        detailsComposed = details && interactionReady, onPrepared = { imagePrepared = true }, onDrawn = { frame ->
                        if (!imageWitnessed && (s != null || reading is BodySceneState.Failed)) {
                            val image = BodyFirstImage(region, frame, frame.detailsComposedAtDraw)
                            imageWitnessed = true
                            imageObserver(image)
                        }
                    })
                    if (geometryNeeded && geometry == null) {
                        if (geometryState.error != null) {
                            Text(requireNotNull(geometryState.error), color = Color.White, modifier = Modifier.testTag("body-touch-unavailable"))
                            TextButton({ geometryRetry++ }, Modifier.heightIn(min = 48.dp).testTag("body-touch-retry")) { Text("Réessayer les zones tactiles", color = Color.White) }
                        } else Text(if (pendingTouch == null) "Préparation des zones tactiles…"
                            else "Ton toucher sera vérifié dès que les zones seront prêtes.", color = Color.White,
                            modifier = Modifier.testTag("body-touch-preparing").semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite })
                    }
                    if (voyageUnit != null && !windowReady) BodyVoyageControls(periods, voyageUnit, voyage, motion,
                        chooseUnit = { u -> voyageUnitName = u?.name; voyageKey = null },
                        periodsPending = periodState.value == null && periodError == null,
                        periodsError = periodError,
                        select = { voyageKey = it.key })
                    if (details && interactionReady && windowReady) {
                        detailsState.SaveableStateProvider("body-controls") {
                            Column(Modifier.testTag("body-details").graphicsLayer { alpha = detailsOpacity.value },
                                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                // Les couches : chacune porte sa nature, pour que la couleur ne soit jamais la seule information.
                                val layerScroll = rememberScrollState()
                                Row(Modifier.fillMaxWidth().rightOverflowFade(layerScroll).horizontalScroll(layerScroll), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    BodyLayer.entries.forEach { l ->
                                        val on = l == layer
                                        Surface(onClick = { layerName = l.name }, shape = RoundedCornerShape(18.dp),
                                            color = if (on) layerColor(l).copy(alpha = .22f) else Color.White.copy(alpha = .06f),
                                            modifier = Modifier.askable(
                                                SelfNode.Period(window.from, window.until),
                                                "${l.labelFr} · ${window.labelFr}",
                                                openAction = { layerName = l.name },
                                                askActionLabelFr = "Demander",
                                            ).semantics {
                                                role = androidx.compose.ui.semantics.Role.Button
                                                contentDescription = "${l.labelFr}, ${l.natureFr}. ${l.honestyFr}"
                                                stateDescription = if (on) "affichée" else "non affichée"
                                            }.testTag("body-layer-${l.name}")) {
                                            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                                Text(l.labelFr, style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, color = Color.White)
                                                if (l == BodyLayer.DEMANDS) Text(l.natureFr.lowercase(Locale.FRENCH), style = MaterialTheme.typography.labelSmall, color = layerColor(l))
                                            }
                                        }
                                    }
                                }
                                if (emptyJournal) {
                                    // Les deux gestes passent à la ligne : en défilement horizontal, le second était coupé à l'écran.
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        OutlinedButton({ act(AskAction.OpenTests) }, Modifier.heightIn(min = 48.dp).testTag("body-first-test")) {
                                            Text("Faire un test de repère", color = Color.White) }
                                        TextButton({ act(AskAction.NotePain(null)) }, Modifier.heightIn(min = 48.dp).testTag("body-first-pain")) {
                                            Text("Signaler une douleur", color = Color.White) }
                                    }
                                }
                                // Le temps : la durée, puis on glisse vers le passé ; « maintenant » ramène au présent.
                                if (!emptyJournal) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    BodySpan.entries.forEach { s ->
                                        FilterChip(s == span, { spanName = s.name; untilDay = null }, { Text(s.labelFr) }, Modifier.testTag("body-span-${s.name}"),
                                            colors = FilterChipDefaults.filterChipColors(labelColor = Color.White.copy(alpha = .8f), selectedContainerColor = Color.White.copy(alpha = .18f), selectedLabelColor = Color.White))
                                    }
                                }
                                if (voyage == null && !emptyJournal) {
                                    val prev = window.previous(); val next = window.next(world.today)
                                    val large = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f
                                    val before: @Composable () -> Unit = { TextButton({ prev?.let { untilDay = it.until.toString() } }, enabled = prev != null, modifier = Modifier.heightIn(min = 48.dp).testTag("body-window-previous")) {
                                        Text("‹ Avant", color = if (prev != null) Color.White else Color.White.copy(alpha = .3f), maxLines = 1, softWrap = false) } }
                                    val after: @Composable () -> Unit = { TextButton({ next?.let { untilDay = if (!next.until.isBefore(world.today.plusDays(1))) null else next.until.toString() } }, enabled = next != null,
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("body-window-next")) { Text("Après ›", color = if (next != null) Color.White else Color.White.copy(alpha = .3f), maxLines = 1, softWrap = false) } }
                                    // Grand texte : la période sur sa ligne, les deux gestes dessous (la rangée écrasait le libellé lettre par lettre).
                                    if (large) Column {
                                        Text(window.labelFr, style = MaterialTheme.typography.titleSmall, color = Color.White, modifier = Modifier.testTag("body-window-label"))
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { before(); after() }
                                    } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        before()
                                        Text(window.labelFr, style = MaterialTheme.typography.titleSmall, color = Color.White, modifier = Modifier.weight(1f).testTag("body-window-label"))
                                        after()
                                    }
                                }
                                if (!emptyJournal) BodyVoyageControls(periods, voyageUnit, voyage, motion,
                                    chooseUnit = { u -> voyageUnitName = u?.name; voyageKey = null },
                                    periodsPending = voyageUnit != null && periodState.value == null && periodState.error == null,
                                    periodsError = periodState.error,
                                    select = { voyageKey = it.key })
                                if (voyage == null && !emptyJournal && layer != BodyLayer.PAIN && span != BodySpan.ALL) Row(
                                    Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(compare,
                                        role = androidx.compose.ui.semantics.Role.Switch, onValueChange = { compare = it }).testTag("body-compare"),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Switch(compare, onCheckedChange = null)
                                    Text("Comparer à la période d'avant", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = .86f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                    Box(Modifier.padding(top = 4.dp).size(10.dp).clip(CircleShape).background(layerColor(layer)))
                                    Text(layer.honestyFr, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = .72f), modifier = Modifier.testTag("body-honesty"))
                                }
                            }
                        }
                    }
                }
            }
        }
        if (details && interactionReady && windowReady && s != null) {
            items(s.readings.take(12), key = { "reading:${it.id}" }) { r ->
                Box(Modifier.graphicsLayer { alpha = detailsOpacity.value }) {
                    RegionRow(r, layer, r.id == region) { touchedSite = null; openRegion(r.id) }
                }
            }
            if (!emptyJournal) item(key = "thread") { TextButton({ act(AskAction.OpenTimeline(window.from)) }, modifier = Modifier.graphicsLayer { alpha = detailsOpacity.value }.testTag("body-open-thread")) { Text("Voir cette période dans le Fil") } }
            if (shareText != null) item(key = "share") { OutlinedButton({ sharing = true }, Modifier.heightIn(min = 48.dp).graphicsLayer { alpha = detailsOpacity.value }.testTag("body-share")) { Text("Montrer cette période") } }
        }
    }
    if (details && interactionReady && windowReady && sharing && shareText != null && figure != null) {
        val shareTitle=requireNotNull(voyage).labelFr
        key(sourceOwner,BodySourceOwner(figure),shareText,shareTitle) {
            BodyShareSheet(shareText,figure,shareTitle) {sharing=false}
        }
    }
    if (details && interactionReady && windowReady) region?.takeIf { it != closedFor }?.let { id ->
        RegionStoryHost(world, qualifiedStoryWorld, id, regionStories, readRegion, closeSheet, act, openPlan,
            ambitions, bodyNavigation.goalId, openAmbition, opacity = { detailsOpacity.value })
    }
}

// Size and raster completion invalidate only the figure, not every control and region row.
@Composable
private fun BodyFigureView(figureState: Computed<BodyFigureResult?>, reading: BodySceneState,
    scene: BodyLayerScene?, layer: BodyLayer, window: BodyWindow, frameOwner: BodySourceOwner,
    selectionOverlay: NativeDrawOps?, touches: BodyFigureTouches?, onTouch: (BodySite) -> Unit,
    onPendingTouch: (Offset, IntSize) -> Unit,
    onSizeChanged: (IntSize) -> Unit, detailsComposed: Boolean, onPrepared: () -> Unit, onDrawn: (BodyImageFrame) -> Unit) {
    val figure = figureState.value?.figure
    val picture = figureState.value?.raster
    val currentTouch by rememberUpdatedState(onTouch)
    val currentTouches by rememberUpdatedState(touches)
    val currentPendingTouch by rememberUpdatedState(onPendingTouch)
    val staleFigure = scene?.let { it.layer != layer || it.window != window } ?: false
    val hasSilhouette = figure != null && picture != null && !staleFigure
    val terminal = reading is BodySceneState.Failed || reading is BodySceneState.Read &&
        (figureState.error != null || figureState.value != null && picture == null)
    val imageDrawn = rememberBodyImageCommit(listOf(frameOwner, figure, picture, reading, selectionOverlay), hasSilhouette || terminal,
        hasSilhouette, detailsComposed, onDrawn)
    LaunchedEffect(figure, picture, selectionOverlay, hasSilhouette, terminal) { if (hasSilhouette || terminal) onPrepared() }
    Box(Modifier.fillMaxWidth().height(290.dp).onSizeChanged(onSizeChanged).semantics { contentDescription = scene?.summaryFr ?: (reading as? BodySceneState.Failed)?.reason ?: "Lecture du corps" }.testTag("digital-body-figure"),
        contentAlignment = Alignment.Center) {
        val ops = figure
        // Pendant un recalcul, l'ancienne figure s'estompe et le dit : jamais une couche affichée sous le nom d'une autre.
        val stale = scene?.let { it.layer != layer || it.window != window } ?: false
        if (stale) Text("Lecture…", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = .8f),
            modifier = Modifier.align(Alignment.TopEnd).testTag("digital-body-reading"))
        if (ops != null && picture != null) Canvas(Modifier.fillMaxSize().testTag("body-silhouette")
            .pointerInput(layer, window, hasSilhouette) {
                if (hasSilhouette) detectTapGestures { point ->
                    val prepared = currentTouches
                    if (prepared != null) prepared.hit(point.x, point.y, size.width.toFloat(), size.height.toFloat())?.let(currentTouch)
                    else currentPendingTouch(point, IntSize(size.width, size.height))
                }
            }.then(if (stale) Modifier.graphicsLayer { alpha = .35f } else Modifier)) {
            val drawStarted = System.nanoTime()
            drawIntoCanvas { canvas ->
                val bitmap = picture.bitmap
                if (bitmap != null) canvas.nativeCanvas.drawBitmap(bitmap, 0f, 0f, null)
                else ops.draw(canvas.nativeCanvas, size.width, size.height)
                selectionOverlay?.draw(canvas.nativeCanvas, size.width, size.height)
            }
            // Une estimation est hachurée : elle ne se lit pas comme une mesure pleine.
            if (layer == BodyLayer.LOAD || layer == BodyLayer.MOBILITY) {
                val step = 9.dp.toPx(); var x = -size.height
                while (x < size.width) { drawLine(Color.White.copy(alpha = .05f), Offset(x, size.height), Offset(x + size.height, 0f), 1.2f); x += step }
            }
            if (!stale) imageDrawn(drawStarted, System.nanoTime())
        } else when (val state = reading) {
            // Les données restent vraies même sans figure : la figure absente est dite, elle ne tourne pas.
            is BodySceneState.Read -> Text(if (figureState.error != null || figureState.value != null && picture == null) "Figure indisponible — les lectures ci-dessous restent exactes." else "Préparation de la figure — les lectures ci-dessous restent exactes.",
                style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = .82f),
                modifier = Modifier.testTag("digital-body-no-figure").drawWithContent {
                    val start = System.nanoTime()
                    drawContent()
                    // A terminal failure must not hide exact journal readings forever.
                    if (figureState.error != null || figureState.value != null && picture == null)
                        imageDrawn(start, System.nanoTime())
                })
            is BodySceneState.Failed -> Text(state.reason, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("digital-body-error").drawWithContent {
                    val start = System.nanoTime(); drawContent(); imageDrawn(start, System.nanoTime())
                })
            BodySceneState.Reading -> CircularProgressIndicator(color = Amber, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
        }
    }
}

/**
 * À travers le temps : mois par mois ou année par année, du premier fait à aujourd'hui. Chaque période est une tuile ;
 * sa barre dit le nombre de séries, une période vide reste visible (contour pointillé, « sans séance »). Lecture pas à
 * pas, avancer, reculer, pause ; chaque geste a son action TalkBack.
 */
@Composable
private fun BodyVoyageControls(periods: List<VoyagePeriod>, unit: VoyageUnit?, current: VoyagePeriod?, motion: Boolean,
    chooseUnit: (VoyageUnit?) -> Unit, periodsPending: Boolean, periodsError: String?, select: (VoyagePeriod) -> Unit) {
    var playing by rememberSaveable { mutableStateOf(false) }
    val index = periods.indexOf(current)
    val latestIndex by rememberUpdatedState(index)
    val latestPeriods by rememberUpdatedState(periods)
    LaunchedEffect(playing, unit) {
        while (playing) {
            kotlinx.coroutines.delay(VOYAGE_STEP_MS)
            val next = latestIndex + 1
            if (next !in latestPeriods.indices) { playing = false; break }
            select(latestPeriods[next])
        }
    }
    LaunchedEffect(unit) { if (unit == null) playing = false }
    Column(Modifier.fillMaxWidth().testTag("body-voyage"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("À travers le temps", style = SportType.overline, color = Color.White.copy(alpha = .72f))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val chip = FilterChipDefaults.filterChipColors(labelColor = Color.White.copy(alpha = .8f), selectedContainerColor = Color.White.copy(alpha = .18f), selectedLabelColor = Color.White)
            FilterChip(unit == null, { chooseUnit(null) }, { Text("Fenêtre glissante") }, Modifier.testTag("body-voyage-off"), colors = chip)
            VoyageUnit.entries.forEach { u -> FilterChip(unit == u, { chooseUnit(u) }, { Text(u.labelFr) }, Modifier.testTag("body-voyage-${u.name}"), colors = chip) }
        }
        if (unit == null) return@Column
        if (periodsPending || periodsError != null) {
            Text(periodsError ?: "Lecture des périodes…", style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = .72f), modifier = Modifier.testTag("body-voyage-reading"))
            return@Column
        }
        if (periods.isEmpty()) { Text("Aucun fait dans le journal : aucune période à parcourir.", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = .72f),
            modifier = Modifier.testTag("body-voyage-empty")); return@Column }
        val top = periods.maxOf { it.sets }.coerceAtLeast(1)
        val list = androidx.compose.foundation.lazy.rememberLazyListState()
        LaunchedEffect(index) { if (index >= 0) { if (motion) list.animateScrollToItem((index - 2).coerceAtLeast(0)) else list.scrollToItem((index - 2).coerceAtLeast(0)) } }
        androidx.compose.foundation.lazy.LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().testTag("body-voyage-strip")) {
            items(periods.size, key = { periods[it].key }) { i ->
                val p = periods[i]; val on = p == current
                Surface(onClick = { playing = false; select(p) }, shape = RoundedCornerShape(14.dp),
                    color = if (on) Ember.copy(alpha = .26f) else Color.White.copy(alpha = .06f),
                    border = if (p.empty) androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .3f)) else null,
                    modifier = Modifier.widthIn(min = 56.dp).heightIn(min = 72.dp).semantics {
                        role = androidx.compose.ui.semantics.Role.Button
                        contentDescription = p.descriptionFr
                        stateDescription = if (on) "affichée" else "non affichée"
                    }.testTag("body-voyage-period-${p.key}")) {
                    Column(Modifier.width(IntrinsicSize.Max).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        Box(Modifier.height(34.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                            if (p.empty) Text("—", color = Color.White.copy(alpha = .5f), style = MaterialTheme.typography.labelSmall)
                            else Box(Modifier.width(14.dp).fillMaxHeight(p.sets.toFloat() / top).clip(RoundedCornerShape(4.dp)).background(if (on) Ember else Gold.copy(alpha = .8f)))
                        }
                        Text(p.shortFr, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
        // Le nom de la période sur sa propre ligne, les gestes dessous : rien ne s'écrase à 200 %.
        Text(current?.labelFr ?: "", style = MaterialTheme.typography.titleSmall, color = Color.White,
            modifier = Modifier.fillMaxWidth().semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }.testTag("body-voyage-label"))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val prev = periods.getOrNull(index - 1); val next = periods.getOrNull(index + 1)
            TextButton({ playing = false; prev?.let(select) }, enabled = prev != null, modifier = Modifier.heightIn(min = 48.dp).testTag("body-voyage-previous")) {
                Text("‹ Avant", color = if (prev != null) Color.White else Color.White.copy(alpha = .3f), maxLines = 1, softWrap = false) }
            TextButton({ playing = !playing }, enabled = next != null || playing, modifier = Modifier.heightIn(min = 48.dp).testTag("body-voyage-play")) {
                Text(if (playing) "Pause" else "Lire", color = Color.White, maxLines = 1, softWrap = false) }
            TextButton({ playing = false; next?.let(select) }, enabled = next != null, modifier = Modifier.heightIn(min = 48.dp).testTag("body-voyage-next")) {
                Text("Après ›", color = if (next != null) Color.White else Color.White.copy(alpha = .3f), maxLines = 1, softWrap = false) }
        }
        current?.let { Text(it.descriptionFr, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = .72f), modifier = Modifier.testTag("body-voyage-period-detail")) }
    }
}

private const val VOYAGE_STEP_MS = 1_600L

/** Montrer une période : l'image exacte, ce qui reste privé, puis le partage du téléphone (même mécanisme que C-17). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BodyShareSheet(text: String, figure: NativeDrawOps, titleFr: String, dismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val owner=remember {PrivateImageShareOwner()}
    val revision by owner.revision.collectAsState()
    val gesture=remember(owner,revision) {owner.capture()}
    val lifecycle=androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    var ticket by remember {mutableStateOf<PrivateImageShareOwner.Ticket?>(null)}
    var preparedName by remember {mutableStateOf<String?>(null)}
    var preparing by remember {mutableStateOf(false)}
    var failed by remember {mutableStateOf(false)}
    val imageSlot=remember(text,BodySourceOwner(figure)) {mutableStateOf<android.graphics.Bitmap?>(null)}
    val image=imageSlot.value
    LaunchedEffect(imageSlot) {
        try {withContext(Dispatchers.Main.immediate) {
            imageSlot.value=withContext(Dispatchers.Default) {ChapterShareImage.renderBody(context,figure,text)}
        }}
        catch(cancelled:kotlinx.coroutines.CancellationException) {throw cancelled}
        catch(error:Exception) {withContext(Dispatchers.Main.immediate) {failed=true}}
    }
    fun remove(name:String?) {name?.let {ChapterShareImage.delete(context,it)}}
    fun cancel() {if(bodyShareGestureCurrent(owner,gesture)) {remove(owner.close());dismiss()}}
    DisposableEffect(owner,lifecycle) {
        val observer=androidx.lifecycle.LifecycleEventObserver {_,event->
            if(event==androidx.lifecycle.Lifecycle.Event.ON_PAUSE)owner.pause()?.let {retired->
                remove(retired.file)
                if(ticket===retired.ticket) {ticket=null;preparedName=null;preparing=false}
            }
        }
        lifecycle.addObserver(observer)
        onDispose {lifecycle.removeObserver(observer);remove(owner.close())}
    }
    key(ticket) {
        val rendered=ticket
        val chooser=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) {
            if(rendered!=null && owner.current(rendered)) {
                owner.finish(rendered)?.let {ChapterShareImage.finished(context,it)}
                if(ticket===rendered) {ticket=null;preparedName=null}
                dismiss()
            }
        }
        LaunchedEffect(rendered,preparedName) {
            val name=preparedName
            if(rendered!=null && name!=null && owner.current(rendered)) {
                if(!lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                    remove(owner.finish(rendered));ticket=null;preparedName=null;return@LaunchedEffect
                }
                if(owner.launch(rendered))try {chooser.launch(ChapterShareImage.chooser(context,name,titleFr))}
                catch(cancelled:kotlinx.coroutines.CancellationException) {throw cancelled}
                catch(error:Exception) {
                    remove(owner.finish(rendered));if(ticket===rendered) {ticket=null;preparedName=null};failed=true
                }
            }
        }
    }
    ModalBottomSheet(onDismissRequest = ::cancel, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), modifier = Modifier.testTag("body-share-sheet")) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Ce qui sera montré", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Surface(shape = RoundedCornerShape(32.dp), color = Ink, modifier = Modifier.fillMaxWidth().aspectRatio(4f / 5f)
                .semantics { contentDescription = "Image de la période : $text" }.testTag("body-share-card")) {
                image?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.fillMaxSize().testTag("body-share-image")) }
                    ?: Box(contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Amber, strokeWidth = 2.dp, modifier = Modifier.size(28.dp)) }
            }
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("body-share-text"))
            Text("Reste privé : douleurs, santé, charges et notes. Rien ne part sans ton choix dans le partage du téléphone ; l'image n'est pas enregistrée dans ta galerie.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if(failed)Text("Le partage n’a pas pu être préparé. Réessaie.",Modifier.testTag("body-share-failure"))
            Button({
                if(!lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED))return@Button
                val bitmap=image ?: return@Button
                val requested=owner.begin(gesture) ?: return@Button
                ticket=requested;preparing=true;failed=false
                scope.launch {
                    try {
                        val active=kotlinx.coroutines.currentCoroutineContext()
                        val name=withContext(Dispatchers.IO) {
                            ChapterShareImage.prepare(context,bitmap,"corps",{
                                active.ensureActive()
                                if(!owner.current(requested))throw kotlinx.coroutines.CancellationException("SHARE_RETIRED")
                            },{name->if(!owner.prepared(requested,name))throw kotlinx.coroutines.CancellationException("SHARE_RETIRED")})
                        }
                        if(owner.current(requested))preparedName=name else ChapterShareImage.delete(context,name)
                    } catch(cancelled:kotlinx.coroutines.CancellationException) {
                        remove(owner.finish(requested));throw cancelled
                    } catch(error:Exception) {
                        remove(owner.finish(requested));if(ticket===requested) {ticket=null;preparedName=null;failed=true}
                    } finally {if(ticket===requested)preparing=false}
                }
            }, Modifier.fillMaxWidth().testTag("body-share-send"), enabled = image != null && ticket==null && !preparing) { Text(if(preparing)"Préparation…" else "Partager l’image") }
            TextButton(::cancel, Modifier.fillMaxWidth().testTag("body-share-cancel")) { Text("Annuler") }
        }
    }
}

@Composable
private fun RegionRow(r: RegionReading, layer: BodyLayer, selected: Boolean, open: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = open, shape = RoundedCornerShape(20.dp), color = if (selected) colors.surfaceContainerHigh else colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
            .askable(SelfNode.Muscle(r.id), r.nameFr, openAction = open, askActionLabelFr = "Demander")
            .semantics(mergeDescendants = true) {
                role = androidx.compose.ui.semantics.Role.Button
                contentDescription = "${r.nameFr}, ${r.valueFr}. ${layer.labelFr} · ${layer.natureFr}. ${r.detailFr}" +
                    (r.change?.let { ", ${it.labelFr}" + (r.previousFr?.let { p -> ", avant $p" } ?: "") } ?: "")
            }.testTag("body-region-${r.id}")) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(layerColor(layer)))
            Column(Modifier.weight(1f)) {
                Text(r.nameFr, style = MaterialTheme.typography.titleSmall)
                Text(r.detailFr, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(r.valueFr, style = SportType.metric.copy(fontSize = 24.sp, lineHeight = 26.sp))
                r.change?.let { c -> Text("${c.symbolFr} ${c.labelFr}" + (r.previousFr?.let { " · avant $it" } ?: ""), style = MaterialTheme.typography.labelSmall,
                    color = if (c == Change.SAME) colors.onSurfaceVariant else changeColor(c).let { if (it == Gold) Color(0xFFB07A1C) else Color(0xFF5B4BCF) },
                    modifier = Modifier.testTag("body-region-change-${r.id}")) }
            }
        }
    }
}

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH)

private data class RegionStoryResult(val story: RegionStory?)

/** Open with the canonical known name; history is prepared off Main and cached only in this world. */
@Composable
private fun RegionStoryHost(knownWorld: SelfWorld, world: SelfWorld?, id: String, cache: MutableMap<String, RegionStory>,
    readRegion: (SelfWorld, String) -> RegionStory?, dismiss: () -> Unit, act: (AskAction) -> Unit, openPlan: (String) -> Unit,
    ambitions: BodyAmbitionState, ambitionId: String?, openAmbition: (String) -> Unit, opacity: () -> Float = { 1f }) {
    val knownName = knownWorld.anatomy?.taxonomy?.find(StructureId(id))?.let { it.commonFr ?: it.labelFr } ?: id
    val qualified=currentBodyStoryWorld(knownWorld,world)
    val readWorld=qualified ?: knownWorld
    val cached = cache[id]
    val detail = computed(BodySourceOwner(readWorld), id, readRegion) {
        RegionStoryResult(cached ?: readRegion(readWorld, id)?.also { cache[id] = it })
    }
    RegionSheet(detail.value?.story ?: cached, knownName,
        detail.error ?: if (detail.value != null && detail.value?.story == null) "Histoire de cette région indisponible." else null,
        dismiss, act, openPlan,
        ambitions, ambitionId, openAmbition, opacity, futureReady = qualified != null)
}

/** L'histoire d'une région, composée seulement pour les lignes visibles. */
@Composable
private fun RegionSheet(story: RegionStory?, knownName: String, error: String?, dismiss: () -> Unit, act: (AskAction) -> Unit, openPlan: (String) -> Unit,
    ambitions: BodyAmbitionState, ambitionId: String?, openAmbition: (String) -> Unit, opacity: () -> Float = { 1f },
    futureReady: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    val ask = LocalAsk.current
    // À mi-hauteur : la silhouette et sa surbrillance restent visibles ; on tire vers le haut pour tout lire.
    // Pas de fillMaxHeight : la feuille s'ouvre en PartiallyExpanded (~50 %) et n'occupe pas tout l'écran d'emblée.
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = sheetState, modifier = Modifier.graphicsLayer { alpha = opacity() }.testTag("region-sheet")) {
        // Keep the opening anchor stable while background history arrives.
        LazyColumn(Modifier.fillMaxWidth().fillMaxHeight(0.5f).testTag("region-history"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item(key = "title") {
                Column(Modifier.semantics(mergeDescendants = true) { heading() }) {
                    Text("Région", style = SportType.overline, color = colors.onSurfaceVariant)
                    Text(story?.nameFr ?: knownName, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.testTag("region-title"))
                    if (story != null) Text(story.exposureFr, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, modifier = Modifier.testTag("region-exposure"))
                }
            }
            if (story == null) item(key = "reading") {
                Text(error ?: "Lecture de l’histoire de cette région…", modifier = Modifier.testTag("region-reading"))
            } else {
                // Known facts are readable immediately; the sheet already supplies its opening motion.
                item(key = "ambition") { BodyAmbitionRegion(ambitions, story.id, ambitionId, openAmbition) }
                if (ask != null) story.exercises.firstOrNull()?.let { e ->
                    item(key = "ask") { TextButton({ ask(SelfNode.Exercise(e.id)) }) { Text("✦ Demander à propos de ${e.nameFr}") } }
                }
                regionSection("EXERCICES DU JOURNAL", story.exercises.isEmpty(), "Aucun exercice enregistré ne sollicite cette région.") {
                    items(story.exercises, key = { "exercise:${it.id}" }) { e ->
                        StoryRow(e.nameFr, listOfNotNull("${e.roleFr} · ${e.lastFr}", e.bestFr).joinToString("\n"), e.change?.let { "${it.symbolFr} ${it.labelFr}" }, "region-exercise-${e.id}") {
                            act(AskAction.Open(SelfNode.Exercise(e.id)))
                        }
                    }
                }
                regionSection("SÉANCES", story.sessions.isEmpty(), "Aucune séance ne l'a sollicitée.") {
                    items(story.sessions, key = { "session:${it.id}" }) { s ->
                        StoryRow(s.titleFr, "${DAY.format(s.day)} · ${s.setsFr}", null, "region-session-${s.id}") { act(AskAction.Open(SelfNode.Session(s.id))) }
                    }
                    story.sessions.firstOrNull()?.let { s ->
                        item(key = "thread") { TextButton({ act(AskAction.OpenTimeline(s.day)) }, modifier = Modifier.testTag("region-open-thread")) { Text("Situer dans le Fil") } }
                    }
                }
                if (story.restrictions.isNotEmpty()) regionSection("DOULEURS ET RESTRICTIONS DÉCLARÉES", false, "") {
                    items(story.restrictions) { Text(it, style = MaterialTheme.typography.bodyMedium) }
                }
                if (story.goals.isNotEmpty()) regionSection("OBJECTIFS QU'ELLE SERT", false, "") {
                    items(story.goals, key = { "goal:${it.first}" }) { (id, name) ->
                        StoryRow(name, "objectif d'exercice", null, "region-goal-$id") { act(AskAction.Open(SelfNode.Goal(id))) }
                    }
                }
                if (futureReady) regionSection("À VENIR", story.upcoming.isEmpty(), "Aucune séance à venir connue ne la sollicite.") {
                    items(story.upcoming) { u ->
                        StoryRow(u.titleFr, "${DAY.format(u.day)} · ${u.whyFr}", null, "region-upcoming-${u.planId}") { u.planId?.let(openPlan) ?: act(AskAction.OpenPlanning) }
                    }
                } else item(key = "future-reading") {
                    Text("La lecture des séances à venir n'est pas encore disponible. Les séries et séances ci-dessus viennent du journal.",
                        Modifier.testTag("region-upcoming-reading"), style = MaterialTheme.typography.bodyMedium)
                }
                if (story.catalogExercises.isNotEmpty()) regionSection("À DÉCOUVRIR DANS LE CATALOGUE", false, "") {
                    item(key = "catalog") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            story.catalogExercises.forEach { (id, name) -> AssistChip({ act(AskAction.Open(SelfNode.Exercise(id))) }, { Text(name) }, Modifier.testTag("region-catalog-$id")) }
                        }
                    }
                }
                if (futureReady) regionSection("CE QUI N'EST PAS MESURÉ", false, "") {
                    items(story.unknown) { Text("○ $it", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
                } else item(key = "measurement-honesty") {
                    Text("La sollicitation est une estimation, pas une mesure de fatigue ou de récupération.",
                        Modifier.testTag("region-pending-honesty"), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}

private fun LazyListScope.regionSection(title: String, empty: Boolean, emptyFr: String, content: LazyListScope.() -> Unit) {
    item(key = "section:$title") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (empty) Text(emptyFr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (!empty) content()
}

@Composable
private fun StoryRow(title: String, detail: String, trailing: String?, tag: String, open: () -> Unit) {
    Surface(onClick = open, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().testTag(tag)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // L'évolution se lit sous le nom, jamais à côté : le nom garde toute la largeur, même à 200 %.
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.readable())
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                trailing?.let { Text(it, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold) }
            }
            Icon(SportIcons.ChevronForward, null,  tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
