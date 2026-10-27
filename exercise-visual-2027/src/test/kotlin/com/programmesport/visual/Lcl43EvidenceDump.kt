package com.programmesport.visual

import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.visual.guide.ExerciseGuide2027
import com.programmesport.visual.guide.GuideView
import com.programmesport.visual.guide.GuideVisual2027
import com.programmesport.visual.rig3d.Figure3D
import com.programmesport.visual.rig3d.Invariants3
import com.programmesport.visual.rig3d.Motions3D
import com.programmesport.visual.rig3d.NamedView
import com.programmesport.visual.rig3d.Rig3DPreviews
import org.junit.Test
import java.io.File

/**
 * Produit les preuves L-CL-43 sous docs/evidence/grokbot/L-CL-43/.
 * Exécuté dans la suite de tests (pas un main hors classpath).
 */
class Lcl43EvidenceDump {
    private val root = File("../docs/evidence/grokbot/L-CL-43")
    private val ids = listOf("dead_hang", "farmer", "bulgarian_split", "db_step_up")

    @Test
    fun dumpApres3DAndFaultsAndThemes() {
        // Régénération explicite : LCL43_DUMP=1 ./gradlew …Lcl43EvidenceDump
        if (System.getenv("LCL43_DUMP") != "1") return
        val apres = File(root, "apres").apply { mkdirs() }
        val faults = File(root, "faults").apply { mkdirs() }
        val themes = File(root, "rendus-themes").apply { mkdirs() }
        val comparisons = File(root, "comparisons").apply { mkdirs() }

        for (theme in AnatomyTheme.entries) {
            for (id in ids) {
                val m = Motions3D.ofCandidate(id)!!
                File(apres, "${id}-${theme.name.lowercase()}.svg").writeText(sheet3d(m, theme))
            }
        }

        val a = AnatomyV2.default
        val guides = GuideVisual2027(a.taxonomy, a.exercises)
        val width = 640
        for (id in ids) {
            val text = javaClass.getResourceAsStream("/guides/$id.json")!!.use { it.readBytes().toString(Charsets.UTF_8) }
            val g = ExerciseGuide2027.parse(text)
            val m = ExerciseMotions.ofCandidate(id)!!
            val tl = runCatching { com.programmesport.visual.explorer.RepTimeline.of(g) }.getOrNull()
            for (theme in AnatomyTheme.entries) {
                // Theme strip: phases 0 / 0.5 / 1
                val dir = File(themes, "${id}-${theme.name.lowercase()}").apply { mkdirs() }
                for (ph in listOf(0f, 0.5f, 1f)) {
                    val scene = guides.render(g, m, theme, GuideView(at = ph, ghostStart = false, markers = true, alignment = false, trajectory = false)).scene
                    val h = (width * scene.viewBox.height / scene.viewBox.width).toInt().coerceIn(width * 3 / 8, width * 3 / 2)
                    File(dir, "phase-${ph}.svg").writeText(
                        AnatomySvg2027.ops(listOf(scene.ops), listOf(0f to 0f), scene.viewBox, scene.background, width, h, "$id-$ph"),
                    )
                }
            }
            for (e in g.errors.filter { it.fault != null }) {
                val phase = if (tl != null) {
                    tl.at(tl.momentOf(e.stages, e.moment)!!).rigPhase
                } else g.phases.firstOrNull { it.rigAt != null }?.rigAt ?: 0.5f
                for (theme in AnatomyTheme.entries) {
                    val dir = File(faults, "$id/${theme.name.lowercase()}").apply { mkdirs() }
                    fun write(name: String, scene: ExerciseScene) {
                        val h = (width * scene.viewBox.height / scene.viewBox.width).toInt().coerceIn(width * 3 / 8, width * 3 / 2)
                        File(dir, "$name.svg").writeText(
                            AnatomySvg2027.ops(listOf(scene.ops), listOf(0f to 0f), scene.viewBox, scene.background, width, h, "$id-$name"),
                        )
                    }
                    write("${e.id}-ok", guides.render(g, m, theme, GuideView(at = phase, ghostStart = false, markers = false, alignment = false, trajectory = false)).scene)
                    write("${e.id}-fault", guides.render(g, m, theme, GuideView(at = phase, ghostStart = false, markers = false, alignment = false, trajectory = false, fault = e.fault)).scene)
                }
            }
        }

        // Comparisons: copy apres SVGs next to avant if present
        val avant = File(root, "avant")
        if (avant.isDirectory) {
            apres.listFiles()?.filter { it.extension == "svg" }?.forEach { f ->
                f.copyTo(File(comparisons, "apres-${f.name}"), overwrite = true)
                val before = File(avant, f.name)
                if (before.exists()) before.copyTo(File(comparisons, "avant-${f.name}"), overwrite = true)
            }
        }
        println("L-CL-43 evidence → ${root.absolutePath}")
    }

    private fun sheet3d(m: com.programmesport.visual.rig3d.Motion3D, theme: AnatomyTheme): String {
        val fig = Figure3D(theme)
        val ink = if (theme == AnatomyTheme.LIGHT) "#2A221D" else "#E8ECF2"
        val bg = fig.render(m, 0f, NamedView.PROFILE.view).background.hex
        val cw = 300; val ch = 280; val top = 60; val left = 90
        val phases = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        val w = left + cw * NamedView.entries.size + 10; val h = top + ch * phases.size + 10
        val font = "font-family=\"Inter, Arial, sans-serif\""
        val sb = StringBuilder("""<svg xmlns="http://www.w3.org/2000/svg" width="$w" height="$h" viewBox="0 0 $w $h"><rect width="$w" height="$h" fill="$bg"/>""")
        sb.append("""<text x="12" y="30" $font font-size="20" font-weight="700" fill="$ink">${AnatomySvg2027.escape(m.motion.nameFr)} — ${m.exerciseId} (L-CL-43)</text>""")
        NamedView.entries.forEachIndexed { c, v -> sb.append("""<text x="${left + c * cw + 8}" y="52" $font font-size="14" font-weight="700" fill="$ink">${v.labelFr}</text>""") }
        phases.forEachIndexed { r, ph ->
            val f = m.frame(ph)
            val rep = Invariants3.check(f.pose, f.contacts, m.mirrored)
            sb.append("""<text x="10" y="${top + r * ch + ch / 2}" $font font-size="14" font-weight="700" fill="$ink">phase $ph</text>""")
            sb.append("""<text x="10" y="${top + r * ch + ch / 2 + 18}" $font font-size="11" fill="$ink">${if (rep.ok) "invariants OK" else "${rep.breaches.size} hors limite"}</text>""")
            NamedView.entries.forEachIndexed { c, v ->
                sb.append(Rig3DPreviews.svg(fig.render(m, ph, v.view, Figure3D.Options(ghost = 0f)), cw - 10, theme, ch - 10, "p${r}c$c")
                    .replaceFirst("<svg ", """<svg x="${left + c * cw}" y="${top + r * ch}" """))
            }
        }
        sb.append("</svg>")
        return sb.toString()
    }
}
