package com.programmesport.visual

import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.visual.guide.ExerciseGuide2027
import com.programmesport.visual.guide.GuideView
import com.programmesport.visual.guide.GuideVisual2027
import java.io.File

/** Rendus correct vs faute pour L-CL-42 (outil de preuve). */
object Lcl42FaultPreviews {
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
            val tl = runCatching { com.programmesport.visual.explorer.RepTimeline.of(g) }.getOrNull()
            for (e in g.errors.filter { it.fault != null }) {
                val phase = if (tl != null) {
                    tl.at(tl.momentOf(e.stages, e.moment)!!).rigPhase
                } else {
                    g.phases.firstOrNull { it.rigAt != null }?.rigAt ?: 0.5f
                }
                for (theme in listOf(AnatomyTheme.LIGHT, AnatomyTheme.DARK)) {
                    val dir = File(out, "$id/${theme.name.lowercase()}").apply { mkdirs() }
                    fun write(name: String, scene: ExerciseScene) {
                        val h = (width * scene.viewBox.height / scene.viewBox.width).toInt().coerceIn(width * 3 / 8, width * 3 / 2)
                        File(dir, "$name.svg").writeText(
                            AnatomySvg2027.ops(listOf(scene.ops), listOf(0f to 0f), scene.viewBox, scene.background, width, h, "$id-$name"),
                        )
                    }
                    write(
                        "${e.id}-ok",
                        guides.render(g, m, theme, GuideView(at = phase, ghostStart = false, markers = false, alignment = false, trajectory = false)).scene,
                    )
                    write(
                        "${e.id}-fault",
                        guides.render(g, m, theme, GuideView(at = phase, ghostStart = false, markers = false, alignment = false, trajectory = false, fault = e.fault)).scene,
                    )
                }
                println("$id ${e.id} @ $phase (${e.fault})")
            }
        }
    }
}
