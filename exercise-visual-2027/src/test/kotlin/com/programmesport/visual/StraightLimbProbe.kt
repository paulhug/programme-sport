package com.programmesport.visual

import com.programmesport.visual.guide.FaultKind
import com.programmesport.visual.rig3d.Angles3
import com.programmesport.visual.rig3d.Motions3D
import com.programmesport.visual.rig3d.Side

/**
 * Sonde L-CL-24 : flexion du genou et du coude de chaque étape et de chaque erreur des guides, telle que DESSINÉE
 * (profil projeté, côté proche / lointain) et dans le gréement 3D (droit / gauche), en degrés.
 */
object StraightLimbProbe {
    private fun f(v: Float) = "%5.1f".format(v)
    @JvmStatic fun main(args: Array<String>) {
        ExerciseMotions.ALL.forEach { m ->
            val m3 = Motions3D.of(m.exerciseId)
            fun row(label: String, p: Pose, phase: Float, fault: com.programmesport.visual.rig3d.Fault3?) {
                val p3 = m3?.frame(phase, fault)?.pose
                val d3 = p3?.let { "3D genou ${f(Angles3.knee(it, Side.RIGHT))}/${f(Angles3.knee(it, Side.LEFT))} coude ${f(Angles3.elbow(it, Side.RIGHT))}/${f(Angles3.elbow(it, Side.LEFT))}" } ?: ""
                println("${m.exerciseId}\t$label\tdessin genou ${f(180f - p.jointAngle(Joint.KNEE, Near.NEAR))}/${f(180f - p.jointAngle(Joint.KNEE, Near.FAR))} coude ${f(180f - p.jointAngle(Joint.ELBOW, Near.NEAR))}/${f(180f - p.jointAngle(Joint.ELBOW, Near.FAR))}\t$d3")
            }
            m.phases.forEach { ph -> row("étape ${ph.at}", m.pose(ph.at), ph.at, null) }
            m3?.faults?.forEach { fl -> listOf(0f, 0.5f, 1f).forEach { ph -> m.faultPose(fl.sagittal ?: return@forEach, ph)?.let { row("${fl.name}@$ph", it, ph, fl) } } }
        }
    }
}
