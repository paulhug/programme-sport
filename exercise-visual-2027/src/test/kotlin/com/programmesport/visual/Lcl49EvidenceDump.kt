package com.programmesport.visual

import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.visual.guide.GuideView
import com.programmesport.visual.guide.GuideVisual2027
import com.programmesport.visual.guide.Guides
import com.programmesport.visual.rig3d.Figure3D
import com.programmesport.visual.rig3d.Invariants3
import com.programmesport.visual.rig3d.Motions3D
import com.programmesport.visual.rig3d.NamedView
import com.programmesport.visual.rig3d.Rig3DPreviews
import org.junit.Test
import java.io.File
import kotlin.math.atan2

/** Preuves L-CL-49 sous docs/evidence/grokbot/L-CL-49/. LCL49_DUMP=1 pour régénérer. */
class Lcl49EvidenceDump {
    private val root = File("../docs/evidence/grokbot/L-CL-49")
    private val ids = listOf("back_squat", "deadlift", "pullup")

    @Test
    fun dumpAuditRendersMeasuresAndSheets() {
        if (System.getenv("LCL49_DUMP") != "1") return
        val a = AnatomyV2.default
        val visual = ExerciseVisual2027(a.taxonomy, a.exercises)
        val guides = GuideVisual2027(a.taxonomy, a.exercises)
        val width = 640
        val measures = File(root, "measures").apply { mkdirs() }
        val lines = mutableListOf<String>()
        lines += "# L-CL-49 measures HEAD ${System.getenv("LCL49_HEAD") ?: "(local)"}"
        lines += ""

        for (id in ids) {
            val m = ExerciseMotions.of(id)!!
            val g = Guides.of(id)!!
            val audit = File(root, "audit/$id").apply { mkdirs() }
            for (theme in AnatomyTheme.entries) {
                val dir = File(audit, theme.name.lowercase()).apply { mkdirs() }
                m.phases.forEachIndexed { i, ph ->
                    val scene = guides.render(
                        g, m, theme,
                        GuideView(at = ph.at, ghostStart = false, markers = true, alignment = false, trajectory = false),
                    ).scene
                    val h = (width * scene.viewBox.height / scene.viewBox.width).toInt().coerceIn(width * 3 / 8, width * 3 / 2)
                    File(dir, "phase-${ph.at}-step$i.svg").writeText(
                        AnatomySvg2027.ops(listOf(scene.ops), listOf(0f to 0f), scene.viewBox, scene.background, width, h, "$id-$theme-${ph.at}"),
                    )
                    val plain = visual.render(
                        m, theme,
                        VisualOptions(focusPhase = ph.at, ghostPhases = emptyList(), trajectory = false, amplitude = false, joints = false),
                    )
                    val hp = (width * plain.viewBox.height / plain.viewBox.width).toInt().coerceIn(width * 3 / 8, width * 3 / 2)
                    File(dir, "plain-${ph.at}.svg").writeText(
                        AnatomySvg2027.ops(listOf(plain.ops), listOf(0f to 0f), plain.viewBox, plain.background, width, hp, "$id-plain"),
                    )
                }
                Motions3D.of(id)?.let { m3 ->
                    val fig = Figure3D(theme)
                    File(dir, "sheet3d.svg").writeText(sheet3d(m3, theme, fig))
                }
            }
            // Mesures discriminantes (enquête oct. → HEAD actuel).
            lines += "## $id"
            m.phases.forEach { ph ->
                val p = m.pose(ph.at)
                val bar = m.landmark(com.programmesport.visual.guide.Anchor.BAR, p, ph.at) ?: m.tracked(p)
                val knee = p.knee(Near.NEAR)
                val c7 = p.neckBase
                val up = Vec.dir(p.head); val front = up.rot(deg(90f) * p.facing)
                val chin = p.headPivot + front * 34f + up * 4f
                val shin = (knee - p.ankle(Near.NEAR)).let { Math.toDegrees(atan2(it.x.toDouble(), (-it.y).toDouble())) }
                lines += String.format(
                    java.util.Locale.ROOT,
                    "- phase %.2f « %s » : tronc %.1f° tête/vert %.1f° cou/tronc %.1f° | hip-knee y %.1f | knee-bar x %.1f | tibia %.1f° | bar-C7 y %.1f | chin-bar y %.1f | elbow-sh x %.1f",
                    ph.at, ph.labelFr,
                    Math.toDegrees(p.trunk.toDouble()) + 90.0,
                    Math.toDegrees(p.head.toDouble()) + 90.0,
                    Math.toDegrees((p.neck - p.trunk).toDouble()),
                    knee.y - p.hip.y, knee.x - bar.x, shin,
                    bar.y - c7.y, bar.y - chin.y, p.elbow(Near.NEAR).x - p.shoulder.x,
                )
            }
            if (m === BackSquat) {
                val p = m.pose(0f); val bar = m.tracked(p)
                fun dot(a: Vec, b: Vec) = a.x * b.x + a.y * b.y
                val rel = (bar - p.hip).let { Vec(dot(it, Vec.dir(p.trunk).rot(deg(90f) * p.facing)), dot(it, Vec.dir(p.trunk))) }
                val gap = -rel.x - ProfileBody.TORSO.back(rel.y / Bones.TRUNK) - Equipment2027.BAR_R
                lines += String.format(java.util.Locale.ROOT, "- barre traps : along=%.1f (C7=%.1f) gapDos=%.1f", rel.y, Bones.NECK_BASE.y, gap)
            }
            lines += ""
        }
        File(measures, "HEAD-measures.md").writeText(lines.joinToString("\n"))
        println("L-CL-49 evidence → ${root.absolutePath}")
    }

    private fun sheet3d(m: com.programmesport.visual.rig3d.Motion3D, theme: AnatomyTheme, fig: Figure3D): String {
        val ink = if (theme == AnatomyTheme.LIGHT) "#2A221D" else "#E8ECF2"
        val bg = fig.render(m, 0f, NamedView.PROFILE.view).background.hex
        val cw = 300; val ch = 280; val top = 60; val left = 90
        val phases = listOf(0f, 0.5f, 1f)
        val w = left + cw * NamedView.entries.size + 10; val h = top + ch * phases.size + 10
        val font = "font-family=\"Inter, Arial, sans-serif\""
        val sb = StringBuilder("""<svg xmlns="http://www.w3.org/2000/svg" width="$w" height="$h" viewBox="0 0 $w $h"><rect width="$w" height="$h" fill="$bg"/>""")
        sb.append("""<text x="12" y="30" $font font-size="20" font-weight="700" fill="$ink">${AnatomySvg2027.escape(m.motion.nameFr)} — ${m.exerciseId} (L-CL-49)</text>""")
        NamedView.entries.forEachIndexed { c, v -> sb.append("""<text x="${left + c * cw + 8}" y="52" $font font-size="14" font-weight="700" fill="$ink">${v.labelFr}</text>""") }
        phases.forEachIndexed { r, ph ->
            val f = m.frame(ph)
            val rep = Invariants3.check(f.pose, f.contacts, m.mirrored)
            sb.append("""<text x="10" y="${top + r * ch + ch / 2}" $font font-size="14" font-weight="700" fill="$ink">phase $ph</text>""")
            sb.append("""<text x="10" y="${top + r * ch + ch / 2 + 18}" $font font-size="11" fill="$ink">${if (rep.ok) "OK c=${f.contacts.size}" else "${rep.breaches.size} hors"}</text>""")
            NamedView.entries.forEachIndexed { c, v ->
                sb.append(
                    Rig3DPreviews.svg(fig.render(m, ph, v.view, Figure3D.Options(ghost = 0f)), cw - 10, theme, ch - 10, "p${r}c$c")
                        .replaceFirst("<svg ", """<svg x="${left + c * cw}" y="${top + r * ch}" """),
                )
            }
        }
        sb.append("</svg>")
        return sb.toString()
    }
}
