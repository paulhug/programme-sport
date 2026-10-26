package com.programmesport.visual.rig3d

import com.programmesport.visual.Bones
import com.programmesport.visual.Pose
import com.programmesport.visual.UNIT_MM
import kotlin.math.asin
import kotlin.math.atan2

/**
 * Gréement 3D (P0 du contrat EXERCISE-VISUALS-2027 §12) : les **mêmes os** que la figure de profil
 * ([Bones], longueurs canoniques), deux côtés réels au lieu d'un membre « lointain » décalé, et les
 * largeurs que le profil ne pouvait pas dire.
 *
 * Largeurs : approximations de conception pour un adulte de 1,80 m dans le repère de l'atlas, **pas
 * des mesures sourcées** ; elles fixent la géométrie, elles ne prétendent rien sur une personne.
 */
object Body3D {
    /** Demi-écart des centres des articulations de hanche (≈ 8,8 cm). */
    const val HIP_HALF = 46f
    /** Demi-écart des centres des articulations d'épaule (≈ 17,6 cm). */
    const val SHOULDER_HALF = 92f
    /** Talon et pointe le long du pied, sole sous la cheville : mêmes repères que le profil (GuideRig). */
    const val HEEL_BACK = 24f
    const val TOE_FRONT = 100f
    /** Tête des métatarsiens (appui de l'avant-pied), sur la sole. */
    const val BALL_FRONT = 72f
    /** Orteils, de la tête des métatarsiens au bout (≈ 5 cm). */
    const val TOES = 28f
    const val TOE_DROP = 6f
    /** Poignet → articulations des doigts (poing, main à plat). */
    const val HAND = 26f
    /** Écart toléré pour dire qu'un contact tient (≈ 1 mm). */
    const val CONTACT_TOLERANCE = 0.5f
    /** Allonge maximale d'un bras ou d'une jambe : tendu sans verrou forcé ([Bones.STRAIGHT_SLACK] sous la longueur des deux os). */
    fun reach(l1: Float, l2: Float) = l1 + l2 - Bones.STRAIGHT_SLACK
}

/** Côté du corps. Une personne tournée vers la droite de l'écran montre son côté droit à l'œil (+z). */
enum class Side(val sign: Int, val labelFr: String) { RIGHT(1, "droit"), LEFT(-1, "gauche") }

/** `heel` et `ball` sont sur la sole (talon, tête des métatarsiens) ; `toe` est le bout des orteils, un peu relevé. */
data class Leg3(val hip: Vec3, val knee: Vec3, val ankle: Vec3, val heel: Vec3, val ball: Vec3, val toe: Vec3) {
    val footDir get() = (ball - heel).normalized()
}

data class Arm3(val shoulder: Vec3, val elbow: Vec3, val wrist: Vec3, val knuckles: Vec3)

/**
 * Posture 3D complète. Le tronc est un segment rigide (hanches → épaules), comme sur le profil ;
 * `axis` va des hanches aux épaules, `front` sort de la poitrine, `right` vers le côté droit.
 */
data class Pose3D(
    val pelvis: Vec3,
    val axis: Vec3,
    val front: Vec3,
    val neckBase: Vec3,
    val headPivot: Vec3,
    val headUp: Vec3,
    val headFront: Vec3,
    val legs: Map<Side, Leg3>,
    val arms: Map<Side, Arm3>,
    val grip: Pose.Grip,
) {
    val right: Vec3 get() = (axis cross front).normalized()
    val shoulderCenter: Vec3 get() = (arms.getValue(Side.RIGHT).shoulder + arms.getValue(Side.LEFT).shoulder) * 0.5f

    fun leg(s: Side) = legs.getValue(s)
    fun arm(s: Side) = arms.getValue(s)

    /** Toutes les articulations nommées, pour la projection, le toucher et les tests. */
    fun joints(): Map<Joint3, Vec3> = buildMap {
        put(Joint3(JointKind.PELVIS, null), pelvis)
        put(Joint3(JointKind.NECK, null), neckBase)
        put(Joint3(JointKind.HEAD, null), headPivot)
        Side.entries.forEach { s ->
            val l = leg(s); val a = arm(s)
            put(Joint3(JointKind.HIP, s), l.hip); put(Joint3(JointKind.KNEE, s), l.knee); put(Joint3(JointKind.ANKLE, s), l.ankle)
            put(Joint3(JointKind.HEEL, s), l.heel); put(Joint3(JointKind.TOE, s), l.toe)
            put(Joint3(JointKind.SHOULDER, s), a.shoulder); put(Joint3(JointKind.ELBOW, s), a.elbow); put(Joint3(JointKind.WRIST, s), a.wrist)
            put(Joint3(JointKind.HAND, s), a.knuckles)
        }
    }

    fun map(f: (Vec3) -> Vec3) = copy(
        pelvis = f(pelvis), neckBase = f(neckBase), headPivot = f(headPivot),
        legs = legs.mapValues { (_, l) -> Leg3(f(l.hip), f(l.knee), f(l.ankle), f(l.heel), f(l.ball), f(l.toe)) },
        arms = arms.mapValues { (_, a) -> Arm3(f(a.shoulder), f(a.elbow), f(a.wrist), f(a.knuckles)) },
    )
}

enum class JointKind(val labelFr: String) {
    PELVIS("bassin"), NECK("base du cou"), HEAD("tête"), HIP("hanche"), KNEE("genou"), ANKLE("cheville"), HEEL("talon"), TOE("pointe du pied"),
    SHOULDER("épaule"), ELBOW("coude"), WRIST("poignet"), HAND("main")
}

data class Joint3(val kind: JointKind, val side: Side?) {
    val labelFr get() = kind.labelFr + (side?.let { " " + it.labelFr } ?: "")
    val key get() = kind.name.lowercase() + (side?.let { "-" + it.name.lowercase() } ?: "")
}

/**
 * Angles anatomiques mesurés **dans le plan de chaque articulation** (pas à l'écran) : c'est ce que le
 * profil ne pouvait pas faire pour un coude écarté. Conventions : flexion positive, 0 = membre tendu.
 */
object Angles3 {
    /** Flexion d'une charnière (genou, coude) : 180° − angle intérieur. */
    fun flexion(root: Vec3, mid: Vec3, end: Vec3) = 180f - angleDeg(root - mid, end - mid)

    fun knee(p: Pose3D, s: Side) = p.leg(s).let { flexion(it.hip, it.knee, it.ankle) }
    fun elbow(p: Pose3D, s: Side) = p.arm(s).let { flexion(it.shoulder, it.elbow, it.wrist) }

    /** Flexion de hanche dans le plan sagittal du bassin (cuisse vers l'avant > 0, en arrière < 0). */
    fun hipFlexion(p: Pose3D, s: Side): Float {
        val d = (p.leg(s).knee - p.leg(s).hip).normalized()
        return Math.toDegrees(atan2((d dot p.front).toDouble(), (d dot -p.axis).toDouble())).toFloat()
    }

    /** Abduction de hanche : cuisse écartée du plan sagittal, vers l'extérieur > 0. */
    fun hipAbduction(p: Pose3D, s: Side): Float {
        val d = (p.leg(s).knee - p.leg(s).hip).normalized()
        return Math.toDegrees(asin(((d dot p.right) * s.sign).coerceIn(-1f, 1f)).toDouble()).toFloat()
    }

    /** Flexion dorsale de cheville : pointe remontée vers le tibia > 0 (pied à angle droit = 0). */
    fun ankleDorsiflexion(p: Pose3D, s: Side): Float = p.leg(s).let { 90f - angleDeg(it.knee - it.ankle, it.footDir) }

    /** Élévation du bras par rapport au tronc (bras le long du corps = 0, au-dessus de la tête = 180). */
    fun shoulderElevation(p: Pose3D, s: Side) = p.arm(s).let { angleDeg(it.elbow - it.shoulder, -p.axis) }

    /** Bras passé derrière le plan du tronc (> 0) ; devant (< 0). */
    fun shoulderBehind(p: Pose3D, s: Side): Float {
        val d = (p.arm(s).elbow - p.arm(s).shoulder).normalized()
        return Math.toDegrees(asin((-(d dot p.front)).coerceIn(-1f, 1f)).toDouble()).toFloat()
    }

    /**
     * Écartement du coude « vu de dessus » (guides : 45–70° au développé couché, ≈ 45° à la pompe) :
     * angle, dans le plan du tronc (axe × côté), entre le bras et l'axe du tronc dirigé vers les
     * hanches. 0 = coude collé au corps, 90 = bras en T. `null` si le bras est presque perpendiculaire
     * à ce plan (vu de dessus, il n'a alors pas de direction lisible).
     */
    /** Part du bras visible de dessus (sin 30°) au-dessous de laquelle l'écartement n'est pas lu. */
    const val FLARE_READABLE = 0.5f

    fun elbowFlare(p: Pose3D, s: Side): Float? {
        val d = inPlane(p.arm(s).elbow - p.arm(s).shoulder, p.front)
        // Bras presque dans l'axe du buste (barre en haut, bras tendus) : vu de dessus, le bras n'est qu'un point et
        // l'angle ne dit plus rien (il valait 86° au début de la descente). Lisible à partir de 30° de l'axe.
        if (d.length < Bones.UPPER_ARM * FLARE_READABLE) return null
        return Math.toDegrees(atan2(((d dot p.right) * s.sign).toDouble(), (d dot -p.axis).toDouble())).toFloat()
    }

    /**
     * Le genou suit-il la pointe du pied ? Écart (°) entre le plan de la jambe (hanche, genou, cheville)
     * et la direction du pied ; 0 = genou exactement dans l'axe des orteils. `null` jambe presque tendue.
     */
    fun kneeTracking(p: Pose3D, s: Side): Float? {
        val l = p.leg(s)
        val n = ((l.knee - l.hip) cross (l.ankle - l.knee))
        if (n.length < 1e-3f * Bones.THIGH * Bones.SHANK || knee(p, s) < 8f) return null
        // Angle entre la direction du pied et le plan de la jambe : 0 quand le pied est dans ce plan.
        return Math.toDegrees(asin(kotlin.math.abs(l.footDir dot n.normalized()).coerceIn(0f, 1f).toDouble())).toFloat()
    }

    /** Inclinaison d'un segment par rapport à la verticale, vue dans un plan (normale [view]). */
    fun fromVertical(a: Vec3, b: Vec3, view: Vec3): Float {
        val d = inPlane(b - a, view)
        return if (d.length < 1e-4f) 0f else angleDeg(d, Vec3.DOWN).let { if (it > 90f) 180f - it else it }
    }
}

/** Bornes de plausibilité du gréement (garde-fous contre une posture impossible), **pas des normes cliniques**. */
object Limits3 {
    data class Range(val labelFr: String, val min: Float, val max: Float)

    val KNEE = Range("flexion du genou", -5f, 155f)
    val ELBOW = Range("flexion du coude", -5f, 150f)
    /** Le tronc est un seul segment : l'angle mesuré est tronc–cuisse, bassin et bas du dos compris. */
    val HIP_FLEXION = Range("angle tronc–cuisse", -25f, 140f)
    val HIP_ABDUCTION = Range("abduction de hanche", -20f, 50f)
    val ANKLE = Range("flexion dorsale de cheville", -60f, 45f)
    val SHOULDER_BEHIND = Range("bras derrière le tronc", -95f, 50f)

    data class Breach(val joint: String, val range: Range, val value: Float)

    fun check(p: Pose3D): List<Breach> = Side.entries.flatMap { s ->
        listOfNotNull(
            breach("genou ${s.labelFr}", KNEE, Angles3.knee(p, s)),
            breach("coude ${s.labelFr}", ELBOW, Angles3.elbow(p, s)),
            breach("hanche ${s.labelFr}", HIP_FLEXION, Angles3.hipFlexion(p, s)),
            breach("hanche ${s.labelFr}", HIP_ABDUCTION, Angles3.hipAbduction(p, s)),
            breach("cheville ${s.labelFr}", ANKLE, Angles3.ankleDorsiflexion(p, s)),
            breach("épaule ${s.labelFr}", SHOULDER_BEHIND, Angles3.shoulderBehind(p, s)),
        )
    }

    private fun breach(j: String, r: Range, v: Float) = if (v < r.min || v > r.max) Breach(j, r, v) else null
}

/**
 * Invariants vérifiables d'une posture 3D, en millimètres : longueurs d'os conservées, contacts tenus,
 * symétrie gauche/droite, amplitudes plausibles. Une posture qui en viole un n'est jamais dessinée en
 * silence : les tests la refusent.
 */
object Invariants3 {
    data class Report(
        val boneErrorMm: Float,
        val contactErrorMm: Float,
        val symmetryErrorMm: Float,
        val breaches: List<Limits3.Breach>,
    ) {
        val ok get() = boneErrorMm < 0.5f && contactErrorMm < Body3D.CONTACT_TOLERANCE * UNIT_MM && symmetryErrorMm < 0.5f && breaches.isEmpty()
    }

    /** Un contact : un point du corps et l'endroit où il doit être (barre, sol). */
    data class Contact(val labelFr: String, val body: Vec3, val target: Vec3) {
        val errorMm get() = body.distanceTo(target) * UNIT_MM
    }

    fun boneErrorMm(p: Pose3D): Float = Side.entries.maxOf { s ->
        val l = p.leg(s); val a = p.arm(s)
        maxOf(
            kotlin.math.abs(l.hip.distanceTo(l.knee) - Bones.THIGH), kotlin.math.abs(l.knee.distanceTo(l.ankle) - Bones.SHANK),
            kotlin.math.abs(a.shoulder.distanceTo(a.elbow) - Bones.UPPER_ARM), kotlin.math.abs(a.elbow.distanceTo(a.wrist) - Bones.FOREARM),
        )
    } * UNIT_MM

    /** Miroir par le plan sagittal du bassin : chaque articulation gauche est le reflet de la droite. */
    fun symmetryErrorMm(p: Pose3D, kinds: Set<JointKind> = JointKind.entries.toSet()): Float {
        val n = p.right; val o = p.pelvis
        fun mirror(v: Vec3) = v - n * (2 * ((v - o) dot n))
        val j = p.joints()
        return JointKind.entries.filter { k -> k in kinds && j.containsKey(Joint3(k, Side.RIGHT)) }.maxOf { k ->
            mirror(j.getValue(Joint3(k, Side.RIGHT))).distanceTo(j.getValue(Joint3(k, Side.LEFT)))
        } * UNIT_MM
    }

    fun check(p: Pose3D, contacts: List<Contact>, mirrored: Set<JointKind> = JointKind.entries.toSet()) = Report(
        boneErrorMm(p), contacts.maxOfOrNull { it.errorMm } ?: 0f, symmetryErrorMm(p, mirrored), Limits3.check(p),
    )
}
