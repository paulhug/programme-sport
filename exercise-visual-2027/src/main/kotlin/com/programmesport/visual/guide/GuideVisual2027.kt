package com.programmesport.visual.guide

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomyTaxonomy
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.Argb
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.ExerciseAnatomyCatalog
import com.programmesport.anatomy.Fill
import com.programmesport.anatomy.HighlightRole
import com.programmesport.anatomy.PathCommand
import com.programmesport.anatomy.Point
import com.programmesport.anatomy.VectorPath
import com.programmesport.visual.Equipment2027
import com.programmesport.visual.ExerciseMotion
import com.programmesport.visual.ExerciseScene
import com.programmesport.visual.ExerciseVisual2027
import com.programmesport.visual.BodyPart
import com.programmesport.visual.FigurePainter
import com.programmesport.visual.Pose
import com.programmesport.visual.FigureStyle
import com.programmesport.visual.LabelStyle
import com.programmesport.visual.Near
import com.programmesport.visual.SceneLabel
import com.programmesport.visual.Smooth
import com.programmesport.visual.Vec
import com.programmesport.visual.deg
import kotlin.math.abs
import kotlin.math.roundToInt

/** Ce que montre une vue pédagogique. Tout est désactivable (couches, mouvement réduit, vignette). */
data class GuideView(
    /** Phase du rig (0..1) ou [GuideRig.SETUP]. */
    val at: Float = 1f,
    val ghostStart: Boolean = true,
    val markers: Boolean = true,
    val alignment: Boolean = true,
    val muscles: Boolean = true,
    /** Rôles musculaires colorés et touchables (filtre principal / secondaire / stabilisateur). */
    val roles: Set<com.programmesport.anatomy.MuscleRole> = com.programmesport.anatomy.MuscleRole.entries.toSet(),
    /** Articulations dessinées et touchables (jamais une zone de toucher invisible). */
    val joints: Boolean = false,
    val trajectory: Boolean = true,
    /** Posture fautive superposée en rouge, à comparer à la posture juste. */
    val fault: FaultKind? = null,
    /** Repère choisi (pastille mise en avant). */
    val selected: Anchor? = null,
    /** Pastilles de l'installation, de l'exécution, ou des deux (null). */
    val part: GuidePart? = null,
    /** Modelé fin (fibres, contours intérieurs) ; false = rendu léger, mêmes formes et couleurs. */
    val detail: Boolean = true,
    /** Gros plan : repère au centre, largeur de la fenêtre en unités du personnage (format 4:3). */
    val zoom: Pair<Anchor, Float>? = null,
)

/** Les consignes d'installation et d'exécution sont numérotées et montrées séparément. */
enum class GuidePart(val labelFr: String) { SETUP("Installation"), EXECUTION("Exécution") }

/** Un repère et ses consignes, dans une partie ; numéro stable pour toute la fiche. */
data class AnchorGroup(val number: Int, val part: GuidePart, val anchor: Anchor, val cues: List<Cue>)

/** Pastille numérotée posée sur un repère ; elle regroupe toutes les consignes de ce repère. */
data class AnchorMarker(val number: Int, val part: GuidePart, val anchor: Anchor, val at: Point, val badge: Point, val cueIds: List<String>, val titleFr: String)

/** Ce que le toucher peut désigner sur la vue de profil. */
sealed interface TouchTarget {
    data class Marker(val anchor: Anchor) : TouchTarget
    data class Joint(val code: String) : TouchTarget
    data class Muscle(val structure: String) : TouchTarget
}

/** Zone de toucher : disque (pastille, articulation) ou polygone (muscle). Rayons en unités de scène. */
data class TouchZone(val target: TouchTarget, val center: Point, val radius: Float = 0f, val polygon: List<Point> = emptyList()) {
    fun contains(p: Point): Boolean = if (polygon.size >= 3) inside(p, polygon) else (p.x - center.x).let { it * it } + (p.y - center.y).let { it * it } <= radius * radius

    private fun inside(p: Point, poly: List<Point>): Boolean {
        var c = false
        var j = poly.size - 1
        for (i in poly.indices) {
            val a = poly[i]; val b = poly[j]
            if ((a.y > p.y) != (b.y > p.y) && p.x < (b.x - a.x) * (p.y - a.y) / (b.y - a.y) + a.x) c = !c
            j = i
        }
        return c
    }
}

data class GuideScene(val scene: ExerciseScene, val markers: List<AnchorMarker>, val touch: List<TouchZone>)

/**
 * Vue pédagogique d'un exercice : l'illustration 2027, plus les repères numérotés des consignes, les
 * lignes d'alignement de ce que le guide mesure (avant-bras vertical, aplomb des yeux…), la posture
 * fautive en rouge et les zones de toucher. Mêmes opérations neutres que l'atlas : Compose et SVG.
 */
class GuideVisual2027(private val taxonomy: AnatomyTaxonomy, anatomy: ExerciseAnatomyCatalog) {
    private val visual = ExerciseVisual2027(taxonomy, anatomy)
    private val anatomy = anatomy

    /** Repères numérotés : installation d'abord, puis exécution ; dans chaque partie, ordre de première mention. */
    fun groups(guide: ExerciseGuide2027): List<AnchorGroup> {
        val setup = guide.setup.filter { it.anchor != null }.groupBy { it.anchor!! }.toList()
        val exec = guide.cues.filter { it.anchor != null }.groupBy { it.anchor!! }.toList()
        return setup.mapIndexed { i, (a, c) -> AnchorGroup(i + 1, GuidePart.SETUP, a, c) } +
            exec.mapIndexed { i, (a, c) -> AnchorGroup(setup.size + i + 1, GuidePart.EXECUTION, a, c) }
    }

    fun render(guide: ExerciseGuide2027, motion: ExerciseMotion, theme: AnatomyTheme, view: GuideView = GuideView()): GuideScene {
        val setup = view.at < 0f
        val base = visual.render(motion, theme, com.programmesport.visual.VisualOptions(
            focusPhase = view.at.coerceIn(0f, 1f), setup = setup,
            ghostPhases = if (view.ghostStart && !setup && view.at >= 0.5f && motion.sideBySideDx == null) listOf(0f) else emptyList(),
            trajectory = view.trajectory && !setup && view.at >= 0.5f, amplitude = false, joints = view.joints, muscles = view.muscles,
            fibers = view.detail, innerEdges = view.detail, roles = view.roles,
        ))
        val palette = AnatomyPalette2027.of(theme)
        val ops = base.ops.toMutableList()
        val labels = base.labels.toMutableList()
        val k = base.viewBox.width / 1000f

        view.fault?.let { fault(motion, it, view.at, guide, palette, k, ops, labels) }
        if (view.alignment) alignment(guide, motion, view.at, palette, k, ops, labels)
        val markers = if (view.markers) markers(guide, motion, view, k, base.viewBox) else emptyList()
        markers.forEach { m -> drawMarker(m, m.anchor == view.selected, palette, k, ops, labels) }

        val touch = buildList {
            markers.forEach { add(TouchZone(TouchTarget.Marker(it.anchor), it.badge, 22f * k)) }
            if (view.joints) jointPoints(motion, view.at).forEach { (code, p) -> add(TouchZone(TouchTarget.Joint(code), p.toPoint(), 20f)) }
            // Muscles en dernier : une pastille ou une articulation posée dessus reste prioritaire.
            base.muscleTouch.asReversed().forEach { (id, poly) -> add(TouchZone(TouchTarget.Muscle(id), poly.first(), polygon = poly)) }
        }
        val frame = view.zoom?.let { (anchor, w) ->
            val c = GuideRig.anchor(motion, anchor, view.at) ?: return@let null
            val h = w * base.viewBox.height / base.viewBox.width
            com.programmesport.anatomy.Bounds(c.x - w / 2, c.y - h / 2, c.x + w / 2, c.y + h / 2)
        } ?: fit(base.viewBox, markers, k)
        return GuideScene(base.copy(ops = ops, labels = labels, viewBox = frame), markers, touch)
    }

    /** Cadre élargi pour contenir les pastilles, au même format (4:3). */
    private fun fit(vb: com.programmesport.anatomy.Bounds, markers: List<AnchorMarker>, k: Float): com.programmesport.anatomy.Bounds {
        if (markers.isEmpty()) return vb
        val m = 26f * k
        val l = minOf(vb.left, markers.minOf { it.badge.x } - m); val t = minOf(vb.top, markers.minOf { it.badge.y } - m)
        val r = maxOf(vb.right, markers.maxOf { it.badge.x } + m); val b = maxOf(vb.bottom, markers.maxOf { it.badge.y } + m)
        val w = r - l; val h = b - t
        val ratio = vb.width / vb.height
        return if (w / h < ratio) { val nw = h * ratio; com.programmesport.anatomy.Bounds(l - (nw - w) / 2, t, r + (nw - w) / 2, b) }
        else { val nh = w / ratio; com.programmesport.anatomy.Bounds(l, t - (nh - h) / 2, r, b + (nh - h) / 2) }
    }

    /** Ce que désigne un toucher (coordonnées de scène) : pastille, puis articulation, puis muscle. */
    fun hit(scene: GuideScene, p: Point): TouchTarget? = scene.touch.firstOrNull { it.contains(p) }?.target

    private fun jointPoints(motion: ExerciseMotion, at: Float): List<Pair<String, Vec>> {
        val pose = GuideRig.pose(motion, at) ?: return emptyList()
        val codes = anatomy[motion.exerciseId]?.joints?.map { it.key } ?: return emptyList()
        return codes.mapNotNull { code ->
            when (code) {
                "shoulder" -> pose.shoulder
                "elbow" -> pose.elbow(Near.NEAR)
                "wrist" -> pose.wrist(Near.NEAR)
                "hip" -> pose.hip
                "knee" -> pose.knee(Near.NEAR)
                "ankle" -> pose.ankle(Near.NEAR)
                "lumbar_spine" -> GuideRig.body(Anchor.LOWER_BACK, pose)
                "scapulothoracic" -> GuideRig.body(Anchor.SCAPULA, pose)
                else -> null
            }?.let { code to it }
        }
    }

    /**
     * Pastilles sur des rails hors du corps : au-dessus et au-dessous d'une figure couchée, à gauche et
     * à droite d'une figure debout. Triées le long du rail dans l'ordre de leurs repères, elles ne se
     * chevauchent pas et leurs traits ne se croisent pas.
     */
    private fun markers(guide: ExerciseGuide2027, motion: ExerciseMotion, view: GuideView, k: Float, frame: com.programmesport.anatomy.Bounds): List<AnchorMarker> {
        val at = view.at
        val pose = GuideRig.pose(motion, at) ?: return emptyList()
        val items = groups(guide).filter { view.part == null || it.part == view.part }
            .mapNotNull { g -> GuideRig.anchor(motion, g.anchor, at)?.let { g to it } }
        if (items.isEmpty()) return emptyList()
        val body = com.programmesport.visual.BodyBounds.of(pose)
        val wide = body.width >= body.height
        val gap = 40f * k
        val placed = mutableListOf<AnchorMarker>()
        fun spread(list: List<Pair<AnchorGroup, Vec>>, key: (Vec) -> Float): List<Float> {
            val pos = list.map { key(it.second) }.toMutableList()
            for (i in 1 until pos.size) pos[i] = maxOf(pos[i], pos[i - 1] + gap)
            // Recentrer : le décalage moyen dû à l'écartement est réparti des deux côtés.
            val shift = (list.map { key(it.second) }.sum() - pos.sum()) / pos.size
            for (i in pos.indices) pos[i] += shift
            for (i in 1 until pos.size) pos[i] = maxOf(pos[i], pos[i - 1] + gap)
            return pos
        }
        if (wide) {
            val split = body.top + body.height * 0.62f
            val (top, bottom) = items.partition { it.second.y < split }
            // Rails dans les marges du cadre : au-dessus du matériel (disques, crochets), sous le sol.
            listOf(top to minOf(frame.top + 30f * k, top.minOfOrNull { it.second.y - 60f * k } ?: frame.top), bottom to maxOf(frame.bottom - 24f * k, body.bottom)).forEach { (list, y) ->
                val sorted = list.sortedBy { it.second.x }
                spread(sorted) { it.x }.zip(sorted).forEach { (x, gp) -> placed += marker(gp.first, gp.second, Vec(x, y)) }
            }
        } else {
            val (left, right) = items.partition { it.second.x < (body.left + body.right) / 2 }
            listOf(left to minOf(frame.left + 30f * k, body.left), right to maxOf(frame.right - 30f * k, body.right)).forEach { (list, x) ->
                val sorted = list.sortedBy { it.second.y }
                spread(sorted) { it.y }.zip(sorted).forEach { (y, gp) -> placed += marker(gp.first, gp.second, Vec(x, y)) }
            }
        }
        return placed.sortedBy { it.number }
    }

    private fun marker(g: AnchorGroup, p: Vec, badge: Vec) =
        AnchorMarker(g.number, g.part, g.anchor, p.toPoint(), badge.toPoint(), g.cues.map { it.id }, g.anchor.labelFr.replaceFirstChar { it.uppercase() })

    private fun drawMarker(m: AnchorMarker, selected: Boolean, palette: AnatomyPalette2027, k: Float, ops: MutableList<DrawOp>, labels: MutableList<SceneLabel>) {
        val tone = palette.roles.getValue(HighlightRole.SELECTED)
        // Thème sombre : pastille violette et traits clairs (l'encre sombre du thème clair disparaîtrait).
        val dark = palette.background.let { it.red + it.green + it.blue } < 3 * 110
        val ink = when { selected -> tone.shadow; dark -> tone.base.mix(tone.shadow, 0.25f); else -> palette.shadow.mix(tone.shadow, 0.35f) }
        val stroke = if (dark) palette.muscle.light else ink
        val p = Vec(m.at.x, m.at.y); val b = Vec(m.badge.x, m.badge.y)
        val r = 13f * k
        val d = (b - p).let { it * (1f / it.length.coerceAtLeast(0.01f)) }
        ops += DrawOp.StrokePath(line(p + d * 3f, b - d * r), palette.background, 3f * k, 0.7f)
        ops += DrawOp.StrokePath(line(p + d * 3f, b - d * r), stroke, 1.1f * k, 0.75f)
        ops += DrawOp.FillPath(Smooth.circle(p, 3.6f * k), Fill.Solid(stroke))
        if (selected) ops += DrawOp.Glow(Smooth.circle(b, r), tone.base, 8f * k, 0.6f)
        ops += DrawOp.FillPath(Smooth.circle(b, r + 1.6f * k), Fill.Solid(palette.background))
        ops += DrawOp.FillPath(Smooth.circle(b, r), Fill.Solid(if (selected) tone.base else ink))
        labels += SceneLabel(Point(b.x, b.y + 5f * k), m.number.toString(), emphasis = true, centered = true, style = LabelStyle.BADGE)
    }

    /** Lignes d'alignement des contrôles mesurés à cette phase : la consigne se voit, et elle est vraie. */
    private fun alignment(guide: ExerciseGuide2027, motion: ExerciseMotion, at: Float, palette: AnatomyPalette2027, k: Float, ops: MutableList<DrawOp>, labels: MutableList<SceneLabel>) {
        val color = palette.roles.getValue(HighlightRole.JOINT).base
        val dash = listOf(6f * k, 5f * k)
        (guide.setup + guide.cues).filter { it.check != null && abs(it.check.at - at) < 0.06f }.forEach { cue ->
            val c = cue.check!!
            val a = GuideRig.anchor(motion, c.a, c.at) ?: return@forEach
            val b = c.b?.let { GuideRig.anchor(motion, it, c.at) } ?: return@forEach
            val m = GuideRig.measure(motion, c) ?: return@forEach
            fun stroke(path: VectorPath) {
                ops += DrawOp.StrokePath(path, palette.background, 4f * k, 0.7f)
                ops += DrawOp.StrokePath(path, color, 1.8f * k, 0.95f, dash = dash)
            }
            when (c.kind) {
                CheckKind.SEGMENT_FROM_VERTICAL -> {
                    val top = minOf(a.y, b.y) - 46f; val bottom = maxOf(a.y, b.y) + 18f
                    stroke(line(Vec(a.x, bottom), Vec(a.x, top)))
                    labels += SceneLabel(Point(a.x + 10f * k, bottom + 2f), "≈ ${m.value.roundToInt()}° de la verticale", movable = true)
                }
                CheckKind.HORIZONTAL_OFFSET -> {
                    // Aplomb : verticale depuis le repère de référence jusqu'au repère mesuré.
                    stroke(line(Vec(b.x, b.y), Vec(b.x, a.y)))
                    ops += DrawOp.StrokePath(line(Vec(minOf(a.x, b.x) - 8f, a.y), Vec(maxOf(a.x, b.x) + 8f, a.y)), color, 1.8f * k, 0.95f)
                }
                CheckKind.HEIGHT_ABOVE -> {
                    stroke(line(Vec(b.x - 70f, b.y), Vec(b.x + 70f, b.y)))
                    labels += SceneLabel(Point(b.x + 78f, b.y + 5f * k), "${cue.shortFr} · ≈ ${(m.value / 10f).roundToInt()} cm", movable = true)
                }
                CheckKind.COLLINEAR -> {
                    val cc = c.c?.let { GuideRig.anchor(motion, it, c.at) } ?: return@forEach
                    stroke(line(a, cc))
                }
            }
        }
    }

    private fun fault(motion: ExerciseMotion, kind: FaultKind, at: Float, guide: ExerciseGuide2027, palette: AnatomyPalette2027, k: Float, ops: MutableList<DrawOp>, labels: MutableList<SceneLabel>) {
        val phase = at.coerceIn(0f, 1f)
        val pose = motion.faultPose(kind, phase) ?: return
        val red = FAULT_RED
        val painter = FigurePainter(taxonomy, palette)
        painter.paint(pose, emptyMap(), FigureStyle(alpha = 0.22f, ghost = true, fibers = false, tint = red), ops, parts = changedParts(motion.pose(phase), pose))
        motion.faultTracked(kind, phase)?.let { bar ->
            if (motion.landmark(Anchor.BAR, motion.pose(phase), phase) != null && motion.floorY != null && motion.exerciseId != "pushup") {
                ops += DrawOp.StrokePath(Smooth.circle(bar, Equipment2027.PLATE_R), red, 1.6f * k, 0.55f, dash = listOf(5f * k, 4f * k))
                ops += DrawOp.FillPath(Smooth.circle(bar, 13f), Fill.Solid(red), 0.75f)
            }
        }
        val error = guide.errors.firstOrNull { it.fault == kind }
        val at2 = GuideRig.body(error?.region ?: Anchor.PELVIS, pose) ?: motion.landmark(error?.region ?: Anchor.BAR, pose, phase) ?: pose.hip
        labels += SceneLabel(Point(at2.x, at2.y - 70f * k), "✗ ${error?.titleFr ?: "Faute"}", emphasis = true, centered = true, style = LabelStyle.FAULT)
    }

    private fun line(a: Vec, b: Vec) = VectorPath.of(listOf(PathCommand.MoveTo(a.x, a.y), PathCommand.LineTo(b.x, b.y)))

    /** Parties dont une articulation bouge de plus de 6 unités (≈ 1 cm) entre posture juste et fautive. */
    private fun changedParts(right: Pose, wrong: Pose): Set<BodyPart> {
        fun moved(vararg pairs: Pair<Vec, Vec>) = pairs.any { (a, b) -> (a - b).length > 6f }
        fun tip(p: Pose, s: Near) = p.ankle(s) + Vec.dir(p.foot.getValue(s)) * 100f
        val headTop = { p: Pose -> p.headPivot + Vec.dir(p.head) * 100f }
        return buildSet {
            if (moved(right.hip to wrong.hip, right.shoulder to wrong.shoulder)) { add(BodyPart.TRUNK); add(BodyPart.HEAD) }
            if (moved(right.headPivot to wrong.headPivot, headTop(right) to headTop(wrong))) add(BodyPart.HEAD)
            Near.entries.forEach { s ->
                if (moved(right.elbow(s) to wrong.elbow(s), right.wrist(s) to wrong.wrist(s), right.shoulder to wrong.shoulder))
                    add(if (s == Near.NEAR) BodyPart.NEAR_ARM else BodyPart.FAR_ARM)
                if (moved(right.knee(s) to wrong.knee(s), right.ankle(s) to wrong.ankle(s), tip(right, s) to tip(wrong, s), right.hip to wrong.hip))
                    add(if (s == Near.NEAR) BodyPart.NEAR_LEG else BodyPart.FAR_LEG)
            }
        }
    }

    companion object {
        /** Rouge des postures fautives : distinct des rôles musculaires (rouge-orangé) par sa teinte froide. */
        val FAULT_RED: Argb = Argb.rgb(0xD7263D)
    }
}
