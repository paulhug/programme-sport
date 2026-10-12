package com.programmesport.visual

import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import java.io.File

/**
 * Planche de choix des vignettes : chaque guide à trois phases, en grand et à la taille d'une liste.
 * `tools/v2/harness.sh run com.programmesport.visual.ThumbnailPreviews <dossier>` puis
 * `node tools/v2/render_svg.js <dossier>/thumbnails-light.html …`. JVM de développement.
 */
object ThumbnailPreviews {
    @JvmStatic
    fun main(args: Array<String>) {
        val out = File(args.firstOrNull() ?: "tools/v2/.out/thumbnails").apply { mkdirs() }
        val a = AnatomyV2.default
        val visual = ExerciseVisual2027(a.taxonomy, a.exercises)
        for (theme in AnatomyTheme.entries) {
            val sb = StringBuilder("<html><body style=\"margin:0;background:${if (theme == AnatomyTheme.LIGHT) "#fff" else "#111"};font:12px sans-serif;color:#888\">")
            for (m in ExerciseMotions.ALL) {
                sb.append("<div style=\"display:flex;gap:12px;align-items:center;padding:8px\"><div style=\"width:90px\">${m.exerciseId}</div>")
                for (ph in listOf(0f, 0.5f, 1f)) {
                    val full = visual.render(m, theme, GuideThumbnails.options(GuideThumbnails.Choice(ph, "", "")))
                    val box = GuideThumbnails.frame(m.pose(ph), full.viewBox)
                    val chosen = GuideThumbnails.CHOICES[m.exerciseId]?.phase == ph
                    listOf(160, 48).forEach { px ->
                        val svg = AnatomySvg2027.ops(listOf(full.ops), listOf(0f to 0f), box, full.background, px, px, "${m.exerciseId} $ph", idPrefix = "t${m.exerciseId}${(ph * 10).toInt()}$px")
                        sb.append("<div style=\"border-radius:${px / 5}px;overflow:hidden;outline:${if (chosen) "3px solid #c60" else "none"}\">$svg</div>")
                    }
                }
                sb.append("</div>")
            }
            sb.append("</body></html>")
            File(out, "thumbnails-${theme.name.lowercase()}.html").writeText(sb.toString())
        }
        println("planches : ${out.absolutePath}")
    }
}
