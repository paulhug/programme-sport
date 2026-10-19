package com.programmesport.visual

import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import java.io.File
import kotlin.math.atan2

/**
 * Aperçus et mesures des guides (L-CL-23), sans Android :
 *   tools/v2/harness.sh run com.programmesport.visual.GuidePreviews <sortie> [id…]
 * Écrit `<id>/step-<i>.svg` pour chaque étape, dans l'ordre du geste (sans fantôme, sans repère), `fault-<faute>.svg`
 * (posture fautive de chaque erreur, à son étape) et `3d-<vue>-<i>.svg` (prototype 3D, face et trois quarts) ; largeur
 * `PREVIEW_WIDTH` (640 par défaut). Puis affiche, phase par phase, les mesures qui décident de la justesse du geste (hanche / genou, genou / barre, tête, menton / barre, barre /
 * C7). Puis : node tools/v2/render_svgs.js <sortie>. Les mesures ne valident rien : la revue visuelle décide.
 */
object GuidePreviews {
    private fun d(v: Float) = Math.toDegrees(v.toDouble()).toFloat()

    @JvmStatic fun main(args: Array<String>) {
        val out = File(args[0]).apply { mkdirs() }
        val wanted = args.drop(1).toSet()
        val a = AnatomyV2.default
        val visual = ExerciseVisual2027(a.taxonomy, a.exercises)
        val width = System.getenv("PREVIEW_WIDTH")?.toIntOrNull() ?: 640
        val guides = com.programmesport.visual.guide.GuideVisual2027(a.taxonomy, a.exercises)
        ExerciseMotions.ALL.filter { wanted.isEmpty() || it.exerciseId in wanted }.forEach { m ->
            val dir = File(out, m.exerciseId).apply { mkdirs() }
            println("== ${m.exerciseId}")
            fun write(name: String, scene: ExerciseScene) {
                val h = (width * scene.viewBox.height / scene.viewBox.width).toInt().coerceIn(width * 3 / 8, width * 3 / 2)
                File(dir, "$name.svg").writeText(AnatomySvg2027.ops(listOf(scene.ops), listOf(0f to 0f), scene.viewBox, scene.background, width, h, m.exerciseId))
            }
            // Erreurs : posture fautive en rouge sur la posture juste, à l'étape où l'explorateur la montre.
            com.programmesport.visual.guide.Guides.of(m.exerciseId)?.let { g ->
                val tl = com.programmesport.visual.explorer.RepTimeline.of(g)
                g.errors.filter { it.fault != null }.forEach { e ->
                    val at = tl.at(tl.momentOf(e.stages, e.moment)!!).rigPhase
                    val m3 = com.programmesport.visual.rig3d.Motions3D.of(m.exerciseId)
                    val f3 = m3?.faults?.firstOrNull { it.sagittal == e.fault }?.let { m3.frame(at, it).pose }
                    val wrong = m.faultPose(e.fault!!, at)!!; val right = m.pose(at)
                    println(String.format(java.util.Locale.ROOT, "  erreur %s montrée à la phase %.2f : coude 3D %.1f°, barre déplacée de %.1f", e.fault, at,
                        f3?.let { com.programmesport.visual.rig3d.Angles3.elbow(it, com.programmesport.visual.rig3d.Side.RIGHT) } ?: Float.NaN,
                        ((m.faultTracked(e.fault!!, at) ?: m.tracked(wrong)) - m.tracked(right)).length))
                    write("fault-${e.fault!!.name.lowercase()}", guides.render(g, m, AnatomyTheme.LIGHT, com.programmesport.visual.guide.GuideView(at = at,
                        ghostStart = false, markers = false, alignment = false, trajectory = false, fault = e.fault)).scene)
                }
            }
            // 3D (prototype de la fiche) : face et trois quarts, à chaque étape, dans l'ordre du geste.
            com.programmesport.visual.rig3d.Motions3D.of(m.exerciseId)?.let { m3 ->
                val fig = com.programmesport.visual.rig3d.Figure3D(AnatomyTheme.LIGHT)
                m.phases.forEachIndexed { i, ph ->
                    listOf(com.programmesport.visual.rig3d.NamedView.FRONT, com.programmesport.visual.rig3d.NamedView.THREE_QUARTER).forEach { v ->
                        File(dir, "3d-${v.name.lowercase()}-$i.svg").writeText(com.programmesport.visual.rig3d.Rig3DPreviews.svg(
                            fig.render(m3, ph.at, v.view, com.programmesport.visual.rig3d.Figure3D.Options(ghost = 0f)), width / 2, AnatomyTheme.LIGHT))
                    }
                }
            }
            // Étapes dans l'ordre du geste (le soulevé de terre part du sol), numérotées.
            m.phases.forEachIndexed { i, ph ->
                write("step-$i", visual.render(m, AnatomyTheme.LIGHT, VisualOptions(focusPhase = ph.at, ghostPhases = emptyList(), trajectory = false, amplitude = false, joints = false)))
            }
            m.phases.sortedBy { it.at }.forEach { ph ->
                val p = m.pose(ph.at)
                val knee = p.knee(Near.NEAR); val hip = p.hip
                val bar = m.landmark(com.programmesport.visual.guide.Anchor.BAR, p, ph.at) ?: m.tracked(p)
                val f3 = com.programmesport.visual.rig3d.Motions3D.of(m.exerciseId)?.frame(ph.at)?.pose
                val elbow3 = f3?.let { com.programmesport.visual.rig3d.Angles3.elbow(it, com.programmesport.visual.rig3d.Side.RIGHT) } ?: Float.NaN
                val knee3 = f3?.let { com.programmesport.visual.rig3d.Angles3.knee(it, com.programmesport.visual.rig3d.Side.RIGHT) } ?: Float.NaN
                val c7 = p.neckBase
                val headFromVertical = d(p.head) + 90f
                val neckFromTrunk = d(p.neck - p.trunk)
                val elbow = p.elbow(Near.NEAR)
                // Menton : devant et sous le pivot de la tête, dans son repère.
                val up = Vec.dir(p.head); val front = up.rot(deg(90f) * p.facing)
                val chin = p.headPivot + front * 34f + up * 4f
                val shin = (knee - p.ankle(Near.NEAR)).let { d(atan2(it.x, -it.y)) }
                println(String.format(java.util.Locale.ROOT,
                    "  %4.2f %-22s tronc %6.1f° tête/vert %6.1f° cou/tronc %6.1f° | hanche-genou %6.1f | genou-barre x %6.1f | tibia %5.1f° | barre-C7 y %6.1f x %6.1f | menton-barre y %6.1f | coude-épaule x %6.1f | coude 3D %5.1f° genou 3D %5.1f°",
                    ph.at, ph.labelFr, d(p.trunk) + 90f, headFromVertical, neckFromTrunk, knee.y - hip.y, knee.x - bar.x, shin,
                    bar.y - c7.y, bar.x - c7.x, bar.y - chin.y, elbow.x - p.shoulder.x, elbow3, knee3))
                f3?.arm(com.programmesport.visual.rig3d.Side.RIGHT)?.let { arm ->
                    val f = arm.wrist - arm.elbow
                    println(String.format(java.util.Locale.ROOT, "       3D : avant-bras vu de face %.1f° (> 0 main à l'extérieur), coude %.1f devant l'épaule, %.1f sous l'épaule, %.1f à l'extérieur de la main",
                        d(atan2(f.z, -f.y)), arm.elbow.x - arm.shoulder.x, arm.elbow.y - arm.shoulder.y, arm.elbow.z - arm.wrist.z))
                }
            }
            if (m === BackSquat) {
                // Barre posée sur le dos : distance du centre de la barre au contour arrière du tronc, moins le rayon de la barre.
                val p = m.pose(0f); val bar = m.tracked(p)
                fun dot(a: Vec, b: Vec) = a.x * b.x + a.y * b.y
                val rel = (bar - p.hip).let { Vec(dot(it, Vec.dir(p.trunk).rot(deg(90f) * p.facing)), dot(it, Vec.dir(p.trunk))) }
                val gap = -rel.x - ProfileBody.TORSO.back(rel.y / Bones.TRUNK) - Equipment2027.BAR_R
                println(String.format(java.util.Locale.ROOT, "  barre : %.1f le long du tronc (C7 %.1f), écart au dos %.1f", rel.y, Bones.NECK_BASE.y, gap))
            }
            if (m === PullUp) {
                // Dégagement tête–barre (la barre traverse toute la largeur : un recouvrement de profil est une collision).
                val painter = FigurePainter(a.taxonomy, com.programmesport.anatomy.AnatomyPalette2027.of(AnatomyTheme.LIGHT))
                val bar = m.landmark(com.programmesport.visual.guide.Anchor.BAR, m.pose(0f), 0f)!!
                fun clearance(p: Pose): Float {
                    val ops = mutableListOf<com.programmesport.anatomy.DrawOp>()
                    painter.paint(p, emptyMap(), FigureStyle(fibers = false), ops, parts = setOf(BodyPart.HEAD))
                    val pts = ops.mapNotNull { (it as? com.programmesport.anatomy.DrawOp.FillPath)?.path }.flatMap { path -> path.commands.flatMap { c -> when (c) {
                        is com.programmesport.anatomy.PathCommand.MoveTo -> listOf(Vec(c.x, c.y))
                        is com.programmesport.anatomy.PathCommand.LineTo -> listOf(Vec(c.x, c.y))
                        is com.programmesport.anatomy.PathCommand.CubicTo -> listOf(Vec(c.x, c.y))
                        else -> emptyList()
                    } } }
                    return pts.minOf { (it - bar).length } - 10f
                }
                val parts = m.phases.map { "${it.labelFr} ${String.format(java.util.Locale.ROOT, "%.1f", clearance(m.pose(it.at)))}" } +
                    com.programmesport.visual.guide.Guides.of(m.exerciseId)!!.let { g -> val tl = com.programmesport.visual.explorer.RepTimeline.of(g)
                        g.errors.filter { it.fault != null }.map { e -> val at = tl.at(tl.momentOf(e.stages, e.moment)!!).rigPhase
                            "${e.fault} ${String.format(java.util.Locale.ROOT, "%.1f", clearance(m.faultPose(e.fault!!, at)!!))}" } }
                println("  dégagement tête–barre (unités, < 0 = collision) : " + parts.joinToString(" ; "))
                val (worstAt, worst) = (0..80).map { it / 80f }.map { t -> t to clearance(m.pose(t)) }.minBy { it.second }
                println(String.format(java.util.Locale.ROOT, "  sur toute la répétition : %.1f au plus près, à la phase %.3f", worst, worstAt))
            }
            // Raccourci perspectif le plus fort du bras proche sur tout le geste (le dessin le borne à 0,15 de l'os).
            val (at, scale) = (0..40).map { it / 40f }.map { t -> t to m.pose(t).let { (it.elbow(Near.NEAR) - it.shoulder).length / Bones.UPPER_ARM } }.minBy { it.second }
            println(String.format(java.util.Locale.ROOT, "  bras proche le plus raccourci : %.2f de l'os à %.3f", scale, at))
        }
    }
}
