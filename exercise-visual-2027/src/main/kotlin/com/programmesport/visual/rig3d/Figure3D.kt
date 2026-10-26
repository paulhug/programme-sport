package com.programmesport.visual.rig3d

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.Argb
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.anatomy.HighlightRole
import com.programmesport.anatomy.MuscleRole
import com.programmesport.anatomy.PathCommand
import com.programmesport.anatomy.Tone
import com.programmesport.anatomy.VectorPath
import com.programmesport.visual.BenchPress
import com.programmesport.visual.Bones
import com.programmesport.visual.Equipment2027
import com.programmesport.visual.Pose
import com.programmesport.visual.ProfileBody
import com.programmesport.visual.Smooth
import com.programmesport.visual.Vec
import com.programmesport.visual.guide.Anchor
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** Un repère écrit sur la scène (l'interface l'écrit ; la scène dit où). */
data class Label3(val at: Vec, val text: String, val emphasis: Boolean = false)

/** Ce que la figure 3D rend : opérations neutres, cadre stable, articulations projetées (toucher), repères. */
data class Scene3D(
    val exerciseId: String,
    val view: View3D,
    val viewBox: Bounds,
    val background: Argb,
    val ops: List<DrawOp>,
    val joints: Map<Joint3, Projected>,
    val labels: List<Label3>,
    val descriptionFr: String,
    /** Zones musculaires visibles (centre et rayon à l'écran, unités de la scène) : pour le toucher. */
    val muscles: List<MuscleSpot3> = emptyList(),
)

/** Une zone musculaire visible dans une scène : le muscle (identifiant du catalogue), son côté, où la toucher. */
data class MuscleSpot3(val structure: String, val side: Side?, val at: Vec, val radius: Float, val depth: Float)

/**
 * Rendu de la figure 3D (P1 du contrat EXERCISE-VISUALS-2027 §12) : volumes ombrés — membres en cônes
 * arrondis, tronc en deux volumes (bassin, thorax) dont la profondeur reprend celle du profil — triés
 * de l'arrière vers l'avant et sortis en [DrawOp] neutres : **le même pipeline natif** que la figure
 * de profil, aucun moteur 3D tiers. Lumière fixée à la caméra (en haut à gauche), côté lointain
 * légèrement fondu dans le fond : la profondeur se lit sans effet décoratif.
 *
 * C'est un mannequin de cinématique : il montre positions, angles et écartements ; les muscles et
 * leurs rôles restent dessinés sur la figure de profil, où ils sont anatomiquement placés.
 */
class Figure3D(val theme: AnatomyTheme) {
    data class Options(
        val fault: Fault3? = null,
        /** Posture fantôme (départ) dessinée en transparence derrière la posture courante. */
        val ghost: Float? = null,
        /** Articulation désignée (toucher, lecture choisie) : anneau, et son angle quand c'est une charnière. */
        val selected: Joint3? = null,
        /** Trajet de la barre (ou des épaules) sur toute la répétition. */
        val trace: Boolean = true,
        /** Avec une faute : la posture **du guide au même moment**, en transparence derrière la posture fautive (remplace [ghost]). */
        val guideGhost: Boolean = false,
        /**
         * Ce que dit l'étiquette de l'articulation désignée : `null` = sa flexion vraie, avec son arc ; sinon la
         * lecture choisie (« 90° · écartement des coudes »), sans arc de flexion qui dirait autre chose.
         */
        val selectedText: String? = null,
        /** Muscles au travail et leur rôle (catalogue d'anatomie) : zones posées sur les volumes (§12.9). */
        val muscles: Map<String, MuscleRole> = emptyMap(),
        /** Muscle désigné : sa zone cernée. */
        val selectedMuscle: String? = null,
    )

    private val palette = AnatomyPalette2027.of(theme)
    private val eq = Equipment2027.colors(theme)
    private val bg = palette.background
    private val body = palette.skin
    private val bodyFault = palette.roles.getValue(HighlightRole.SYMPTOM_ACTIVE)
    private val selectedTone = palette.roles.getValue(HighlightRole.SELECTED)
    /** Vers la lumière, à l'écran (en haut à gauche). */
    private val toLight = Vec(-0.55f, -0.84f).let { it * (1f / it.length) }

    private class Prim(val depth: Float, val emit: (MutableList<DrawOp>) -> Unit)

    fun render(m: Motion3D, phase: Float, view: View3D, o: Options = Options()): Scene3D {
        val frame = m.frame(phase, o.fault)
        val pose = frame.pose
        val depths = pose.joints().values.map { view.project(it).depth }
        val near = depths.max(); val far = depths.min()
        fun dim(depth: Float) = 0.34f * ((near - depth) / (near - far + 1e-3f)).coerceIn(0f, 1f)
        val prims = mutableListOf<Prim>()
        val tone = if (o.fault != null) body.mix(bodyFault, 0.38f) else body
        figure(pose, view, tone, 1f, ::dim, prims)
        val spots = muscles(pose, view, o, ::dim, prims)
        equipment(m, frame, view, prims)
        props(frame, view, prims)
        setting(m, view, prims)
        val ops = mutableListOf<DrawOp>()
        m.floorY?.let { floor(it, m, view, ops) }
        // Fantôme : la posture du guide au même moment derrière une faute (plus présente, pour comparer), sinon le départ.
        val guideGhost = o.guideGhost && o.fault != null
        (if (guideGhost) m.frame(phase).pose else o.ghost?.let { m.frame(it).pose })?.let { gp ->
            val ghostPrims = mutableListOf<Prim>()
            // Le guide dans la couleur froide de la sélection (et de la courbe du guide), la faute en chaud : lisible clair comme sombre.
            figure(gp, view, if (guideGhost) selectedTone else body, if (guideGhost) 0.34f else 0.14f, { 0f }, ghostPrims, outline = guideGhost)
            ghostPrims.sortedBy { it.depth }.forEach { it.emit(ops) }
        }
        prims.sortedBy { it.depth }.forEach { it.emit(ops) }
        // Le trajet est un repère, pas un objet : par-dessus la figure.
        if (o.trace) trace(m, view, ops)
        val labels = mutableListOf<Label3>()
        o.selected?.let { j -> selection(pose, j, view, ops, labels, o.selectedText) }
        val joints = pose.joints().mapValues { view.project(it.value) }
        return Scene3D(m.exerciseId, view, frame(m, view), bg, ops, joints, labels, describe(m, phase, view, o), spots)
    }

    /**
     * Zones musculaires : une par muscle et par côté, teintées par rôle, seulement si leur face regarde la
     * caméra (elles s'estompent quand la face tourne), triées avec les volumes (un bras devant le torse la cache).
     */
    private fun muscles(p: Pose3D, v: View3D, o: Options, dim: (Float) -> Float, out: MutableList<Prim>): List<MuscleSpot3> {
        if (o.muscles.isEmpty()) return emptyList()
        val spots = mutableListOf<MuscleSpot3>()
        MuscleZones3D.patches(p, o.muscles.keys).forEach { z ->
            val facing = z.normal dot v.toCamera
            if (facing < 0.12f) return@forEach
            val fade = ((facing - 0.12f) / 0.33f).coerceIn(0f, 1f)
            val role = o.muscles.getValue(z.structure)
            val tone = palette.roles.getValue(when (role) { MuscleRole.PRIMARY -> HighlightRole.PRIMARY; MuscleRole.SECONDARY -> HighlightRole.SECONDARY; MuscleRole.STABILIZER -> HighlightRole.STABILIZER })
            val strength = when (role) { MuscleRole.PRIMARY -> 0.86f; MuscleRole.SECONDARY -> 0.66f; MuscleRole.STABILIZER -> 0.46f }
            val pa = v.project(z.a); val pb = v.project(z.b)
            val r = z.radius * (0.55f + 0.45f * facing)
            // Posée sur la surface : juste devant son volume, derrière ce qui passe devant lui.
            val depth = (pa.depth + pb.depth) / 2 + 0.25f
            val selected = o.selectedMuscle == z.structure
            out += Prim(depth) { ops ->
                val path = capsulePath(pa.xy(), r, pb.xy(), r)
                ops += DrawOp.FillPath(path, Fill.Solid(tone.mix(Tone(bg, bg, bg), dim(depth)).base), strength * fade)
                if (selected) ops += DrawOp.StrokePath(path, selectedTone.base, 3f, fade)
            }
            spots += MuscleSpot3(z.structure, z.side, (pa.xy() + pb.xy()) * 0.5f, r + (pa.xy() - pb.xy()).length / 2, depth)
        }
        return spots
    }

    // — Corps —

    private fun figure(p: Pose3D, v: View3D, tone: Tone, alpha: Float, dim: (Float) -> Float, out: MutableList<Prim>, outline: Boolean = true) {
        fun cap(a: Vec3, ra: Float, b: Vec3, rb: Float) {
            val pa = v.project(a); val pb = v.project(b); val depth = (pa.depth + pb.depth) / 2
            out += Prim(depth) { ops -> capsuleOps(pa, ra, pb, rb, tone.mix(Tone(bg, bg, bg), dim(depth)), alpha, outline, ops) }
        }
        fun ball(c: Vec3, r: Float, bias: Float = 0f) {
            val pc = v.project(c)
            out += Prim(pc.depth + bias) { ops -> ballOps(pc, r, tone.mix(Tone(bg, bg, bg), dim(pc.depth)), alpha, outline, ops) }
        }
        /** Enveloppe de sphères : exacte en projection orthographique (chaque sphère se projette en cercle). */
        fun balls(spheres: List<Pair<Vec3, Float>>) {
            val proj = spheres.map { (c, r) -> v.project(c) to r }
            val depth = proj.map { it.first.depth }.average().toFloat()
            out += Prim(depth) { ops ->
                val pts = proj.flatMap { (c, r) -> (0 until 16).map { k -> val a = 2 * PI.toFloat() * k / 16; Projected(c.x + cos(a) * r, c.y + sin(a) * r, c.depth) } }
                hullOps(pts, tone.mix(Tone(bg, bg, bg), dim(depth)), alpha, outline, ops)
            }
        }
        fun hull(pts: List<Vec3>, depthAt: Vec3) {
            val proj = pts.map { v.project(it) }
            val depth = v.project(depthAt).depth
            out += Prim(depth) { ops -> hullOps(proj, tone.mix(Tone(bg, bg, bg), dim(depth)), alpha, outline, ops) }
        }
        Side.entries.forEach { s ->
            val l = p.leg(s); val a = p.arm(s)
            cap(l.hip, 44f, l.knee, 28f); ball(l.knee, 27f, -0.5f)
            cap(l.knee, 29f, l.ankle, 14f)
            // Pied : cheville, talon, avant-pied et orteils en un seul volume posé sur sa sole.
            val up = (l.ankle - (l.heel + l.ball) * 0.5f).normalized()
            balls(listOf(l.ankle to 15f, l.heel + up * 15f to 15f, l.ball + up * 13f to 13f, l.toe + up * 8f to 8f))
            cap(a.shoulder, 30f, a.elbow, 19f); ball(a.elbow, 18f, -0.5f)
            cap(a.elbow, 20f, a.wrist, 12f)
            if (p.grip == Pose.Grip.FLAT) cap(a.wrist, 13f, a.knuckles, 11f) else ball(a.wrist + (a.knuckles - a.wrist) * 0.55f, 17f)
            ball(a.shoulder, 31f, 0.5f)
        }
        // Tronc : bassin et thorax, sections elliptiques dont avant et arrière reprennent le profil.
        fun section(t: Float, half: Float): List<Vec3> {
            val c = p.pelvis + p.axis * (t * Bones.TRUNK)
            val f = ProfileBody.TORSO.front(t); val b = ProfileBody.TORSO.back(t)
            val mid = c + p.front * ((f - b) / 2); val depth = (f + b) / 2
            return (0 until 20).map { k -> val a = 2 * PI.toFloat() * k / 20; mid + p.front * (cos(a) * depth) + p.right * (sin(a) * half) }
        }
        hull(section(-0.15f, 84f) + section(0f, 98f) + section(0.2f, 92f) + section(0.42f, 80f), p.pelvis + p.axis * (0.15f * Bones.TRUNK))
        hull(section(0.38f, 80f) + section(0.6f, 92f) + section(0.78f, 100f) + section(0.92f, 98f) + section(1.03f, 70f), p.pelvis + p.axis * (0.7f * Bones.TRUNK))
        // Cou et tête (la mâchoire dit vers où regarde la tête).
        val head = p.headPivot + p.headUp * 56f + p.headFront * 8f
        cap(p.neckBase, 27f, p.headPivot + p.headUp * 10f, 22f)
        ball(head, 50f)
        ball(head + p.headFront * 30f - p.headUp * 28f, 26f, 0.3f)
    }

    private fun capsuleOps(a: Projected, ra: Float, b: Projected, rb: Float, tone: Tone, alpha: Float, outline: Boolean, ops: MutableList<DrawOp>) {
        val path = capsulePath(a.xy(), ra, b.xy(), rb)
        val dx = b.x - a.x; val dy = b.y - a.y; val len = hypot(dx, dy)
        val n = if (len < 1e-3f) toLight else Vec(-dy / len, dx / len).let { if (it.x * toLight.x + it.y * toLight.y >= 0) it else it * -1f }
        val mid = (a.xy() + b.xy()) * 0.5f; val r = (ra + rb) / 2
        val lit = mid + n * r; val dark = mid - n * r
        ops += DrawOp.FillPath(path, Fill.Linear(lit.x, lit.y, dark.x, dark.y, listOf(0f to tone.light, 0.42f to tone.base, 1f to tone.shadow), listOf(1f, 1f, 1f)), alpha)
        if (outline) ops += DrawOp.StrokePath(path, palette.edge, 1.3f, palette.edgeAlpha * alpha)
    }

    private fun ballOps(c: Projected, r: Float, tone: Tone, alpha: Float, outline: Boolean, ops: MutableList<DrawOp>) {
        val path = Smooth.circle(c.xy(), r)
        ops += DrawOp.FillPath(path, Fill.Radial(c.x + toLight.x * r * 0.4f, c.y + toLight.y * r * 0.4f, r * 1.35f,
            listOf(0f to tone.light, 0.5f to tone.base, 1f to tone.shadow)), alpha)
        if (outline) ops += DrawOp.StrokePath(path, palette.edge, 1.3f, palette.edgeAlpha * alpha)
    }

    private fun hullOps(pts: List<Projected>, tone: Tone, alpha: Float, outline: Boolean, ops: MutableList<DrawOp>) {
        val h = convexHull(pts.map { it.xy() })
        if (h.size < 3) return
        val path = Smooth.closed(h)
        val along = h.map { it.x * toLight.x + it.y * toLight.y }
        val c = Vec(h.sumOf { it.x.toDouble() }.toFloat() / h.size, h.sumOf { it.y.toDouble() }.toFloat() / h.size)
        val lit = c + toLight * (along.max() - (c.x * toLight.x + c.y * toLight.y))
        val dark = c - toLight * ((c.x * toLight.x + c.y * toLight.y) - along.min())
        ops += DrawOp.FillPath(path, Fill.Linear(lit.x, lit.y, dark.x, dark.y, listOf(0f to tone.light, 0.45f to tone.base, 1f to tone.shadow), listOf(1f, 1f, 1f)), alpha)
        if (outline) ops += DrawOp.StrokePath(path, palette.edge, 1.3f, palette.edgeAlpha * alpha)
    }

    // — Matériel —

    private fun equipment(m: Motion3D, f: Frame3, v: View3D, out: MutableList<Prim>) {
        val bar = f.bar ?: return
        val chrome = Tone(eq.chrome.first, eq.chrome.second, eq.chrome.third)
        val plate = Tone(eq.plate.first, eq.plate.second, eq.plate.third)
        // Barre découpée en tronçons : chacun se trie à sa profondeur (elle passe devant une main, derrière l'autre).
        val inner = if (bar.plates) 340f else bar.halfLength
        val n = 14
        for (k in 0 until n) {
            val a = bar.center + bar.along * (-inner + 2 * inner * k / n); val b = bar.center + bar.along * (-inner + 2 * inner * (k + 1) / n)
            val pa = v.project(a); val pb = v.project(b)
            out += Prim((pa.depth + pb.depth) / 2) { ops -> capsuleOps(pa, bar.radius, pb, bar.radius, chrome, 1f, false, ops) }
        }
        if (bar.plates) for (s in listOf(-1f, 1f)) {
            val sleeveA = bar.center + bar.along * (s * 340f); val sleeveB = bar.center + bar.along * (s * bar.halfLength)
            val pa = v.project(sleeveA); val pb = v.project(sleeveB)
            out += Prim((pa.depth + pb.depth) / 2 - 1f) { ops -> capsuleOps(pa, 13f, pb, 13f, chrome, 1f, false, ops) }
            disc(bar.center + bar.along * (s * 352f), bar.along, 22f, 10f, chrome, v, out)
            // Disque plus proche que le corps : en transparence, comme sur le profil (45 cm cacheraient le buste).
            val c = bar.center + bar.along * (s * 392f)
            val clear = v.project(c).depth > v.project(f.pose.pelvis).depth + 40f
            disc(c, bar.along, Equipment2027.PLATE_R, 26f, plate, v, out, if (clear) 0.32f else 1f)
        }
        // Barre fixe murale, comme sur le profil : on fait face au mur ; à chaque bout, un bras horizontal vers le mur, et sa
        // platine. Le côté proche de l'œil est en transparence, comme le disque proche.
        if (m.exerciseId == "pullup") for (s in listOf(-1f, 1f)) {
            val end = bar.center + bar.along * (s * (bar.halfLength + 8f))
            val reach = Equipment2027.PULL_UP_BAR_REACH
            val frame = Tone(eq.frame, eq.frame, eq.frame.mix(eq.ink, 0.4f))
            val arm = end + Vec3.X * (reach / 2); val plate = end + Vec3.X * (reach + 7f)
            // Le côté du bout de barre le plus proche de l'œil, le même à toutes les étapes (la barre ne bouge pas).
            val alpha = if (v.project(end).depth > v.project(bar.center).depth) 0.3f else 1f
            box(arm, Vec3.X * (reach / 2), Vec3.UP * 6f, bar.along * 6f, frame, v, out, alpha)
            box(plate, Vec3.X * 7f, Vec3.UP * 46f, bar.along * 30f, frame, v, out, alpha)
        }
    }

    /** Kit 3D générique ([Prop3]) : pavés, tiges découpées en tronçons (triés à leur profondeur) et charges sphériques. */
    private fun props(f: Frame3, v: View3D, out: MutableList<Prim>) {
        fun tone(r: Prop3.Role) = when (r) {
            Prop3.Role.PAD -> Tone(eq.pad.first, eq.pad.second, eq.pad.third)
            Prop3.Role.FRAME -> Tone(eq.frame, eq.frame.mix(eq.ink, 0.2f), eq.frame.mix(eq.ink, 0.5f))
            Prop3.Role.LOAD -> Tone(eq.plate.first, eq.plate.second, eq.plate.third)
            Prop3.Role.CABLE -> Tone(eq.chrome.first, eq.chrome.second, eq.chrome.third)
        }
        f.props.forEach { p ->
            when (p) {
                is Prop3.Block -> box(p.center, p.hx, p.hy, p.hz, tone(p.role), v, out)
                is Prop3.Rod -> {
                    val n = maxOf(1, (p.a.distanceTo(p.b) / 60f).toInt())
                    for (k in 0 until n) {
                        val pa = v.project(p.a + (p.b - p.a) * (k.toFloat() / n)); val pb = v.project(p.a + (p.b - p.a) * ((k + 1f) / n))
                        out += Prim((pa.depth + pb.depth) / 2) { ops -> capsuleOps(pa, p.radius, pb, p.radius, tone(p.role), 1f, false, ops) }
                    }
                }
                is Prop3.Ball -> v.project(p.center).let { c -> out += Prim(c.depth) { ops -> ballOps(c, p.radius, tone(p.role), 1f, true, ops) } }
            }
        }
    }

    /** Disque (ou manchon) d'axe [axis] : bande latérale puis la face tournée vers l'œil. */
    private fun disc(c: Vec3, axis: Vec3, r: Float, halfThick: Float, tone: Tone, v: View3D, out: MutableList<Prim>, alpha: Float = 1f) {
        val u = inPlane(if (kotlin.math.abs(axis.y) < 0.9f) Vec3.DOWN else Vec3.X, axis).normalized(); val w = axis cross u
        fun rim(cc: Vec3) = (0 until 28).map { k -> val a = 2 * PI.toFloat() * k / 28; v.project(cc + (u * cos(a) + w * sin(a)) * r) }
        val faceSign = if ((axis dot v.toCamera) >= 0f) 1f else -1f
        val front = rim(c + axis * (halfThick * faceSign)); val back = rim(c - axis * (halfThick * faceSign))
        val depth = v.project(c).depth
        out += Prim(depth) { ops ->
            val side = convexHull((front + back).map { it.xy() })
            ops += DrawOp.FillPath(Smooth.polygon(side), Fill.Solid(tone.shadow), alpha)
            val face = Smooth.closed(front.map { it.xy() })
            val fc = v.project(c + axis * (halfThick * faceSign))
            ops += DrawOp.FillPath(face, Fill.Radial(fc.x + toLight.x * r * 0.3f, fc.y + toLight.y * r * 0.3f, r * 1.5f,
                listOf(0f to tone.light, 0.55f to tone.base, 1f to tone.shadow)), alpha)
            if (r > 40f) {
                ops += DrawOp.StrokePath(Smooth.closed(rim(c + axis * (halfThick * faceSign)).map { it.xy() }), eq.rim, 1.4f, 0.9f)
                if (alpha < 1f) ops += DrawOp.StrokePath(Smooth.polygon(side), eq.rim, 1.2f, 0.7f)
                ops += DrawOp.StrokePath(Smooth.closed((0 until 24).map { k -> val a = 2 * PI.toFloat() * k / 24
                    v.project(c + axis * (halfThick * faceSign) + (u * cos(a) + w * sin(a)) * (r * 0.62f)).xy() }), eq.rim, 1.1f, 0.45f)
            }
        }
    }

    /** Pavé (banc, montants) : faces visibles seulement, chacune éclairée selon son orientation. */
    private fun box(c: Vec3, hx: Vec3, hy: Vec3, hz: Vec3, tone: Tone, v: View3D, out: MutableList<Prim>, alpha: Float = 1f, depthBias: Float = 0f) {
        val faces = listOf(hx, -hx, hy, -hy, hz, -hz).map { n ->
            val (a, b) = when (n) { hx, -hx -> hy to hz; hy, -hy -> hx to hz; else -> hx to hy }
            n to listOf(c + n + a + b, c + n + a - b, c + n - a - b, c + n - a + b)
        }
        val depth = v.project(c).depth + depthBias
        out += Prim(depth) { ops ->
            faces.filter { (n, _) -> (n dot v.toCamera) > 1e-3f }.forEach { (n, q) ->
                val lightness = ((n.normalized() dot (v.screenUp * 0.8f + v.screenRight * -0.4f + v.toCamera * 0.4f).normalized()) * 0.5f + 0.5f)
                val color = tone.shadow.mix(tone.light, lightness.coerceIn(0f, 1f))
                val poly = Smooth.polygon(q.map { v.project(it).xy() })
                ops += DrawOp.FillPath(poly, Fill.Solid(color), alpha)
                ops += DrawOp.StrokePath(poly, palette.edge, 1f, palette.edgeAlpha * 0.6f * alpha)
            }
        }
    }

    /** Décor fixe : banc et rack du développé couché, tapis de la pompe, triés avec la figure. */
    private fun setting(m: Motion3D, v: View3D, out: MutableList<Prim>) {
        val pad = Tone(eq.pad.first, eq.pad.second, eq.pad.third)
        val frameTone = Tone(eq.frame, eq.frame.mix(eq.ink, 0.2f), eq.frame.mix(eq.ink, 0.5f))
        when (m.exerciseId) {
            "bench" -> {
                val top = 930f - Equipment2027.BENCH_TOP
                box(Vec3(460f, top + 22f, 0f), Vec3.X * 310f, Vec3.DOWN * 22f, Vec3.Z * 62f, pad, v, out)
                for (x in listOf(230f, 690f)) {
                    box(Vec3(x, (top + 44f + 924f) / 2, 0f), Vec3.X * 12f, Vec3.DOWN * ((924f - top - 44f) / 2), Vec3.Z * 40f, frameTone, v, out)
                    box(Vec3(x, 925f, 0f), Vec3.X * 16f, Vec3.DOWN * 5f, Vec3.Z * 74f, frameTone, v, out)
                }
                val setup = BenchPress.sagittalSetup()
                val hooks = BenchPress.landmark(Anchor.HOOKS, setup, -1f)!!
                val safety = BenchPress.landmark(Anchor.SAFETY, setup, -1f)!!
                val uprightX = safety.x - 150f
                for (z in listOf(-300f, 300f)) {
                    val topY = hooks.y - 78f
                    box(Vec3(uprightX, (topY + 926f) / 2, z), Vec3.X * 10f, Vec3.DOWN * ((926f - topY) / 2), Vec3.Z * 10f, frameTone, v, out, 0.92f)
                    box(Vec3(uprightX + 12f, hooks.y + 4f, z), Vec3.X * 14f, Vec3.DOWN * 6f, Vec3.Z * 8f, frameTone, v, out)
                    box(Vec3(uprightX + 75f, safety.y + 7f, z), Vec3.X * 75f, Vec3.DOWN * 7f, Vec3.Z * 8f, frameTone, v, out, 0.92f)
                }
            }
            // Tapis : sous tout le reste, quelle que soit la vue.
            "pushup" -> box(Vec3(480f, 926f, 0f), Vec3.X * 420f, Vec3.DOWN * 4f, Vec3.Z * 150f, Tone(eq.mat, eq.mat, eq.mat.mix(eq.ink, 0.25f)), v, out, depthBias = -1e5f)
        }
    }

    private fun floor(y: Float, m: Motion3D, v: View3D, ops: MutableList<DrawOp>) {
        val x0 = 40f; val x1 = 960f; val z = 420f
        val corners = listOf(Vec3(x0, y, -z), Vec3(x1, y, -z), Vec3(x1, y, z), Vec3(x0, y, z)).map { v.project(it).xy() }
        ops += DrawOp.FillPath(Smooth.polygon(corners), Fill.Solid(eq.floor), if (v.pitchDeg < 2f) 0f else 0.55f)
        val lines = mutableListOf<List<Vec>>()
        var x = x0; while (x <= x1 + 1) { lines += listOf(v.project(Vec3(x, y, -z)).xy(), v.project(Vec3(x, y, z)).xy()); x += 92f }
        var zz = -z; while (zz <= z + 1) { lines += listOf(v.project(Vec3(x0, y, zz)).xy(), v.project(Vec3(x1, y, zz)).xy()); zz += 92f }
        Smooth.lines(lines)?.let { ops += DrawOp.StrokePath(it, eq.ink, 1f, if (v.pitchDeg < 2f) 0f else 0.16f) }
        // Ligne du sol, toujours (de profil, c'est elle qui se voit).
        ops += DrawOp.StrokePath(VectorPath.of(listOf(PathCommand.MoveTo(corners[0].x, corners[0].y), PathCommand.LineTo(corners[1].x, corners[1].y),
            PathCommand.LineTo(corners[2].x, corners[2].y), PathCommand.LineTo(corners[3].x, corners[3].y), PathCommand.Close)), eq.ink, 1.4f, 0.35f)
        // Ombre portée douce sous le corps.
        val p = m.frame(0.5f).pose
        val c = Vec3(p.pelvis.x, y, 0f)
        val shadow = (0 until 24).map { k -> val a = 2 * PI.toFloat() * k / 24; v.project(c + Vec3(cos(a) * 260f, 0f, sin(a) * 150f)).xy() }
        ops += DrawOp.FillPath(Smooth.closed(shadow), Fill.Solid(palette.shadow), if (v.pitchDeg < 2f) 0f else 0.08f)
    }

    private fun trace(m: Motion3D, v: View3D, ops: MutableList<DrawOp>) {
        val pts = (0..24).map { k ->
            val f = m.frame(k / 24f)
            val at = if (f.bar != null && m.exerciseId != "pullup") f.bar.center else f.pose.shoulderCenter
            v.project(at).xy()
        }
        val path = VectorPath.of(Smooth.open(pts))
        ops += DrawOp.StrokePath(path, bg, 5f, 0.5f)
        ops += DrawOp.StrokePath(path, palette.roles.getValue(HighlightRole.LOAD).base, 2.4f, 0.85f, dash = listOf(10f, 7f))
    }

    // — Désignation —

    private fun selection(p: Pose3D, j: Joint3, v: View3D, ops: MutableList<DrawOp>, labels: MutableList<Label3>, text: String? = null) {
        val at = p.joints()[j] ?: return
        val c = v.project(at).xy()
        ops += DrawOp.Glow(Smooth.circle(c, 22f), selectedTone.base, 12f, 0.55f)
        ops += DrawOp.StrokePath(Smooth.circle(c, 22f), selectedTone.base, 3f, 1f)
        // Une autre lecture que la flexion : son étiquette, au-dessus de l'articulation, sans arc trompeur.
        if (text != null) { labels += Label3(c + Vec(0f, -48f), text, emphasis = true); return }
        val chain = when (j.kind) {
            JointKind.KNEE -> p.leg(j.side!!).let { Triple(it.hip, it.knee, it.ankle) }
            JointKind.ELBOW -> p.arm(j.side!!).let { Triple(it.shoulder, it.elbow, it.wrist) }
            else -> null
        } ?: return
        val (a, mid, b) = chain
        val u = (a - mid).normalized(); val w = (b - mid).normalized()
        val theta = acos((u dot w).coerceIn(-1f, 1f))
        if (theta < 0.05f) return
        // Arc dans le plan de l'articulation : l'angle vrai, quelle que soit la vue.
        val arc = (0..20).map { k ->
            val t = k / 20f
            val s = sin(theta)
            val dir = (u * (sin((1 - t) * theta) / s) + w * (sin(t * theta) / s))
            v.project(mid + dir * 52f).xy()
        }
        ops += DrawOp.StrokePath(VectorPath.of(Smooth.open(arc)), bg, 7f, 0.8f)
        ops += DrawOp.StrokePath(VectorPath.of(Smooth.open(arc)), selectedTone.base, 3f, 1f)
        val flex = 180f - Math.toDegrees(theta.toDouble()).toFloat()
        val m = arc[10]; val dir = (m - c).let { it * (1f / maxOf(it.length, 1e-3f)) }
        labels += Label3(m + dir * 26f, "${flex.roundToInt()}° de flexion", emphasis = true)
    }

    // — Cadre et mots —

    private val frames = ConcurrentHashMap<Pair<String, View3D>, Bounds>()

    /** Cadre stable pour un mouvement et une vue : il ne bouge pas quand on fait défiler la répétition. */
    fun frame(m: Motion3D, v: View3D): Bounds = frames.getOrPut(m.exerciseId to v) {
        val pts = mutableListOf<Vec>()
        for (k in 0..8) {
            val f = m.frame(k / 8f)
            f.pose.joints().values.forEach { pts += v.project(it).xy() }
            f.pose.let { pts += v.project(it.headPivot + it.headUp * 110f).xy() }
            f.props.forEach { p ->
                when (p) {
                    is Prop3.Block -> for (a in listOf(-1f, 1f)) for (b in listOf(-1f, 1f)) for (c in listOf(-1f, 1f))
                        pts += v.project(p.center + p.hx * a + p.hy * b + p.hz * c).xy()
                    is Prop3.Rod -> { pts += v.project(p.a).xy(); pts += v.project(p.b).xy() }
                    is Prop3.Ball -> pts += v.project(p.center).xy()
                }
            }
            f.bar?.let { b ->
                val reach = if (b.plates) b.halfLength else b.halfLength + 8f
                for (s in listOf(-1f, 1f)) { val e = b.center + b.along * (s * reach); pts += v.project(e).xy() }
                if (b.plates) for (s in listOf(-1f, 1f)) for (dy in listOf(-1f, 1f)) pts += v.project(b.center + b.along * (s * 392f) + Vec3.DOWN * (dy * Equipment2027.PLATE_R)).xy()
            }
        }
        m.floorY?.let { y -> pts += v.project(Vec3(pts.minOf { it.x }, y, 0f)).xy() }
        val margin = 70f
        val l = pts.minOf { it.x } - margin; val r = pts.maxOf { it.x } + margin
        val t = pts.minOf { it.y } - margin; val b = pts.maxOf { it.y } + margin
        // Jamais plus étroit que haut de 3/4 : la figure respire sur un écran de téléphone.
        val w = maxOf(r - l, (b - t) * 0.75f); val h = maxOf(b - t, w * 0.6f)
        val cx = (l + r) / 2; val cy = (t + b) / 2
        Bounds(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)
    }

    private fun describe(m: Motion3D, phase: Float, v: View3D, o: Options): String {
        val name = m.motion.nameFr
        val viewFr = NamedView.near(v, 1f)?.labelFr?.lowercase() ?: Orbit3D(v.yawDeg, v.pitchDeg).describeFr().replaceFirstChar { it.lowercase() }
        val phaseFr = m.motion.phases.minBy { kotlin.math.abs(it.at - phase) }.labelFr.lowercase()
        val readings = Readings3D.of(m, phase, o.fault).take(2).joinToString(", ") { "${it.labelFr.lowercase()} ${it.valueFr}" }
        val fault = o.fault?.let { " Posture fautive : ${it.titleFr.replaceFirstChar { c -> c.lowercase() }}." +
            (if (o.guideGhost) " En transparence, la posture du guide au même moment." else "") } ?: ""
        return "$name en 3D, vue $viewFr, $phaseFr : $readings.$fault"
    }

    companion object {
        /** Contour d'un cône arrondi : deux cercles et leurs tangentes extérieures. */
        fun capsulePath(a: Vec, ra: Float, b: Vec, rb: Float): VectorPath {
            val d = hypot(b.x - a.x, b.y - a.y)
            if (d <= kotlin.math.abs(ra - rb) + 0.01f) return Smooth.circle(if (ra >= rb) a else b, maxOf(ra, rb))
            val phi = atan2(b.y - a.y, b.x - a.x)
            val alpha = acos(((ra - rb) / d).coerceIn(-1f, 1f))
            val pts = mutableListOf<Vec>()
            val stepsA = 14; val stepsB = 10
            for (k in 0..stepsA) { val t = phi + alpha + (2 * PI.toFloat() - 2 * alpha) * k / stepsA; pts += a + Vec(cos(t), sin(t)) * ra }
            for (k in 0..stepsB) { val t = phi - alpha + 2 * alpha * k / stepsB; pts += b + Vec(cos(t), sin(t)) * rb }
            return Smooth.polygon(pts)
        }

        /** Enveloppe convexe (chaîne monotone d'Andrew). */
        fun convexHull(points: List<Vec>): List<Vec> {
            val p = points.sortedWith(compareBy<Vec> { it.x }.thenBy { it.y })
            if (p.size < 3) return p
            fun cross(o: Vec, a: Vec, b: Vec) = (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)
            val lower = mutableListOf<Vec>()
            for (q in p) { while (lower.size >= 2 && cross(lower[lower.size - 2], lower.last(), q) <= 0) lower.removeAt(lower.lastIndex); lower += q }
            val upper = mutableListOf<Vec>()
            for (q in p.asReversed()) { while (upper.size >= 2 && cross(upper[upper.size - 2], upper.last(), q) <= 0) upper.removeAt(upper.lastIndex); upper += q }
            return lower.dropLast(1) + upper.dropLast(1)
        }
    }
}
