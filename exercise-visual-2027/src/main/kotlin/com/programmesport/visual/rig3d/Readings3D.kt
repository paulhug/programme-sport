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

/**
 * Une lecture suivie sur toute la répétition (de la première à la dernière phase du guide) : ce qui
 * rend le mouvement **inspectable**, pas seulement une image. Valeurs du gréement, pas de la personne.
 */
data class ReadingCourse(
    val key: String,
    val labelFr: String,
    /** Phases du gréement, dans l'ordre du mouvement. */
    val phases: List<Float>,
    /** Valeur à chaque phase ; `null` là où la lecture ne se lit pas (écartement trop tôt dans la descente). */
    val values: List<Float?>,
    /** Même lecture avec la posture fautive montrée, s'il y en a une. */
    val faultValues: List<Float?>?,
    /** « Entre 4° et 118° de « Départ » à « Contact » » */
    val rangeFr: String,
    val faultRangeFr: String?,
    val descriptionFr: String,
    /** Les phases nommées du guide, à leur place le long du mouvement (0 → 1). */
    val marks: List<Pair<Float, String>> = emptyList(),
    /** Quand la lecture ne se lit pas dès le début : « Ne se lit qu'à partir de « Descente ». » — dit à l'écran, pas seulement à TalkBack. */
    val gapFr: String? = null,
) {
    val start get() = phases.first()
    val end get() = phases.last()
    /** Position (0 → 1, gauche → droite) d'une phase du gréement le long du mouvement. */
    fun along(phase: Float) = if (end == start) 0f else ((phase - start) / (end - start)).coerceIn(0f, 1f)
    /** Phase du gréement à une position le long du mouvement. */
    fun phaseAt(along: Float) = start + (end - start) * along.coerceIn(0f, 1f)
}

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
            "leg_press", "reverse_lunge", "goblet_squat" -> listOf(kneeFlex(p), trunkThigh(p), ankle(p))
            "hip_thrust" -> listOf(kneeFlex(p), trunkThigh(p))
            "front_plank" -> listOf(
                elbowFlex(p),
                Reading3("line", "Ligne du corps", "${bodyLineMm(p).roundToInt()} mm",
                    "Écart des hanches à la droite épaules–chevilles", guideFr = "corps aligné",
                    joint = Joint3(JointKind.PELVIS, null), value = bodyLineMm(p)),
            )
            "lat_pulldown" -> listOf(elbowFlex(p), trunkThigh(p))
            "bar_row" -> listOf(elbowFlex(p), trunkThigh(p))
            "bar_rdl" -> listOf(kneeFlex(p), trunkThigh(p), elbowFlex(p))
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
            // L-CL-47 : lectures minimales pour guides proposés à l'admission (angles du gréement, pas biomécanique pro).
            "farmer", "bulgarian_split", "db_step_up", "box_jump", "bear_crawl" -> listOf(kneeFlex(p), trunkThigh(p), elbowFlex(p))
            "burpee" -> listOfNotNull(
                elbowFlex(p),
                Reading3("line", "Ligne du corps", "${bodyLineMm(p).roundToInt()} mm",
                    "Écart des hanches à la droite épaules–chevilles", guideFr = "corps aligné", joint = Joint3(JointKind.PELVIS, null), value = bodyLineMm(p)),
            )
            "hanging_knee" -> listOf(
                elbowFlex(p),
                Reading3("raise", "Bras levés", d(Angles3.shoulderElevation(p, R)), "Bras par rapport au tronc",
                    joint = Joint3(JointKind.SHOULDER, R), bestView = NamedView.FRONT, value = Angles3.shoulderElevation(p, R)),
                trunkThigh(p),
            )
            else -> emptyList()
        }
    }

    private fun fmt(key: String, v: Float) = if (key == "line") "${v.roundToInt()} mm" else d(v)

    /**
     * La lecture [key] suivie d'un bout à l'autre du mouvement, dans l'ordre des phases du guide (le
     * soulevé de terre part du sol) : l'amplitude, où elle se joue, et ce que la faute change. `null`
     * si ce mouvement n'a pas cette lecture.
     */
    fun course(m: Motion3D, key: String, fault: Fault3? = null, samples: Int = 33): ReadingCourse? {
        val ordered = m.motion.phases
        val start = ordered.first().at; val end = ordered.last().at
        val at = (0 until samples).map { start + (end - start) * it / (samples - 1f) }
        fun series(f: Fault3?) = at.map { ph -> of(m, ph, f).firstOrNull { it.key == key }?.value }
        val values = series(null)
        val first = values.indices.firstNotNullOfOrNull { i -> values[i]?.let { i } } ?: return null
        val label = of(m, at[first]).first { it.key == key }.labelFr
        val faultValues = fault?.let { series(it) }
        fun range(v: List<Float?>): String {
            val known = v.filterNotNull()
            val lo = fmt(key, known.min()); val hi = fmt(key, known.max())
            return if (lo == hi) "$lo tout du long" else "entre $lo et $hi"
        }
        val from = ordered.first().labelFr; val to = ordered.last().labelFr
        val span = "${range(values)}, de « $from » à « $to »"
        val rangeFr = span.replaceFirstChar { it.uppercase() }
        val faultRangeFr = faultValues?.takeIf { v -> v.any { it != null } }?.let { "Avec la faute : ${range(it)}" }
        // Où la lecture commence : à une phase nommée, ou « pas tout au début » (articulation presque tendue).
        val startsAt = ordered.minBy { kotlin.math.abs(it.at - at[first]) }
        val gapFr = when {
            first == 0 -> null
            startsAt == ordered.first() -> "ne se lit pas tout au début, segment presque dans l'axe"
            else -> "ne se lit qu'à partir de « ${startsAt.labelFr} »"
        }
        val gap = gapFr?.let { " ; $it" } ?: ""
        // « + 0f » : jamais de -0 quand le mouvement va de 1 vers 0.
        val marks = ordered.map { (if (end == start) 0f else (it.at - start) / (end - start) + 0f) to it.labelFr }
        return ReadingCourse(key, label, at, values, faultValues, rangeFr, faultRangeFr, marks = marks, gapFr = gapFr?.let { it.replaceFirstChar { c -> c.uppercase() } + "." }, descriptionFr =
            "$label au fil du mouvement : $span$gap." +
                (if (fault != null && faultRangeFr != null) " $faultRangeFr (${fault.titleFr.replaceFirstChar { it.lowercase() }})." else ""))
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
