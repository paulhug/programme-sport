package com.programmesport.visual.rig3d

import com.programmesport.visual.UNIT_MM
import kotlin.math.roundToInt

/**
 * Une lecture du mouvement, mesurée **sur le gréement** (pas sur la personne) dans le plan de
 * l'articulation : ce que la 3D rend inspectable et que le profil ne pouvait pas dire juste (un coude
 * écarté y paraissait moins plié qu'il ne l'est).
 */
data class Reading3(
    val key: String,
    val labelFr: String,
    val valueFr: String,
    /** Où l'angle se lit (plan, vue). */
    val whereFr: String,
    /** La consigne du guide qu'elle illustre, s'il y en a une chiffrée. */
    val guideFr: String? = null,
    /** L'articulation à montrer quand on choisit la lecture. */
    val joint: Joint3? = null,
    /** Vue où elle se lit le mieux. */
    val bestView: NamedView = NamedView.PROFILE,
    val value: Float = 0f,
)

object Readings3D {
    private val R = Side.RIGHT
    private fun d(v: Float) = "${v.roundToInt()}°"

    private fun kneeFlex(p: Pose3D) = Reading3("knee", "Flexion du genou", d(Angles3.knee(p, R)), "Dans le plan de la jambe",
        joint = Joint3(JointKind.KNEE, R), value = Angles3.knee(p, R))
    private fun elbowFlex(p: Pose3D) = Reading3("elbow", "Flexion du coude", d(Angles3.elbow(p, R)), "Dans le plan du bras, même coude écarté",
        joint = Joint3(JointKind.ELBOW, R), bestView = NamedView.THREE_QUARTER, value = Angles3.elbow(p, R))
    private fun trunkThigh(p: Pose3D) = Reading3("hip", "Angle tronc–cuisse", d(Angles3.hipFlexion(p, R)), "Bassin et bas du dos compris (le tronc est un seul segment)",
        joint = Joint3(JointKind.HIP, R), value = Angles3.hipFlexion(p, R))
    private fun ankle(p: Pose3D) = Reading3("ankle", "Flexion de cheville", d(Angles3.ankleDorsiflexion(p, R)), "Tibia vers la pointe du pied",
        joint = Joint3(JointKind.ANKLE, R), value = Angles3.ankleDorsiflexion(p, R))

    /** Les lectures utiles de ce mouvement à cette phase ; l'écartement des coudes seulement quand le guide en parle. */
    fun of(m: Motion3D, phase: Float, fault: Fault3? = null): List<Reading3> {
        val f = m.frame(phase, fault); val p = f.pose
        val flare = Angles3.elbowFlare(p, R)
        return when (m.exerciseId) {
            "bench" -> listOfNotNull(
                elbowFlex(p),
                flare?.takeIf { phase >= 0.3f }?.let { Reading3("flare", "Écartement des coudes", d(it), "Vu de dessus, entre le bras et le buste",
                    guideFr = "45 à 70° du buste", joint = Joint3(JointKind.ELBOW, R), bestView = NamedView.TOP, value = it) },
                Reading3("forearm", "Avant-bras", d(Angles3.fromVertical(p.arm(R).elbow, p.arm(R).wrist, Vec3.X)),
                    "Écart à la verticale, vu des pieds", guideFr = "vertical en bas", joint = Joint3(JointKind.WRIST, R), bestView = NamedView.FRONT,
                    value = Angles3.fromVertical(p.arm(R).elbow, p.arm(R).wrist, Vec3.X)),
            )
            "pullup" -> listOf(
                elbowFlex(p),
                Reading3("raise", "Bras levés", d(Angles3.shoulderElevation(p, R)), "Bras par rapport au tronc (180° = au-dessus de la tête)",
                    joint = Joint3(JointKind.SHOULDER, R), bestView = NamedView.FRONT, value = Angles3.shoulderElevation(p, R)),
            )
            "back_squat" -> listOfNotNull(
                kneeFlex(p), trunkThigh(p), ankle(p),
                Angles3.kneeTracking(p, R)?.let { Reading3("tracking", "Genou et pointe du pied", d(it),
                    "Écart entre le genou et l'axe du pied (0° = dans l'axe)", guideFr = "dans l'axe des pointes", joint = Joint3(JointKind.KNEE, R),
                    bestView = NamedView.FRONT, value = it) },
            )
            "deadlift" -> listOf(kneeFlex(p), trunkThigh(p),
                Reading3("arms", "Bras", d(Angles3.fromVertical(p.arm(R).shoulder, p.arm(R).wrist, Vec3.Z)),
                    "Écart à la verticale, de profil ; la barre pend aux mains", guideFr = "épaules légèrement devant la barre", joint = Joint3(JointKind.SHOULDER, R),
                    value = Angles3.fromVertical(p.arm(R).shoulder, p.arm(R).wrist, Vec3.Z)))
            "pushup" -> listOfNotNull(
                elbowFlex(p),
                flare?.takeIf { phase >= 0.2f }?.let { Reading3("flare", "Écartement des coudes", d(it), "Vu de dessus, entre le bras et le buste",
                    guideFr = "≈ 45° du buste", joint = Joint3(JointKind.ELBOW, R), bestView = NamedView.TOP, value = it) },
                Reading3("line", "Ligne du corps", "${bodyLineMm(p).roundToInt()} mm",
                    "Écart des hanches à la droite épaules–chevilles", guideFr = "corps aligné", joint = Joint3(JointKind.PELVIS, null), value = bodyLineMm(p)),
            )
            else -> emptyList()
        }
    }

    /** Écart du bassin à la droite épaules–chevilles (mm) : 0 = gainé en planche. */
    fun bodyLineMm(p: Pose3D): Float {
        val a = (p.leg(Side.RIGHT).ankle + p.leg(Side.LEFT).ankle) * 0.5f
        val s = p.shoulderCenter
        val u = (s - a).normalized()
        val v = p.pelvis - a
        return (v - u * (v dot u)).length * UNIT_MM
    }
}
