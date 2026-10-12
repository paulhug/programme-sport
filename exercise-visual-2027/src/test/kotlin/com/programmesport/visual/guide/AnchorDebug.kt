package com.programmesport.visual.guide

import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.visual.ExerciseMotions
import com.programmesport.visual.ExerciseVisual2027
import com.programmesport.visual.VisualOptions
import com.programmesport.visual.VisualPreviews
import java.io.File

/** Débogage : chaque repère du rig nommé sur la posture (outil de mise au point, pas un aperçu officiel). */
object AnchorDebug {
    @JvmStatic
    fun main(args: Array<String>) {
        val out = File(args[0]).apply { mkdirs() }
        val a = AnatomyV2.default
        val v = ExerciseVisual2027(a.taxonomy, a.exercises)
        for (m in ExerciseMotions.ALL) for (at in listOf(-1f, 0f, 1f)) {
            if (at < 0 && m.setupPose() == null) continue
            val sc = v.render(m, AnatomyTheme.LIGHT, VisualOptions(focusPhase = at.coerceAtLeast(0f), setup = at < 0, ghostPhases = emptyList(), trajectory = false, amplitude = false, joints = false))
            val dots = Anchor.entries.mapNotNull { an -> GuideRig.anchor(m, an, at)?.let { an to it } }.joinToString("") { (an, p) ->
                """<circle cx="${p.x}" cy="${p.y}" r="4" fill="#E0115F"/><text x="${p.x + 6}" y="${p.y - 4}" font-size="11" fill="#E0115F" font-family="Arial">${an.name}</text>"""
            }
            val svg = VisualPreviews.svg(sc, 1200, AnatomyTheme.LIGHT).replace("</svg>", "$dots</svg>")
            File(out, "${m.exerciseId}-${if (at < 0) "setup" else at.toInt()}.svg").writeText(svg)
        }
    }
}
