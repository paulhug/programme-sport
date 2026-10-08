package com.programmesport.visual

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomyTaxonomy
import com.programmesport.anatomy.Argb
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.anatomy.HighlightRole
import com.programmesport.anatomy.StructureId
import com.programmesport.anatomy.Tone
import com.programmesport.anatomy.VectorPath
import kotlin.math.max

/** Rôle visuel d'un muscle dans l'illustration (rôle + intensité 0–1). */
data class MuscleEmphasis(val role: HighlightRole, val intensity: Float)

/** Comment dessiner une posture : pleine (phase mise en avant) ou fantôme (phase de départ, intermédiaire). */
data class FigureStyle(val alpha: Float = 1f, val ghost: Boolean = false, val fibers: Boolean = true, val muscleOverlay: Boolean = true)

/**
 * Dessine le personnage de profil en opérations neutres (mêmes types que l'atlas 2027, donc même
 * rendu Compose/SVG). Ordre de profondeur : bras lointain, jambe lointaine, tronc, cou, tête, jambe
 * proche, bras proche ; les membres lointains sont assombris (lumière et profondeur).
 */
class FigurePainter(private val taxonomy: AnatomyTaxonomy, private val palette: AnatomyPalette2027) {

    /** Structures réellement dessinées de profil (pour la légende « non visible de profil »). */
    val drawn: Set<String> = (ProfileBody.TORSO_BANDS + ProfileBody.THIGH_BANDS + ProfileBody.SHANK_BANDS + ProfileBody.UPPER_ARM_BANDS +
        ProfileBody.FOREARM_BANDS + ProfileBody.NECK_BANDS).map { it.structure }.toSet()

    /** Développe les groupes (quadriceps → droit fémoral, vaste latéral…) ; le rôle le plus fort l'emporte. */
    fun resolve(muscles: Map<StructureId, MuscleEmphasis>): Map<String, MuscleEmphasis> {
        val out = linkedMapOf<String, MuscleEmphasis>()
        fun put(id: String, e: MuscleEmphasis) {
            val cur = out[id]
            if (cur == null || e.role < cur.role || (e.role == cur.role && e.intensity > cur.intensity)) out[id] = e
        }
        muscles.forEach { (id, e) ->
            put(id.value, e)
            fun expand(s: StructureId) { taxonomy.parts(s).forEach { p -> put(p.id.value, e); expand(p.id) } }
            expand(id)
        }
        return out
    }

    /** `beforeNearArm` : appelé juste avant le bras proche (disque de barre proche, par exemple). */
    fun paint(pose: Pose, emphasis: Map<String, MuscleEmphasis>, style: FigureStyle, ops: MutableList<DrawOp>, beforeNearArm: () -> Unit = {}) {
        val f = pose.facing
        fun limb(origin: Vec, angle: Float, len: Float, profile: RadiusProfile, bands: List<Band>, far: Boolean) =
            segment(SegmentFrame(origin, angle, len, profile, f), bands, emphasis, style, far, ops)

        fun arm(s: Near) {
            val far = s == Near.FAR
            limb(pose.shoulder, pose.upperArm.getValue(s), pose.upperArmLength(s), ProfileBody.UPPER_ARM, ProfileBody.UPPER_ARM_BANDS, far)
            limb(pose.elbow(s), pose.forearm.getValue(s), Bones.FOREARM, ProfileBody.FOREARM, ProfileBody.FOREARM_BANDS, far)
            hand(pose, s, style, far, ops)
        }

        fun leg(s: Near) {
            val far = s == Near.FAR
            limb(pose.hip, pose.thigh.getValue(s), Bones.THIGH, ProfileBody.THIGH, ProfileBody.THIGH_BANDS, far)
            limb(pose.knee(s), pose.shank.getValue(s), Bones.SHANK, ProfileBody.SHANK, ProfileBody.SHANK_BANDS, far)
            foot(pose, s, style, far, ops)
        }

        arm(Near.FAR)
        leg(Near.FAR)
        segment(SegmentFrame(pose.hip, pose.trunk, Bones.TRUNK, ProfileBody.TORSO, -f), ProfileBody.TORSO_BANDS, emphasis, style, false, ops)
        segment(SegmentFrame(pose.neckBase, pose.neck, Bones.NECK, ProfileBody.NECK, -f), ProfileBody.NECK_BANDS, emphasis, style, false, ops)
        head(pose, style, ops)
        leg(Near.NEAR)
        beforeNearArm()
        arm(Near.NEAR)
    }

    private fun tone(base: Tone, far: Boolean, style: FigureStyle): Tone {
        var t = base
        if (far) t = t.mix(Tone(palette.deep, palette.deep, palette.deep), 0.28f)
        return t
    }

    /**
     * Modelé cylindrique commun au segment : lumière en haut à gauche, ombre du côté opposé, le long
     * de la normale à l'os. Toutes les bandes du segment le partagent : un membre se lit comme UN
     * volume au relief musculaire, pas comme des tubes juxtaposés.
     */
    private fun cylinder(frame: SegmentFrame, t: Tone): Fill.Linear {
        val mid = frame.at(0.5f, 0f)
        val a = frame.at(0.5f, 1f); val b = frame.at(0.5f, -1f)
        val light = Vec(-0.6f, -0.8f)
        val (lit, dark) = if ((a - mid).x * light.x + (a - mid).y * light.y >= 0) a to b else b to a
        return Fill.Linear(lit.x, lit.y, dark.x, dark.y, listOf(0f to t.light, 0.42f to t.base, 1f to t.shadow), listOf(1f, 1f, 1f))
    }

    private fun segment(frame: SegmentFrame, bands: List<Band>, emphasis: Map<String, MuscleEmphasis>, style: FigureStyle, far: Boolean, ops: MutableList<DrawOp>) {
        val outline = Smooth.closed(frame.outline())
        // Sous-couche : volume neutre du segment, puis contour fin (silhouette lisible sur tout fond).
        ops += DrawOp.FillPath(outline, cylinder(frame, tone(palette.muscle, far, style).mix(Tone(palette.deep, palette.deep, palette.deep), 0.12f)), style.alpha)
        if (!style.muscleOverlay) {
            ops += DrawOp.StrokePath(outline, palette.edge, 1.1f, 0.5f * style.alpha)
            return
        }
        bands.forEach { band ->
            val path = Smooth.closed(frame.band(band))
            val e = emphasis[band.structure]
            val neutral = when {
                band.tendon -> palette.tendon
                else -> palette.muscle
            }
            val shown = if (e != null && !style.ghost) neutral.mix(palette.roles.getValue(e.role), 0.35f + 0.65f * e.intensity) else neutral
            val t = tone(shown, far, style)
            if (e != null && !style.ghost && !far && e.role <= HighlightRole.SECONDARY) {
                ops += DrawOp.Glow(path, palette.roles.getValue(e.role).base, 6f, 0.4f * e.intensity * style.alpha)
            }
            ops += DrawOp.FillPath(path, cylinder(frame, t), style.alpha)
            if (!style.ghost) {
                ops += DrawOp.StrokePath(path, palette.edge, 2.2f, 0.7f * palette.edgeAlpha * style.alpha * (if (band.tendon) 0.4f else 1f), clip = path)
                ops += DrawOp.StrokePath(path, palette.deep, 0.6f, 0.55f * style.alpha)
            }
            if (style.fibers && !style.ghost && band.fibers > 0) {
                Smooth.lines(frame.fibers(band))?.let {
                    val col = if (e != null && !far) palette.roles.getValue(e.role).shadow else palette.fiber
                    ops += DrawOp.StrokePath(it, col, 0.6f, palette.fiberAlpha * (if (e != null) 1.4f else 1f) * style.alpha, clip = path)
                }
            }
        }
        ops += DrawOp.StrokePath(outline, palette.edge, 1.0f, 0.55f * style.alpha)
    }

    private fun skin(path: VectorPath, far: Boolean, style: FigureStyle, ops: MutableList<DrawOp>) {
        ops += DrawOp.FillPath(path, radial(path, tone(palette.skin, far, style)), style.alpha)
        if (!style.ghost) ops += DrawOp.StrokePath(path, palette.edge, 2.4f, palette.edgeAlpha * 0.8f * style.alpha, clip = path)
        ops += DrawOp.StrokePath(path, palette.edge, 1.0f, 0.55f * style.alpha)
    }

    private fun head(pose: Pose, style: FigureStyle, ops: MutableList<DrawOp>) {
        val up = Vec.dir(pose.head)
        val front = up.rot(deg(90f) * pose.facing)
        val pts = ProfileBody.map(ProfileBody.HEAD, pose.headPivot, front, up)
        skin(Smooth.closed(pts), false, style, ops)
        val ear = Smooth.closed(ProfileBody.map(ProfileBody.EAR, pose.headPivot, front, up))
        ops += DrawOp.FillPath(ear, Fill.Solid(palette.skin.shadow), 0.7f * style.alpha)
    }

    private fun foot(pose: Pose, s: Near, style: FigureStyle, far: Boolean, ops: MutableList<DrawOp>) {
        val axis = Vec.dir(pose.foot.getValue(s))
        val down = axis.rot(deg(90f) * pose.facing)
        skin(Smooth.closed(ProfileBody.map(if (pose.tucked) ProfileBody.FOOT_TUCKED else ProfileBody.FOOT, pose.ankle(s), axis, down)), far, style, ops)
    }

    private fun hand(pose: Pose, s: Near, style: FigureStyle, far: Boolean, ops: MutableList<DrawOp>) {
        val axis = Vec.dir(pose.hand.getValue(s))
        val down = axis.rot(deg(90f) * pose.facing)
        val shape = if (pose.grip == Pose.Grip.FIST) ProfileBody.FIST else ProfileBody.FLAT
        skin(Smooth.closed(ProfileBody.map(shape, pose.wrist(s), axis, down)), far, style, ops)
    }

    private fun radial(path: VectorPath, t: Tone): Fill.Radial {
        val b = path.bounds
        return Fill.Radial(b.center.x - 0.08f * b.width, b.top + 0.3f * b.height, max(b.width, b.height) * 0.8f,
            listOf(0f to t.light, 0.55f to t.base, 1f to t.shadow))
    }

    companion object {
        fun argb(hex: Long) = Argb.rgb(hex)
    }
}
