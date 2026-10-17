package com.programmesport.visual

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.MuscleRole
import kotlin.math.abs
import kotlin.math.sin

/**
 * Une scène de profil sans guide : image [focus] pleine, la position de départ en fantôme (comme les guides), sol,
 * tapis ou mur au contact réel, muscles colorés depuis le catalogue d'anatomie (rôle principal seul en vignette).
 * Aucun texte, aucune amplitude, aucun repère : la figure dit la posture, la fiche dit le reste.
 */
object FigureScene2027 {
    const val FLOOR_Y = SketchRig2027.FLOOR_Y

    /** Le matériel nommé dans la description lue par TalkBack. */
    val GEAR_FR = mapOf(
        "barbell" to "barre", "ez_bar" to "barre EZ", "dumbbell" to "haltères", "kettlebell" to "kettlebell", "medball" to "médecine-ball",
        "bench" to "banc", "incline_bench" to "banc incliné", "box" to "caisse", "pullbar" to "barre fixe", "rings" to "anneaux",
        "dip_bars" to "barres parallèles", "low_bar" to "barre basse",
    )

    fun scene(visual: ExerciseVisual2027, painter: FigurePainter, exerciseId: String, nameFr: String, poses: List<Pose>,
              setting: SketchSetting, theme: AnatomyTheme, focus: Int, thumbnail: Boolean, wallX: Float?, descriptionTail: String,
              world: AuthoredWorld = AuthoredWorld.EMPTY): ExerciseScene {
        val palette = AnatomyPalette2027.of(theme)
        val colors = Equipment2027.colors(theme)
        val roles = if (thumbnail) setOf(MuscleRole.PRIMARY) else MuscleRole.entries.toSet()
        val shown = roles.map { visual.roleOf(it) }.toSet()
        val emphasis = runCatching { visual.emphasis(exerciseId) }.getOrDefault(emptyMap()).filterValues { it.role in shown }
        val resolved = painter.resolve(emphasis)
        val bounds = poses.map { BodyBounds.of(it) }
        var l = bounds.minOf { it.left } - 40f; var t = bounds.minOf { it.top } - 40f
        var r = bounds.maxOf { it.right } + 40f; val b = FLOOR_Y + 60f
        // Le contour dessiné dépasse parfois les articulations (bassin en haut d'une pompe piquée) : le cadre le contient.
        val drawn = poses.mapNotNull { p ->
            mutableListOf<DrawOp>().also { painter.paint(p, emptyMap(), FigureStyle(fibers = false), it) }
                .mapNotNull { (it as? DrawOp.FillPath)?.path?.bounds }.takeIf { it.isNotEmpty() }
        }.flatten()
        if (drawn.isNotEmpty()) {
            t = minOf(t, drawn.minOf { it.top } - 24f)
            l = minOf(l, drawn.minOf { it.left } - 24f); r = maxOf(r, drawn.maxOf { it.right } + 24f)
        }
        wallX?.let { r = maxOf(r, it + 60f) }
        // Le matériel (atelier L-CL-24) entre dans le cadre : objets tenus de l'image montrée et du fantôme, supports.
        val shownHeld = listOfNotNull(world.held.getOrNull(focus.coerceIn(poses.indices)), world.held.getOrNull(0).takeIf { !thumbnail && focus != 0 }).flatten()
        val gear = shownHeld.flatMap { EquipmentKit2027.extent(it) } + world.supports.flatMap { EquipmentKit2027.extent(it) }
        if (gear.isNotEmpty()) {
            l = minOf(l, gear.minOf { it.x } - 24f); r = maxOf(r, gear.maxOf { it.x } + 24f); t = minOf(t, gear.minOf { it.y } - 24f)
        }
        // Barre fixe et anneaux pendent d'une traverse au haut du cadre.
        if (world.supports.any { it.kind == "rings" }) t = minOf(t, world.supports.filter { it.kind == "rings" }.mapNotNull { it.point?.y }.min() - 120f)
        val ops = mutableListOf<DrawOp>()
        val focusPose = poses[focus.coerceIn(poses.indices)]
        BodyBounds.of(focusPose).let { fb -> ops += DrawOp.GroundShadow((fb.left + fb.right) / 2, FLOOR_Y + 2f, (fb.width / 2).coerceAtMost(330f), 10f, palette.shadow, 0.22f) }
        Equipment2027.floor(FLOOR_Y, l + 20f, r - 20f, colors, ops)
        // Tapis : au sol seulement (un corps suspendu à l'horizontale, relevé de genoux, n'en a pas).
        val hanging = world.supports.any { it.kind in AuthoredWorld2027.HANGING }
        if (setting == SketchSetting.MAT || (!hanging && poses.any { abs(sin(it.trunk)) < 0.5f })) Equipment2027.mat(FLOOR_Y, l + 40f, (wallX ?: r) - 40f, colors, ops)
        wallX?.let { Equipment2027.wall(it, t, FLOOR_Y, colors, ops) }
        // Haut du cadre final (après le recadrage 4:3 ou carré) : les sangles des anneaux y montent.
        val frameTop = (r - l).let { w -> (b - t).let { h -> if (thumbnail) b - maxOf(w, h) else if (w / h < 4f / 3f) t else b - w * 3f / 4f } }
        fun ringOf(i: Int) = world.rings.getOrNull(i)
        world.supports.forEach { EquipmentKit2027.support(it, front = false, frameTop = frameTop, c = colors, ops = ops, ring = ringOf(focus.coerceIn(poses.indices))) }
        val focusIndex = focus.coerceIn(poses.indices)
        fun heldOf(i: Int) = world.held.getOrElse(i) { emptyList() }
        // Un seul fantôme, la position de départ (comme les guides) : plusieurs superposés brouillaient le geste.
        if (!thumbnail && focus != 0) {
            val ghostAlpha = 0.34f
            heldOf(0).forEach { EquipmentKit2027.held(it, front = false, c = colors, alpha = ghostAlpha * 0.8f, ops = ops) }
            painter.paint(poses.first(), emptyMap(), FigureStyle(alpha = ghostAlpha, ghost = true, fibers = false), ops) {
                heldOf(0).forEach { EquipmentKit2027.held(it, front = true, c = colors, alpha = ghostAlpha * 0.8f, ops = ops) }
            }
        }
        heldOf(focusIndex).forEach { EquipmentKit2027.held(it, front = false, c = colors, alpha = 1f, ops = ops) }
        painter.paint(focusPose, resolved, FigureStyle(fibers = !thumbnail, innerEdges = !thumbnail), ops) {
            heldOf(focusIndex).forEach { EquipmentKit2027.held(it, front = true, c = colors, alpha = 1f, ops = ops, head = focusPose.headPivot + Vec.dir(focusPose.head) * 50f) }
        }
        world.supports.forEach { EquipmentKit2027.support(it, front = true, frameTop = frameTop, c = colors, ops = ops, ring = ringOf(focusIndex)) }
        // Cadre 4:3 (fiche) ou carré (vignette), centré.
        val w = r - l; val h = b - t
        val vb = if (thumbnail) {
            val side = maxOf(w, h); Bounds((l + r) / 2 - side / 2, b - side, (l + r) / 2 + side / 2, b)
        } else if (w / h < 4f / 3f) { val nw = h * 4f / 3f; l -= (nw - w) / 2; r += (nw - w) / 2; Bounds(l, t, r, b) }
        else { val nh = w * 3f / 4f; Bounds(l, b - nh, r, b) }
        val primary = runCatching { visual.primaryNamesFr(exerciseId) }.getOrDefault(emptyList())
        val gearFr = (world.held.flatten().map { it.kind }.distinct().map { GEAR_FR.getValue(it) } + world.supports.map { GEAR_FR.getValue(it.kind) }).distinct()
        val description = "$nameFr, vue de profil." + (if (gearFr.isNotEmpty()) " Matériel : ${gearFr.joinToString(", ")}." else "") + (if (primary.isNotEmpty()) " Muscles principaux : ${primary.joinToString(", ")}." else "") + descriptionTail
        return ExerciseScene(exerciseId, vb, palette.background, ops, emptyList(), emptyList(), emptyList(), description)
    }
}
