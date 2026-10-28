package com.programmesport.visual

import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.visual.guide.ExerciseGuide2027
import com.programmesport.visual.guide.GuideView
import com.programmesport.visual.guide.GuideVisual2027
import com.programmesport.visual.rig3d.Figure3D
import com.programmesport.visual.rig3d.Motions3D
import com.programmesport.visual.rig3d.NamedView
import org.junit.Test
import java.io.File

/** Planches biblio-guides-20261028. Activer avec BIBLIO_DUMP=1. */
class BiblioEvidenceDump20261028 {
    private val root = File("../docs/evidence/grokbot/biblio-guides-20261028")
    private val ids = listOf("farmer", "db_step_up", "bear_crawl", "hanging_knee", "burpee", "bulgarian_split", "box_jump")

    @Test
    fun dumpPlanches() {
        if (System.getenv("BIBLIO_DUMP") != "1") return
        val apres = File(root, "apres").apply { mkdirs() }
        val transitions = File(root, "transitions").apply { mkdirs() }
        val faults = File(root, "faults").apply { mkdirs() }
        val theme = AnatomyTheme.LIGHT
        val fig = Figure3D(theme)
        val a = AnatomyV2.default
        val guides = GuideVisual2027(a.taxonomy, a.exercises)
        val width = 640

        for (id in ids) {
            val m3 = Motions3D.of(id) ?: Motions3D.ofCandidate(id)!!
            File(apres, "$id-3d-light.svg").writeText(sheet3d(m3, theme, fig))
            val dense = File(transitions, id).apply { mkdirs() }
            for (i in listOf(0, 10, 25, 32, 40, 50, 72, 75, 90, 100)) {
                val ph = i / 100f
                val scene = fig.render(m3, ph, NamedView.PROFILE.view)
                File(dense, "ph-${"%03d".format(i)}.svg").writeText(
                    AnatomySvg2027.ops(listOf(scene.ops), listOf(0f to 0f), scene.viewBox, scene.background, 420, 380, "$id-$ph"),
                )
            }
            val text = javaClass.getResourceAsStream("/guides/$id.json")!!.use { it.readBytes().toString(Charsets.UTF_8) }
            val g = ExerciseGuide2027.parse(text)
            val m2 = ExerciseMotions.of(id) ?: ExerciseMotions.ofCandidate(id)!!
            for (e in g.errors.filter { it.fault != null }) {
                val phase = g.phases.firstOrNull { it.rigAt != null }?.rigAt ?: 0.5f
                val dir = File(faults, id).apply { mkdirs() }
                fun write(name: String, fault: com.programmesport.visual.guide.FaultKind?) {
                    val scene = guides.render(
                        g, m2, theme,
                        GuideView(at = phase, ghostStart = false, markers = false, alignment = false, trajectory = false, fault = fault),
                    ).scene
                    val h = (width * scene.viewBox.height / scene.viewBox.width).toInt().coerceIn(width * 3 / 8, width * 3 / 2)
                    File(dir, "$name.svg").writeText(
                        AnatomySvg2027.ops(listOf(scene.ops), listOf(0f to 0f), scene.viewBox, scene.background, width, h, "$id-$name"),
                    )
                }
                write("${e.id}-ok", null)
                write("${e.id}-fault", e.fault)
            }
        }
        println("biblio evidence → ${root.absolutePath}")
    }

    private fun sheet3d(m: com.programmesport.visual.rig3d.Motion3D, theme: AnatomyTheme, fig: Figure3D): String {
        val ink = if (theme == AnatomyTheme.LIGHT) "#2A221D" else "#E8ECF2"
        val bg = fig.render(m, 0f, NamedView.PROFILE.view).background.hex
        val cw = 300; val ch = 280; val top = 60; val left = 90
        val phases = listOf(0f, 0.25f, 0.5f, 0.72f, 1f)
        val w = left + cw * NamedView.entries.size + 10
        val h = top + ch * phases.size + 10
        val font = "font-family=\"Inter, Arial, sans-serif\""
        val sb = StringBuilder("""<svg xmlns="http://www.w3.org/2000/svg" width="$w" height="$h" viewBox="0 0 $w $h"><rect width="$w" height="$h" fill="$bg"/>""")
        sb.append("""<text x="16" y="36" fill="$ink" font-size="20" $font>${m.exerciseId} — biblio 2026-10-28</text>""")
        phases.forEachIndexed { row, ph ->
            NamedView.entries.forEachIndexed { col, view ->
                val scene = fig.render(m, ph, view.view)
                val x = left + col * cw; val y = top + row * ch
                sb.append("""<svg x="$x" y="$y" width="$cw" height="$ch">${AnatomySvg2027.ops(listOf(scene.ops), listOf(0f to 0f), scene.viewBox, scene.background, cw, ch, "${m.exerciseId}-$ph-${view.name}")}</svg>""")
                if (col == 0) sb.append("""<text x="12" y="${y + 24}" fill="$ink" font-size="12" $font>ph=$ph</text>""")
            }
        }
        sb.append("</svg>")
        return sb.toString()
    }
}
