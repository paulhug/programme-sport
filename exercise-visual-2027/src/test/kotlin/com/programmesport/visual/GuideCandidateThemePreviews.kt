package com.programmesport.visual

import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import java.io.File

/**
 * Aperçus clair/sombre des motions candidates (L-CL-37) :
 *   tools/v2/harness.sh run com.programmesport.visual.GuideCandidateThemePreviews <sortie> [id…]
 * Écrit `<id>/<theme>/step-<i>.svg` et `thumb.svg` (LIGHT et DARK).
 */
object GuideCandidateThemePreviews {
    @JvmStatic fun main(args: Array<String>) {
        val out = File(args[0]).apply { mkdirs() }
        val wanted = args.drop(1).toSet()
        val a = AnatomyV2.default
        val visual = ExerciseVisual2027(a.taxonomy, a.exercises)
        val width = System.getenv("PREVIEW_WIDTH")?.toIntOrNull() ?: 640
        ExerciseMotions.CANDIDATES.filter { wanted.isEmpty() || it.exerciseId in wanted }.forEach { m ->
            val choice = GuideThumbnails.CANDIDATE_CHOICES[m.exerciseId]
            for (theme in listOf(AnatomyTheme.LIGHT, AnatomyTheme.DARK)) {
                val dir = File(out, "${m.exerciseId}/${theme.name.lowercase()}").apply { mkdirs() }
                fun write(name: String, scene: ExerciseScene, w: Int = width) {
                    val h = (w * scene.viewBox.height / scene.viewBox.width).toInt().coerceIn(w * 3 / 8, w * 3 / 2)
                    File(dir, "$name.svg").writeText(
                        AnatomySvg2027.ops(listOf(scene.ops), listOf(0f to 0f), scene.viewBox, scene.background, w, h, m.exerciseId),
                    )
                }
                m.phases.forEachIndexed { i, ph ->
                    write(
                        "step-$i",
                        visual.render(
                            m, theme,
                            VisualOptions(
                                focusPhase = ph.at, ghostPhases = emptyList(),
                                trajectory = false, amplitude = false, joints = false,
                            ),
                        ),
                    )
                }
                val thumbPhase = choice?.phase ?: m.phases.last().at
                val thumb = GuideThumbnails.candidateScene(visual, m.exerciseId, theme)
                    ?: visual.render(
                        m, theme,
                        VisualOptions(
                            focusPhase = thumbPhase, ghostPhases = emptyList(),
                            trajectory = false, amplitude = false, joints = false, muscles = false, fibers = false,
                        ),
                    )
                write("thumb", thumb, w = 320)
            }
            println("${m.exerciseId} : ${m.phases.size} étapes × 2 thèmes → ${File(out, m.exerciseId).absolutePath}")
        }
    }
}
