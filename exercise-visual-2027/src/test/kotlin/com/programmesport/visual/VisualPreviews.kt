package com.programmesport.visual

import com.programmesport.anatomy.AnatomyAtlas2027
import com.programmesport.anatomy.AnatomyLayerMode
import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomyRenderer2027
import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.BodyView
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.HighlightRole
import java.io.File
import java.util.Locale

/**
 * Planches de référence des visuels 2027 : `tools/v2/harness.sh run com.programmesport.visual.VisualPreviews <dossier>`.
 * Les PNG se rendent ensuite avec `node tools/v2/render_svg.js`. JVM de développement.
 */
object VisualPreviews {
    private fun labelsSvg(scene: ExerciseScene, theme: AnatomyTheme): String {
        val ink = if (theme == AnatomyTheme.LIGHT) "#2A221D" else "#E8ECF2"
        val sub = if (theme == AnatomyTheme.LIGHT) "#6B5E55" else "#9AA3B5"
        val k = scene.viewBox.width / 1000f
        // Liseré couleur de carte : le texte reste lisible quand il passe sur le corps ou le matériel.
        val halo = if (theme == AnatomyTheme.LIGHT) "#FBF9F6" else "#141922"
        return scene.labels.joinToString("") { l ->
            val size = (if (l.emphasis) 22f else 14f) * k
            """<text x="${n(l.at.x)}" y="${n(l.at.y)}" font-family="Inter, 'Helvetica Neue', Arial, sans-serif" font-size="${n(size)}" font-weight="${if (l.emphasis) 700 else 500}" fill="${if (l.emphasis) ink else sub}" stroke="$halo" stroke-width="${n(3.2f * k)}" stroke-linejoin="round" paint-order="stroke"${if (l.anchorEnd) " text-anchor=\"end\"" else if (l.centered) " text-anchor=\"middle\"" else ""}>${AnatomySvg2027.escape(l.text)}</text>"""
        }
    }

    /** Scène imbriquée dans une planche (identifiants préfixés : plusieurs scènes cohabitent). */
    private fun nested(scene: ExerciseScene, theme: AnatomyTheme, x: Int, y: Int, w: Int, h: Int, prefix: String, labels: Boolean = true): String =
        AnatomySvg2027.ops(listOf(scene.ops), listOf(0f to 0f), scene.viewBox, null, w, h, scene.exerciseId, if (labels) labelsSvg(scene, theme) else "", prefix)
            .replaceFirst("<svg ", "<svg x=\"$x\" y=\"$y\" ")

    /**
     * Planche de référence : illustration principale (phase finale pleine, départ en transparence,
     * trajectoire, amplitude, articulations), carte anatomique face/dos de l'atlas 2027, légende
     * des rôles, étapes. Ce que verrait une fiche exercice ; le texte serait celui de Work.
     */
    fun sheet(v: ExerciseVisual2027, atlasRenderer: AnatomyRenderer2027, m: ExerciseMotion, theme: AnatomyTheme): String {
        val pal = AnatomyPalette2027.of(theme)
        val ink = if (theme == AnatomyTheme.LIGHT) "#2A221D" else "#E8ECF2"
        val sub = if (theme == AnatomyTheme.LIGHT) "#6B5E55" else "#9AA3B5"
        val card = if (theme == AnatomyTheme.LIGHT) "#FBF9F6" else "#141922"
        val font = "font-family=\"Inter, 'Helvetica Neue', Arial, sans-serif\""
        val hero = v.render(m, theme)
        val sb = StringBuilder()
        sb.append("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1600 1090" width="1600" height="1090" role="img" aria-label="${AnatomySvg2027.escape(hero.contentDescriptionFr)}">""")
        sb.append("""<title>${AnatomySvg2027.escape(hero.contentDescriptionFr)}</title><rect width="1600" height="1090" fill="${pal.background.hex}"/>""")
        sb.append("""<rect x="24" y="92" width="912" height="676" rx="28" fill="$card"/>""")
        sb.append("""<text x="40" y="62" $font font-size="34" font-weight="700" fill="$ink">${AnatomySvg2027.escape(m.nameFr)}</text>""")
        sb.append("""<text x="960" y="62" $font font-size="15" font-weight="500" fill="$sub">Vue de ${m.viewFr.lowercase()} · illustration synthétique, non relue par un professionnel</text>""")
        sb.append(nested(hero, theme, 40, 100, 880, 660, "h"))
        val ea = AnatomyV2.default.exercises[m.exerciseId]!!
        val highlights = AnatomyV2.default.highlighter.forExercise(ea)
        listOf(BodyView.ANTERIOR to 960, BodyView.POSTERIOR to 1270).forEach { (view, x) ->
            val sc = atlasRenderer.render(view, AnatomyLayerMode.MUSCLES, theme, highlights)
            sb.append("""<rect x="${x - 8}" y="92" width="${276}" height="676" rx="28" fill="$card"/>""")
            sb.append(AnatomySvg2027.ops(listOf(sc.ops), listOf(0f to 0f), sc.viewBox, null, 260, 650, view.labelFr, "", "a${view.code.take(1)}").replaceFirst("<svg ", "<svg x=\"$x\" y=\"104\" "))
            sb.append("""<text x="${x + 130}" y="758" $font font-size="15" font-weight="600" fill="$sub" text-anchor="middle">${view.labelFr}</text>""")
        }
        var ly = 812
        hero.legend.forEach { (role, names) ->
            val c = pal.roles.getValue(role).base.hex
            sb.append("""<circle cx="968" cy="${ly - 5}" r="8" fill="$c"/>""")
            sb.append("""<text x="986" y="$ly" $font font-size="16" font-weight="700" fill="$ink">${role.labelFr}</text>""")
            // Retour à la ligne entre deux noms (≈ 66 caractères par ligne dans la colonne).
            val lines = names.fold(mutableListOf<String>()) { acc, name ->
                if (acc.isEmpty() || acc.last().length + name.length + 3 > 66) acc += name else acc[acc.lastIndex] = acc.last() + " · " + name; acc
            }
            lines.forEachIndexed { i, line ->
                sb.append("""<text x="986" y="${ly + 22 + i * 19}" $font font-size="15" font-weight="400" fill="$sub">${AnatomySvg2027.escape(line)}</text>""")
            }
            ly += 58 + (lines.size - 1) * 19
        }
        if (hero.notVisibleFr.isNotEmpty()) {
            sb.append("""<text x="968" y="${ly + 4}" $font font-size="13" font-weight="400" fill="$sub">Profonds ou non visibles de profil (montrés sur la carte) : ${AnatomySvg2027.escape(hero.notVisibleFr.joinToString(", "))}</text>""")
        }
        v.steps(m, theme).forEachIndexed { i, (phase, scene) ->
            val x = 24 + i * 308
            sb.append("""<rect x="$x" y="790" width="296" height="284" rx="22" fill="$card"/>""")
            sb.append(nested(scene, theme, x + 8, 798, 280, 210, "s$i", labels = false))
            sb.append("""<text x="${x + 18}" y="1034" $font font-size="16" font-weight="700" fill="$ink">${i + 1}. ${AnatomySvg2027.escape(phase.labelFr)}</text>""")
            val cue = phase.cueFr
            val cut = if (cue.length > 44) cue.lastIndexOf(' ', 44).coerceAtLeast(20) else cue.length
            sb.append("""<text x="${x + 18}" y="1054" $font font-size="12.5" fill="$sub">${AnatomySvg2027.escape(cue.substring(0, cut))}</text>""")
            if (cut < cue.length) sb.append("""<text x="${x + 18}" y="1069" $font font-size="12.5" fill="$sub">${AnatomySvg2027.escape(cue.substring(cut).trim().let { if (it.length > 48) it.take(46) + "…" else it })}</text>""")
        }
        sb.append("</svg>")
        return sb.toString()
    }

    fun svg(scene: ExerciseScene, widthPx: Int, theme: AnatomyTheme, title: String = scene.contentDescriptionFr): String {
        val vb = scene.viewBox
        val ink = if (theme == AnatomyTheme.LIGHT) "#2A221D" else "#E8ECF2"
        val sub = if (theme == AnatomyTheme.LIGHT) "#6B5E55" else "#9AA3B5"
        val k = vb.width / 1000f
        val halo = scene.background.hex
        val extra = scene.labels.joinToString("") { l ->
            val size = (if (l.emphasis) 20f else 13f) * k
            """<text x="${n(l.at.x)}" y="${n(l.at.y)}" font-family="Inter, 'Helvetica Neue', Arial, sans-serif" font-size="${n(size)}" font-weight="${if (l.emphasis) 700 else 500}" fill="${if (l.emphasis) ink else sub}" stroke="$halo" stroke-width="${n(3.2f * k)}" stroke-linejoin="round" paint-order="stroke"${if (l.anchorEnd) " text-anchor=\"end\"" else if (l.centered) " text-anchor=\"middle\"" else ""}>${AnatomySvg2027.escape(l.text)}</text>"""
        }
        return AnatomySvg2027.ops(listOf(scene.ops), listOf(0f to 0f), vb, scene.background, widthPx, (widthPx * vb.height / vb.width).toInt(), title, extra)
    }

    private fun n(v: Float) = String.format(Locale.ROOT, "%.1f", v)

    @JvmStatic
    fun main(args: Array<String>) {
        val out = File(args.getOrElse(0) { "tools/v2/.out/visual2027" }).apply { mkdirs() }
        val a = AnatomyV2.default
        val v = ExerciseVisual2027(a.taxonomy, a.exercises)
        val t0 = System.nanoTime()
        var n = 0
        val atlasRenderer = AnatomyRenderer2027(a.taxonomy, AnatomyAtlas2027.load(a.taxonomy))
        for (theme in AnatomyTheme.entries) for (m in ExerciseMotions.ALL) {
            val k = theme.name.lowercase()
            File(out, "${m.exerciseId}-hero-$k.svg").writeText(svg(v.render(m, theme), 1200, theme))
            File(out, "${m.exerciseId}-sheet-$k.svg").writeText(sheet(v, atlasRenderer, m, theme))
            v.steps(m, theme).forEachIndexed { i, (_, s) -> File(out, "${m.exerciseId}-step$i-$k.svg").writeText(svg(s, 600, theme)) }
            n++
        }
        val ms = (System.nanoTime() - t0) / 1e6 / n
        val frames = v.frames(BackSquat, AnatomyTheme.DARK, 24)
        val t1 = System.nanoTime()
        repeat(3) { v.frames(BackSquat, AnatomyTheme.DARK, 24) }
        val frameMs = (System.nanoTime() - t1) / 1e6 / (3 * 24)
        println("visuels 2027 : %d planches, %.1f ms par planche (héros + étapes), %.2f ms par image d'animation, %d opérations par image"
            .format(n, ms, frameMs, frames.first().ops.size))
    }
}
