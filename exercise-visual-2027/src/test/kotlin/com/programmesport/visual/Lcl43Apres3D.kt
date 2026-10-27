package com.programmesport.visual

import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.visual.rig3d.Figure3D
import com.programmesport.visual.rig3d.Invariants3
import com.programmesport.visual.rig3d.Motions3D
import com.programmesport.visual.rig3d.NamedView
import com.programmesport.visual.rig3d.Rig3DPreviews
import java.io.File

/** Planches 3D L-CL-43 : farmer marche, bulgarian, step-up, dead_hang — multi-phases + multi-vues. */
object Lcl43Apres3D {
    private val ids = listOf("dead_hang", "farmer", "bulgarian_split", "db_step_up")

    @JvmStatic fun main(args: Array<String>) {
        val dir = File(args[0]).apply { mkdirs() }
        for (theme in AnatomyTheme.entries) {
            for (id in ids) {
                val m = Motions3D.ofCandidate(id)!!
                File(dir, "${m.exerciseId}-${theme.name.lowercase()}.svg").writeText(sheet(m, theme))
                println("${m.exerciseId} ${theme.name}")
            }
        }
    }

    private fun sheet(m: com.programmesport.visual.rig3d.Motion3D, theme: AnatomyTheme): String {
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
