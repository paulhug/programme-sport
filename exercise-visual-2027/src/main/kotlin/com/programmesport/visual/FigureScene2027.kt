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

    fun scene(visual: ExerciseVisual2027, painter: FigurePainter, exerciseId: String, nameFr: String, poses: List<Pose>,
              setting: SketchSetting, theme: AnatomyTheme, focus: Int, thumbnail: Boolean, wallX: Float?, descriptionTail: String): ExerciseScene {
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
        val ops = mutableListOf<DrawOp>()
        val focusPose = poses[focus.coerceIn(poses.indices)]
        BodyBounds.of(focusPose).let { fb -> ops += DrawOp.GroundShadow((fb.left + fb.right) / 2, FLOOR_Y + 2f, (fb.width / 2).coerceAtMost(330f), 10f, palette.shadow, 0.22f) }
        Equipment2027.floor(FLOOR_Y, l + 20f, r - 20f, colors, ops)
        if (setting == SketchSetting.MAT || poses.any { abs(sin(it.trunk)) < 0.5f }) Equipment2027.mat(FLOOR_Y, l + 40f, (wallX ?: r) - 40f, colors, ops)
        wallX?.let { Equipment2027.wall(it, t, FLOOR_Y, colors, ops) }
        // Un seul fantôme, la position de départ (comme les guides) : plusieurs superposés brouillaient le geste.
        if (!thumbnail && focus != 0) painter.paint(poses.first(), emptyMap(), FigureStyle(alpha = 0.34f, ghost = true, fibers = false), ops)
        painter.paint(focusPose, resolved, FigureStyle(fibers = !thumbnail, innerEdges = !thumbnail), ops)
        // Cadre 4:3 (fiche) ou carré (vignette), centré.
        val w = r - l; val h = b - t
        val vb = if (thumbnail) {
            val side = maxOf(w, h); Bounds((l + r) / 2 - side / 2, b - side, (l + r) / 2 + side / 2, b)
        } else if (w / h < 4f / 3f) { val nw = h * 4f / 3f; l -= (nw - w) / 2; r += (nw - w) / 2; Bounds(l, t, r, b) }
        else { val nh = w * 3f / 4f; Bounds(l, b - nh, r, b) }
        val primary = runCatching { visual.primaryNamesFr(exerciseId) }.getOrDefault(emptyList())
        val description = "$nameFr, vue de profil." + (if (primary.isNotEmpty()) " Muscles principaux : ${primary.joinToString(", ")}." else "") + descriptionTail
        return ExerciseScene(exerciseId, vb, palette.background, ops, emptyList(), emptyList(), emptyList(), description)
    }
}
