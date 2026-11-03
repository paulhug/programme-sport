package com.programmesport.visual

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.anatomy.HighlightRole
import com.programmesport.anatomy.PathCommand
import com.programmesport.anatomy.VectorPath
import kotlin.math.cos
import kotlin.math.sin

/**
 * This new D35 ID alone uses an elevated orthographic camera. A frontal projection collapses every
 * seated leg on the same screen line, misleadingly implying a complete split. The authored Body3 is
 * unchanged: only the observer moves; the mat and body share the same projection.
 */
object D35AdductorSketch2027 {
    const val ID = "adductor_straddle_stretch"
    private const val CAMERA_DEGREES = 32f

    fun camera(body: Body3, degrees: Float = CAMERA_DEGREES): Body3 {
        val a = deg(degrees); val c = cos(a); val s = sin(a)
        fun direction(v: V3) = V3(v.x, c * v.y + s * v.z, -s * v.y + c * v.z)
        fun point(v: V3) = direction(v - V3(0f, AuthoredPose2027.FLOOR_Y, 0f)) + V3(0f, AuthoredPose2027.FLOOR_Y, 0f)
        fun points(v: Map<Near, V3>) = v.mapValues { point(it.value) }
        fun directions(v: Map<Near, V3>) = v.mapValues { direction(it.value) }
        return body.copy(pelvis = point(body.pelvis), neckBase = point(body.neckBase), headPivot = point(body.headPivot),
            headUp = direction(body.headUp), up = direction(body.up), left = direction(body.left),
            forward = direction(body.forward), chestLeft = direction(body.chestLeft),
            hip = points(body.hip), knee = points(body.knee), ankle = points(body.ankle),
            shoulder = points(body.shoulder), elbow = points(body.elbow), wrist = points(body.wrist),
            handX = directions(body.handX), handZ = directions(body.handZ))
    }

    private fun groundPoint(x: Float, z: Float, degrees: Float): Vec = Vec(x,
        AuthoredPose2027.FLOOR_Y + sin(deg(degrees)) * z)

    fun scene(visual: ExerciseVisual2027, painter: FigurePainter, figure: AuthoredFigure,
              nameFr: String, theme: AnatomyTheme, step: Int, thumbnail: Boolean,
              cameraDegrees: Float = CAMERA_DEGREES): ExerciseScene {
        require(figure.spec.id == ID && figure.bodies.isNotEmpty())
        val index = if (thumbnail) figure.spec.thumb ?: 1 else figure.spec.sequence?.getOrNull(step) ?: step
        val p = FrontRig2027.project(camera(figure.bodies[index], cameraDegrees), FigureView.FRONT)
        val c = Equipment2027.colors(theme)
        val palette = AnatomyPalette2027.of(theme)
        val ops = mutableListOf<DrawOp>()
        val corners = listOf(groundPoint(-450f, -90f, cameraDegrees), groundPoint(450f, -90f, cameraDegrees),
            groundPoint(450f, 550f, cameraDegrees), groundPoint(-450f, 550f, cameraDegrees))
        val mat = VectorPath.of(listOf(PathCommand.MoveTo(corners.first().x, corners.first().y)) +
            corners.drop(1).map { PathCommand.LineTo(it.x, it.y) } + PathCommand.Close)
        ops += DrawOp.FillPath(mat, Fill.Solid(c.mat), .65f)
        ops += DrawOp.StrokePath(mat, c.floor, 2f, .8f)
        val emphasis = visual.emphasis(ID).filterValues { !thumbnail || it.role == HighlightRole.PRIMARY }
        FrontRig2027.paint(painter, p, painter.resolve(emphasis), FigureStyle(), ops)
        val paths = ops.mapNotNull { when (it) {
            is DrawOp.FillPath -> it.path.bounds
            is DrawOp.StrokePath -> it.path.bounds
            else -> null
        } }
        val left = paths.minOf { it.left } - 35f; val right = paths.maxOf { it.right } + 35f
        val top = paths.minOf { it.top } - 35f; val bottom = paths.maxOf { it.bottom } + 35f
        val w = right-left; val h = bottom-top
        val box = if (thumbnail) {
            val side = maxOf(w,h); Bounds((left+right-side)/2f, bottom-side, (left+right+side)/2f, bottom)
        } else {
            val width = maxOf(w,h*4f/3f); val height = width*3f/4f
            Bounds((left+right-width)/2f, bottom-height, (left+right+width)/2f, bottom)
        }
        return ExerciseScene(ID, box, palette.background, ops, emptyList(), emptyList(), emptyList(),
            "$nameFr, vue de trois quarts depuis le haut. Les deux jambes sont écartées et tendues dans une amplitude illustrative. " +
                "Le bassin s'incline légèrement, sans pression des mains sur les genoux. " +
                "La respiration et l'arrêt restent décrits par les consignes écrites. " +
                "Illustration synthétique rédigée et relue visuellement ; elle n'est pas validée par un professionnel.")
    }
}
