package com.programmesport.visual

import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.visual.guide.ExerciseGuide2027
import com.programmesport.visual.guide.GuideView
import com.programmesport.visual.guide.GuideVisual2027
import java.io.File

/** Planches clair/sombre des quatre guides L-CL-42 (outil de preuve). */
object Lcl42GuideSheets {
    private val ids = listOf("dead_hang", "farmer", "bulgarian_split", "db_step_up")

    private fun motion(id: String): ExerciseMotion =
        ExerciseMotions.ofCandidate(id)
            ?: ExerciseMotions.LCL42_2D.first { it.exerciseId == id }

    @JvmStatic fun main(args: Array<String>) {
        val out = File(args[0]).apply { mkdirs() }
        val a = AnatomyV2.default
        val guides = GuideVisual2027(a.taxonomy, a.exercises)
        val width = 640
        for (id in ids) {
            val text = javaClass.getResourceAsStream("/guides/$id.json")!!.use { it.readBytes().toString(Charsets.UTF_8) }
            val g = ExerciseGuide2027.parse(text)
            val m = motion(id)
            val at = GuideThumbnails.CANDIDATE_CHOICES[id]?.phase
                ?: g.phases.firstOrNull { it.rigAt != null }?.rigAt
                ?: 0.5f
            for (theme in listOf(AnatomyTheme.LIGHT, AnatomyTheme.DARK)) {
                val scene = guides.render(
                    g, m, theme,
                    GuideView(at = at, ghostStart = false, markers = false, alignment = false, trajectory = false),
                ).scene
                val h = (width * scene.viewBox.height / scene.viewBox.width).toInt().coerceIn(width * 3 / 8, width * 3 / 2)
                val tag = theme.name.lowercase()
                File(out, "$id-$tag.svg").writeText(
                    AnatomySvg2027.ops(listOf(scene.ops), listOf(0f to 0f), scene.viewBox, scene.background, width, h, "$id-$tag"),
                )
                println("$id $tag @ $at")
            }
        }
    }
}
