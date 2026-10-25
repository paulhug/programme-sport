package com.programmesport.visual

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import java.io.File

/**
 * Aperçus clair et sombre des postures rédigées (L-CL-34+).
 *   tools/v2/harness.sh run com.programmesport.visual.AuthoredThemePreviews <specs> <sortie> [id…]
 * Écrit `<id>/<theme>/step-<i>.svg` et `thumb.svg` pour LIGHT et DARK.
 */
object AuthoredThemePreviews {
    @JvmStatic fun main(args: Array<String>) {
        val specs = File(args[0]); val out = File(args[1]).apply { mkdirs() }
        val wanted = args.drop(2).toSet()
        val a = AnatomyV2.default
        val visual = ExerciseVisual2027(a.taxonomy, a.exercises)
        val files = specs.listFiles { f -> f.extension == "json" && f.name != "index.json" }.orEmpty().sortedBy { it.name }
        var n = 0
        for (file in files) {
            val id = file.nameWithoutExtension
            if (wanted.isNotEmpty() && id !in wanted) continue
            val load = { parent: String -> File(specs, AuthoredPose2027.specPath(parent)).takeIf { f -> f.exists() }?.readText() }
            val resolved = AuthoredWorld2027.resolve(file.readText(), load)
            val spec = AuthoredWorld2027.decode(resolved)
            require(spec.id == id) { "id « ${spec.id} » ≠ nom de fichier « $id »" }
            val figure = AuthoredPose2027.build(spec)
            val steps = spec.sequence?.size ?: spec.frames.size
            for (theme in listOf(AnatomyTheme.LIGHT, AnatomyTheme.DARK)) {
                val painter = FigurePainter(a.taxonomy, AnatomyPalette2027.of(theme))
                val dir = File(out, "$id/${theme.name.lowercase()}").apply { mkdirs() }
                for (i in 0 until steps) {
                    val scene = AuthoredPose2027.scene(visual, painter, figure, id, theme, i, thumbnail = false)
                    File(dir, "step-$i.svg").writeText(AnatomySvg2027.ops(listOf(scene.ops), listOf(0f to 0f), scene.viewBox, scene.background, 640, 480, id))
                }
                val thumb = AuthoredPose2027.scene(visual, painter, figure, id, theme, 1.coerceAtMost(steps - 1), thumbnail = true)
                File(dir, "thumb.svg").writeText(AnatomySvg2027.ops(listOf(thumb.ops), listOf(0f to 0f), thumb.viewBox, thumb.background, 320, 320, id))
            }
            println("$id : ${steps} étapes × 2 thèmes → ${File(out, id).absolutePath}")
            n++
        }
        println("$n spec(s) → ${out.absolutePath}")
    }
}
