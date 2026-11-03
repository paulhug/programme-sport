package com.programmesport.visual

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.anatomy.PathCommand
import com.programmesport.anatomy.VectorPath
import kotlin.math.atan

/**
 * Isolated D35 candidate: gravity stays vertical; each foot is solved against an actual sloping plane.
 * No camera/body rotation, no flat-ground alias, no numerical prescription or animation.
 * The illustrative 8% slope is below D35's 10% limit; it is not a terrain measurement or a target.
 * Historical poses and FigureScene2027 are not changed.
 */
object D35DownhillWalk2027 : ExerciseMotion {
    override val exerciseId = "downhill_walk"
    override val nameFr = "Descente marchée sur pente modérée"
    override val viewFr = "Profil, verticale conservée"
    override val amplitudeJoint = Joint.KNEE
    override val trackedFr = "bassin"
    override val floorY = 930f
    override val phases = listOf(
        Phase(0f, "Départ", "Une descente régulière, non technique et connue."),
        Phase(1f, "Geste", "Petits pas contrôlés, avec la possibilité de s'arrêter."),
    )
    const val SLOPE = .08f
    private val slopeAngle = atan(SLOPE)
    private val sequence = listOf(0, 1, 1, 2)
    fun groundAt(x: Float) = floorY + SLOPE * x

    /** The packaged authored document records the actual joint angles and the named terrain, never a flat alias. */
    fun spec(): AuthoredSpec {
        fun degrees(a: Float) = a * 180f / Math.PI.toFloat()
        val frames = (0..2).map { i ->
            val p=poseAt(i)
            fun side(s: Near) = LimbSpec(
                hip=90f-degrees(p.thigh.getValue(s)), knee=degrees(p.shank.getValue(s)-p.thigh.getValue(s)),
                ankle=degrees(p.shank.getValue(s))-90f-degrees(p.foot.getValue(s)),
                shoulder=90f-degrees(p.upperArm.getValue(s)), elbow=degrees(p.upperArm.getValue(s)-p.forearm.getValue(s)))
            FrameSpec(near=side(Near.NEAR),far=side(Near.FAR),dx=p.hip.x-(if(i==0)0f else poseAt(i-1).hip.x))
        }
        return AuthoredSpec(exerciseId,"d35_downhill_terrain",frames,sequence,
            noteFr="Positions rédigées sur un terrain illustratif à 8 %, sous le plafond D35 de 10 %. " +
                "Le terrain de l'utilisateur n'est pas mesuré. Départ stable, petit pas contrôlé, respiration régulière, arrêt plus bas. " +
                "Aucune dose ni amplitude cible n'est déduite du dessin.",thumb=1)
    }

    /** Only this ID and its exact reviewed authored document can select the new terrain renderer. */
    fun build(declared: AuthoredSpec): AuthoredFigure {
        val expected=spec()
        require(declared == expected) { "D35 downhill authored document differs from the reviewed terrain/poses" }
        val poses=(0..2).map(::poseAt)
        val issues=AuthoredPose2027.limitViolations(declared).toMutableList()
        poses.forEachIndexed { i,p ->
            for(side in Near.entries) {
                val part=if(side==Near.NEAR)"near_foot" else "far_foot"
                val gap=AuthoredPose2027.outline(p,part).minOf { groundAt(it.x)-it.y }
                if(kotlin.math.abs(gap)>.01f) issues+=PoseIssue(i,"CONTACT_GAP","$part : écart au terrain incliné",true,kotlin.math.abs(gap))
            }
            val over=AuthoredPose2027.outline(p,"all").maxOf { it.y-groundAt(it.x) }
            if(over>.01f) issues+=PoseIssue(i,"PENETRATION","Le contour traverse le terrain incliné",true,over)
        }
        return AuthoredFigure(declared,poses,issues,null,solved=declared.frames)
    }

    private fun ankleAt(x: Float): Vec {
        val raw = AuthoredPose2027.fk(FrameSpec())
        val foot = raw.copy(foot = Near.entries.associateWith { slopeAngle })
        val a = foot.ankle(Near.NEAR)
        val below = AuthoredPose2027.outline(foot, "near_foot").maxOf {
            (it.y - a.y) - SLOPE * (it.x - a.x)
        }
        return Vec(x, groundAt(x) - below)
    }

    /** Three stills: stable start, one small step, stable stop further downhill. */
    fun poseAt(index: Int): Pose {
        require(index in 0..2)
        val xs = when (index) { 0 -> 0f to 20f; 1 -> 170f to 30f; else -> 200f to 220f }
        val center = (xs.first + xs.second) / 2f
        val hip = Vec(center, groundAt(center) - if (index == 1) 465f else 480f)
        val ankles = mapOf(Near.NEAR to ankleAt(xs.first), Near.FAR to ankleAt(xs.second))
        val legs = ankles.mapValues { (_, target) ->
            require((target - hip).length < Bones.THIGH + Bones.SHANK) { "Unreachable foot: $target" }
            IK.twoBone(hip, target, Bones.THIGH, Bones.SHANK, 1)
        }
        val arm = if (index == 1) 14f else 0f
        val base = AuthoredPose2027.fk(FrameSpec(
            near = LimbSpec(shoulder = -arm, elbow = 20f),
            far = LimbSpec(shoulder = arm, elbow = 20f),
        ), hip)
        return base.copy(
            thigh = legs.mapValues { it.value.first }, shank = legs.mapValues { it.value.second },
            foot = Near.entries.associateWith { slopeAngle },
        )
    }

    override fun sagittal(phase: Float) = poseAt(if (phase < .5f) 0 else 1)
    override fun pose(phase: Float) = sagittal(phase)
    override fun tracked(pose: Pose) = pose.hip

    fun scene(visual: ExerciseVisual2027, painter: FigurePainter, theme: AnatomyTheme, step: Int, thumbnail: Boolean): ExerciseScene {
        val index = if (thumbnail) 1 else sequence[step.coerceIn(sequence.indices)]
        val pose = poseAt(index)
        val c = Equipment2027.colors(theme)
        val palette = AnatomyPalette2027.of(theme)
        val ops = mutableListOf<DrawOp>()
        val l = -320f; val r = 590f
        val ground = VectorPath.of(listOf(
            PathCommand.MoveTo(l, groundAt(l)), PathCommand.LineTo(r, groundAt(r)),
            PathCommand.LineTo(r, 1040f), PathCommand.LineTo(l, 1040f), PathCommand.Close,
        ))
        ops += DrawOp.FillPath(ground, Fill.Solid(c.mat))
        val top = VectorPath.of(listOf(PathCommand.MoveTo(l, groundAt(l)), PathCommand.LineTo(r, groundAt(r))))
        ops += DrawOp.StrokePath(top, c.ink, 4f, 1f)
        // Only the integrated anatomy catalogue supplies the color roles.
        val emphasis = painter.resolve(visual.emphasis(exerciseId))
        painter.paint(pose, emphasis, FigureStyle(), ops)
        val bodyTop = (0..2).minOf { i -> AuthoredPose2027.outline(poseAt(i), "all").minOf { it.y } } - 35f
        val bottom = 1040f
        val h = bottom-bodyTop
        val width = maxOf(r-l, if (thumbnail) h else h*4f/3f)
        val height = if (thumbnail) width else width*3f/4f
        val box = Bounds((l+r-width)/2f,bottom-height,(l+r+width)/2f,bottom)
        return ExerciseScene(exerciseId, box, palette.background, ops, emptyList(), emptyList(), emptyList(),
            "$nameFr, vue de profil. Le tronc reste vertical ; les pieds suivent le sol incliné. " +
                "Schéma de terrain illustratif, sans mesure du terrain réel. " +
                "Les consignes écrites décrivent la pente autorisée, la respiration et l'arrêt. " +
                "Illustration synthétique rédigée et relue visuellement ; elle n'est pas validée par un professionnel.")
    }
}
