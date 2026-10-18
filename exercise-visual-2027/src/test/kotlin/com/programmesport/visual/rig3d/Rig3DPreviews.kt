package com.programmesport.visual.rig3d

import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import java.io.File
import java.util.Locale

/**
 * Aperçus du gréement 3D (outil de test, rien en production) : chaque guide dans les quatre vues
 * nommées, à la phase la plus parlante, plus les postures fautives que seule la 3D dessine.
 */
object Rig3DPreviews {
    private fun n(v: Float) = String.format(Locale.ROOT, "%.1f", v)

    fun svg(s: Scene3D, w: Int, theme: AnatomyTheme, h: Int = (w * s.viewBox.height / s.viewBox.width).toInt(), id: String = ""): String {
        val vb = s.viewBox
        val ink = if (theme == AnatomyTheme.LIGHT) "#2A221D" else "#E8ECF2"
        val k = vb.width / 900f
        val labels = s.labels.joinToString("") { l ->
            """<text x="${n(l.at.x)}" y="${n(l.at.y)}" font-family="Inter, Arial, sans-serif" font-size="${n(22f * k)}" font-weight="700" fill="$ink" stroke="${s.background.hex}" stroke-width="${n(4f * k)}" paint-order="stroke" text-anchor="middle">${AnatomySvg2027.escape(l.text)}</text>"""
        }
        return AnatomySvg2027.ops(listOf(s.ops), listOf(0f to 0f), vb, s.background, w, h, s.descriptionFr, labels, id)
    }

    /** Planche de preuve : chaque guide (lignes) dans les quatre vues nommées (colonnes), phase la plus parlante. */
    fun sheet(theme: AnatomyTheme): String {
        val fig = Figure3D(theme)
        val ink = if (theme == AnatomyTheme.LIGHT) "#2A221D" else "#E8ECF2"
        val sub = if (theme == AnatomyTheme.LIGHT) "#6B5E55" else "#9AA3B5"
        val bg = fig.render(Bench3D, 0f, NamedView.PROFILE.view).background.hex
        val cw = 360; val ch = 300; val left = 170; val top = 70
        val sb = StringBuilder()
        val w = left + cw * 4 + 20; val h = top + ch * Motions3D.ALL.size + 20
        sb.append("""<svg xmlns="http://www.w3.org/2000/svg" width="$w" height="$h" viewBox="0 0 $w $h"><rect width="$w" height="$h" fill="$bg"/>""")
        val font = "font-family=\"Inter, Arial, sans-serif\""
        NamedView.entries.forEachIndexed { i, v -> sb.append("""<text x="${left + i * cw + 12}" y="44" $font font-size="20" font-weight="700" fill="$ink">${v.labelFr}</text>""") }
        Motions3D.ALL.forEachIndexed { r, m ->
            val y = top + r * ch
            m.motion.nameFr.split(" ").chunked(2).forEachIndexed { i, words ->
                sb.append("""<text x="16" y="${y + ch / 2 + i * 20}" $font font-size="16" font-weight="700" fill="$ink">${AnatomySvg2027.escape(words.joinToString(" "))}</text>""") }
            m.settings.firstOrNull()?.let { sb.append("""<text x="16" y="${y + ch / 2 + 46}" $font font-size="11.5" fill="$sub">${AnatomySvg2027.escape(it.labelFr + " : " + it.valueFr.substringBefore(" entre"))}</text>""") }
            NamedView.entries.forEachIndexed { c, v ->
                val ph = PHASE.getValue(m.exerciseId)
                val sel = Readings3D.of(m, ph).firstOrNull { it.bestView == v }?.joint
                val inner = svg(fig.render(m, ph, v.view, Figure3D.Options(ghost = 0f, selected = sel)), cw - 12, theme, ch - 12, "r${r}c$c")
                    .replaceFirst("<svg ", """<svg x="${left + c * cw}" y="$y" """)
                sb.append(inner)
            }
        }
        sb.append("</svg>")
        return sb.toString()
    }

    /** Fautes hors du plan : juste (en haut) et fautif (en bas), dans la vue qui les montre. */
    /** Toutes les fautes des cinq guides, chacune à son moment et dans sa vue, la posture du guide en transparence (§12.8). */
    fun allFaults(theme: AnatomyTheme): String {
        val fig = Figure3D(theme)
        val ink = if (theme == AnatomyTheme.LIGHT) "#2A221D" else "#E8ECF2"
        val bg = fig.render(Bench3D, 0f, NamedView.PROFILE.view).background.hex
        val cw = 300; val ch = 290; val top = 10; val left = 130
        val cols = Motions3D.ALL.maxOf { it.faults.size }
        val w = left + cw * cols + 10; val h = top + ch * Motions3D.ALL.size + 10
        val font = "font-family=\"Inter, Arial, sans-serif\""
        val sb = StringBuilder("""<svg xmlns="http://www.w3.org/2000/svg" width="$w" height="$h" viewBox="0 0 $w $h"><rect width="$w" height="$h" fill="$bg"/>""")
        Motions3D.ALL.forEachIndexed { r, m ->
            sb.append("""<text x="12" y="${top + r * ch + ch / 2}" $font font-size="15" font-weight="700" fill="$ink">${AnatomySvg2027.escape(m.motion.nameFr)}</text>""")
            m.faults.forEachIndexed { c, f ->
                val st = FaultStudies.of(m, f)
                val reading = st.readingKey?.let { k -> Readings3D.of(m, st.phase, f).firstOrNull { it.key == k } }
                val sel = reading?.joint
                val text = reading?.takeIf { it.key !in setOf("elbow", "knee") }?.let { "${it.valueFr} · ${it.labelFr.lowercase()}" }
                sb.append("""<text x="${left + c * cw + 6}" y="${top + r * ch + 18}" $font font-size="12" font-weight="700" fill="$ink">${AnatomySvg2027.escape(st.titleFr.take(34))}</text>""")
                sb.append("""<text x="${left + c * cw + 6}" y="${top + r * ch + 34}" $font font-size="11" fill="$ink">${AnatomySvg2027.escape("${st.phaseFr} · ${st.view.labelFr.lowercase()}")}</text>""")
                sb.append(svg(fig.render(m, st.phase, st.view.view, Figure3D.Options(fault = f, trace = false, guideGhost = true, selected = sel, selectedText = text)),
                    cw - 10, theme, ch - 46, "a${r}c$c").replaceFirst("<svg ", """<svg x="${left + c * cw}" y="${top + r * ch + 40}" """))
            }
        }
        sb.append("</svg>")
        return sb.toString()
    }

    /** Les muscles au travail sur les volumes (§12.9) : chaque guide de trois-quarts avant, de trois-quarts arrière et de profil. */
    fun muscles(theme: AnatomyTheme): String {
        val fig = Figure3D(theme)
        val ink = if (theme == AnatomyTheme.LIGHT) "#2A221D" else "#E8ECF2"
        val bg = fig.render(Bench3D, 0f, NamedView.PROFILE.view).background.hex
        val views = listOf("Trois-quarts avant" to NamedView.THREE_QUARTER.view, "Trois-quarts arrière" to View3D(218f, 16f), "Profil" to NamedView.PROFILE.view)
        val cw = 360; val ch = 300; val top = 40; val left = 150
        val w = left + cw * views.size + 10; val h = top + ch * Motions3D.ALL.size + 10
        val font = "font-family=\"Inter, Arial, sans-serif\""
        val sb = StringBuilder("""<svg xmlns="http://www.w3.org/2000/svg" width="$w" height="$h" viewBox="0 0 $w $h"><rect width="$w" height="$h" fill="$bg"/>""")
        views.forEachIndexed { c, (t, _) -> sb.append("""<text x="${left + c * cw + 8}" y="26" $font font-size="15" font-weight="700" fill="$ink">$t</text>""") }
        val catalog = com.programmesport.anatomy.AnatomyV2.default.exercises
        Motions3D.ALL.forEachIndexed { r, m ->
            val roles = catalog[m.exerciseId]!!.muscles.mapKeys { it.key.value }
            sb.append("""<text x="12" y="${top + r * ch + ch / 2}" $font font-size="15" font-weight="700" fill="$ink">${AnatomySvg2027.escape(m.motion.nameFr)}</text>""")
            views.forEachIndexed { c, (_, v) ->
                sb.append(svg(fig.render(m, PHASE.getValue(m.exerciseId), v, Figure3D.Options(trace = false, muscles = roles)), cw - 10, theme, ch - 10, "m${r}c$c")
                    .replaceFirst("<svg ", """<svg x="${left + c * cw}" y="${top + r * ch}" """))
            }
        }
        sb.append("</svg>")
        return sb.toString()
    }

    fun faults(theme: AnatomyTheme): String {
        val fig = Figure3D(theme)
        val ink = if (theme == AnatomyTheme.LIGHT) "#2A221D" else "#E8ECF2"
        val bg = fig.render(Bench3D, 0f, NamedView.PROFILE.view).background.hex
        val cases = listOf(Triple(Bench3D, Fault3.ELBOWS_FLARED, NamedView.TOP), Triple(PushUp3D, Fault3.ELBOWS_FLARED, NamedView.TOP),
            Triple(Squat3D, Fault3.KNEES_IN, NamedView.FRONT), Triple(PullUp3D, Fault3.GRIP_TOO_WIDE, NamedView.FRONT))
        val cw = 380; val ch = 330; val top = 60; val left = 120
        val w = left + cw * cases.size + 10; val h = top + ch * 2 + 10
        val font = "font-family=\"Inter, Arial, sans-serif\""
        val sb = StringBuilder("""<svg xmlns="http://www.w3.org/2000/svg" width="$w" height="$h" viewBox="0 0 $w $h"><rect width="$w" height="$h" fill="$bg"/>""")
        sb.append("""<text x="16" y="${top + ch / 2}" $font font-size="17" font-weight="700" fill="$ink">Juste</text><text x="16" y="${top + ch + ch / 2}" $font font-size="17" font-weight="700" fill="$ink">Fautif</text>""")
        cases.forEachIndexed { c, (m, f, v) ->
            val title = "${m.motion.nameFr} · ${f.titleFr.replaceFirstChar { it.lowercase() }} · ${v.labelFr.lowercase()}"
            sb.append("""<text x="${left + c * cw + 8}" y="40" $font font-size="15" font-weight="700" fill="$ink">${AnatomySvg2027.escape(title)}</text>""")
            listOf(null, f).forEachIndexed { r, fault ->
                val sel = if (f == Fault3.KNEES_IN) Joint3(JointKind.KNEE, Side.RIGHT) else Joint3(JointKind.ELBOW, Side.RIGHT)
                sb.append(svg(fig.render(m, 1f, v.view, Figure3D.Options(fault = fault, trace = false, selected = sel.takeIf { f != Fault3.GRIP_TOO_WIDE })),
                    cw - 12, theme, ch - 12, "f${r}c$c").replaceFirst("<svg ", """<svg x="${left + c * cw}" y="${top + r * ch}" """))
            }
        }
        sb.append("</svg>")
        return sb.toString()
    }

    val PHASE = mapOf("bench" to 1f, "pullup" to 1f, "back_squat" to 1f, "deadlift" to 1f, "pushup" to 1f)

    @JvmStatic
    fun main(args: Array<String>) {
        val out = File(args.getOrElse(0) { "tools/v2/.out/rig3d" }).apply { mkdirs() }
        val t0 = System.nanoTime(); var count = 0
        for (theme in AnatomyTheme.entries) {
            val fig = Figure3D(theme); val k = theme.name.lowercase()
            for (m in Motions3D.ALL) {
                val ph = PHASE.getValue(m.exerciseId)
                for (v in NamedView.entries) {
                    val sel = Readings3D.of(m, ph).firstOrNull { it.bestView == v }?.joint
                    File(out, "${m.exerciseId}-${v.name.lowercase()}-$k.svg").writeText(svg(fig.render(m, ph, v.view, Figure3D.Options(ghost = 0f, selected = sel)), 640, theme)); count++
                }
                m.faults.forEach { f ->
                    val study = FaultStudies.of(m, f)
                    File(out, "${m.exerciseId}-fault-${f.name.lowercase()}-$k.svg").writeText(svg(fig.render(m, study.phase, study.view.view, Figure3D.Options(fault = f, trace = false)), 640, theme)); count++
                }
            }
        }
        for (theme in AnatomyTheme.entries) {
            File(out, "sheet-${theme.name.lowercase()}.svg").writeText(sheet(theme))
            File(out, "faults-${theme.name.lowercase()}.svg").writeText(faults(theme))
            File(out, "faults-all-${theme.name.lowercase()}.svg").writeText(allFaults(theme))
            File(out, "muscles-${theme.name.lowercase()}.svg").writeText(muscles(theme))
        }
        val ms = (System.nanoTime() - t0) / 1e6 / count
        val fig = Figure3D(AnatomyTheme.DARK)
        val t1 = System.nanoTime(); var ops = 0
        repeat(3) { for (i in 0..23) ops = fig.render(Bench3D, i / 23f, NamedView.THREE_QUARTER.view, Figure3D.Options(trace = false)).ops.size }
        val frame = (System.nanoTime() - t1) / 1e6 / 72
        println("rig3d : %d scènes, %.1f ms par scène (avec cadre et lectures), %.2f ms par image d'animation (JVM de développement, pas le Galaxy), %d opérations".format(count, ms, frame, ops))
    }
}
