package com.programmesport.visual.rig3d

import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.guide.Anchor
import com.programmesport.visual.guide.Guides
import com.programmesport.visual.guide.Stage
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Une faute expliquée sur le gréement (EXERCISE-VISUALS-2027 §12.8) : le texte de l'erreur **du guide**
 * (ce qu'on voit, le risque, la correction), le moment et la vue où elle se lit, et ce qui change vraiment
 * sur le gréement à cet endroit du corps. Positions du gréement de démonstration, pas une mesure de la
 * personne ; aucune validation biomécanique.
 */
data class FaultStudy(
    val fault: Fault3,
    val titleFr: String,
    val seeFr: String?,
    val riskFr: String?,
    val fixFr: String?,
    /** Phase du gréement où la faute s'écarte le plus du guide, parmi les étapes que le guide lui donne. */
    val phase: Float,
    val phaseFr: String,
    val view: NamedView,
    /** La lecture qui dit la faute, s'il y en a une qui change nettement à l'endroit concerné. */
    val readingKey: String?,
    /** « En « Contact », écartement des coudes : 67° selon le guide, 90° avec la faute. » */
    val measureFr: String,
    /** La faute franchit une borne de plausibilité du gréement : dit, jamais caché. */
    val beyondFr: String?,
    /** Les phases où le guide place l'erreur (ses étapes). */
    val stagePhases: List<Float>,
    val descriptionFr: String,
)

object FaultStudies {
    /** Écart à partir duquel une lecture « change nettement » : 4° ou 15 mm. */
    private fun scale(key: String) = if (key == "line") 15f else 4f
    private fun fmt(key: String, v: Float) = if (key == "line") "${v.roundToInt()} mm" else "${v.roundToInt()}°"
    private fun cm(units: Float) = (units * UNIT_MM / 10f).roundToInt()

    /** Les phases du gréement où le guide place l'erreur (0 = bras ou jambes tendus / suspension, 1 = bas, ou menton au-dessus). */
    fun stagePhases(m: Motion3D, stages: List<Stage>): List<Float> {
        val first = m.motion.phases.first().at
        val all = listOf(0f, 0.5f, 1f)
        return stages.flatMap { st ->
            when (st) {
                Stage.SETUP, Stage.START -> listOf(first)
                Stage.ECCENTRIC, Stage.CONCENTRIC -> listOf(0.5f)
                Stage.BOTTOM, Stage.TOP_PAUSE -> listOf(1f)
                Stage.LOCKOUT, Stage.RACK -> listOf(0f)
                Stage.ALL -> all
            }
        }.distinct().ifEmpty { all }
    }

    /** Les articulations qui disent une région du corps nommée par le guide. */
    private fun kinds(region: Anchor?): Set<JointKind> = when (region) {
        Anchor.HEAD, Anchor.CHIN, Anchor.NECK, Anchor.EYES -> setOf(JointKind.HEAD, JointKind.NECK)
        Anchor.PELVIS, Anchor.GLUTES, Anchor.LOWER_BACK, Anchor.ABDOMEN -> setOf(JointKind.PELVIS, JointKind.HIP)
        Anchor.UPPER_BACK, Anchor.SHOULDER, Anchor.SCAPULA, Anchor.CHEST -> setOf(JointKind.SHOULDER, JointKind.HIP, JointKind.NECK)
        Anchor.KNEE, Anchor.SHIN -> setOf(JointKind.KNEE)
        Anchor.HEEL, Anchor.FOOT, Anchor.TOES, Anchor.ANKLE -> setOf(JointKind.ANKLE, JointKind.HEEL, JointKind.TOE)
        Anchor.ELBOW, Anchor.FOREARM -> setOf(JointKind.ELBOW, JointKind.WRIST)
        Anchor.HAND, Anchor.WRIST -> setOf(JointKind.WRIST, JointKind.HAND)
        else -> emptySet()
    }

    /** « tête : 4 cm plus haut que selon le guide » (sans accord : un libellé d'articulation peut être masculin ou féminin). */
    private fun moved(label: String, v: Vec3, phaseFr: String): String? {
        val n = cm(v.length)
        if (n < 1) return null
        // y vers le bas : un déplacement surtout vertical se dit « plus haut » ou « plus bas ».
        val how = when {
            abs(v.y) > 0.7f * v.length -> if (v.y < 0) "$n cm plus haut que selon le guide" else "$n cm plus bas que selon le guide"
            else -> "à $n cm de sa place selon le guide"
        }
        return "En « $phaseFr », $label : $how."
    }

    /**
     * Ce que la posture fautive franchit à cette phase : une borne de plausibilité du gréement (pas une limite
     * médicale). `null` si rien n'est franchi. C'est souvent la faute elle-même (cambrure, dos qui s'effondre).
     */
    fun beyondFr(m: Motion3D, fault: Fault3, phase: Float): String? =
        Limits3.check(m.frame(phase, fault).pose).distinctBy { it.range }.takeIf { it.isNotEmpty() }
            ?.joinToString(" ; ", "Au-delà des bornes de plausibilité du gréement : ", ".") { b ->
                val limit = if (b.value < b.range.min) b.range.min else b.range.max
                "${b.range.labelFr} ${b.value.roundToInt()}° (borne ${limit.roundToInt()}°)"
            }

    fun of(m: Motion3D, fault: Fault3): FaultStudy {
        val error = runCatching { Guides.of(m.exerciseId)?.errors?.firstOrNull { it.id == fault.guideErrorId } }.getOrNull()
        val stagePhases = stagePhases(m, error?.stages.orEmpty())
        fun gap(ph: Float): Float {
            val a = m.frame(ph).pose.joints(); val b = m.frame(ph, fault).pose.joints()
            return a.keys.filter { it in b }.maxOfOrNull { (b.getValue(it) - a.getValue(it)).length } ?: 0f
        }
        // Le moment, parmi ceux du guide, où la posture fautive s'écarte le plus de la sienne.
        val phase = stagePhases.maxBy(::gap)
        val phaseFr = m.motion.phases.minBy { abs(it.at - phase) }.labelFr
        val good = m.frame(phase); val bad = m.frame(phase, fault)
        val region = kinds(error?.region)
        val guide = Readings3D.of(m, phase).associateBy { it.key }
        val changed = Readings3D.of(m, phase, fault).mapNotNull { r -> guide[r.key]?.let { g -> Triple(g, r, abs(r.value - g.value) / scale(r.key)) } }
            .filter { it.third >= 1f }
        fun reading(t: Triple<Reading3, Reading3, Float>) =
            "En « $phaseFr », ${t.first.labelFr.replaceFirstChar { it.lowercase() }} : ${fmt(t.first.key, t.first.value)} selon le guide, ${fmt(t.second.key, t.second.value)} avec la faute."
        val inRegion = changed.filter { it.first.joint?.kind in region }.maxByOrNull { it.third }
        val joints = good.pose.joints(); val faulty = bad.pose.joints()
        val regionJoint = joints.keys.filter { it.kind in region && it in faulty }.maxByOrNull { (faulty.getValue(it) - joints.getValue(it)).length }
        val width = { p: Pose3D -> (p.arm(Side.RIGHT).wrist - p.arm(Side.LEFT).wrist).length }
        var key: String? = null
        val measureFr = when {
            inRegion != null -> { key = inRegion.first.key; reading(inRegion) }
            error?.region in setOf(Anchor.HAND, Anchor.WRIST) && cm(abs(width(bad.pose) - width(good.pose))) >= 1 ->
                "En « $phaseFr », largeur entre les mains : ${cm(width(good.pose))} cm selon le guide, ${cm(width(bad.pose))} cm avec la faute."
            error?.region == Anchor.BAR && good.bar != null && bad.bar != null && cm((bad.bar.center - good.bar.center).length) >= 1 ->
                moved("la barre", bad.bar.center - good.bar.center, phaseFr)!!
            regionJoint != null && moved(regionJoint.labelFr, faulty.getValue(regionJoint) - joints.getValue(regionJoint), phaseFr) != null ->
                moved(regionJoint.labelFr, faulty.getValue(regionJoint) - joints.getValue(regionJoint), phaseFr)!!
            changed.isNotEmpty() -> changed.maxBy { it.third }.let { key = it.first.key; reading(it) }
            else -> joints.keys.filter { it in faulty }.maxByOrNull { (faulty.getValue(it) - joints.getValue(it)).length }
                ?.let { j -> moved(j.labelFr, faulty.getValue(j) - joints.getValue(j), phaseFr) }
                ?: "En « $phaseFr », la différence est fine sur ce gréement : comparez à la posture du guide, en transparence."
        }
        val view = fault.view ?: changed.firstOrNull { it.first.key == key }?.first?.bestView ?: NamedView.THREE_QUARTER
        val beyondFr = beyondFr(m, fault, phase)
        val title = error?.titleFr ?: fault.titleFr
        return FaultStudy(fault, title, error?.seeFr, error?.riskFr, error?.fixFr, phase, phaseFr, view, key, measureFr, beyondFr, stagePhases,
            listOfNotNull("$title.", error?.seeFr?.let { "Ce qu'on voit : $it" }, error?.riskFr?.let { "Risque : $it" },
                error?.fixFr?.let { "Corriger : $it" }, measureFr, beyondFr).joinToString(" "))
    }
}
