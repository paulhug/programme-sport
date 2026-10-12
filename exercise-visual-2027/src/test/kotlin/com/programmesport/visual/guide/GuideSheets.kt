package com.programmesport.visual.guide

import com.programmesport.anatomy.AnatomyAtlas2027
import com.programmesport.anatomy.AnatomyLayerMode
import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomyRenderer2027
import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.BodyView
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.HighlightRole
import com.programmesport.anatomy.MuscleRole
import com.programmesport.visual.ExerciseMotions
import com.programmesport.visual.LabelStyle
import com.programmesport.visual.SceneLabel
import com.programmesport.visual.guide.Breathing
import java.io.File
import java.util.Locale

/**
 * Planches pédagogiques (aperçu de ce que montre la fiche 2027, version statique complète = mouvement
 * réduit) : `tools/v2/harness.sh run com.programmesport.visual.guide.GuideSheets <dossier>`.
 */
object GuideSheets {
    private const val W = 1600
    private val font = "font-family=\"Inter, 'Helvetica Neue', Arial, sans-serif\""

    private class Theme(theme: AnatomyTheme) {
        val light = theme == AnatomyTheme.LIGHT
        val pal = AnatomyPalette2027.of(theme)
        val ink = if (light) "#2A221D" else "#E8ECF2"
        val sub = if (light) "#6B5E55" else "#9AA3B5"
        val card = if (light) "#FBF9F6" else "#141922"
        val line = if (light) "#E6DED6" else "#252C38"
        val teal = pal.roles.getValue(HighlightRole.JOINT).base.hex
        val violet = pal.roles.getValue(HighlightRole.SELECTED).base.hex
        val red = GuideVisual2027.FAULT_RED.hex
        val amber = pal.roles.getValue(HighlightRole.SECONDARY).base.hex
        val bg = pal.background.hex
    }

    private fun n(v: Float) = String.format(Locale.ROOT, "%.1f", v)
    private fun esc(s: String) = AnatomySvg2027.escape(s)

    fun wrap(text: String, max: Int): List<String> = text.split(' ').fold(mutableListOf<String>()) { acc, w ->
        if (acc.isEmpty() || acc.last().length + w.length + 1 > max) acc += w else acc[acc.lastIndex] = acc.last() + " " + w; acc
    }

    private fun labels(ls: List<SceneLabel>, t: Theme, k: Float, normal: Float = 14f, strong: Float = 22f): String = ls.joinToString("") { l ->
        val size = (if (l.emphasis) strong else normal) * k
        val fill = when (l.style) { LabelStyle.BADGE -> "#FFFFFF"; LabelStyle.FAULT -> t.red; LabelStyle.OK -> t.teal; else -> if (l.emphasis) t.ink else t.sub }
        val badge = l.style == LabelStyle.BADGE
        val fs = if (badge) 15f * k else size
        """<text x="${n(l.at.x)}" y="${n(l.at.y)}" $font font-size="${n(fs)}" font-weight="${if (l.emphasis) 700 else 500}" fill="$fill"${if (badge) "" else " stroke=\"${t.card}\" stroke-width=\"${n(3.2f * k)}\" stroke-linejoin=\"round\" paint-order=\"stroke\""}${if (l.anchorEnd) " text-anchor=\"end\"" else if (l.centered) " text-anchor=\"middle\"" else ""}>${esc(l.text)}</text>"""
    }

    private fun scene(ops: List<DrawOp>, vb: Bounds, extra: String, x: Int, y: Int, w: Int, h: Int, prefix: String, title: String) =
        AnatomySvg2027.ops(listOf(ops), listOf(0f to 0f), vb, null, w, h, title, extra, prefix).replaceFirst("<svg ", "<svg x=\"$x\" y=\"$y\" ")

    private fun text(sb: StringBuilder, x: Int, y: Int, s: String, size: Float, weight: Int, fill: String, anchor: String? = null) {
        sb.append("""<text x="$x" y="$y" $font font-size="${n(size)}" font-weight="$weight" fill="$fill"${anchor?.let { " text-anchor=\"$it\"" } ?: ""}>${esc(s)}</text>""")
    }

    private fun para(sb: StringBuilder, x: Int, y: Int, s: String, max: Int, size: Float, fill: String, lh: Int = (size * 1.35f).toInt(), weight: Int = 400): Int {
        val lines = wrap(s, max)
        lines.forEachIndexed { i, l -> text(sb, x, y + i * lh, l, size, weight, fill) }
        return y + lines.size * lh
    }

    private fun chip(sb: StringBuilder, x: Int, y: Int, s: String, color: String, t: Theme): Int {
        val w = (s.length * 6.6f + 18).toInt()
        sb.append("""<rect x="$x" y="${y - 14}" width="$w" height="20" rx="10" fill="$color" fill-opacity="0.16"/>""")
        text(sb, x + 9, y + 1, s, 11.5f, 700, color)
        return x + w + 8
    }

    private fun severityColor(s: Severity, t: Theme) = when (s) { Severity.CORRECT -> t.amber; Severity.REDUCE_LOAD -> t.violet; Severity.STOP -> t.red }

    /** Page 1 : comprendre et s'installer. */
    fun pageA(g: ExerciseGuide2027, theme: AnatomyTheme): String {
        val t = Theme(theme)
        val a = AnatomyV2.default
        val gv = GuideVisual2027(a.taxonomy, a.exercises)
        val motion = requireNotNull(ExerciseMotions.of(g.exerciseId))
        val H = 2300
        val sb = StringBuilder()
        sb.append("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 $W $H" width="$W" height="$H"><rect width="$W" height="$H" fill="${t.bg}"/>""")
        text(sb, 40, 62, g.nameFr, 34f, 700, t.ink)
        chip(sb, 40, 96, "Synthèse non relue par un professionnel", t.amber, t)
        chip(sb, 330, 96, g.levelFr, t.violet, t)
        para(sb, 820, 46, g.summaryFr, 88, 14.5f, t.sub)

        // Deux héros : installation (barre dans les crochets) et exécution (contact, départ en transparence).
        val groups = gv.groups(g)
        var listBottom = 0
        val setupAt = if (g.setupRigAt < 0f && motion.setupPose() == null) 0f else g.setupRigAt
        val showcase = g.phases.firstOrNull { it.rigAt == g.showcaseRigAt && it.stage != Stage.SETUP }
        listOf(GuidePart.SETUP to GuideView(at = setupAt, part = GuidePart.SETUP, ghostStart = false, trajectory = false),
            GuidePart.EXECUTION to GuideView(at = g.showcaseRigAt, part = GuidePart.EXECUTION, ghostStart = motion.sideBySideDx == null)).forEachIndexed { i, (part, view) ->
            val x = 24 + i * 784
            val hero = gv.render(g, motion, theme, view)
            sb.append("""<rect x="$x" y="120" width="772" height="1010" rx="28" fill="${t.card}"/>""")
            text(sb, x + 24, 158, part.labelFr, 20f, 700, t.ink)
            val sub = if (part == GuidePart.SETUP) (if (setupAt < 0f) "barre dans les crochets" else "posture de départ")
                else "${showcase?.labelFr ?: "Fin"}${if (view.ghostStart && g.showcaseRigAt >= 0.5f) " · autre extrémité en transparence" else ""}"
            text(sb, x + 748, 158, sub, 12.5f, 500, t.sub, "end")
            val k = hero.scene.viewBox.width / 1000f
            sb.append(scene(hero.scene.ops, hero.scene.viewBox, labels(hero.scene.labels, t, k), x + 10, 170, 752, 564, "h$i", hero.scene.contentDescriptionFr))
            var y = 768
            groups.filter { it.part == part }.forEach { gr ->
                sb.append("""<circle cx="${x + 34}" cy="${y - 5}" r="11" fill="${t.ink}"/>""")
                text(sb, x + 34, y, "${gr.number}", 12f, 700, t.card, "middle")
                val title = gr.anchor.labelFr.replaceFirstChar { it.uppercase() }
                text(sb, x + 54, y, title, 13.5f, 700, t.ink)
                val lines = wrap(gr.cues.joinToString(" · ") { it.shortFr }, 74)
                text(sb, x + 54 + (title.length * 7.7f).toInt() + 12, y, lines.first(), 13f, 400, t.sub)
                lines.drop(1).forEach { l -> y += 17; text(sb, x + 54, y, l, 13f, 400, t.sub) }
                y += 25
            }
            listBottom = maxOf(listBottom, y)
        }

        // Étapes : installation, départ, descente, contact, avec la respiration.
        var y = 1150
        text(sb, 40, y + 20, "Étapes et respiration", 20f, 700, t.ink)
        val shown = g.phases.filter { it.stage in setOf(Stage.SETUP, Stage.START, Stage.ECCENTRIC, Stage.BOTTOM, Stage.CONCENTRIC) }
        shown.forEachIndexed { i, ph ->
            val x = 24 + i * 312
            sb.append("""<rect x="$x" y="${y + 36}" width="300" height="330" rx="22" fill="${t.card}"/>""")
            val at = ph.rigAt ?: 0f
            val sc = gv.render(g, motion, theme, GuideView(at = at, ghostStart = false, markers = false, alignment = at < 0f || at == 0f, trajectory = false))
            sb.append(scene(sc.scene.ops, sc.scene.viewBox, "", x + 8, y + 44, 284, 200, "p$i", ph.labelFr))
            text(sb, x + 16, y + 266, "${i + 1}. ${ph.labelFr}", 16f, 700, t.ink)
            var cx = x + 16
            ph.breathing?.let { cx = chip(sb, cx, y + 292, it.labelFr, t.teal, t) }
            ph.durationHintFr?.let { chip(sb, cx, y + 292, it, t.violet, t) }
            para(sb, x + 16, y + 318, ph.cueFr, 44, 12.5f, t.sub, 16)
        }

        // Tempo : frise d'une répétition (repère, jamais une prescription).
        y = 1534
        sb.append("""<rect x="24" y="$y" width="1552" height="150" rx="22" fill="${t.card}"/>""")
        text(sb, 44, y + 34, "Une répétition", 18f, 700, t.ink)
        text(sb, 200, y + 34, g.tempo.noteFr, 13f, 400, t.sub)
        val tl = com.programmesport.visual.explorer.RepTimeline.of(g)
        val total = tl.durationS
        var sx = 44f
        tl.segments.forEachIndexed { i, seg ->
            val ww = 1510f * seg.seconds / total - 6f
            val color = when (seg.phase.stage) { Stage.ECCENTRIC -> t.violet; Stage.CONCENTRIC -> t.red; else -> t.ink }
            sb.append("""<rect x="${n(sx)}" y="${y + 52}" width="${n(ww)}" height="38" rx="10" fill="$color" fill-opacity="${if (seg.moving) 0.16 else 0.1}"/>""")
            val label = "${seg.phase.labelFr} · ${seg.phase.durationHintFr ?: (fmt(seg.seconds) + " s")}"
            text(sb, (sx + 12).toInt(), y + 76, if (label.length * 7.6f > ww - 14) seg.phase.labelFr else label, 13.5f, 700, t.ink)
            val bc = when (seg.breathing) { Breathing.EXHALE -> t.violet; Breathing.INHALE -> t.amber; else -> t.teal }
            sb.append("""<rect x="${n(sx)}" y="${y + 100}" width="${n(ww)}" height="6" rx="3" fill="$bc" fill-opacity="0.7"/>""")
            text(sb, (sx + 4).toInt(), y + 128, seg.breathing?.labelFr ?: "", 12.5f, 500, t.sub)
            sx += ww + 6f
        }

        // Vignettes de détail : juste / faute.
        y = 1706
        text(sb, 40, y + 22, "Ce que le profil ne montre pas", 20f, 700, t.ink)
        val kinds = (g.setup + g.cues).mapNotNull { it.inset }.distinct().filter { it in DetailInsets.DRAWN }
        kinds.forEachIndexed { i, kind ->
            val x = 24 + i * 312
            sb.append("""<rect x="$x" y="${y + 40}" width="300" height="540" rx="22" fill="${t.card}"/>""")
            text(sb, x + 16, y + 70, kind.titleFr, 15f, 700, t.ink)
            val (ok, bad) = DetailInsets.pair(kind, theme)
            listOf(ok, bad).forEachIndexed { j, panel ->
                val py = y + 84 + j * 246
                sb.append(scene(panel.ops, panel.viewBox, labels(panel.labels, t, 1f, 11.5f, 13f), x + 10, py, 280, 205, "i$i$j", panel.descriptionFr))
                text(sb, x + 16, py + 222, panel.captionFr, 13f, 700, if (panel.correct) t.teal else t.red)
            }
        }
        sb.append("</svg>")
        return sb.toString()
    }

    /** Page 2 : erreurs, sécurité, variantes, muscles. */
    fun pageB(g: ExerciseGuide2027, theme: AnatomyTheme): String {
        val t = Theme(theme)
        val a = AnatomyV2.default
        val gv = GuideVisual2027(a.taxonomy, a.exercises)
        val motion = requireNotNull(ExerciseMotions.of(g.exerciseId))
        val H = 2400
        val sb = StringBuilder()
        sb.append("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 $W $H" width="$W" height="$H"><rect width="$W" height="$H" fill="${t.bg}"/>""")
        text(sb, 40, 62, "${g.nameFr} — erreurs, sécurité, variantes", 30f, 700, t.ink)
        var cx = chip(sb, 40, 96, "À corriger", t.amber, t)
        cx = chip(sb, cx, 96, "Alléger la charge", t.violet, t)
        chip(sb, cx, 96, "Arrêter", t.red, t)

        // Fautes visibles de profil : la posture fautive (rouge) sur la posture juste.
        val drawn = g.errors.filter { it.fault != null }
        drawn.forEachIndexed { i, e ->
            val x = 24 + i * 312; val y = 120
            sb.append("""<rect x="$x" y="$y" width="300" height="430" rx="22" fill="${t.card}"/>""")
            val at = if (Stage.CONCENTRIC in e.stages) 0.55f else 1f
            val focus = when (e.region) { Anchor.BAR -> Anchor.CHEST_CONTACT; Anchor.GLUTES -> Anchor.PELVIS; Anchor.FOOT -> Anchor.ANKLE; else -> e.region }
            val sc = gv.render(g, motion, theme, GuideView(at = at, ghostStart = false, markers = false, alignment = false, trajectory = false, muscles = false, fault = e.fault, zoom = focus to 430f))
            sb.append(scene(sc.scene.ops, sc.scene.viewBox, "", x + 8, y + 8, 284, 200, "f$i", e.titleFr))
            text(sb, x + 16, y + 232, e.titleFr, 15.5f, 700, t.ink)
            chip(sb, x + 16, y + 258, e.severity.labelFr, severityColor(e.severity, t), t)
            var yy = para(sb, x + 16, y + 286, e.seeFr, 44, 12.5f, t.sub, 16)
            para(sb, x + 16, yy + 6, "→ " + e.fixFr, 44, 12.5f, t.ink, 16, 500)
        }

        // Toutes les erreurs, en texte (y compris celles des vignettes).
        var y = 580
        text(sb, 40, y + 20, "Erreurs fréquentes et corrections", 20f, 700, t.ink)
        y += 44
        val others = g.errors.filter { it.fault == null }
        others.forEachIndexed { i, e ->
            val col = i % 2; val row = i / 2
            val x = 24 + col * 780; val yy = y + row * 132
            sb.append("""<rect x="$x" y="$yy" width="768" height="120" rx="18" fill="${t.card}"/>""")
            text(sb, x + 18, yy + 30, e.titleFr, 15f, 700, t.ink)
            chip(sb, x + 18 + (e.titleFr.length * 8.4f).toInt() + 14, yy + 30, e.severity.labelFr, severityColor(e.severity, t), t)
            e.inset?.let { text(sb, x + 750, yy + 30, "vignette : ${it.titleFr.lowercase()}", 11.5f, 500, t.sub, "end") }
            val after = para(sb, x + 18, yy + 54, e.seeFr + " " + e.riskFr, 118, 12.5f, t.sub, 16)
            para(sb, x + 18, after + 2, "→ " + e.fixFr, 118, 12.5f, t.ink, 16, 500)
        }
        y += ((others.size + 1) / 2) * 132 + 16

        // Sensations : ce qui doit travailler / ce qui ne doit pas faire mal.
        sb.append("""<rect x="24" y="$y" width="768" height="200" rx="22" fill="${t.card}"/>""")
        sb.append("""<rect x="804" y="$y" width="772" height="200" rx="22" fill="${t.card}"/>""")
        text(sb, 44, y + 34, "Ce qui doit travailler", 18f, 700, t.teal)
        text(sb, 824, y + 34, "Ce qui ne doit pas faire mal", 18f, 700, t.red)
        var ya = y + 62
        g.sensations.expectedFr.forEach { ya = para(sb, 44, ya, "• $it", 92, 13.5f, t.ink, 18) + 6 }
        var yb = y + 62
        g.sensations.mustNotHurtFr.forEach { yb = para(sb, 824, yb, "• $it", 92, 13.5f, t.ink, 18) + 6 }
        y += 220

        // Sécurité seul et échec.
        sb.append("""<rect x="24" y="$y" width="1552" height="340" rx="22" fill="${t.card}"/>""")
        text(sb, 44, y + 34, "Seul à la salle", 18f, 700, t.ink)
        listOf("Avant la série" to g.safety.setupFr, "Les risques sans partenaire" to g.safety.aloneFr, "Si une répétition échoue" to g.safety.failureFr).forEachIndexed { i, (title, items) ->
            val x = 44 + i * 512
            text(sb, x, y + 66, title, 14.5f, 700, if (i == 2) t.red else t.ink)
            var yy = y + 92
            items.forEach { yy = para(sb, x, yy, "• $it", 64, 12.8f, t.sub, 17) + 8 }
        }
        y += 360

        // Variantes et muscles.
        sb.append("""<rect x="24" y="$y" width="768" height="${H - y - 24}" rx="22" fill="${t.card}"/>""")
        text(sb, 44, y + 34, "Variantes", 18f, 700, t.ink)
        var yv = y + 66
        g.variants.forEach { v ->
            val x2 = chip(sb, 44, yv, v.kind.labelFr, t.violet, t)
            text(sb, x2, yv + 1, v.nameFr + if (v.catalogId == null) "  (hors catalogue)" else "", 13.5f, 700, t.ink)
            yv = para(sb, 44, yv + 22, v.whyFr.removeSuffix(" Hors catalogue de l'application."), 100, 12.5f, t.sub, 16) + 12
        }
        sb.append("""<rect x="804" y="$y" width="772" height="${H - y - 24}" rx="22" fill="${t.card}"/>""")
        text(sb, 824, y + 34, "Muscles et rôles", 18f, 700, t.ink)
        val ea = a.exercises[g.exerciseId]!!
        val atlas = AnatomyRenderer2027(a.taxonomy, AnatomyAtlas2027.load(a.taxonomy))
        val hl = a.highlighter.forExercise(ea)
        listOf(BodyView.ANTERIOR to 824, BodyView.POSTERIOR to 964).forEach { (view, x) ->
            val sc = atlas.render(view, AnatomyLayerMode.MUSCLES, theme, hl)
            sb.append(AnatomySvg2027.ops(listOf(sc.ops), listOf(0f to 0f), sc.viewBox, null, 130, 330, view.labelFr, "", "m${view.code.take(1)}").replaceFirst("<svg ", "<svg x=\"$x\" y=\"${y + 52}\" "))
        }
        var ym = y + 66
        MuscleRole.entries.forEach { role ->
            ea.muscles.filterValues { it == role }.keys.forEach { id ->
                val label = a.taxonomy[id].let { it.commonFr ?: it.labelFr }
                val color = AnatomyPalette2027.of(theme).roles.getValue(when (role) { MuscleRole.PRIMARY -> HighlightRole.PRIMARY; MuscleRole.SECONDARY -> HighlightRole.SECONDARY; MuscleRole.STABILIZER -> HighlightRole.STABILIZER }).base.hex
                sb.append("""<circle cx="1112" cy="${ym - 5}" r="6" fill="$color"/>""")
                text(sb, 1126, ym, label, 13.5f, 700, t.ink)
                ym = para(sb, 1126, ym + 18, g.muscleRolesFr[id.value] ?: "", 58, 12.5f, t.sub, 16) + 10
            }
        }
        sb.append("</svg>")
        return sb.toString()
    }

    private fun fmt(v: Float) = if (v % 1f == 0f) v.toInt().toString() else String.format(Locale.FRANCE, "%.1f", v)

    @JvmStatic
    fun main(args: Array<String>) {
        val out = File(args.getOrElse(0) { "tools/v2/.out/guide2027" }).apply { mkdirs() }
        for (g in Guides.ALL) for (theme in AnatomyTheme.entries) {
            val k = theme.name.lowercase()
            File(out, "${g.exerciseId}-guide-a-$k.svg").writeText(pageA(g, theme))
            File(out, "${g.exerciseId}-guide-b-$k.svg").writeText(pageB(g, theme))
        }
        println("planches pédagogiques : ${Guides.ALL.size} exercices → $out")
    }
}
