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

/** Parties du personnage, pour ne dessiner que ce qui change (posture fautive). */
enum class BodyPart { TRUNK, HEAD, NEAR_ARM, FAR_ARM, NEAR_LEG, FAR_LEG }

/** Rôle visuel d'un muscle dans l'illustration (rôle + intensité 0–1). */
data class MuscleEmphasis(val role: HighlightRole, val intensity: Float)

/** Comment dessiner une posture : pleine (phase mise en avant) ou fantôme (phase de départ, intermédiaire). */
data class FigureStyle(
    val alpha: Float = 1f, val ghost: Boolean = false, val fibers: Boolean = true, val muscleOverlay: Boolean = true,
    /** Teinte d'une posture à comparer (faute en rouge) : volumes teintés, contour net de cette couleur. */
    val tint: Argb? = null,
    /** Contours intérieurs découpés (modelé fin) ; coupés pour un rendu léger (prototype, vignette, appareil modeste). */
    val innerEdges: Boolean = true,
)

/**
 * Dessine le personnage de profil en opérations neutres (mêmes types que l'atlas 2027, donc même
 * rendu Compose/SVG). Ordre de profondeur : bras lointain, jambe lointaine, tronc, cou, tête, jambe
 * proche, bras proche (bras proche puis jambe proche, mains entre les genoux) ; les membres lointains sont assombris
 * (lumière et profondeur).
 */
class FigurePainter(private val taxonomy: AnatomyTaxonomy, private val palette: AnatomyPalette2027) {

    /**
     * Bandes musculaires du membre proche et du tronc effectivement peintes (posture pleine) : zones de
     * toucher d'un muscle sur la vue de profil. Remplies par [paint], dans l'ordre de dessin.
     */
    val touchBands = mutableListOf<Pair<String, List<Vec>>>()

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

    /**
     * `beforeNearArm` : appelé juste avant le bras proche (disque de barre proche, par exemple) ; mains entre les genoux
     * ([Pose.armsInside]), après la jambe proche.
     */
    fun paint(pose: Pose, emphasis: Map<String, MuscleEmphasis>, style: FigureStyle, ops: MutableList<DrawOp>,
              parts: Set<BodyPart> = BodyPart.entries.toSet(), beforeNearArm: () -> Unit = {}) {
        val f = pose.facing
        fun limb(origin: Vec, angle: Float, len: Float, profile: RadiusProfile, bands: List<Band>, far: Boolean) =
            segment(SegmentFrame(origin, angle, len, profile, f), bands, emphasis, style, far, ops)

        fun arm(s: Near) = arm(pose, s, emphasis, style, ops)

        fun leg(s: Near) {
            val far = s == Near.FAR
            segment(SegmentFrame(pose.hipOf(s), pose.thigh.getValue(s), pose.thighLength(s), ProfileBody.THIGH, f), ProfileBody.THIGH_BANDS, emphasis, style, far, ops, open = -0.08f..1.1f)
            // Pied sous la jambe (même raison), puis la malléole externe par-dessus.
            foot(pose, s, style, far, ops)
            val shank = SegmentFrame(pose.knee(s), pose.shank.getValue(s), pose.shankLength(s), ProfileBody.SHANK, f)
            segment(shank, ProfileBody.SHANK_BANDS, emphasis, style, far, ops, open = 0.02f..1.03f)
            malleolus(shank, style, far, ops)
        }

        if (BodyPart.FAR_ARM in parts) arm(Near.FAR)
        if (BodyPart.FAR_LEG in parts) leg(Near.FAR)
        if (BodyPart.TRUNK in parts) segment(SegmentFrame(pose.hip, pose.trunk, Bones.TRUNK, ProfileBody.TORSO, -f), ProfileBody.TORSO_BANDS, emphasis, style, false, ops)
        if (BodyPart.HEAD in parts) {
            segment(SegmentFrame(pose.neckBase, pose.neck, Bones.NECK, ProfileBody.NECK, -f), ProfileBody.NECK_BANDS, emphasis, style, false, ops)
            head(pose, style, ops)
        }
        if (pose.armsInside) {
            // Mains entre les genoux : le bras proche passe derrière la jambe proche ; le matériel proche (disque) reste devant.
            if (BodyPart.NEAR_ARM in parts) arm(Near.NEAR)
            if (BodyPart.NEAR_LEG in parts) leg(Near.NEAR)
            beforeNearArm()
            return
        }
        if (BodyPart.NEAR_LEG in parts) leg(Near.NEAR)
        beforeNearArm()
        if (BodyPart.NEAR_ARM in parts) arm(Near.NEAR)
    }

    private fun arm(pose: Pose, s: Near, emphasis: Map<String, MuscleEmphasis>, style: FigureStyle, ops: MutableList<DrawOp>) {
        val far = s == Near.FAR
        val f = pose.facing
        segment(SegmentFrame(pose.shoulderOf(s), pose.upperArm.getValue(s), pose.upperArmLength(s), ProfileBody.UPPER_ARM, f), ProfileBody.UPPER_ARM_BANDS, emphasis, style, far, ops)
        // Main sous l'avant-bras : le bout arrondi du radius couvre sa base (pas de « manchette »).
        hand(pose, s, style, far, ops)
        segment(SegmentFrame(pose.elbow(s), pose.forearm.getValue(s), pose.forearmLength(s), ProfileBody.FOREARM, f), ProfileBody.FOREARM_BANDS, emphasis, style, far, ops, open = 0.02f..1.02f)
    }

    /** Bras proche seul (gros plan de la prise, du poignet) : rien du tronc ne passe derrière. */
    fun paintNearArm(pose: Pose, style: FigureStyle, ops: MutableList<DrawOp>, emphasis: Map<String, MuscleEmphasis> = emptyMap()) = arm(pose, Near.NEAR, emphasis, style, ops)

    private fun tone(base: Tone, far: Boolean, style: FigureStyle): Tone {
        var t = base
        if (far) t = t.mix(Tone(palette.deep, palette.deep, palette.deep), 0.28f)
        style.tint?.let { t = t.mix(Tone(it, it, it), 0.45f) }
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

    /**
     * `open` : les bouts du segment recouvrent une articulation (genou, coude) ou une extrémité (pied,
     * main) ; seuls les bords latéraux sont tracés entre ces `t`, et les bouts se fondent dans ce
     * qu'ils recouvrent au lieu d'y dessiner un rebord (« genouillère », « manchette »).
     */
    private fun segment(frame: SegmentFrame, bands: List<Band>, emphasis: Map<String, MuscleEmphasis>, style: FigureStyle, far: Boolean, ops: MutableList<DrawOp>, open: ClosedFloatingPointRange<Float>? = null) {
        val outline = Smooth.closed(frame.outline())
        val contour = open?.let { Smooth.lines(frame.sides(it.start, it.endInclusive)) } ?: outline
        // Sous-couche : volume neutre du segment, puis contour fin (silhouette lisible sur tout fond).
        ops += DrawOp.FillPath(outline, cylinder(frame, tone(palette.muscle, far, style).mix(Tone(palette.deep, palette.deep, palette.deep), 0.12f)), style.alpha)
        if (!style.muscleOverlay) {
            ops += DrawOp.StrokePath(contour, edge(style), if (style.tint != null) 1.6f else 1.1f, contourAlpha(style, 0.5f))
            return
        }
        bands.forEach { band ->
            val bandPts = frame.band(band)
            val path = Smooth.closed(bandPts)
            if (!style.ghost && !far && style.tint == null) touchBands += band.structure to bandPts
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
            if (!style.ghost && style.innerEdges) {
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
        ops += DrawOp.StrokePath(contour, edge(style), if (style.tint != null) 1.6f else 1.0f, contourAlpha(style, 0.55f))
    }

    private fun skin(path: VectorPath, far: Boolean, style: FigureStyle, ops: MutableList<DrawOp>, details: List<List<Vec>> = emptyList()) {
        ops += DrawOp.FillPath(path, radial(path, tone(palette.skin, far, style)), style.alpha)
        if (!style.ghost && style.innerEdges) ops += DrawOp.StrokePath(path, palette.edge, 2.4f, palette.edgeAlpha * 0.8f * style.alpha, clip = path)
        if (!style.ghost && details.isNotEmpty()) Smooth.lines(details)?.let { ops += DrawOp.StrokePath(it, palette.edge, 0.8f, 0.42f * style.alpha, clip = path) }
        ops += DrawOp.StrokePath(path, edge(style), if (style.tint != null) 1.6f else 1.0f, contourAlpha(style, 0.55f))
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
        val (shape, details) = if (pose.tucked) ProfileBody.FOOT_TUCKED to ProfileBody.FOOT_TUCKED_DETAILS else ProfileBody.FOOT to ProfileBody.FOOT_DETAILS
        val at = pose.ankle(s)
        skin(Smooth.closed(ProfileBody.map(shape, at, axis, down)), far, style, ops, details.map { ProfileBody.map(it, at, axis, down) })
    }

    private fun malleolus(frame: SegmentFrame, style: FigureStyle, far: Boolean, ops: MutableList<DrawOp>) {
        if (style.ghost) return
        val (t, u, r) = ProfileBody.MALLEOLUS
        val c = frame.at(t, u)
        val along = (frame.at(t + 0.1f, u) - c).let { it * (1f / it.length) }
        val across = along.rot(deg(90f))
        val pts = (0..16).map { i -> val a = (2 * Math.PI * i / 16).toFloat(); c + across * (kotlin.math.cos(a) * r.x) + along * (kotlin.math.sin(a) * r.y) }
        // Relief doux : reflet sur le dessus, ombre portée sous la saillie (pas de contour fermé).
        ops += DrawOp.FillPath(Smooth.closed(pts), Fill.Solid(tone(palette.skin, far, style).light), 0.4f * style.alpha)
        Smooth.lines(listOf(pts.subList(1, 8)))?.let { ops += DrawOp.StrokePath(it, palette.edge, 1f, 0.3f * style.alpha) }
    }

    private fun hand(pose: Pose, s: Near, style: FigureStyle, far: Boolean, ops: MutableList<DrawOp>) {
        val axis = Vec.dir(pose.hand.getValue(s))
        // Supination : le poing est retourné autour de son axe (pouce et jointures de l'autre côté de la barre).
        val down = axis.rot(deg(90f) * pose.facing * (if (pose.supinated && pose.grip == Pose.Grip.FIST) -1 else 1))
        val (shape, details) = if (pose.grip == Pose.Grip.FIST) ProfileBody.FIST to ProfileBody.FIST_DETAILS else ProfileBody.FLAT to ProfileBody.FLAT_DETAILS
        val at = pose.wrist(s)
        skin(Smooth.closed(ProfileBody.map(shape, at, axis, down)), far, style, ops, details.map { ProfileBody.map(it, at, axis, down) })
    }

    private fun edge(style: FigureStyle) = style.tint ?: palette.edge
    private fun contourAlpha(style: FigureStyle, base: Float) = if (style.tint != null) 0.9f else base * style.alpha

    private fun radial(path: VectorPath, t: Tone): Fill.Radial {
        val b = path.bounds
        return Fill.Radial(b.center.x - 0.08f * b.width, b.top + 0.3f * b.height, max(b.width, b.height) * 0.8f,
            listOf(0f to t.light, 0.55f to t.base, 1f to t.shadow))
    }

    companion object {
        fun argb(hex: Long) = Argb.rgb(hex)
    }
}
