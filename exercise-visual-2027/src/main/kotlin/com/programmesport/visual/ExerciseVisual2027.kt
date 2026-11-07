package com.programmesport.visual

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomyTaxonomy
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.Argb
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.ExerciseAnatomyCatalog
import com.programmesport.anatomy.Fill
import com.programmesport.anatomy.HighlightRole
import com.programmesport.anatomy.MuscleRole
import com.programmesport.anatomy.PathCommand
import com.programmesport.anatomy.Point
import com.programmesport.anatomy.StructureId
import com.programmesport.anatomy.VectorPath
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.roundToInt

/** Texte posé sur l'illustration (Compose le dessine avec la typographie de Work ; le SVG avec une police système). */
data class SceneLabel(
    val at: Point, val text: String, val emphasis: Boolean = false, val anchorEnd: Boolean = false, val centered: Boolean = false,
    /** Libellé secondaire qui peut glisser verticalement pour ne pas en chevaucher un autre. */
    val movable: Boolean = false,
    val style: LabelStyle = LabelStyle.NORMAL,
)

/** NORMAL : texte de la planche ; BADGE : numéro blanc dans une pastille ; FAULT / OK : posture fautive / juste. */
enum class LabelStyle { NORMAL, BADGE, FAULT, OK }

data class ExerciseScene(
    val exerciseId: String,
    val viewBox: Bounds,
    val background: Argb,
    val ops: List<DrawOp>,
    val labels: List<SceneLabel>,
    val legend: List<Pair<HighlightRole, List<String>>>,
    /** Muscles concernés mais non visibles sous cet angle (dits, jamais inventés). */
    val notVisibleFr: List<String>,
    val contentDescriptionFr: String,
    /** Toujours vrai : illustration synthétique non relue (règle H). */
    val synthetic: Boolean = true,
    /** Zones de toucher des muscles visibles de profil (posture pleine), dans l'ordre de dessin : la dernière qui contient le point gagne. */
    val muscleTouch: List<Pair<String, List<Point>>> = emptyList(),
)

/** Ce que montre une illustration. Tout est désactivable (vignette, réduction des animations, préférence). */
data class VisualOptions(
    val focusPhase: Float = 1f,
    /** Posture d'installation (barre dans les crochets) au lieu de la phase. */
    val setup: Boolean = false,
    val ghostPhases: List<Float> = listOf(0f),
    val trajectory: Boolean = true,
    val amplitude: Boolean = true,
    val joints: Boolean = true,
    val muscles: Boolean = true,
    val fibers: Boolean = true,
    /** Modelé fin (contours intérieurs découpés) : coupé dans le rendu léger. */
    val innerEdges: Boolean = true,
    /** Rôles colorés (filtre principal / secondaire / stabilisateur) ; les autres muscles restent neutres. */
    val roles: Set<MuscleRole> = MuscleRole.entries.toSet(),
)

class ExerciseVisual2027(private val taxonomy: AnatomyTaxonomy, private val anatomy: ExerciseAnatomyCatalog) {

    fun emphasis(exerciseId: String): Map<StructureId, MuscleEmphasis> {
        val ea = requireNotNull(anatomy[exerciseId]) { "Aucune anatomie pour $exerciseId" }
        return ea.muscles.mapValues { (_, role) ->
            when (role) {
                MuscleRole.PRIMARY -> MuscleEmphasis(HighlightRole.PRIMARY, 1f)
                MuscleRole.SECONDARY -> MuscleEmphasis(HighlightRole.SECONDARY, 0.75f)
                MuscleRole.STABILIZER -> MuscleEmphasis(HighlightRole.STABILIZER, 0.5f)
            }
        }
    }

    fun render(motion: ExerciseMotion, theme: AnatomyTheme, options: VisualOptions = VisualOptions()): ExerciseScene {
        val palette = AnatomyPalette2027.of(theme)
        val colors = Equipment2027.colors(theme)
        val painter = FigurePainter(taxonomy, palette)
        val raw = emphasis(motion.exerciseId)
        val shownRoles = options.roles.map { roleOf(it) }.toSet()
        val resolved = if (options.muscles) painter.resolve(raw.filterValues { it.role in shownRoles }) else emptyMap()
        val ops = mutableListOf<DrawOp>()
        val labels = mutableListOf<SceneLabel>()
        val focus = (if (options.setup) motion.setupPose() else null) ?: motion.pose(options.focusPhase)
        // Diptyque (traction) : seulement pour l'image « départ + fin », pas pour une étape ni une animation.
        val split = motion.sideBySideDx?.takeIf { 0f in options.ghostPhases && options.focusPhase == 1f }
        val vb = viewBox(motion, split)
        // Les textes sont mis à l'échelle du cadre (1 000 unités de large = taille nominale) : interlignes aussi.
        val k = vb.width / 1000f

        motion.floorY?.let { y ->
            val r = BodyBounds.of(focus)
            ops += DrawOp.GroundShadow((r.left + r.right) / 2, y + 2f, (r.width / 2).coerceAtMost(330f), 10f, palette.shadow, 0.22f)
        }
        if (split != null && options.trajectory) levelGuide(motion, split, k, palette, ops, labels)
        motion.setting(colors, ops)

        if (split != null) {
            // Départ plein, à gauche, avec sa propre barre ; rôles atténués (la fin reste l'image principale).
            val start = motion.pose(0f)
            val part = mutableListOf<DrawOp>()
            motion.setting(colors, part)
            motion.equipmentBehind(start, colors, 1f, part)
            painter.paint(start, resolved.mapValues { (_, e) -> e.copy(intensity = e.intensity * 0.55f) }, FigureStyle(fibers = options.fibers, innerEdges = options.innerEdges), part) {
                motion.equipmentFront(start, colors, 1f, part)
            }
            motion.equipmentTop(start, colors, 1f, part)
            ops += part.map { it.shifted(Vec(split, 0f)) }
        }

        // Fantômes : phases de départ (et intermédiaires) en transparence, sans fibres ni couleur de rôle.
        options.ghostPhases.filter { split == null || it != 0f }.forEach { ph ->
            val pose = motion.pose(ph)
            val alpha = if (ph == 0f || ph == 1f) 0.34f else 0.18f
            motion.equipmentBehind(pose, colors, alpha * 0.8f, ops)
            painter.paint(pose, emptyMap(), FigureStyle(alpha = alpha, ghost = true, fibers = false), ops) {
                motion.equipmentFront(pose, colors, alpha * 0.8f, ops)
            }
            motion.equipmentTop(pose, colors, alpha * 0.8f, ops)
        }
        // Trajectoire du point suivi, entre fantôme et phase pleine (le diptyque a son repère de niveau).
        if (options.trajectory && split == null) trajectory(motion, palette, ops, labels)

        motion.equipmentBehind(focus, colors, 1f, ops)
        painter.touchBands.clear()
        // Le disque proche passe devant le corps mais derrière le bras proche (lisibilité de la prise).
        painter.paint(focus, resolved, FigureStyle(fibers = options.fibers, muscleOverlay = true, innerEdges = options.innerEdges), ops) {
            motion.equipmentFront(focus, colors, 1f, ops)
        }
        motion.equipmentTop(focus, colors, 1f, ops)
        motion.settingTop(colors, ops)

        if (options.amplitude) amplitude(motion, focus, k, palette, ops, labels)
        if (options.joints) joints(motion, focus, palette, ops)
        if (split != null) captions(motion, split, k, labels)

        val legend = MuscleRole.entries.mapNotNull { role ->
            val names = anatomy[motion.exerciseId]!!.muscles.filterValues { it == role }.keys.map { label(it) }
            if (names.isEmpty()) null else roleOf(role) to names
        }
        val notVisible = raw.keys.filter { id -> id.value !in painter.drawn && taxonomy.parts(id).none { it.id.value in painter.drawn } }.map { label(it) }
        // Dans l'ordre du geste (le soulevé de terre part du sol), pas dans l'ordre du paramètre du gréement.
        val phasesFr = motion.phases.joinToString(" ; ") { "${it.labelFr} : ${it.cueFr}" }
        val description = "${motion.nameFr}, vue de ${motion.viewFr.lowercase()}. " +
            legend.joinToString(" ") { (r, n) -> "${r.labelFr} : ${n.joinToString(", ")}." } +
            (if (notVisible.isNotEmpty()) " Non visibles sous cet angle : ${notVisible.joinToString(", ")}." else "") +
            " Étapes — $phasesFr. Illustration synthétique, non relue par un professionnel."
        return ExerciseScene(motion.exerciseId, vb, palette.background, ops, separate(labels, k), legend.map { it.first to it.second }, notVisible, description,
            muscleTouch = painter.touchBands.map { (id, pts) -> id to pts.map { it.toPoint() } })
    }

    /** Images d'animation : phases échantillonnées et adoucies, aller-retour. Réduction des animations → [render] seul. */
    fun frames(motion: ExerciseMotion, theme: AnatomyTheme, count: Int = 24): List<ExerciseScene> =
        (0 until count).map { i ->
            val t = i.toFloat() / count
            val ph = if (t < 0.5f) t * 2 else 2 - t * 2
            render(motion, theme, VisualOptions(focusPhase = ph, ghostPhases = emptyList(), trajectory = false, amplitude = false, joints = false))
        }

    /** Une image par étape (départ, intermédiaire, fin), sans fantôme : la planche d'étapes. */
    fun steps(motion: ExerciseMotion, theme: AnatomyTheme): List<Pair<Phase, ExerciseScene>> =
        motion.phases.map { ph ->
            ph to render(motion, theme, VisualOptions(focusPhase = ph.at, ghostPhases = emptyList(), trajectory = false, amplitude = ph.at == 1f, joints = false))
        }

    /**
     * Diptyque : repère pointillé à hauteur de la barre, commun aux deux images, dessiné derrière les
     * personnages. Le critère se lit d'un coup d'œil : tête loin dessous au départ, menton au-dessus à la fin.
     */
    private fun levelGuide(motion: ExerciseMotion, dx: Float, k: Float, palette: AnatomyPalette2027, ops: MutableList<DrawOp>, labels: MutableList<SceneLabel>) {
        val (y, name) = motion.levelGuide ?: return
        val a = BodyBounds.of(motion.pose(0f)).let { it.left + dx + 20f }
        val b = BodyBounds.of(motion.pose(1f)).right - 20f
        val color = palette.roles.getValue(HighlightRole.SELECTED).base
        ops += DrawOp.StrokePath(VectorPath.of(listOf(PathCommand.MoveTo(a, y), PathCommand.LineTo(b, y))), color, 1.6f * k, 0.7f, dash = listOf(7f * k, 6f * k))
        // Texte entre les deux barres, au-dessus du repère : ni bras ni tête à cet endroit.
        val x0 = motion.pose(0f).wrist(Near.NEAR).x + dx; val x1 = motion.pose(1f).headPivot.x - 60f
        labels += SceneLabel(Point((x0 + x1) / 2 + 20f, y - 10f * k), name, centered = true, movable = true)
    }

    /** Légendes du diptyque, sous chaque image, sur une même ligne. */
    private fun captions(motion: ExerciseMotion, dx: Float, k: Float, labels: MutableList<SceneLabel>) {
        val first = motion.phases.minBy { it.at }; val last = motion.phases.maxBy { it.at }
        val y = maxOf(BodyBounds.of(motion.pose(0f)).bottom, BodyBounds.of(motion.pose(1f)).bottom) + 24f
        listOf(Triple(motion.pose(0f), dx, "Départ" to first), Triple(motion.pose(1f), 0f, "Fin" to last)).forEach { (pose, shift, t) ->
            val x = pose.shoulder.x + shift
            labels += SceneLabel(Point(x, y), t.second.labelFr, emphasis = true, centered = true)
            labels += SceneLabel(Point(x, y + 24f * k), t.first.lowercase().replaceFirstChar { it.uppercase() }, centered = true)
        }
    }

    private fun trajectory(motion: ExerciseMotion, palette: AnatomyPalette2027, ops: MutableList<DrawOp>, labels: MutableList<SceneLabel>) {
        val pts = (0..16).map { motion.tracked(motion.pose(it / 16f)) }
        val color = palette.roles.getValue(HighlightRole.SELECTED).base
        val path = VectorPath.of(Smooth.open(pts))
        ops += DrawOp.StrokePath(path, palette.background, 5f, 0.9f)
        ops += DrawOp.StrokePath(path, color, 2.2f, 0.95f, dash = listOf(7f, 6f))
        val end = pts.last(); val before = pts[pts.size - 3]
        val a = atan2(end.y - before.y, end.x - before.x)
        val head = listOf(end + Vec.dir(a) * 4f, end + Vec.dir(a + deg(150f)) * 14f, end + Vec.dir(a - deg(150f)) * 14f)
        ops += DrawOp.FillPath(Smooth.polygon(head), Fill.Solid(color))
        ops += DrawOp.FillPath(Smooth.circle(pts.first(), 5f), Fill.Solid(color))
        ops += DrawOp.StrokePath(Smooth.circle(pts.first(), 5f), palette.background, 1.5f, 1f)
        val mid = pts[pts.size / 2]
        labels += SceneLabel(Point(mid.x + 16f, mid.y), "Trajectoire de la ${motion.trackedFr}".replace("de la épaule", "de l'épaule").replace("de la haut", "du haut"), movable = true)
    }

    private fun amplitude(motion: ExerciseMotion, pose: Pose, k: Float, palette: AnatomyPalette2027, ops: MutableList<DrawOp>, labels: MutableList<SceneLabel>) {
        if (motion.amplitudeKind == AmplitudeKind.TRAVEL) {
            // Course du point suivi, en centimètres (1 unité ≈ 1,915 mm pour une personne de 1,80 m).
            val a = motion.tracked(motion.pose(0f)); val b = motion.tracked(motion.pose(1f))
            val cm = ((b - a).length * UNIT_MM / 10f).roundToInt()
            val color = palette.roles.getValue(HighlightRole.JOINT).base
            val side = Vec(if (motion is PullUp) 70f else -62f, 0f)
            val p0 = a + side; val p1 = b + side
            ops += DrawOp.StrokePath(VectorPath.of(listOf(PathCommand.MoveTo(p0.x, p0.y), PathCommand.LineTo(p1.x, p1.y))), color, 2.2f, 1f)
            listOf(p0, p1).forEach { p ->
                ops += DrawOp.StrokePath(VectorPath.of(listOf(PathCommand.MoveTo(p.x - 9f, p.y), PathCommand.LineTo(p.x + 9f, p.y))), color, 2.2f, 1f)
            }
            val mid = (p0 + p1) * 0.5f
            val anchorEnd = side.x < 0
            labels += SceneLabel(Point(mid.x + (if (anchorEnd) -14f else 14f), mid.y), "≈ $cm cm", emphasis = true, anchorEnd = anchorEnd)
            labels += SceneLabel(Point(mid.x + (if (anchorEnd) -14f else 14f), mid.y + 20f * k), "course de la ${motion.trackedFr}".replace("de la haut", "du haut"), anchorEnd = anchorEnd)
            return
        }
        val (center, a1, a2) = when (motion.amplitudeJoint) {
            Joint.ELBOW -> Triple(pose.elbow(Near.NEAR), pose.upperArm.getValue(Near.NEAR) + PI.toFloat(), pose.forearm.getValue(Near.NEAR))
            Joint.KNEE -> Triple(pose.knee(Near.NEAR), pose.thigh.getValue(Near.NEAR) + PI.toFloat(), pose.shank.getValue(Near.NEAR))
            Joint.HIP -> Triple(pose.hip, pose.trunk, pose.thigh.getValue(Near.NEAR))
            Joint.SHOULDER -> Triple(pose.shoulder, pose.trunk + PI.toFloat(), pose.upperArm.getValue(Near.NEAR))
        }
        var d = (a2 - a1) % (2 * PI.toFloat())
        if (d > PI) d -= 2 * PI.toFloat()
        if (d < -PI) d += 2 * PI.toFloat()
        val r = 46f
        val arc = (0..20).map { center + Vec.dir(a1 + d * it / 20) * r }
        val color = palette.roles.getValue(HighlightRole.JOINT).base
        ops += DrawOp.StrokePath(VectorPath.of(Smooth.open(arc)), palette.background, 5f, 0.85f)
        ops += DrawOp.StrokePath(VectorPath.of(Smooth.open(arc)), color, 2.4f, 1f)
        listOf(a1, a2).forEach { a -> ops += DrawOp.StrokePath(VectorPath.of(listOf(PathCommand.MoveTo(center.x, center.y), (center + Vec.dir(a) * (r + 10f)).let { PathCommand.LineTo(it.x, it.y) })), color, 1.2f, 0.7f) }
        val deg = pose.jointAngle(motion.amplitudeJoint).roundToInt()
        val start = motion.pose(motion.phases.minBy { it.at }.at).jointAngle(motion.amplitudeJoint).roundToInt()
        val lab = center + Vec.dir(a1 + d / 2) * (r + 26f)
        labels += SceneLabel(lab.toPoint(), "≈ $deg°", emphasis = true)
        labels += SceneLabel(Point(lab.x, lab.y + 19f * k), "${motion.amplitudeJoint.labelFr} (départ ≈ $start°)")
    }

    private fun joints(motion: ExerciseMotion, pose: Pose, palette: AnatomyPalette2027, ops: MutableList<DrawOp>) {
        val codes = anatomy[motion.exerciseId]!!.joints.map { it.key }
        val tone = palette.roles.getValue(HighlightRole.JOINT)
        codes.mapNotNull { code ->
            when (code) {
                "shoulder" -> pose.shoulder
                "elbow" -> pose.elbow(Near.NEAR)
                "wrist" -> pose.wrist(Near.NEAR)
                "hip" -> pose.hip
                "knee" -> pose.knee(Near.NEAR)
                "ankle" -> pose.ankle(Near.NEAR)
                "lumbar_spine" -> pose.trunkPoint(Point(-34f, 120f))
                "scapulothoracic" -> pose.trunkPoint(Point(-44f, 236f))
                else -> null
            }
        }.forEach { c ->
            ops += DrawOp.StrokePath(Smooth.circle(c, 9f), palette.background, 4f, 0.8f)
            ops += DrawOp.StrokePath(Smooth.circle(c, 9f), tone.base, 2f, 1f)
            ops += DrawOp.FillPath(Smooth.circle(c, 2.6f), Fill.Solid(tone.base))
        }
    }

    private fun viewBox(motion: ExerciseMotion, split: Float? = null): Bounds {
        val all = (if (split == null) (0..8).map { BodyBounds.of(motion.pose(it / 8f)) }
        else listOf(BodyBounds.of(motion.pose(0f)).let { Bounds(it.left + split, it.top, it.right + split, it.bottom + 70f) },
            // Fin, plus l'amplitude et son texte à droite.
            BodyBounds.of(motion.pose(1f)).let { Bounds(it.left, it.top, it.right + 120f, it.bottom) })) +
            // Matériel qui dépasse le corps (barre au-dessus de la tête) : il reste dans le cadre.
            motion.extraBounds().map { Bounds(it.x - 130f, it.y - 130f, it.x + 130f, it.y + 130f) }
        var l = all.minOf { it.left }; var t = all.minOf { it.top }; var r = all.maxOf { it.right }; var b = all.maxOf { it.bottom }
        motion.floorY?.let { b = maxOf(b, it + 20f) }
        if (motion.exerciseId in setOf("bench", "back_squat", "deadlift")) { l -= 30f; r += 40f; t -= 40f }
        val pad = 40f
        l -= pad; t -= pad; r += pad; b += pad
        // Format carte 4:3 centré.
        val w = r - l; val h = b - t
        return if (w / h < 4f / 3f) { val nw = h * 4f / 3f; Bounds(l - (nw - w) / 2, t, r + (nw - w) / 2, b) }
        else { val nh = w * 3f / 4f; Bounds(l, t - (nh - h), r, b) }
    }

    /**
     * Écarte les libellés secondaires qui en chevaucheraient un autre (boîtes estimées : 0,55 em par
     * caractère, tailles nominales 22 et 14 mises à l'échelle `k`). Les autres ne bougent jamais.
     */
    private fun separate(labels: List<SceneLabel>, k: Float): List<SceneLabel> {
        fun box(l: SceneLabel): Bounds {
            val size = (if (l.emphasis) 22f else 14f) * k
            val w = l.text.length * size * 0.55f
            val x0 = when { l.anchorEnd -> l.at.x - w; l.centered -> l.at.x - w / 2; else -> l.at.x }
            return Bounds(x0, l.at.y - size, x0 + w, l.at.y + size * 0.3f)
        }
        fun hit(a: Bounds, b: Bounds) = a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom
        val placed = labels.filterNot { it.movable }.toMutableList()
        labels.filter { it.movable }.forEach { l ->
            val step = 14f * k * 1.4f
            val moved = (0..8).asSequence().map { i -> if (i == 0) 0f else step * ((i + 1) / 2) * (if (i % 2 == 1) 1 else -1) }
                .map { dy -> l.copy(at = Point(l.at.x, l.at.y + dy)) }
                .firstOrNull { c -> placed.none { hit(box(it), box(c)) } } ?: l
            placed += moved
        }
        return labels.map { l -> if (l.movable) placed.first { it.text == l.text && it.movable } else l }
    }

    private fun label(id: StructureId) = taxonomy[id].let { it.commonFr ?: it.labelFr }

    /** Muscles principaux d'un exercice, en mots du lexique (vide sans entrée d'anatomie). */
    fun primaryNamesFr(exerciseId: String): List<String> =
        anatomy[exerciseId]?.muscles?.filterValues { it == MuscleRole.PRIMARY }?.keys?.map { label(it) }.orEmpty()

    internal fun roleOf(r: MuscleRole) = when (r) {
        MuscleRole.PRIMARY -> HighlightRole.PRIMARY
        MuscleRole.SECONDARY -> HighlightRole.SECONDARY
        MuscleRole.STABILIZER -> HighlightRole.STABILIZER
    }
}

/** Translation d'une opération (diptyque) : chemins, découpes et dégradés suivent. */
internal fun DrawOp.shifted(d: Vec): DrawOp = when (this) {
    is DrawOp.FillPath -> copy(path = path.shifted(d), fill = fill.shifted(d), clip = clip?.shifted(d))
    is DrawOp.StrokePath -> copy(path = path.shifted(d), clip = clip?.shifted(d))
    is DrawOp.Glow -> copy(path = path.shifted(d))
    is DrawOp.GroundShadow -> copy(cx = cx + d.x, cy = cy + d.y)
}

private fun Fill.shifted(d: Vec): Fill = when (this) {
    is Fill.Solid -> this
    is Fill.Radial -> copy(cx = cx + d.x, cy = cy + d.y)
    is Fill.Linear -> copy(x0 = x0 + d.x, y0 = y0 + d.y, x1 = x1 + d.x, y1 = y1 + d.y)
}

private fun VectorPath.shifted(d: Vec) = VectorPath.of(commands.map {
    when (it) {
        is PathCommand.MoveTo -> PathCommand.MoveTo(it.x + d.x, it.y + d.y)
        is PathCommand.LineTo -> PathCommand.LineTo(it.x + d.x, it.y + d.y)
        is PathCommand.CubicTo -> PathCommand.CubicTo(it.x1 + d.x, it.y1 + d.y, it.x2 + d.x, it.y2 + d.y, it.x + d.x, it.y + d.y)
        PathCommand.Close -> PathCommand.Close
    }
})

/** Mise à l'échelle puis translation (gros plan du personnage dans une vignette) : épaisseurs et dégradés suivent. */
fun DrawOp.mapped(k: Float, d: Vec): DrawOp {
    fun pt(x: Float, y: Float) = Vec(x * k + d.x, y * k + d.y)
    fun path(v: VectorPath) = VectorPath.of(v.commands.map {
        when (it) {
            is PathCommand.MoveTo -> pt(it.x, it.y).let { p -> PathCommand.MoveTo(p.x, p.y) }
            is PathCommand.LineTo -> pt(it.x, it.y).let { p -> PathCommand.LineTo(p.x, p.y) }
            is PathCommand.CubicTo -> { val a = pt(it.x1, it.y1); val b = pt(it.x2, it.y2); val c = pt(it.x, it.y); PathCommand.CubicTo(a.x, a.y, b.x, b.y, c.x, c.y) }
            PathCommand.Close -> PathCommand.Close
        }
    })
    fun fill(f: Fill): Fill = when (f) {
        is Fill.Solid -> f
        is Fill.Radial -> pt(f.cx, f.cy).let { f.copy(cx = it.x, cy = it.y, radius = f.radius * k) }
        is Fill.Linear -> { val a = pt(f.x0, f.y0); val b = pt(f.x1, f.y1); f.copy(x0 = a.x, y0 = a.y, x1 = b.x, y1 = b.y) }
    }
    return when (this) {
        is DrawOp.FillPath -> copy(path = path(path), fill = fill(fill), clip = clip?.let { path(it) })
        is DrawOp.StrokePath -> copy(path = path(path), width = width * k, clip = clip?.let { path(it) }, dash = dash?.map { it * k })
        is DrawOp.Glow -> copy(path = path(path), radius = radius * k)
        is DrawOp.GroundShadow -> pt(cx, cy).let { copy(cx = it.x, cy = it.y, rx = rx * k, ry = ry * k) }
    }
}

/** Échelle du personnage : 940 unités pour 1,80 m. */
const val UNIT_MM = 1800f / 940f

/** Encombrement d'une posture (articulations et extrémités), pour le cadrage. */
object BodyBounds {
    fun of(p: Pose): Bounds {
        val pts = listOf(p.hip, p.shoulder, p.headPivot, p.headPivot + Vec.dir(p.head) * 108f) +
            Near.entries.flatMap { listOf(p.knee(it), p.ankle(it), p.elbow(it), p.wrist(it), p.ankle(it) + Vec.dir(p.foot.getValue(it)) * 120f) }
        return Bounds(pts.minOf { it.x } - 70f, pts.minOf { it.y } - 50f, pts.maxOf { it.x } + 70f, pts.maxOf { it.y } + 50f)
    }
}
