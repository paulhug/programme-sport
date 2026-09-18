package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.programmesport.*
import kotlin.math.*
import kotlinx.coroutines.delay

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
            "${remaining.coerceAtLeast(0)} s",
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

@Composable
fun ExerciseDetailScreen(e: Exercise, returnLabel: String, onBack: () -> Unit) {
    val uri = LocalUriHandler.current
    Column(Modifier.fillMaxSize()) {
        Surface(tonalElevation = 2.dp) {
            TextButton(
                onBack,
                Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("return-from-exercise"),
            ) {
                Text("← $returnLabel")
            }
        }
        Page(e.fr, e.en) {
            Text(e.level, style = MaterialTheme.typography.labelLarge)
            key(e.id) { SketchCard(ExerciseSketches.getValue(e.id)) }
            ExerciseVocabulary(e)
            Panel("Avant de commencer") { Text(e.technique.setup) }
            Panel("Le geste, pas à pas") {
                (e.technique.steps.ifEmpty { listOf(e.technique.execution) }).forEachIndexed {
                    i,
                    text ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "${i + 1}.",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(text, Modifier.weight(1f))
                    }
                }
            }
            if (e.technique.checks.isNotEmpty())
                Panel("Mes repères de posture") {
                    e.technique.checks.forEach { Text("• $it") }
                }
            Panel("Respiration et comptage") {
                Text(e.technique.breathing)
                if (e.technique.counting.isNotBlank()) Text(e.technique.counting)
                Empty(
                    "Les séries, répétitions, allures et repos à suivre sont ceux de votre séance."
                )
            }
            Panel("Erreurs fréquentes") { Text(e.technique.errors) }
            Panel("Si le mouvement est trop difficile") { Text(e.technique.easier) }
            Panel("Confort et progression") {
                Text(e.technique.safety)
                Text(e.technique.progression)
            }
            if (e.technique.sources.isNotEmpty())
                Panel("Pour approfondir") {
                    e.technique.sources.forEach { source ->
                        TextButton({ uri.openUri(source.url) }, Modifier.heightIn(min = 48.dp)) {
                            Text("${source.title} ↗")
                        }
                    }
                    Empty(
                        "Pages de référence externes, en anglais. Les explications de cette fiche restent disponibles hors ligne."
                    )
                }
            Empty(
                "Fiche ${e.version} · positions clés illustrées. Adaptez l’amplitude à votre contrôle et à votre confort."
            )
        }
    }
}

// Original schematic key poses, not imported images or a motion-capture model.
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

@Composable
fun SketchCard(sketch: ExerciseSketch) {
    var phase by rememberSaveable { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    var enlarged by remember { mutableStateOf(false) }
    LaunchedEffect(playing) {
        while (playing) {
            delay(1600)
            phase = (phase + 1) % sketch.sequence.size
        }
    }
    val text = sketch.sequence[phase].text
    @Composable
    fun controls() {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            sketch.sequence.indices.forEach { i ->
                val label =
                    if (sketch.sequence.size == 3)
                        listOf("1 · Départ", "2 · Geste", "3 · Retour")[i]
                    else "${i+1} · Étape"
                FilterChip(
                    phase == i,
                    {
                        phase = i
                        playing = false
                    },
                    label = { Text(label, fontSize = 12.sp) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("sketch-phase-$i"),
                )
            }
        }
        Text(
            "${phase+1}/${sketch.sequence.size} · $text",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.testTag("sketch-caption"),
        )
        TextButton({ playing = !playing }) {
            Text(if (playing) "Arrêter l’animation" else "Animer les positions")
        }
    }
    Panel("Repères du mouvement") {
        Text(sketch.view, style = MaterialTheme.typography.labelMedium)
        SketchDrawing(
            sketch,
            phase,
            Modifier.fillMaxWidth().height(300.dp).testTag("exercise-sketch"),
        )
        controls()
        TextButton({
            playing = false
            enlarged = true
        }) {
            Text("Agrandir le croquis")
        }
        if (sketch.backdrop == "scap") {
            Text(
                "① Coudes allongés pendant tout le mouvement.\n② Épaules éloignées des oreilles : petite montée du corps.\n③ Bassin stable, sans élan des jambes."
            )
            Empty(
                "La barre et les mains restent fixes. L’écart oreilles–épaules augmente. Ne cherchez pas à monter le menton au-dessus de la barre."
            )
        } else
            Text(
                "Bleu : côté proche · clair : côté opposé · ocre : déplacement ou articulation à surveiller.",
                style = MaterialTheme.typography.labelSmall,
            )
        Empty(
            "Positions clés simplifiées, à lire avec les étapes ci-dessous. L’animation présente les repères ; elle ne fixe ni cadence ni amplitude à reproduire exactement."
        )
    }
    if (enlarged)
        Dialog(
            onDismissRequest = {
                enlarged = false
                playing = false
            }
        ) {
            Surface(shape = MaterialTheme.shapes.large) {
                Column(
                    Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Croquis agrandi", style = MaterialTheme.typography.titleLarge)
                    SketchDrawing(sketch, phase, Modifier.fillMaxWidth().height(380.dp))
                    controls()
                    TextButton({
                        enlarged = false
                        playing = false
                    }) {
                        Text("Revenir à la fiche")
                    }
                }
            }
        }
}

@Composable
private fun SketchDrawing(sketch: ExerciseSketch, phase: Int, modifier: Modifier) {
    val body = sketch.sequence[phase].pose
    val apparatus = (sketch.sequence[phase].apparatus ?: sketch.backdrop).split('|').toSet()
    val ink = Color(0xFF24617B)
    val far = Color(0xFF8FAAB7)
    val accent = Color(0xFFB57616)
    val support = Color(0xFF667780)
    val label = sketch.sequence[phase].text
    Canvas(modifier.semantics { contentDescription = "Croquis ${sketch.view} : $label" }) {
        drawRoundRect(
            Color(0xFFF1F6F7),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()),
        )
        val side = minOf(size.width, size.height)
        val origin = Offset((size.width - side) / 2, (size.height - side) / 2)
        fun at(pt: Offset) = origin + pt * side
        fun line(a: Offset, b: Offset, color: Color = ink, width: Float = .022f) {
            drawLine(color, at(a), at(b), side * width, StrokeCap.Round)
        }
        fun joint(pt: Offset) {
            drawCircle(Color.White, side * .012f, at(pt))
            drawCircle(ink, side * .012f, at(pt), style = Stroke(side * .005f))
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
        val leftShoulder = if (front) body.shoulder + Offset(-.095f, 0f) else body.shoulder
        val rightShoulder =
            if (front) body.shoulder + Offset(.095f, 0f) else body.shoulder + Offset(.013f, .008f)
        val leftHip = if (front) body.hip + Offset(-.045f, 0f) else body.hip
        val rightHip = if (front) body.hip + Offset(.045f, 0f) else body.hip + Offset(.01f, 0f)
        line(p(4, 91), p(96, 91), support.copy(alpha = .4f), .006f)
        if ("wall" in apparatus) line(p(82, 5), p(82, 91), support, .015f)
        if ("backwall" in apparatus)
            for (x in listOf(15, 50, 85)) line(p(x, 3), p(x, 93), support.copy(alpha = .15f), .005f)
        if ("scap" in apparatus || "pullbar" in apparatus) {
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
        drawSketchEquipment(apparatus, body, side, origin, phase, false)
        line(rightShoulder, body.otherElbow, far, .034f)
        line(body.otherElbow, body.otherHand, far, .029f)
        line(rightHip, body.otherKnee, far, .052f)
        line(body.otherKnee, body.otherFoot, far, .041f)
        val axis = body.hip - body.shoulder
        val normal =
            if (front) Offset(1f, 0f)
            else Offset(-axis.y, axis.x) / axis.getDistance().coerceAtLeast(.01f)
        val wide = if (front) .11f else .06f
        val torso =
            Path().apply {
                if ("catcow" in apparatus) {
                    val bend = if (phase == 1) .10f else -.18f
                    val mid = (body.shoulder + body.hip) / 2f + Offset(0f, bend)
                    val a = at(body.shoulder - Offset(0f, .045f))
                    val z = at(body.hip - Offset(0f, .035f))
                    val c = at(mid - Offset(0f, .04f))
                    moveTo(a.x, a.y)
                    quadraticTo(c.x, c.y, z.x, z.y)
                    val d = at(body.hip + Offset(0f, .035f))
                    lineTo(d.x, d.y)
                    val e = at(body.shoulder + Offset(0f, .045f))
                    val f = at(mid + Offset(0f, .04f))
                    quadraticTo(f.x, f.y, e.x, e.y)
                    close()
                    return@apply
                }
                val a = at(body.shoulder + normal * wide)
                moveTo(a.x, a.y)
                for (pt in
                    listOf(
                        body.shoulder - normal * wide,
                        body.hip - normal * wide * .60f,
                        body.hip + normal * wide * .60f,
                    )) {
                    val q = at(pt)
                    lineTo(q.x, q.y)
                }
                close()
            }
        drawPath(torso, ink.copy(alpha = .80f))
        drawPath(torso, ink, style = Stroke(side * .008f))
        line(body.head, body.shoulder, ink, .018f)
        line(leftShoulder, body.elbow, ink, .034f)
        line(body.elbow, body.hand, ink, .029f)
        line(leftHip, body.knee, ink, .052f)
        line(body.knee, body.foot, ink, .041f)
        for (pt in listOf(body.elbow, body.knee, body.hand, leftShoulder, leftHip)) joint(pt)
        drawCircle(Color(0xFFFFF5E7), side * .049f, at(body.head))
        drawCircle(ink, side * .049f, at(body.head), style = Stroke(side * .008f))
        if (!front)
            line(body.head + Offset(.036f, -.012f), body.head + Offset(.057f, .008f), ink, .005f)
        if ("calf" in apparatus && phase == 1) line(body.foot, p(54, 90), ink, .018f)
        else line(body.foot, body.foot + Offset(.045f, 0f), ink, .016f)
        drawSketchEquipment(apparatus, body, side, origin, phase, true)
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
