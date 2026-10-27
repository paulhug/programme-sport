package com.programmesport.visual

import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.visual.guide.ExerciseGuide2027
import com.programmesport.visual.guide.GuideView
import com.programmesport.visual.guide.GuideVisual2027
import java.io.File

/** Rendus correct vs faute pour L-CL-41 (outil de preuve). */
object Lcl41FaultPreviews {
    @JvmStatic fun main(args: Array<String>) {
        val out = File(args[0]).apply { mkdirs() }
        val a = AnatomyV2.default
        val guides = GuideVisual2027(a.taxonomy, a.exercises)
        val width = 640
        for (id in listOf("leg_press", "lat_pulldown")) {
            val text = javaClass.getResourceAsStream("/guides/$id.json")!!.use { it.readBytes().toString(Charsets.UTF_8) }
            val g = ExerciseGuide2027.parse(text)
            val m = ExerciseMotions.ofCandidate(id)!!
            val tl = com.programmesport.visual.explorer.RepTimeline.of(g)
            for (e in g.errors.filter { it.fault != null }) {
                val phase = tl.at(tl.momentOf(e.stages, e.moment)!!).rigPhase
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
