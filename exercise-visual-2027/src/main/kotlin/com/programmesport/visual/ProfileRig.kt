package com.programmesport.visual

import com.programmesport.anatomy.PathCommand
import com.programmesport.anatomy.Point
import com.programmesport.anatomy.VectorPath
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Personnage de profil (contrat docs/contracts/EXERCISE-VISUALS-2027.md).
 *
 * Longueurs d'os CANONIQUES, dans le repère de l'atlas 2027 (940 unités de la plante au sommet du
 * crâne, ≈ 1,92 mm par unité pour 1,80 m) : une posture ne peut donc jamais allonger une cuisse ni
 * raccourcir un bras — le défaut mesuré sur les croquis (recette squat × 1,93) disparaît par
 * construction. Une posture est un ensemble d'ANGLES de segments, calculés par cinématique inverse
 * à partir de contraintes réelles (pieds au sol, mains sur la barre).
 *
 * Repère écran : x vers la droite, y vers le bas ; un angle de 0 pointe vers la droite, π/2 vers le bas.
 */
object Bones {
    const val THIGH = 236f
    const val SHANK = 184f
    const val ANKLE_HEIGHT = 62f
    const val UPPER_ARM = 175f
    const val FOREARM = 125f
    const val NECK = 40f
    /** Hanche → épaule le long du tronc. */
    const val TRUNK = 286f
    /** Articulation de l'épaule dans le repère du tronc (avant, haut) : ≈ 50 cm au-dessus de la hanche. */
    val SHOULDER = Point(-2f, 262f)
    /** Base du cou (C7) dans le repère du tronc. */
    val NECK_BASE = Point(-14f, 304f)
    /**
     * Jeu d'un membre « tendu » sous l'allonge complète des deux os (L-CL-24). 0,5 unité laissait ≈ 5,6° de flexion au
     * genou et ≈ 6,7° au coude, vus par la revue (genoux souples debout, bras « cassés ») ; 0,05 unité (≈ 0,1 mm) laisse
     * ≈ 1,8° et ≈ 2,1° : tendu à l'œil, sans verrou forcé ni singularité de la cinématique inverse.
     */
    const val STRAIGHT_SLACK = 0.05f
}

data class Vec(val x: Float, val y: Float) {
    operator fun plus(o: Vec) = Vec(x + o.x, y + o.y)
    operator fun minus(o: Vec) = Vec(x - o.x, y - o.y)
    operator fun times(k: Float) = Vec(x * k, y * k)
    val length get() = hypot(x, y)
    fun rot(a: Float) = Vec(x * cos(a) - y * sin(a), x * sin(a) + y * cos(a))
    fun toPoint() = Point(x, y)

    companion object {
        fun dir(a: Float) = Vec(cos(a), sin(a))
        fun of(p: Point) = Vec(p.x, p.y)
    }
}

fun deg(d: Float) = (d * PI / 180).toFloat()

/** Côté vu : le bras et la jambe proches sont dessinés devant le tronc, les lointains derrière. */
enum class Near { NEAR, FAR }

/**
 * Posture complète : position de la hanche, orientation du tronc (hanche → épaule), et angles
 * ABSOLUS de chaque segment. `facing` = +1 si la personne regarde vers la droite de l'écran.
 */
data class Pose(
    val hip: Vec,
    val trunk: Float,
    val neck: Float,
    val head: Float,
    val thigh: Map<Near, Float>,
    val shank: Map<Near, Float>,
    val foot: Map<Near, Float>,
    val upperArm: Map<Near, Float>,
    val forearm: Map<Near, Float>,
    val hand: Map<Near, Float>,
    val facing: Int = 1,
    /** Main fermée sur une barre, ou à plat au sol. */
    val grip: Grip = Grip.FIST,
    /** Orteils retournés au sol (planche, pompe). */
    val tucked: Boolean = false,
    /**
     * Raccourci perspectif de chaque segment (0,15–1) : la longueur PROJETÉE dans le plan de profil
     * quand le segment en sort (coude écarté, genou ouvert vers la pointe du pied, bras tendus à une
     * prise large). Calculé par la projection du gréement 3D (`ProfileProjection`) ; l'os ne s'allonge
     * jamais.
     */
    val upperArmScale: Map<Near, Float> = ONE,
    val forearmScale: Map<Near, Float> = ONE,
    val thighScale: Map<Near, Float> = ONE,
    val shankScale: Map<Near, Float> = ONE,
    /**
     * Décalage de dessin du côté lointain (profondeur lisible, L-CL-24) : la cuisse et le bras lointains partent de la
     * hanche et de l'épaule décalées d'autant que leurs extrémités. Décaler la seule extrémité raccourcissait la corde du
     * membre et pliait le genou et le coude lointains de 15 à 27° sur un membre tendu (revue : « genoux souples »,
     * « bras cassés »).
     */
    val farShift: Vec = Vec(0f, 0f),
    /** Prise en supination : le poing fermé sur la barre est dessiné retourné (pouce et jointures de l'autre côté). */
    val supinated: Boolean = false,
    /** Mains entre les genoux (soulevé sumo) : la jambe proche, à l'extérieur de la main, passe devant le bras proche. */
    val armsInside: Boolean = false,
    /**
     * Omoplates (illustrations 2027, lot D) : déplacement de l'épaule par rapport au tronc, dans le repère du tronc
     * (x : vers l'avant = protraction, y : vers la tête = élévation ; unités du gréement). Zéro : l'épaule d'origine.
     */
    val scapula: Vec = Vec(0f, 0f),
    /**
     * Colonne courbée (25 octobre 2026), en radians : flexion lombaire et thoracique (+ le dos s'arrondit vers l'avant,
     * − il se creuse). [trunk] reste l'orientation du bassin ; la flexion s'accumule sur le bas puis le haut du tronc
     * ([SpineCurve]). Zéro (par défaut) : le tronc rigide d'avant, dessiné à l'identique.
     */
    val lumbar: Float = 0f,
    val thoracic: Float = 0f,
) {
    init {
        listOf(upperArmScale, forearmScale, thighScale, shankScale).forEach { m ->
            require(m.values.all { it in 0.15f..1.0001f }) { "Raccourci de segment hors de [0,15 ; 1]" }
        }
    }
    enum class Grip { FIST, FLAT }

    /** Repère du tronc : axe (hanche → épaule) et normale avant. */
    val trunkAxis get() = Vec.dir(trunk)
    val trunkFront get() = trunkAxis.rot(deg(90f) * facing)

    /** Tronc courbé : la flexion de la colonne est déclarée (sinon le tronc rigide, calculé comme avant). */
    val curved get() = lumbar != 0f || thoracic != 0f
    /** Orientation du haut du tronc (thorax) : celle du bassin pour un tronc rigide. */
    val trunkTop get() = if (curved) trunk + facing * (lumbar + thoracic) else trunk
    /** La colonne posée, ou null pour un tronc rigide. */
    val spine: SpineCurve? get() = if (curved) SpineCurve(hip, trunk, Bones.TRUNK, facing, lumbar, thoracic) else null
    /** Le repère du tronc dessiné (contour, bandes, appuis) : courbé avec la colonne. */
    fun torsoFrame() = SegmentFrame(hip, trunk, Bones.TRUNK, ProfileBody.TORSO, -facing, spine)

    fun trunkPoint(p: Point) = spine?.let { it.point(p.y / Bones.TRUNK) + it.front(p.y / Bones.TRUNK) * p.x }
        ?: (hip + trunkAxis * p.y + trunkFront * p.x)
    val shoulder get() = if (!curved) trunkPoint(Bones.SHOULDER) + trunkAxis * scapula.y + trunkFront * scapula.x
        else Vec.dir(trunkTop).let { axis -> trunkPoint(Bones.SHOULDER) + axis * scapula.y + axis.rot(deg(90f) * facing) * scapula.x }
    val neckBase get() = trunkPoint(Bones.NECK_BASE)
    val headPivot get() = neckBase + Vec.dir(neck) * Bones.NECK
    fun thighLength(s: Near) = Bones.THIGH * thighScale.getValue(s)
    fun shankLength(s: Near) = Bones.SHANK * shankScale.getValue(s)
    fun upperArmLength(s: Near) = Bones.UPPER_ARM * upperArmScale.getValue(s)
    fun forearmLength(s: Near) = Bones.FOREARM * forearmScale.getValue(s)
    /** Racine de la jambe et du bras de ce côté (le lointain est décalé de [farShift]). */
    fun hipOf(s: Near) = if (s == Near.FAR) hip + farShift else hip
    fun shoulderOf(s: Near) = if (s == Near.FAR) shoulder + farShift else shoulder
    fun knee(s: Near) = hipOf(s) + Vec.dir(thigh.getValue(s)) * thighLength(s)
    fun ankle(s: Near) = knee(s) + Vec.dir(shank.getValue(s)) * shankLength(s)
    fun elbow(s: Near) = shoulderOf(s) + Vec.dir(upperArm.getValue(s)) * upperArmLength(s)
    fun wrist(s: Near) = elbow(s) + Vec.dir(forearm.getValue(s)) * forearmLength(s)

    /** Angle intérieur d'une articulation (180° = tendue), pour l'amplitude affichée. */
    fun jointAngle(joint: Joint, s: Near = Near.NEAR): Float {
        val (a, b) = when (joint) {
            Joint.KNEE -> thigh.getValue(s) + PI.toFloat() to shank.getValue(s)
            Joint.ELBOW -> upperArm.getValue(s) + PI.toFloat() to forearm.getValue(s)
            Joint.HIP -> trunk to thigh.getValue(s)
            Joint.SHOULDER -> trunkTop to upperArm.getValue(s)
        }
        var d = ((a - b) * 180 / PI).toFloat() % 360f
        if (d < 0) d += 360f
        return if (d > 180f) 360f - d else d
    }

    fun lerp(o: Pose, t: Float): Pose {
        fun la(a: Float, b: Float): Float {
            var d = (b - a) % (2 * PI).toFloat()
            if (d > PI) d -= (2 * PI).toFloat()
            if (d < -PI) d += (2 * PI).toFloat()
            return a + d * t
        }
        fun lm(a: Map<Near, Float>, b: Map<Near, Float>) = Near.entries.associateWith { la(a.getValue(it), b.getValue(it)) }
        fun ls(a: Map<Near, Float>, b: Map<Near, Float>) = Near.entries.associateWith { a.getValue(it) + (b.getValue(it) - a.getValue(it)) * t }
        return Pose(hip + (o.hip - hip) * t, la(trunk, o.trunk), la(neck, o.neck), la(head, o.head), lm(thigh, o.thigh), lm(shank, o.shank),
            lm(foot, o.foot), lm(upperArm, o.upperArm), lm(forearm, o.forearm), lm(hand, o.hand), facing, if (t < 0.5f) grip else o.grip, tucked,
            ls(upperArmScale, o.upperArmScale), ls(forearmScale, o.forearmScale), ls(thighScale, o.thighScale), ls(shankScale, o.shankScale),
            farShift + (o.farShift - farShift) * t, if (t < 0.5f) supinated else o.supinated, if (t < 0.5f) armsInside else o.armsInside,
            scapula + (o.scapula - scapula) * t, lumbar + (o.lumbar - lumbar) * t, thoracic + (o.thoracic - thoracic) * t)
    }

    companion object {
        val ONE: Map<Near, Float> = mapOf(Near.NEAR to 1f, Near.FAR to 1f)
    }
}

enum class Joint(val labelFr: String) { KNEE("genou"), ELBOW("coude"), HIP("hanche"), SHOULDER("épaule") }

object IK {
    /**
     * Deux segments (l1, l2) de `root` à `target` ; `bend` = +1 ou -1 choisit le côté du coude/genou.
     * Cible hors de portée : le membre s'aligne au plus près, sans s'allonger.
     */
    fun twoBone(root: Vec, target: Vec, l1: Float, l2: Float, bend: Int): Pair<Float, Float> {
        val d = target - root
        val dist = d.length.coerceIn(kotlin.math.abs(l1 - l2) + 1e-3f, l1 + l2 - 1e-3f)
        val base = atan2(d.y, d.x)
        val a = acos(((l1 * l1 + dist * dist - l2 * l2) / (2 * l1 * dist)).coerceIn(-1f, 1f))
        val a1 = base - bend * a
        val mid = root + Vec.dir(a1) * l1
        val end = root + Vec.dir(base) * dist
        val a2 = atan2(end.y - mid.y, end.x - mid.x)
        return a1 to a2
    }
}

/**
 * Profil de rayons d'un segment : (t le long de l'os, demi-épaisseur avant, demi-épaisseur arrière),
 * t = 0 à l'articulation proximale, 1 à la distale. Le contour lisse passe par ces points.
 */
class RadiusProfile(private val knots: List<Triple<Float, Float, Float>>) {
    val t0 get() = knots.first().first
    val t1 get() = knots.last().first

    fun front(t: Float) = interp(t) { it.second }
    fun back(t: Float) = interp(t) { it.third }

    private fun interp(t: Float, f: (Triple<Float, Float, Float>) -> Float): Float {
        if (t <= knots.first().first) return f(knots.first())
        if (t >= knots.last().first) return f(knots.last())
        val i = knots.indexOfLast { it.first <= t }
        val p1 = knots[i]; val p2 = knots[i + 1]
        val p0 = knots.getOrElse(i - 1) { p1 }; val p3 = knots.getOrElse(i + 2) { p2 }
        val s = (t - p1.first) / (p2.first - p1.first)
        val a = f(p0); val b = f(p1); val c = f(p2); val d = f(p3)
        return 0.5f * (2 * b + (-a + c) * s + (2 * a - 5 * b + 4 * c - d) * s * s + (-a + 3 * b - 3 * c + d) * s * s * s)
    }
}

/**
 * Repère d'un segment posé : origine, direction de l'os, longueur, profil ; `frontSign` oriente l'avant. [spine] : l'os
 * suit une colonne courbée (tronc) au lieu d'une droite ; null, le calcul d'avant, inchangé.
 */
class SegmentFrame(val origin: Vec, val angle: Float, val length: Float, val profile: RadiusProfile, val frontSign: Int,
                   val spine: SpineCurve? = null) {
    private val axis = Vec.dir(angle)
    private val front = axis.rot(deg(-90f) * frontSign)

    /** u ∈ [-1 ; 1] : -1 bord arrière, +1 bord avant, 0 sur l'os. */
    fun at(t: Float, u: Float): Vec {
        val r = if (u >= 0) u * profile.front(t) else u * profile.back(t)
        spine?.let { return it.point(t) + it.front(t) * r }
        return origin + axis * (t * length) + front * r
    }

    fun outline(steps: Int = 18): List<Vec> {
        val ts = (0..steps).map { profile.t0 + (profile.t1 - profile.t0) * it / steps }
        return ts.map { at(it, 1f) } + ts.reversed().map { at(it, -1f) }
    }

    /** Bords avant et arrière entre `from` et `to` (bouts non tracés). */
    fun sides(from: Float, to: Float, steps: Int = 18): List<List<Vec>> {
        val ts = (0..steps).map { from + (to - from) * it / steps }
        return listOf(ts.map { at(it, 1f) }, ts.map { at(it, -1f) })
    }

    /** Bande musculaire entre deux bords u(t) ; sert au contour et aux fibres. */
    fun band(band: Band, steps: Int = 10): List<Vec> {
        val ts = (0..steps).map { band.t0 + (band.t1 - band.t0) * it / steps }
        return ts.map { at(it, band.hi(it)) } + ts.reversed().map { at(it, band.lo(it)) }
    }

    fun fibers(band: Band, steps: Int = 8): List<List<Vec>> = (1 until band.fibers + 1).map { k ->
        val f = k.toFloat() / (band.fibers + 1)
        (0..steps).map { i ->
            val t = band.t0 + (band.t1 - band.t0) * (0.06f + 0.88f * i / steps)
            at(t, band.lo(t) + (band.hi(t) - band.lo(t)) * f)
        }
    }
}

/**
 * Colonne courbée d'un tronc de profil (25 octobre 2026) : le bassin garde l'orientation [base] ; la flexion [lumbar]
 * s'accumule linéairement sur le bas du tronc (t de 0 à [LUMBAR_END]), la flexion [thoracic] sur le haut (jusqu'à
 * [THORACIC_END]) ; au-delà (épaules, base du cou), le thorax garde son orientation. Une flexion positive arrondit le dos
 * (le haut du tronc part vers l'avant, côté [facing]), négative le creuse. L'axe garde sa longueur : la colonne plie, elle
 * ne s'allonge pas. Hors de [0 ; 1] (fesses, base du cou), le prolongement suit la tangente du bout.
 */
class SpineCurve(val origin: Vec, val base: Float, val length: Float, val facing: Int, val lumbar: Float, val thoracic: Float) {
    private val samples: List<Vec> = buildList {
        var p = origin
        add(p)
        for (i in 0 until STEPS) {
            p += Vec.dir(angleAt((i + 0.5f) / STEPS)) * (length / STEPS)
            add(p)
        }
    }

    /** Orientation de l'axe à la hauteur [t] (0 bassin, 1 épaules). */
    fun angleAt(t: Float): Float {
        val l = (t / LUMBAR_END).coerceIn(0f, 1f)
        val h = ((t - LUMBAR_END) / (THORACIC_END - LUMBAR_END)).coerceIn(0f, 1f)
        return base + facing * (lumbar * l + thoracic * h)
    }

    fun point(t: Float): Vec = when {
        t <= 0f -> origin + Vec.dir(angleAt(0f)) * (t * length)
        t >= 1f -> samples.last() + Vec.dir(angleAt(1f)) * ((t - 1f) * length)
        else -> {
            val x = t * STEPS; val i = x.toInt().coerceAtMost(STEPS - 1); val f = x - i
            samples[i] + (samples[i + 1] - samples[i]) * f
        }
    }

    /** Normale avant (côté ventre) à la hauteur [t]. */
    fun front(t: Float): Vec = Vec.dir(angleAt(t)).rot(deg(90f) * facing)

    companion object {
        const val STEPS = 48
        const val LUMBAR_END = 0.45f
        const val THORACIC_END = 0.9f
    }
}

/**
 * Muscle (ou tendon) d'un segment : de t0 à t1, entre les bords `lo` (arrière) et `hi` (avant),
 * interpolés linéairement entre nœuds (t, u). Deux bandes voisines partagent un bord.
 */
data class Band(
    val structure: String,
    val t0: Float,
    val t1: Float,
    val loKnots: List<Pair<Float, Float>>,
    val hiKnots: List<Pair<Float, Float>>,
    val fibers: Int = 5,
    val tendon: Boolean = false,
) {
    fun lo(t: Float) = lin(loKnots, t)
    fun hi(t: Float) = lin(hiKnots, t)

    private fun lin(k: List<Pair<Float, Float>>, t: Float): Float {
        if (t <= k.first().first) return k.first().second
        if (t >= k.last().first) return k.last().second
        val i = k.indexOfLast { it.first <= t }
        val (ta, ua) = k[i]; val (tb, ub) = k[i + 1]
        return ua + (ub - ua) * (t - ta) / (tb - ta)
    }

    companion object {
        /** Bande à bords constants, effilée aux extrémités (tendons). */
        fun of(structure: String, t0: Float, t1: Float, lo: Float, hi: Float, fibers: Int = 5, taper: Float = 0.25f, tendon: Boolean = false): Band {
            val mid = (lo + hi) / 2
            val tl = t0 + (t1 - t0) * 0.18f; val th = t1 - (t1 - t0) * 0.18f
            return Band(structure, t0, t1,
                listOf(t0 to mid + (lo - mid) * taper, tl to lo, th to lo, t1 to mid + (lo - mid) * taper),
                listOf(t0 to mid + (hi - mid) * taper, tl to hi, th to hi, t1 to mid + (hi - mid) * taper), fibers, tendon)
        }
    }
}

/** Courbes lisses (Catmull-Rom → Bézier) vers le format de chemin du moteur anatomique. */
object Smooth {
    fun closed(points: List<Vec>): VectorPath {
        val m = points.size
        val cmds = mutableListOf<PathCommand>(PathCommand.MoveTo(points[0].x, points[0].y))
        for (i in 0 until m) {
            val p0 = points[(i - 1 + m) % m]; val p1 = points[i]; val p2 = points[(i + 1) % m]; val p3 = points[(i + 2) % m]
            cmds += PathCommand.CubicTo(p1.x + (p2.x - p0.x) / 6, p1.y + (p2.y - p0.y) / 6, p2.x - (p3.x - p1.x) / 6, p2.y - (p3.y - p1.y) / 6, p2.x, p2.y)
        }
        cmds += PathCommand.Close
        return VectorPath.of(cmds)
    }

    fun open(points: List<Vec>): List<PathCommand> {
        val ext = listOf(points.first()) + points + listOf(points.last())
        val cmds = mutableListOf<PathCommand>(PathCommand.MoveTo(points[0].x, points[0].y))
        for (i in 1 until ext.size - 2) {
            val p0 = ext[i - 1]; val p1 = ext[i]; val p2 = ext[i + 1]; val p3 = ext[i + 2]
            cmds += PathCommand.CubicTo(p1.x + (p2.x - p0.x) / 6, p1.y + (p2.y - p0.y) / 6, p2.x - (p3.x - p1.x) / 6, p2.y - (p3.y - p1.y) / 6, p2.x, p2.y)
        }
        return cmds
    }

    fun lines(lines: List<List<Vec>>): VectorPath? = lines.filter { it.size >= 2 }.flatMap(::open).takeIf { it.isNotEmpty() }?.let(VectorPath::of)

    fun circle(c: Vec, r: Float): VectorPath = ellipse(c, r, r)

    fun ellipse(c: Vec, rx: Float, ry: Float, angle: Float = 0f): VectorPath =
        closed((0 until 16).map { i -> val a = 2 * PI.toFloat() * i / 16; c + Vec(cos(a) * rx, sin(a) * ry).rot(angle) })

    /** Polygone (coins nets) — matériel. */
    fun polygon(points: List<Vec>): VectorPath =
        VectorPath.of(listOf(PathCommand.MoveTo(points[0].x, points[0].y)) + points.drop(1).map { PathCommand.LineTo(it.x, it.y) } + PathCommand.Close)

    fun roundRect(c: Vec, w: Float, h: Float, r: Float, angle: Float = 0f): VectorPath {
        val pts = mutableListOf<Vec>()
        val corners = listOf(Vec(w / 2 - r, h / 2 - r) to 0f, Vec(-w / 2 + r, h / 2 - r) to 90f, Vec(-w / 2 + r, -h / 2 + r) to 180f, Vec(w / 2 - r, -h / 2 + r) to 270f)
        corners.forEach { (cc, start) -> for (k in 0..3) { val a = deg(start + 30f * k); pts += c + (cc + Vec(cos(a) * r, sin(a) * r)).rot(angle) } }
        return polygon(pts)
    }
}
