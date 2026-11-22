package com.programmesport.adaptive

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.programmesport.*
import kotlin.math.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.programmesport.visual.IllustrationReview2027

@Composable
fun ExerciseDetailsTag(onClick: () -> Unit) {
    AssistChip(
        onClick,
        label = { Text("Voir l’exercice en détail") },
        modifier = Modifier.heightIn(min = 48.dp),
    )
}

@Composable
fun ExerciseHeading(name: String, onDetails: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(name, style = MaterialTheme.typography.headlineSmall)
        ExerciseDetailsTag(onDetails)
    }
}

@Composable
fun CountdownDisplay(title: String, remaining: Int, total: Int) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            HumanDuration.seconds(remaining.coerceAtLeast(0).toLong(), HumanDuration.Precision.SECONDS),
            Modifier.testTag("countdown-seconds"),
            fontSize = 52.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            SessionReducer.minutesLabel(remaining),
            Modifier.testTag("countdown-minutes"),
            style = MaterialTheme.typography.titleMedium,
        )
        LinearProgressIndicator(
            progress = { if (total > 0) (remaining.toFloat() / total).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Keep the matched English name only when the existing search does not also match French. */
internal fun exerciseEnglishNameFromSearch(e: Exercise, query: String): Boolean =
    query.isNotBlank() && ContentSearch.matches(query, listOf(e.en)) && !ContentSearch.matches(query, listOf(e.fr))

@Composable
fun ExerciseDetailScreen(e: Exercise, returnLabel: String, tempo: String? = null,
                         /** Famille 12 : catalogue, étape de la séance d'où l'on vient (sa dose) et journal (étape d'apprentissage). */
                         pack: Pack? = null, sessionStep: Step? = null, activities: List<Activity> = emptyList(),
                         showEnglishName: Boolean = false, onBack: () -> Unit) {
    val readingScroll = rememberScrollState()
    var viewportTop by remember { mutableStateOf(0f) }
    val uri = LocalUriHandler.current
    val catalogue = pack ?: remember { ContentPack.load() }
    Column(Modifier.fillMaxSize()) {
        // Refonte 26/10 : la fiche s'ouvre sur un héros braise — retour, nom du geste en grand, niveau et côté en puces.
        val u = universe(Universe.TRAINING)
        HeroBackground(u, Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .onGloballyPositioned { viewportTop = it.positionInRoot().y + it.size.height }) {
            Column(Modifier.fillMaxWidth().padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onBack, Modifier.heightIn(min = 52.dp).testTag("return-from-exercise"),
                    colors = ButtonDefaults.textButtonColors(contentColor = u.onHero)) { Text("← $returnLabel") }
                Column(Modifier.padding(horizontal = Spacing.pageMargin), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FitText(e.fr, MaterialTheme.typography.headlineLarge, Modifier.askable(com.programmesport.experience.copilot.SelfNode.Exercise(e.id), e.fr)
                        .semantics { heading() }, color = u.onHero, fontWeight = FontWeight.Bold)
                    if (showEnglishName) Text(e.en, style = MaterialTheme.typography.bodyMedium, color = u.onHeroMuted,
                        modifier = Modifier.testTag("exercise-english-name"))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(e.level, Modifier.clip(RoundedCornerShape(50)).background(u.onHero.copy(alpha = .16f)).padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelLarge, color = u.onHero)
                        // P1 : la porte visible vers l'intelligence, en plus de l'appui long.
                        LocalAsk.current?.let { ask ->
                            Text("✦ Demander", Modifier.clip(RoundedCornerShape(50)).background(u.onHero.copy(alpha = .26f))
                                .clickable(onClickLabel = "Demander à propos de ${e.fr}") { ask(com.programmesport.experience.copilot.SelfNode.Exercise(e.id)) }
                                .padding(horizontal = 12.dp, vertical = 6.dp).testTag("exercise-ask"), style = MaterialTheme.typography.labelLarge, color = u.onHero)
                        }
                        if (e.unilateral) Text("Un côté à la fois", Modifier.clip(RoundedCornerShape(50)).background(u.onHero.copy(alpha = .16f))
                            .padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge, color = u.onHero)
                    }
                }
            }
        }
        Page("", scrollState = readingScroll) {
            // Ce que la revue visuelle a admis (L-CL-22) : guide, figure rédigée, planche juste, ou rien (consignes seules).
            if (ExerciseIllustration2027.kind(e.id) == IllustrationKind.GUIDE) key(e.id) {
                StableGuideReading2027(readingScroll, viewportTop) {
                    ExerciseExplorer2027(e.id, tempo) { SketchCard(ExerciseSketches.getValue(e.id), e.id, e.fr, guideFallback = true, exerciseType = e.type) }
                }
            } else key(e.id) {
                if (ExerciseSketches[e.id] != null || ExerciseIllustration2027.kind(e.id) == IllustrationKind.AUTHORED)
                    SketchCard(ExerciseSketches[e.id], e.id, e.fr, exerciseType = e.type)
                else Text(ExerciseIllustration2027.unavailableReason(e.id), modifier = Modifier.testTag("exercise-unillustrated"))
            }

            // La 3D des guides avancés (EXERCISE-VISUALS-2027 §12) : fermée par défaut, dite prototype.
            if (ExerciseIllustration2027.kind(e.id) == IllustrationKind.GUIDE) Movement3DEntry2027(e.id, reducedMotion = !rememberSportMotion(), painter = NativeScene3DPainter)
            // Pédagogie 2027 (PEDAGOGY-2027 §8 à §10) : dose de la séance, ce que l'exercice demande (et sa carte des
            // muscles, R22), étape d'apprentissage, même fiche pour tout le catalogue et mots du lexique ouverts sur place.
            ExercisePedagogy2027(e, catalogue, ExerciseIllustration2027.kind(e.id) == IllustrationKind.GUIDE, sessionStep, activities)
            if (e.technique.sources.isNotEmpty())
                Panel("Références du geste") {
                    Text("Les illustrations et consignes de cette fiche restent disponibles hors ligne.", style = MaterialTheme.typography.bodyMedium)
                    e.technique.sources.forEach { source ->
                        OutlinedButton({ uri.openUri(source.url) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text("${source.title} ↗")
                        }
                    }
                    Text("Pages de référence externes, en anglais. Leur ouverture utilise le navigateur ; aucun extrait vidéo n’est intégré.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            Text("Fiche ${e.version} · illustrations originales Programme Sport. Adapte l’amplitude à ton contrôle et à ton confort.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// Original key-pose storyboards, rendered as an anatomical vector athlete.
// The drawings are authored here; they are not photographs or motion-capture measurements.
// Coordinates are normalized in a square to preserve proportions on any screen.
data class SketchPose(
    val head: Offset,
    val shoulder: Offset,
    val hip: Offset,
    val elbow: Offset,
    val hand: Offset,
    val knee: Offset,
    val foot: Offset,
    val otherElbow: Offset = elbow,
    val otherHand: Offset = hand,
    val otherKnee: Offset = knee,
    val otherFoot: Offset = foot,
)

data class ExerciseSketch(
    val first: SketchPose,
    val second: SketchPose,
    val startText: String,
    val endText: String,
    val backdrop: String = "floor",
    val view: String = "Vue de profil",
    val cue: String = "Revenir lentement au départ en gardant les mêmes appuis.",
    val frames: List<SketchFrame> = emptyList(),
)

data class SketchFrame(val pose: SketchPose, val text: String, val apparatus: String? = null)

val ExerciseSketch.sequence: List<SketchFrame>
    get() = frames.ifEmpty {
        listOf(SketchFrame(first, startText), SketchFrame(second, endText), SketchFrame(first, cue))
    }

internal fun p(x: Int, y: Int) = Offset(x / 100f, y / 100f)

internal fun pose(
    h: Offset,
    s: Offset,
    hip: Offset,
    e: Offset,
    hand: Offset,
    k: Offset,
    f: Offset,
    e2: Offset = e,
    hand2: Offset = hand,
    k2: Offset = k,
    f2: Offset = f,
) = SketchPose(h, s, hip, e, hand, k, f, e2, hand2, k2, f2)

internal val standing =
    pose(
        p(49, 14),
        p(49, 27),
        p(49, 54),
        p(48, 42),
        p(48, 58),
        p(47, 71),
        p(47, 88),
        p(53, 43),
        p(54, 58),
        p(56, 72),
        p(59, 88),
    )
private val BaseSketches: Map<String, ExerciseSketch> =
    mapOf(
        "wall_pushup" to
            ExerciseSketch(
                pose(p(54, 22), p(50, 34), p(42, 58), p(65, 36), p(81, 38), p(34, 73), p(26, 88)),
                pose(p(70, 34), p(64, 43), p(51, 62), p(70, 55), p(81, 38), p(39, 75), p(26, 88)),
                "Paumes au mur ; corps dans un même axe.",
                "Fléchir les coudes, puis repousser le mur.",
                "wall",
            ),
        "pushup" to
            ExerciseSketch(
                pose(p(79, 42), p(68, 49), p(43, 65), p(68, 68), p(68, 88), p(26, 77), p(11, 88)),
                pose(p(82, 67), p(70, 72), p(43, 79), p(61, 80), p(68, 88), p(27, 83), p(11, 88)),
                "Tête, tronc et bassin alignés.",
                "Descendre le corps d’un bloc ; garder la même ligne.",
            ),
        "squat" to
            ExerciseSketch(
                standing,
                pose(
                    p(57, 30),
                    p(52, 43),
                    p(34, 67),
                    p(67, 43),
                    p(81, 43),
                    p(61, 67),
                    p(51, 88),
                    p(65, 45),
                    p(79, 45),
                    p(65, 70),
                    p(58, 88),
                ),
                "Appuis répartis sur tout le pied.",
                "Hanches en arrière ; genoux dans la direction des orteils.",
            ),
        "bridge" to
            ExerciseSketch(
                pose(p(14, 82), p(27, 83), p(52, 83), p(35, 86), p(46, 87), p(66, 58), p(83, 88)),
                pose(p(14, 82), p(27, 83), p(52, 63), p(35, 86), p(46, 87), p(72, 48), p(83, 88)),
                "Pieds au sol, genoux fléchis, nuque détendue.",
                "Lever les hanches sans creuser le bas du dos.",
            ),
        "dead_bug" to
            ExerciseSketch(
                pose(
                    p(13, 83),
                    p(26, 82),
                    p(51, 82),
                    p(27, 58),
                    p(27, 34),
                    p(52, 57),
                    p(78, 57),
                    p(31, 58),
                    p(31, 34),
                    p(56, 60),
                    p(81, 60),
                ),
                pose(
                    p(13, 83),
                    p(26, 82),
                    p(51, 82),
                    p(15, 63),
                    p(5, 42),
                    p(52, 57),
                    p(78, 57),
                    p(31, 58),
                    p(31, 34),
                    p(70, 73),
                    p(91, 73),
                ),
                "Bras levés, genoux au-dessus des hanches.",
                "Éloigner un bras et la jambe opposée ; garder le bassin stable.",
            ),
        "ankle" to
            ExerciseSketch(
                pose(
                    p(48, 19),
                    p(47, 31),
                    p(41, 57),
                    p(61, 36),
                    p(82, 38),
                    p(63, 68),
                    p(64, 88),
                    p(59, 39),
                    p(82, 42),
                    p(31, 71),
                    p(20, 88),
                ),
                pose(
                    p(56, 20),
                    p(55, 32),
                    p(48, 58),
                    p(66, 37),
                    p(82, 38),
                    p(73, 67),
                    p(64, 88),
                    p(62, 41),
                    p(82, 42),
                    p(34, 73),
                    p(20, 88),
                ),
                "Le pied avant reste entièrement en appui.",
                "Avancer le genou vers le mur sans décoller le talon.",
                "wall",
            ),
        "wall_slide" to
            ExerciseSketch(
                pose(
                    p(50, 14),
                    p(50, 29),
                    p(50, 56),
                    p(28, 40),
                    p(27, 21),
                    p(42, 72),
                    p(39, 88),
                    p(72, 40),
                    p(73, 21),
                    p(58, 72),
                    p(61, 88),
                ),
                pose(
                    p(50, 14),
                    p(50, 29),
                    p(50, 56),
                    p(33, 19),
                    p(24, 5),
                    p(42, 72),
                    p(39, 88),
                    p(67, 19),
                    p(76, 5),
                    p(58, 72),
                    p(61, 88),
                ),
                "Bras en W ; contacts avec le mur confortables.",
                "Monter les mains sans pousser les côtes vers l’avant.",
                "backwall",
                "Vue de face",
            ),
        "hip_stretch" to
            ExerciseSketch(
                pose(
                    p(49, 20),
                    p(49, 32),
                    p(49, 58),
                    p(57, 43),
                    p(67, 57),
                    p(48, 88),
                    p(21, 88),
                    p(57, 44),
                    p(68, 58),
                    p(74, 58),
                    p(77, 88),
                ),
                pose(
                    p(53, 20),
                    p(53, 32),
                    p(53, 58),
                    p(59, 43),
                    p(70, 57),
                    p(48, 88),
                    p(21, 88),
                    p(59, 44),
                    p(71, 58),
                    p(77, 59),
                    p(79, 88),
                ),
                "Genou arrière protégé, buste redressé.",
                "Rentrer légèrement le bassin ; avancer très peu.",
            ),
        "calf" to
            ExerciseSketch(
                standing.copy(otherKnee = p(57, 72), otherFoot = p(61, 80)),
                pose(
                    p(49, 8),
                    p(49, 21),
                    p(49, 48),
                    p(48, 36),
                    p(48, 52),
                    p(47, 65),
                    p(47, 82),
                    p(53, 37),
                    p(54, 52),
                    p(57, 65),
                    p(61, 74),
                ),
                "Appui sur une jambe ; main sur un support si nécessaire.",
                "Lever le talon sans rebond ; garder la cheville dans l’axe.",
                "calf",
            ),
        "walk" to
            ExerciseSketch(
                pose(
                    p(50, 13),
                    p(50, 26),
                    p(49, 53),
                    p(62, 41),
                    p(68, 52),
                    p(35, 68),
                    p(22, 87),
                    p(39, 40),
                    p(30, 49),
                    p(61, 69),
                    p(70, 87),
                ),
                pose(
                    p(50, 13),
                    p(50, 26),
                    p(49, 53),
                    p(39, 40),
                    p(30, 49),
                    p(61, 69),
                    p(70, 87),
                    p(62, 41),
                    p(68, 52),
                    p(35, 68),
                    p(22, 87),
                ),
                "Marcher naturellement, regard devant.",
                "Alterner les appuis et laisser les bras accompagner.",
            ),
        "side_plank" to
            ExerciseSketch(
                pose(
                    p(23, 53),
                    p(30, 64),
                    p(50, 82),
                    p(30, 87),
                    p(12, 87),
                    p(72, 87),
                    p(87, 76),
                    p(40, 75),
                    p(50, 81),
                ),
                pose(
                    p(22, 47),
                    p(30, 58),
                    p(51, 73),
                    p(30, 87),
                    p(12, 87),
                    p(72, 87),
                    p(87, 76),
                    p(40, 67),
                    p(51, 73),
                ),
                "Coude sous l’épaule ; variante avec genoux au sol.",
                "Soulever le bassin : aligner épaules, hanches et genoux.",
            ),
    )

val ExerciseSketches: Map<String, ExerciseSketch> =
    completeSketches(BaseSketches + additionalSketches(BaseSketches))

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SketchCard(sketch: ExerciseSketch?, exerciseId: String? = null, nameFr: String? = null, guideFallback: Boolean = false,
               /** Type du catalogue (`strength`, `hold`, `carry`, `cardio`…) : une tenue ou un porté n'a pas de « Geste » ni de « Retour ». */
               exerciseType: String? = null) {
    var phase by rememberSaveable { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    var enlarged by remember { mutableStateOf(false) }
    val motion = rememberSportMotion()
    val haptic = LocalHapticFeedback.current
    val haptics = LocalSportHaptics.current
    fun feedback() { if (haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    val kind = exerciseId?.let { ExerciseIllustration2027.kind(it) }?.takeUnless { guideFallback && it == IllustrationKind.GUIDE } ?: IllustrationKind.NONE
    val figure2027 = kind == IllustrationKind.AUTHORED
    val pictured = figure2027 || kind == IllustrationKind.LEGACY
    val spec by produceState<com.programmesport.visual.AuthoredSpec?>(null, exerciseId, figure2027) {
        // Own publication on Android Main even when the composition uses a host test dispatcher.
        withContext(Dispatchers.Main.immediate) {
            value = if (figure2027 && exerciseId != null) withContext(Dispatchers.Default) { IllustrationReview2027.authored(exerciseId)?.spec } else null
        }
    }
    // An admitted figure no longer needs an unrelated legacy storyboard to enter the sheet.
    val count = if (figure2027) spec?.let { it.sequence?.size ?: it.frames.size } else sketch?.sequence?.size
    if (count == null) { Reading2027("Préparation des positions…"); return }
    val rhythm = com.programmesport.visual.MovementRhythm2027.of(exerciseId.orEmpty(), exerciseType)
    val labels = com.programmesport.visual.MovementRhythm2027.labelsFr(rhythm, count)
    val text = if (figure2027) labels[phase] else sketch?.sequence?.get(phase)?.text ?: labels[phase]
    LaunchedEffect(playing, motion, count) {
        if (!motion) playing = false
        while (playing && motion) { delay(1600); phase = (phase + 1) % count }
    }
    val keyPoints = spec?.let { com.programmesport.visual.MovementRhythm2027.keyPointsFr(it, phase) }.orEmpty()
    @Composable
    fun drawing(p: Int, modifier: Modifier) {
        if (figure2027) AuthoredFigure2027(exerciseId!!, nameFr ?: exerciseId, p, thumbnail = false, modifier = modifier)
        else SketchDrawing(requireNotNull(sketch), p, modifier)
    }
    @Composable
    fun controls() {
        // Les étapes passent à la ligne plutôt que de sortir de l'écran (retour 0.47 : « 3 · Retour » caché à 200 %).
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            (0 until count).forEach { i ->
                val label = labels[i]
                FilterChip(phase == i, { feedback(); phase = i; playing = false }, label = { Text(label, fontSize = 12.sp) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("sketch-phase-$i"))
            }
        }
        Text("${phase+1}/${count} · $text", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("sketch-caption"))
        if (keyPoints.isNotEmpty()) Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }.testTag("sketch-key-points"),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Points clés de cette position", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            keyPoints.forEach { cue -> Text("• $cue", style = MaterialTheme.typography.bodyMedium) }
        }
        com.programmesport.visual.MovementRhythm2027.noteFr(rhythm)?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("sketch-rhythm"))
        }
        LinearProgressIndicator(progress = { (phase + 1f) / count }, modifier = Modifier.fillMaxWidth())
        // Deux boutons côte à côte tant que chaque mot y tient ; sinon l'un sous l'autre, jamais un mot coupé.
        if (pictured) BoxWithConstraints(Modifier.fillMaxWidth()) {
            val animate = if (playing) "Arrêter l’animation" else "Animer les positions"
            val enlarge = "Agrandir le croquis"
            val each = (constraints.maxWidth - with(LocalDensity.current) { (8.dp + 48.dp).roundToPx() }) / 2
            val side = listOf("Arrêter l’animation", "Animer les positions", enlarge).all { wordsFit(it, MaterialTheme.typography.labelLarge, each) }
            @Composable fun buttons(weighted: Modifier) {
                FilledTonalButton({ feedback(); playing = !playing }, enabled = motion, modifier = weighted.testTag("sketch-animate")) { Text(animate) }
                OutlinedButton({ feedback(); playing = false; enlarged = true }, weighted.testTag("sketch-enlarge")) { Text(enlarge) }
            }
            if (side) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { buttons(Modifier.weight(1f)) }
            else Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) { buttons(Modifier.fillMaxWidth()) }
        }
        if (!motion && pictured) Text("Animations réduites : choisis chaque position à ton rythme.", style = MaterialTheme.typography.bodySmall)
    }
    SignatureSurface(SignatureTone.CALM) {
        Text(if (pictured) "L’atelier du mouvement" else "Les étapes du mouvement", style = MaterialTheme.typography.titleLarge)
        // La figure rédigée est toujours de profil : la vue annoncée est la sienne, pas celle de l'ancienne planche.
        // Un schéma de positions clés n'est ni une vidéo ni un mouvement modélisé (seuls les guides le sont) : dit d'emblée.
        if (pictured) Text(if (figure2027) when(exerciseId) {
            "adductor_straddle_stretch" -> "Vue de trois quarts depuis le haut"
            "hamstring_stretch" -> "Vue de trois quarts"
            else -> when(spec?.view) { "front" -> "Vue de face"; "back" -> "Vue de dos"; "flank" -> "Vue de flanc"; else -> "Vue de profil" }
        } else sketch?.view.orEmpty(), modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (kind == IllustrationKind.LEGACY) IllustrationReview2027.declaredLimitFr(exerciseId!!)?.let {
            Text(it.removePrefix("LEGACY — "), style = MaterialTheme.typography.bodySmall)
        }
        if (pictured) Text("Schéma de positions clés : pas un mouvement filmé ni modélisé.", style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("sketch-nature"))
        if (pictured) Crossfade(phase, animationSpec = if (motion) tween(220) else snap(), label = "illustrated-phase") { visiblePhase ->
            drawing(visiblePhase, Modifier.fillMaxWidth().height(300.dp).testTag("exercise-sketch"))
        }
        else Text(exerciseId?.let { ExerciseIllustration2027.unavailableReason(it) } ?: ExerciseIllustration2027.WITHDRAWN_FR, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("exercise-sketch-withdrawn"))
        controls()
        spec?.noteFr?.takeIf { it.isNotBlank() }?.let { Text(sketchInstructions(exerciseId,it), style=MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("sketch-declared-note")) }
        if (sketch?.backdrop == "scap") {
            Text("① Coudes allongés pendant tout le mouvement.\n② Épaules éloignées des oreilles : petite montée du corps.\n③ Bassin stable, sans élan des jambes.")
            Text("La barre et les mains restent fixes. L’écart oreilles–épaules augmente. Ne cherchez pas à monter le menton au-dessus de la barre.",
                style = MaterialTheme.typography.bodySmall)
        } else if (figure2027) Text("Position de départ en transparence · muscles en couleur : principal, secondaire, stabilisateur.",
            style = MaterialTheme.typography.labelSmall)
        else if (pictured) Text("Athlète violet · côté opposé plus clair · cuivre : direction ou repère à surveiller.", style = MaterialTheme.typography.labelSmall)
        if (pictured) Text("Positions clés illustrées, relues visuellement (pas par un professionnel). Le passage d’une image à l’autre aide à lire les étapes ; il ne prescrit ni cadence ni amplitude.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (enlarged && pictured)
        Dialog(onDismissRequest = { enlarged = false; playing = false }) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Mouvement en grand", style = MaterialTheme.typography.titleLarge)
                    drawing(phase, Modifier.fillMaxWidth().height(380.dp))
                    controls()
                    TextButton({ enlarged = false; playing = false }) { Text("Revenir à la fiche") }
                }
            }
        }
}

/**
 * La vignette d'un exercice est le dessin de SA fiche (WC-G46-PED-01), selon le même registre de revue (L-CL-22) :
 * guide, figure rédigée (image du geste), planche admise (départ) — sinon une vignette neutre, jamais une pose fausse.
 */
@Composable
internal fun ExerciseSketchPreview(exerciseId: String, modifier: Modifier = Modifier) {
    val sketch = ExerciseSketches[exerciseId]
    when (ExerciseIllustration2027.kind(exerciseId)) {
        IllustrationKind.GUIDE -> GuideThumbnail2027(exerciseId, modifier) { NeutralExerciseThumb(modifier) }
        IllustrationKind.AUTHORED -> AuthoredFigure2027(exerciseId, "Illustration du geste", 1.coerceAtMost((sketch?.sequence?.size ?: 2) - 1), thumbnail = true, modifier = modifier)
        IllustrationKind.LEGACY -> SketchDrawing(sketch!!, 0, modifier)
        IllustrationKind.NONE -> NeutralExerciseThumb(modifier)
    }
}

/** Vignette sans figure : une teinte et le pictogramme du corps, dite telle quelle à TalkBack. */
@Composable
private fun NeutralExerciseThumb(modifier: Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Box(Modifier.semantics { contentDescription = "Pas d’illustration validée pour cet exercice" }.testTag("exercise-thumb-neutral"), contentAlignment = Alignment.Center) {
            Icon(SportIcons.Body, null, Modifier.size(28.dp), MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .6f))
        }
    }
}

@Composable
internal fun SketchDrawing(sketch: ExerciseSketch, phase: Int, modifier: Modifier) {
    val body = sketch.sequence[phase].pose
    val apparatus = (sketch.sequence[phase].apparatus ?: sketch.backdrop).split('|').toSet()
    val dark = MaterialTheme.colorScheme.surface.luminance() < .2f
    val ink = if (dark) Color(0xFFD0C0EF) else Color(0xFF635386)
    val accent = if (dark) Color(0xFFF3BD99) else Color(0xFFA2633F)
    val support = if (dark) Color(0xFFACBABA) else Color(0xFF72817E)
    val label = sketch.sequence[phase].text
    Canvas(modifier.semantics { contentDescription = "Croquis ${sketch.view} : $label" }) {
        drawRoundRect(Brush.linearGradient(if (dark) listOf(Color(0xFF292C38), Color(0xFF283D3E))
            else listOf(Color(0xFFF2F0FA), Color(0xFFE5F2ED))),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(24.dp.toPx()))
        val side = minOf(size.width, size.height)
        val origin = Offset((size.width - side) / 2, (size.height - side) / 2)
        fun at(pt: Offset) = origin + pt * side
        fun line(a: Offset, b: Offset, color: Color = ink, width: Float = .022f) {
            drawLine(color, at(a), at(b), side * width, StrokeCap.Round)
        }
        fun arrow(a: Offset, b: Offset) {
            if ((a - b).getDistance() < .015f) return
            line(a, b, accent, .010f)
            val d = (a - b) / (a - b).getDistance()
            val normal = Offset(-d.y, d.x)
            line(b, b + d * .035f + normal * .018f, accent, .010f)
            line(b, b + d * .035f - normal * .018f, accent, .010f)
        }
        fun bench(y: Int, x1: Int = 17, x2: Int = 75) {
            line(p(x1, y), p(x2, y), support, .03f)
            line(p(x1 + 5, y), p(x1 + 5, 90), support, .017f)
            line(p(x2 - 5, y), p(x2 - 5, 90), support, .017f)
        }
        val front =
            sketch.view.contains("face") ||
                sketch.view.contains("dos") ||
                sketch.view.contains("dessus")
        line(p(4, 91), p(96, 91), support.copy(alpha = .4f), .006f)
        if ("wall" in apparatus) line(p(82, 5), p(82, 91), support, .015f)
        if ("backwall" in apparatus)
            for (x in listOf(15, 50, 85)) line(p(x, 3), p(x, 93), support.copy(alpha = .15f), .005f)
        if ("chestbar" in apparatus) {
            line(Offset(.16f, .222f), Offset(.84f, .222f), support, .025f)
            line(Offset(.17f, .222f), Offset(.17f, .1646f), support, .012f)
            line(Offset(.83f, .222f), Offset(.83f, .1646f), support, .012f)
        } else if ("scap" in apparatus || "pullbar" in apparatus) {
            line(p(16, 10), p(84, 10), support, .025f)
            line(p(17, 10), p(17, 3), support, .012f)
            line(p(83, 10), p(83, 3), support, .012f)
        }
        if ("bench" in apparatus) bench(70)
        if ("incline" in apparatus) bench(48, 60, 89)
        if ("row" in apparatus) {
            bench(72, 33, 52)
            line(p(80, 55), p(90, 55), support)
            line(p(90, 55), p(90, 87), support)
            line(body.hand, p(89, 52), support, .007f)
        }
        if ("step" in apparatus) bench(66, 54, 83)
        if ("pallof" in apparatus) {
            line(p(8, 15), p(8, 86), support)
            line(p(8, 42), body.hand, accent, .006f)
        }
        drawSketchEquipment(apparatus, body, side, origin, phase, false, dark)
        drawAnatomicalAthlete(body, front, side, origin, dark, apparatus, phase)
        if ("calf" in apparatus && phase == 1) line(body.foot, p(54, 90), ink, .018f)
        drawSketchEquipment(apparatus, body, side, origin, phase, true, dark)
        // This bar meets the front of the upper chest, rather than disappearing behind
        // the torso. Its location stays fixed in suspension, at the top and on return.
        if ("chestbar" in apparatus)
            line(Offset(.16f, .222f), Offset(.84f, .222f), support, .025f)
        if ("scap" in apparatus) {
            val sy = if (phase == 1) 50 else 49
            line(p(44, sy - 3), p(41, sy + 3), accent, .011f)
            line(p(41, sy + 3), p(47, sy + 5), accent, .011f)
            line(p(56, sy - 3), p(59, sy + 3), accent, .011f)
            line(p(59, sy + 3), p(53, sy + 5), accent, .011f)
            arrow(p(72, 65), p(72, 56))
            arrow(p(44, 35), p(44, 41))
            arrow(p(56, 35), p(56, 41))
            val paint =
                android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.rgb(145, 90, 8)
                    textSize = side * .045f
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                }
            for ((n, pt) in listOf("1" to p(21, 32), "2" to p(67, 43), "3" to p(64, 65))) {
                val q = at(pt)
                drawContext.canvas.nativeCanvas.drawText(n, q.x, q.y, paint)
            }
        } else if (sketch.frames.isEmpty()) {
            val pairs =
                listOf(
                    sketch.first.hand to sketch.second.hand,
                    sketch.first.hip to sketch.second.hip,
                    sketch.first.knee to sketch.second.knee,
                )
            val movement = pairs.maxBy { (it.first - it.second).getDistance() }
            val shift = Offset(.10f, 0f)
            if (phase == 2) arrow(movement.second + shift, movement.first + shift)
            else arrow(movement.first + shift, movement.second + shift)
        }
    }
}


/** A clothed, volumetric vector athlete; canonical joints drive every authored catalogue pose. */
private fun DrawScope.drawAnatomicalAthlete(b: SketchPose, front: Boolean, side: Float, origin: Offset, dark: Boolean, apparatus: Set<String>, phase: Int) {
    fun at(p: Offset) = origin + p * side
    val skin = if (dark) Color(0xFFC7BCDA) else Color(0xFFC9BCD5)
    val skinLight = if (dark) Color(0xFFE7DEED) else Color(0xFFF0E7ED)
    val skinShade = if (dark) Color(0xFF9B8FAF) else Color(0xFF9D8CAB)
    val cloth = if (dark) Color(0xFFAF9ADC) else Color(0xFF73618D)
    val clothLight = if (dark) Color(0xFFD0C0EF) else Color(0xFFA48DC0)
    val clothShade = if (dark) Color(0xFF756B92) else Color(0xFF514760)
    val shoeColor = if (dark) Color(0xFF9BC7B8) else Color(0xFF527F72)
    val outline = if (dark) Color(0xFF3C344D) else Color(0xFF584B6E)
    val axis = b.hip - b.shoulder
    val direction = axis / axis.getDistance().coerceAtLeast(.01f)
    val normal = if (front) Offset(1f,0f) else Offset(-direction.y,direction.x)
    val nearShoulder = if(front) b.shoulder - normal * .088f else b.shoulder
    val farShoulder = if(front) b.shoulder + normal * .088f else b.shoulder + Offset(.013f,.008f)
    val nearHip = if(front) b.hip - normal * .046f else b.hip
    val farHip = if(front) b.hip + normal * .046f else b.hip + Offset(.01f,0f)
    fun path(block: Path.() -> Unit) = Path().apply(block)
    fun paint(path: Path, color: Color, light: Color, far: Boolean = false) {
        val base = if(far) color.copy(alpha=.70f) else color
        val shine = if(far) light.copy(alpha=.70f) else light
        drawPath(path,Brush.linearGradient(listOf(shine,base,color),Offset.Zero,Offset(size.width,size.height)))
        drawPath(path,outline.copy(alpha=if(far) .24f else .50f),style=Stroke(side*.003f))
    }
    // Tapered cubic contours give each limb a muscle belly and narrower joint/tendon ends.
    fun segment(a: Offset,z: Offset,start: Float,bulge: Float,end: Float,color: Color,light: Color,far: Boolean=false) {
        val v=z-a; val length=v.getDistance()
        if(length<.002f) return
        val n=Offset(-v.y,v.x)/length
        val q=path {
            val t=at(a+n*start); moveTo(t.x,t.y)
            val c1=at(a+v*.24f+n*bulge);val c2=at(a+v*.68f+n*bulge);val e=at(z+n*end)
            cubicTo(c1.x,c1.y,c2.x,c2.y,e.x,e.y)
            val cap=at(z+v/length*end);val f=at(z-n*end);quadraticTo(cap.x,cap.y,f.x,f.y)
            val c3=at(a+v*.68f-n*bulge*.8f);val c4=at(a+v*.24f-n*bulge*.9f);val g=at(a-n*start)
            cubicTo(c3.x,c3.y,c4.x,c4.y,g.x,g.y)
            val cap2=at(a-v/length*start);quadraticTo(cap2.x,cap2.y,t.x,t.y);close()
        }
        paint(q,color,light,far)
        if(!far && length>.09f) drawLine(light.copy(alpha=.32f),at(a+v*.24f+n*bulge*.36f),at(a+v*.70f+n*bulge*.30f),side*.006f,StrokeCap.Round)
    }
    fun shoe(foot: Offset, knee: Offset, far: Boolean) {
        val v=(foot-knee)/(foot-knee).getDistance().coerceAtLeast(.01f)
        val sole=if(front) Offset(if(foot.x<b.hip.x) -.055f else .055f,.006f) else Offset(.061f,.007f)
        val q=path {
            val a=at(foot-v*.013f-Offset(.014f,0f));moveTo(a.x,a.y)
            val top=at(foot+sole*.60f-v*.016f);val toe=at(foot+sole)
            quadraticTo(top.x,top.y,toe.x,toe.y)
            val end=at(foot+sole+Offset(0f,.014f));lineTo(end.x,end.y)
            val heel=at(foot-Offset(.018f,-.015f));lineTo(heel.x,heel.y);close()
        }
        paint(q,shoeColor,skinLight,far)
    }
    fun leg(hip:Offset,knee:Offset,foot:Offset,far:Boolean) {
        segment(hip,knee,.034f,.043f,.023f,clothShade,clothLight,far)
        segment(knee,foot,.021f,.031f,.012f,skin,skinLight,far)
        // Patella and ankle planes are quiet shading, never a mechanical ball joint.
        drawCircle(skinShade.copy(alpha=if(far) .20f else .28f),side*.017f,at(knee))
        shoe(foot,knee,far)
    }
    fun arm(shoulder:Offset,elbow:Offset,hand:Offset,far:Boolean) {
        segment(shoulder,elbow,.025f,.029f,.018f,skin,skinLight,far)
        segment(elbow,hand,.017f,.022f,.011f,skin,skinLight,far)
        val v=(hand-elbow)/(hand-elbow).getDistance().coerceAtLeast(.01f)
        segment(hand,hand+v*.027f,.013f,.015f,.009f,skin,skinLight,far)
    }
    leg(farHip,b.otherKnee,b.otherFoot,true)
    arm(farShoulder,b.otherElbow,b.otherHand,true)
    // The torso follows the authored spine axis. Cat/cow retains its explicitly curved contour.
    val torso=path {
        if("catcow" in apparatus) {
            val bend=if(phase==1) .10f else -.18f
            val mid=(b.shoulder+b.hip)/2f+Offset(0f,bend)
            val a=at(b.shoulder-Offset(0f,.045f));moveTo(a.x,a.y)
            val c=at(mid-Offset(0f,.04f));val z=at(b.hip-Offset(0f,.035f));quadraticTo(c.x,c.y,z.x,z.y)
            val d=at(b.hip+Offset(0f,.04f));lineTo(d.x,d.y)
            val f=at(mid+Offset(0f,.04f));val e=at(b.shoulder+Offset(0f,.045f));quadraticTo(f.x,f.y,e.x,e.y);close()
        } else {
            val width=if(front) .103f else .061f
            val a=at(b.shoulder-normal*width-direction*.01f);moveTo(a.x,a.y)
            val c1=at(b.shoulder+axis*.27f-normal*width*1.12f)
            val c2=at(b.shoulder+axis*.73f-normal*width*.67f)
            val h=at(b.hip-normal*width*.66f);cubicTo(c1.x,c1.y,c2.x,c2.y,h.x,h.y)
            val pelvis=at(b.hip+direction*.025f);val z=at(b.hip+normal*width*.66f);quadraticTo(pelvis.x,pelvis.y,z.x,z.y)
            val c3=at(b.shoulder+axis*.72f+normal*width*.70f);val c4=at(b.shoulder+axis*.27f+normal*width*1.18f)
            val top=at(b.shoulder+normal*width-direction*.01f);cubicTo(c3.x,c3.y,c4.x,c4.y,top.x,top.y)
            val collar=at(b.shoulder+direction*.035f);quadraticTo(collar.x,collar.y,a.x,a.y);close()
        }
    }
    paint(torso,cloth,clothLight)
    if("catcow" !in apparatus) {
        val width=if(front) .103f else .061f
        drawLine(clothLight.copy(alpha=.42f),at(b.shoulder+axis*.77f-normal*width*.66f),at(b.shoulder+axis*.77f+normal*width*.66f),side*.005f,StrokeCap.Round)
        drawLine(clothShade.copy(alpha=.28f),at(b.shoulder+axis*.20f),at(b.shoulder+axis*.65f),side*.006f,StrokeCap.Round)
    }
    leg(nearHip,b.knee,b.foot,false)
    arm(nearShoulder,b.elbow,b.hand,false)
    val headDistance=(b.shoulder-b.head).getDistance().coerceAtLeast(.01f)
    val headAxis=(b.shoulder-b.head)/headDistance
    val headNormal=Offset(headAxis.y,-headAxis.x)
    // The old skeleton's head anchor includes its line connector. Keep its direction,
    // but give the filled figure a short anatomical neck rather than that full gap.
    val headCenter=b.shoulder-headAxis*minOf(headDistance,.084f)
    segment(headCenter+headAxis*.030f,b.shoulder,.019f,.021f,.026f,skin,skinLight)
    fun h(x:Float,y:Float)=at(headCenter+headNormal*x+headAxis*y)
    val head=path {
        val start=h(0f,-.055f);moveTo(start.x,start.y)
        val c1=h(-.043f,-.056f);val c2=h(-.047f,-.010f);val e=h(-.037f,.022f)
        cubicTo(c1.x,c1.y,c2.x,c2.y,e.x,e.y)
        val chin=h(-.007f,.054f);val jaw=h(.026f,.041f);quadraticTo(chin.x,chin.y,jaw.x,jaw.y)
        if(front) {
            val c3=h(.046f,.010f);val c4=h(.043f,-.056f);cubicTo(c3.x,c3.y,c4.x,c4.y,start.x,start.y)
        } else {
            val cheek=h(.039f,.018f);lineTo(cheek.x,cheek.y)
            val nose=h(.052f,.004f);lineTo(nose.x,nose.y)
            val brow=h(.035f,-.01f);lineTo(brow.x,brow.y)
            val c3=h(.041f,-.045f);val c4=h(.019f,-.056f);cubicTo(c3.x,c3.y,c4.x,c4.y,start.x,start.y)
        };close()
    }
    paint(head,skin,skinLight)
    // Hair cap and small face details keep orientation identifiable without distracting from form.
    val hair=path {
        val a=h(-.038f,-.010f);moveTo(a.x,a.y)
        val c1=h(-.056f,-.056f);val c2=h(.03f,-.076f);val z=h(.037f,-.021f)
        cubicTo(c1.x,c1.y,c2.x,c2.y,z.x,z.y)
        val c3=h(.015f,-.040f);val c4=h(-.019f,-.029f);cubicTo(c3.x,c3.y,c4.x,c4.y,a.x,a.y);close()
    }
    drawPath(hair,clothShade)
    drawCircle(outline.copy(alpha=.6f),side*.003f,h(if(front) -.017f else .027f,-.005f))
    if(front) drawCircle(outline.copy(alpha=.6f),side*.003f,h(.017f,-.005f))
}

