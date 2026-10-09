package com.programmesport.visual.guide

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.Argb
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.anatomy.HighlightRole
import com.programmesport.anatomy.PathCommand
import com.programmesport.anatomy.Point
import com.programmesport.anatomy.Tone
import com.programmesport.anatomy.VectorPath
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.visual.BenchPress
import com.programmesport.visual.Equipment2027
import com.programmesport.visual.FigurePainter
import com.programmesport.visual.FigureStyle
import com.programmesport.visual.LabelStyle
import com.programmesport.visual.Near
import com.programmesport.visual.ProfileBody
import com.programmesport.visual.mapped
import com.programmesport.visual.SceneLabel
import com.programmesport.visual.Smooth
import com.programmesport.visual.Vec
import com.programmesport.visual.deg
import kotlin.math.cos
import kotlin.math.sin

/** Un panneau de vignette (juste ou fautif), dans un cadre de 300 × 220 unités. */
data class InsetPanel(val kind: InsetKind, val correct: Boolean, val captionFr: String, val viewBox: Bounds, val ops: List<DrawOp>, val labels: List<SceneLabel>, val descriptionFr: String)

/**
 * Vignettes de détail : schémas de ce que la vue de profil ne peut pas montrer (vue de dessus, de
 * face, de dos, gros plan), toujours par paire « juste / faute ». Schémas volontairement simplifiés —
 * mêmes teintes et mêmes opérations neutres que l'atlas —, jamais présentés comme des mesures.
 */
object DetailInsets {
    val BOX = Bounds(0f, 0f, 300f, 220f)

    fun pair(kind: InsetKind, theme: AnatomyTheme): Pair<InsetPanel, InsetPanel> = render(kind, theme, true) to render(kind, theme, false)

    fun render(kind: InsetKind, theme: AnatomyTheme, correct: Boolean): InsetPanel {
        val d = Draw(AnatomyPalette2027.of(theme), Equipment2027.colors(theme))
        val (caption, description) = when (kind) {
            InsetKind.BENCH_WRIST -> benchWrist(d, correct, theme)
            InsetKind.BENCH_ELBOWS_TOP -> benchElbows(d, correct)
            InsetKind.BENCH_GRIP_WIDTH -> benchGrip(d, correct)
            InsetKind.BENCH_SCAPULAE -> benchScapulae(d, correct)
            InsetKind.BENCH_SAFETIES -> benchSafeties(d, correct)
            InsetKind.DEADLIFT_STANCE -> deadliftStance(d, correct)
            InsetKind.DEADLIFT_BAR_OVER_FOOT -> deadliftBarOverFoot(d, correct)
            InsetKind.PULLUP_GRIP -> pullupGrip(d, correct)
            InsetKind.PULLUP_SCAPULAE -> pullupScapulae(d, correct)
            InsetKind.PUSHUP_HANDS -> pushupHands(d, correct)
            InsetKind.SQUAT_STANCE -> squatStance(d, correct)
            InsetKind.SQUAT_KNEES -> squatKnees(d, correct)
        }
        d.badge(correct)
        return InsetPanel(kind, correct, caption, BOX, d.ops, d.labels, "${kind.titleFr} — ${if (correct) "juste" else "faute"} : $description")
    }

    /** Vignettes dessinées (les autres restent du texte : jamais une vignette vide). */
    val DRAWN: Set<InsetKind> = InsetKind.entries.toSet()

    // ── Développé couché ─────────────────────────────────────────────────────────────────────────

    /**
     * Gros plan du personnage lui-même (même main, même barre que la figure principale), en bas du
     * mouvement : poignet empilé, ou poignet cassé de 40° et barre sortie de l'axe de l'avant-bras.
     */
    private fun benchWrist(d: Draw, ok: Boolean, theme: AnatomyTheme): Pair<String, String> {
        val right = BenchPress.pose(1f)
        val forearm = right.forearm.getValue(Near.NEAR)
        val pose = if (ok) right else right.copy(hand = right.hand + (Near.NEAR to forearm - deg(40f)))
        val wrist = pose.wrist(Near.NEAR)
        val bar = wrist + Vec.dir(pose.hand.getValue(Near.NEAR)) * ProfileBody.GRIP_BAR
        val rig = mutableListOf<DrawOp>()
        val painter = FigurePainter(AnatomyV2.default.taxonomy, d.p)
        Equipment2027.barSection(bar, d.c, 1f, rig)
        painter.paintNearArm(pose, FigureStyle(fibers = true, muscleOverlay = true), rig)
        // Bout de la barre devant le poing (la barre traverse la main vers l'œil) : sa position se lit.
        Equipment2027.pullUpBarEnd(bar, d.c, 1f, rig)
        // Fenêtre de 300 × 220 unités de vignette pour ≈ 110 unités du personnage (≈ 21 cm) : × 2.
        val k = 2f
        val center = wrist + Vec(0f, -12f)
        val shift = Vec(150f, 118f) - center * k
        d.ops += rig.map { it.mapped(k, shift) }
        fun at(v: Vec) = v * k + shift
        val elbow = at(pose.elbow(Near.NEAR)); val w = at(wrist); val b2 = at(bar)
        val axisDir = (w - elbow).let { it * (1f / it.length) }
        d.axis(w - axisDir * 80f, w + axisDir * 110f)
        if (ok) {
            d.text(Point(196f, 40f), "barre à l'aplomb", false); d.text(Point(196f, 56f), "de l'avant-bras", false)
            return "Barre dans le talon de la main" to "la barre repose en bas de la paume, à l'aplomb de l'avant-bras ; poignet droit."
        }
        val foot = w + axisDir * ((b2 - w).x * axisDir.x + (b2 - w).y * axisDir.y)
        d.arrow(foot, b2 + (foot - b2).let { it * (12f / it.length) }, FAULT)
        d.text(Point(20f, 40f), "poignet cassé de 40° :", false, LabelStyle.FAULT)
        d.text(Point(20f, 56f), "la barre fait levier", false, LabelStyle.FAULT)
        return "Poignet cassé" to "le dos de la main se replie, la barre glisse vers les doigts, hors de l'axe de l'avant-bras."
    }

    /** Vue de dessus : bras à ≈ 60° du buste (zone 45–70° ombrée), ou en T à 90°. */
    private fun benchElbows(d: Draw, ok: Boolean): Pair<String, String> {
        val a = deg(if (ok) 60f else 88f)
        d.torsoTop(Vec(150f, 132f))
        val shoulders = listOf(Vec(98f, 92f), Vec(202f, 92f))
        if (ok) shoulders.forEachIndexed { i, s ->
            val side = if (i == 0) -1f else 1f
            d.sector(s, 58f, 45f, 70f, side, d.p.roles.getValue(HighlightRole.JOINT).light, 0.45f)
        }
        val elbows = shoulders.mapIndexed { i, s ->
            val side = if (i == 0) -1f else 1f
            val dir = Vec(side * sin(a), cos(a))
            val e = s + dir * 74f
            d.capsule(s, e, 13f, 10f, d.p.muscle)
            d.fist(e)
            e
        }
        val y = elbows.first().y
        d.barTop(y)
        val col = if (ok) d.teal else FAULT
        d.angle(shoulders[1], 34f, 0f, if (ok) 60f else 88f, 1f, col)
        d.text(Point(shoulders[1].x + 30f, shoulders[1].y + 52f), if (ok) "≈ 60°" else "90°", true, if (ok) LabelStyle.OK else LabelStyle.FAULT)
        d.text(Point(18f, 206f), if (ok) "zone conseillée : 45 à 70°" else "bras en T, barre vers le cou", false, if (ok) LabelStyle.NORMAL else LabelStyle.FAULT)
        return if (ok) "Coudes à 45–70°" to "vus de dessus, les bras partent en diagonale vers les hanches ; la barre arrive sur le bas des pectoraux."
        else "Coudes à 90°" to "vus de dessus, les bras forment un T avec le buste ; la barre descend vers le haut de la poitrine."
    }

    /** De face, en bas du mouvement : avant-bras verticaux, ou prise trop large (avant-bras en V). */
    private fun benchGrip(d: Draw, ok: Boolean): Pair<String, String> {
        d.benchFront(Vec(150f, 188f))
        d.chestFront(Vec(150f, 158f))
        val elbows = listOf(Vec(62f, 182f), Vec(238f, 182f))
        val hands = if (ok) elbows.map { Vec(it.x, 102f) } else listOf(Vec(28f, 108f), Vec(272f, 108f))
        listOf(Vec(92f, 152f), Vec(208f, 152f)).zip(elbows).forEach { (s, e) -> d.capsule(s, e, 13f, 11f, d.p.muscle) }
        elbows.zip(hands).forEach { (e, h) ->
            if (ok) d.axis(Vec(e.x, e.y + 16f), Vec(e.x, h.y - 24f))
            d.capsule(e, h, 11f, 9f, d.p.muscle); d.fist(h)
        }
        d.barFront(hands.first().y - 4f)
        if (!ok) {
            d.angle(elbows[1], 40f, 180f, 155f, 1f, FAULT)
            d.text(Point(150f, 40f), "avant-bras en V : épaules chargées", false, LabelStyle.FAULT, centered = true)
        } else d.text(Point(150f, 40f), "avant-bras verticaux", false, centered = true)
        return if (ok) "Avant-bras verticaux" to "de face, en bas, chaque avant-bras est vertical sous la barre ; mains à égale distance des bagues."
        else "Prise trop large" to "les mains sont au-delà des coudes : les avant-bras forment un V et l'épaule encaisse."
    }

    /** Vue de dos, haut du dos sur le banc : omoplates serrées et basses, ou écartées et remontées. */
    private fun benchScapulae(d: Draw, ok: Boolean): Pair<String, String> {
        val shrug = if (ok) 0f else -16f
        d.backTop(Vec(150f, 130f), shrug)
        val gap = if (ok) 16f else 44f
        val drop = if (ok) 10f else -10f
        listOf(-1f, 1f).forEach { s -> d.scapula(Vec(150f + s * (gap + 26f), 122f + drop), s) }
        if (ok) {
            d.arrow(Vec(70f, 112f), Vec(104f, 112f), d.teal); d.arrow(Vec(230f, 112f), Vec(196f, 112f), d.teal)
            d.arrow(Vec(150f, 80f), Vec(150f, 104f), d.teal)
            d.text(Point(150f, 208f), "serrées puis tirées vers le bas", false, centered = true)
        } else {
            d.arrow(Vec(122f, 112f), Vec(84f, 112f), FAULT); d.arrow(Vec(178f, 112f), Vec(216f, 112f), FAULT)
            d.text(Point(150f, 208f), "écartées, épaules vers les oreilles", false, LabelStyle.FAULT, centered = true)
        }
        return if (ok) "Omoplates serrées et basses" to "les omoplates se rapprochent de la colonne et descendent ; le cou reste long."
        else "Épaules qui avancent" to "les omoplates s'écartent et remontent ; les épaules montent vers les oreilles."
    }

    /** De profil : sécurités juste sous la poitrine cambrée, ou trop basses (inutiles en cas d'échec). */
    private fun benchSafeties(d: Draw, ok: Boolean): Pair<String, String> {
        val benchY = 170f
        val chestTop = benchY - 66f
        val safety = if (ok) chestTop + 8f else benchY + 26f
        // Le bras de sécurité est à côté du corps : dessiné derrière lui, il dépasse devant et derrière.
        d.safetyArm(safety)
        d.benchSide(benchY)
        d.lyingTorso(Vec(150f, benchY - 30f))
        d.barSection(Vec(150f, chestTop - 10f), 10f)
        if (ok) {
            d.dim(Vec(250f, chestTop), Vec(250f, safety), d.teal, "1–3 cm")
            d.text(Point(18f, 30f), "la barre s'y pose avant le thorax", false)
        } else {
            d.dim(Vec(250f, chestTop), Vec(250f, safety), FAULT, "trop bas")
            d.text(Point(18f, 30f), "en cas d'échec, la barre écrase le thorax", false, LabelStyle.FAULT)
        }
        return if (ok) "Sécurités bien réglées" to "les bras de sécurité sont un ou deux crans sous la poitrine cambrée ; une répétition complète passe."
        else "Sécurités trop basses" to "les bras de sécurité sont sous le banc : en cas d'échec, la barre reste sur la poitrine."
    }

    // ── Soulevé de terre ─────────────────────────────────────────────────────────────────────────

    /** De face, au départ : pieds largeur de hanches, mains juste à l'extérieur des jambes ; ou prise trop large. */
    private fun deadliftStance(d: Draw, ok: Boolean): Pair<String, String> {
        val floor = 196f
        d.floorLine(floor)
        listOf(-1f, 1f).forEach { s -> d.footFront(Vec(150f + s * 34f, floor), s) }
        listOf(-1f, 1f).forEach { s -> d.capsule(Vec(150f + s * 30f, 100f), Vec(150f + s * 33f, floor - 12f), 15f, 9f, d.p.muscle) }
        val hands = if (ok) listOf(103f, 197f) else listOf(48f, 252f)
        val barY = 150f
        d.barFront(barY)
        hands.forEach { x -> d.capsule(Vec(if (x < 150f) 112f else 188f, 60f), Vec(x, barY - 6f), 11f, 8f, d.p.muscle); d.fist(Vec(x, barY)) }
        if (ok) {
            d.axis(Vec(116f, 70f), Vec(116f, floor)); d.axis(Vec(184f, 70f), Vec(184f, floor))
            d.text(Point(150f, 36f), "mains juste à l'extérieur des jambes", false, centered = true)
            return "Pieds largeur de hanches, prise étroite" to "de face : pieds à la largeur des hanches, mains juste à l'extérieur des tibias, bras verticaux."
        }
        d.text(Point(150f, 36f), "prise large : trajet plus long", false, LabelStyle.FAULT, centered = true)
        return "Prise trop large" to "les mains sont loin des jambes : bras en V, trajet plus long, épaules tirées."
    }

    /** De dessus : barre au-dessus du milieu du pied, ou au-dessus des orteils. */
    private fun deadliftBarOverFoot(d: Draw, ok: Boolean): Pair<String, String> {
        listOf(-1f, 1f).forEach { s -> d.footTop(Vec(150f + s * 46f, 120f), s, 0f) }
        val y = if (ok) 120f else 66f
        d.barTop(y)
        d.dim(Vec(262f, 120f), Vec(262f, y), if (ok) d.teal else FAULT, if (ok) "milieu du pied" else "≈ 10 cm devant")
        if (ok) {
            d.text(Point(20f, 208f), "la barre coupe le pied en deux", false)
            return "Barre au-dessus du milieu du pied" to "vue de dessus, la barre passe au niveau des lacets, au milieu de la longueur du pied."
        }
        d.text(Point(20f, 208f), "elle tirera le corps vers l'avant", false, LabelStyle.FAULT)
        return "Barre trop loin" to "la barre est au-dessus des orteils : en décollant, elle part vers l'avant et charge le dos."
    }

    // ── Traction ─────────────────────────────────────────────────────────────────────────────────

    /** De face, en haut : avant-bras verticaux sous la barre ; ou prise très large (avant-bras en V). */
    private fun pullupGrip(d: Draw, ok: Boolean): Pair<String, String> {
        val barY = 46f
        d.barTop(barY)
        val chest = Vec(150f, 140f)
        d.chestUpright(chest)
        val elbows = listOf(Vec(78f, 128f), Vec(222f, 128f))
        val hands = if (ok) listOf(Vec(80f, barY + 4f), Vec(220f, barY + 4f)) else listOf(Vec(22f, barY + 4f), Vec(278f, barY + 4f))
        listOf(Vec(108f, 100f), Vec(192f, 100f)).zip(elbows).forEach { (sh, e) -> d.capsule(sh, e, 14f, 11f, d.p.muscle) }
        elbows.zip(hands).forEach { (e, h) ->
            if (ok) d.axis(Vec(e.x, e.y + 14f), Vec(e.x, h.y - 6f))
            d.capsule(e, h, 11f, 8f, d.p.muscle); d.fist(h)
        }
        if (ok) {
            d.text(Point(150f, 212f), "un peu plus large que les épaules", false, centered = true)
            return "Prise un peu plus large que les épaules" to "de face, en haut : avant-bras verticaux sous la barre, menton au-dessus."
        }
        d.angle(elbows[1], 40f, 180f, 145f, 1f, FAULT)
        d.text(Point(150f, 212f), "très large : amplitude réduite", false, LabelStyle.FAULT, centered = true)
        return "Prise trop large" to "les mains sont très au-delà des coudes : avant-bras en V, épaules forcées, amplitude raccourcie."
    }

    /** De dos, en suspension : épaules engagées (abaissées), ou suspension passive (épaules aux oreilles). */
    private fun pullupScapulae(d: Draw, ok: Boolean): Pair<String, String> {
        d.barTop(26f)
        val shrug = if (ok) 0f else -22f
        d.backTop(Vec(150f, 140f), shrug)
        listOf(-1f, 1f).forEach { s ->
            d.capsule(Vec(150f + s * 70f, 92f + shrug), Vec(150f + s * 84f, 30f), 13f, 10f, d.p.muscle)
            d.fist(Vec(150f + s * 84f, 26f))
            d.scapula(Vec(150f + s * (if (ok) 44f else 58f), 132f + (if (ok) 8f else -12f)), s)
        }
        if (ok) {
            d.arrow(Vec(104f, 104f), Vec(104f, 128f), d.teal); d.arrow(Vec(196f, 104f), Vec(196f, 128f), d.teal)
            d.text(Point(150f, 212f), "épaules tirées vers le bas", false, centered = true)
            return "Épaules engagées" to "en suspension, les épaules descendent loin des oreilles avant que les coudes plient."
        }
        d.text(Point(150f, 212f), "épaules collées aux oreilles", false, LabelStyle.FAULT, centered = true)
        return "Suspension passive" to "les épaules remontent aux oreilles : l'articulation pend sur ses structures passives."
    }

    // ── Pompe ────────────────────────────────────────────────────────────────────────────────────

    /** De dessus : mains un peu plus larges que les épaules, coudes à ≈ 45° ; ou coudes en T. */
    private fun pushupHands(d: Draw, ok: Boolean): Pair<String, String> {
        val a = deg(if (ok) 45f else 88f)
        d.torsoTop(Vec(150f, 132f))
        val shoulders = listOf(Vec(98f, 92f), Vec(202f, 92f))
        if (ok) shoulders.forEachIndexed { i, s -> d.sector(s, 56f, 35f, 55f, if (i == 0) -1f else 1f, d.p.roles.getValue(HighlightRole.JOINT).light, 0.45f) }
        shoulders.forEachIndexed { i, s ->
            val side = if (i == 0) -1f else 1f
            val e = s + Vec(side * sin(a), cos(a)) * 62f
            d.capsule(s, e, 13f, 10f, d.p.muscle)
            val hand = Vec(s.x + side * 18f, s.y + 26f)
            d.capsule(e, hand, 10f, 8f, d.p.muscle)
            d.palm(hand)
        }
        d.angle(shoulders[1], 34f, 0f, if (ok) 45f else 88f, 1f, if (ok) d.teal else FAULT)
        d.text(Point(shoulders[1].x + 30f, shoulders[1].y + 56f), if (ok) "≈ 45°" else "90°", true, if (ok) LabelStyle.OK else LabelStyle.FAULT)
        return if (ok) "Coudes à ≈ 45°" to "vus de dessus, mains sous le haut de la poitrine, coudes en diagonale vers l'arrière."
        else "Coudes en T" to "vus de dessus, les coudes partent à 90° du buste : l'épaule travaille en position exposée."
    }

    // ── Squat ────────────────────────────────────────────────────────────────────────────────────

    /** De dessus : pieds largeur d'épaules, pointes ouvertes de 15 à 30° ; ou pieds serrés et parallèles. */
    private fun squatStance(d: Draw, ok: Boolean): Pair<String, String> {
        val spread = if (ok) 62f else 30f
        val turn = if (ok) 22f else 0f
        listOf(-1f, 1f).forEach { s -> d.footTop(Vec(150f + s * spread, 124f), s, turn) }
        d.ops += com.programmesport.anatomy.DrawOp.StrokePath(VectorPath.of(listOf(PathCommand.MoveTo(150f - 70f, 60f), PathCommand.LineTo(150f + 70f, 60f))), d.p.edge, 1.2f, 0.5f, dash = listOf(4f, 4f))
        d.text(Point(150f, 50f), "largeur d'épaules", false, centered = true)
        if (ok) {
            d.angle(Vec(150f + spread, 150f), 46f, 180f, 180f - turn, 1f, d.teal)
            d.text(Point(20f, 208f), "pointes ouvertes de 15 à 30°", false)
            return "Pieds largeur d'épaules, pointes ouvertes" to "vus de dessus, pieds à la largeur des épaules, pointes tournées vers l'extérieur de 15 à 30°."
        }
        d.text(Point(20f, 208f), "pieds serrés et parallèles", false, LabelStyle.FAULT)
        return "Pieds serrés" to "pieds joints et parallèles : les hanches n'ont pas la place de descendre, le dos compense."
    }

    /** De face, en remontée : genoux dans l'axe des pieds ; ou genoux qui rentrent. */
    private fun squatKnees(d: Draw, ok: Boolean): Pair<String, String> {
        val floor = 200f
        d.floorLine(floor)
        listOf(-1f, 1f).forEach { s ->
            val foot = Vec(150f + s * 64f, floor)
            d.footFront(foot, s)
            val knee = if (ok) Vec(150f + s * 76f, 120f) else Vec(150f + s * 30f, 124f)
            val hip = Vec(150f + s * 40f, 74f)
            d.capsule(hip, knee, 20f, 14f, d.p.muscle)
            d.capsule(knee, foot - Vec(0f, 10f), 14f, 9f, d.p.muscle)
            if (ok) d.axis(Vec(foot.x + s * 4f, floor), Vec(foot.x + s * 16f, 80f))
        }
        d.pelvisFront(Vec(150f, 70f))
        if (ok) {
            d.text(Point(150f, 30f), "genoux au-dessus des pieds", false, centered = true)
            return "Genoux dans l'axe des pieds" to "de face, chaque genou suit la direction de la pointe de son pied."
        }
        d.arrow(Vec(204f, 118f), Vec(186f, 122f), FAULT); d.arrow(Vec(96f, 118f), Vec(114f, 122f), FAULT)
        d.text(Point(150f, 30f), "les genoux rentrent vers l'intérieur", false, LabelStyle.FAULT, centered = true)
        return "Genoux qui rentrent" to "en remontant, les genoux se rapprochent : le genou travaille en torsion."
    }

    val FAULT: Argb = GuideVisual2027.FAULT_RED

    /** Petit atelier de dessin schématique (mêmes teintes que l'atlas et le matériel). */
    private class Draw(val p: AnatomyPalette2027, val c: Equipment2027.Colors) {
        val ops = mutableListOf<DrawOp>()
        val labels = mutableListOf<SceneLabel>()
        val teal = p.roles.getValue(HighlightRole.JOINT).base

        private fun shade(t: Tone, a: Vec, b: Vec) = Fill.Linear(a.x, a.y, b.x, b.y, listOf(0f to t.light, 0.45f to t.base, 1f to t.shadow), listOf(1f, 1f, 1f))
        private fun line(a: Vec, b: Vec) = VectorPath.of(listOf(PathCommand.MoveTo(a.x, a.y), PathCommand.LineTo(b.x, b.y)))

        fun fillEdge(path: VectorPath, fill: Fill, alpha: Float = 1f) {
            ops += DrawOp.FillPath(path, fill, alpha)
            ops += DrawOp.StrokePath(path, p.edge, 1.2f, 0.6f * alpha)
        }

        fun capsule(a: Vec, b: Vec, ra: Float, rb: Float, t: Tone) {
            val d = (b - a).let { it * (1f / it.length) }
            val n = d.rot(deg(90f))
            val pts = (0..12).map { i -> val ang = deg(90f + 180f * i / 12); a + (d * cos(ang) + n * sin(ang)) * ra } +
                (0..12).map { i -> val ang = deg(-90f + 180f * i / 12); b + (d * cos(ang) + n * sin(ang)) * rb }
            fillEdge(Smooth.closed(pts), shade(t, (a + b) * 0.5f + n * ra, (a + b) * 0.5f - n * ra))
        }

        fun fist(c0: Vec) = fillEdge(Smooth.circle(c0, 12f), shade(p.skin, c0 + Vec(-8f, -8f), c0 + Vec(8f, 8f)))

        fun barSection(c0: Vec, r: Float) {
            ops += DrawOp.FillPath(Smooth.circle(c0, r), Fill.Radial(c0.x - r * 0.3f, c0.y - r * 0.35f, r * 1.5f, listOf(0f to c.chrome.first, 0.5f to c.chrome.second, 1f to c.chrome.third)))
            ops += DrawOp.StrokePath(Smooth.circle(c0, r), c.chrome.third, 1.2f, 0.9f)
        }

        fun ringSector(c0: Vec, r0: Float, r1: Float, a0: Float, a1: Float, t: Tone) {
            val outer = (0..16).map { i -> c0 + Vec.dir(deg(a0 + (a1 - a0) * i / 16)) * r1 }
            val inner = (0..16).map { i -> c0 + Vec.dir(deg(a1 - (a1 - a0) * i / 16)) * r0 }
            fillEdge(Smooth.closed(outer + inner), shade(t, c0 + Vec(-r1, -r1), c0 + Vec(r1, r1)))
        }

        fun axis(a: Vec, b: Vec) {
            ops += DrawOp.StrokePath(line(a, b), teal, 1.6f, 0.9f, dash = listOf(5f, 4f))
        }

        fun arrow(a: Vec, b: Vec, col: Argb) {
            ops += DrawOp.StrokePath(line(a, b), col, 2.2f, 1f)
            val d = (b - a).let { it * (1f / it.length) }
            ops += DrawOp.FillPath(Smooth.polygon(listOf(b + d * 3f, b - d * 9f + d.rot(deg(90f)) * 5f, b - d * 9f - d.rot(deg(90f)) * 5f)), Fill.Solid(col))
        }

        fun dim(a: Vec, b: Vec, col: Argb, text: String) {
            ops += DrawOp.StrokePath(line(a, b), col, 1.8f, 1f)
            listOf(a, b).forEach { ops += DrawOp.StrokePath(line(it - Vec(7f, 0f), it + Vec(7f, 0f)), col, 1.8f, 1f) }
            labels += SceneLabel(Point(a.x - 12f, (a.y + b.y) / 2 + 4f), text, emphasis = true, anchorEnd = true, style = if (col == FAULT) LabelStyle.FAULT else LabelStyle.OK)
        }

        /** Secteur angulaire mesuré depuis l'axe du buste (vers les pieds), côté `side`. */
        fun sector(c0: Vec, r: Float, from: Float, to: Float, side: Float, col: Argb, alpha: Float) {
            val pts = listOf(c0) + (0..12).map { i -> val a = deg(from + (to - from) * i / 12); c0 + Vec(side * sin(a), cos(a)) * r }
            ops += DrawOp.FillPath(Smooth.polygon(pts), Fill.Solid(col), alpha)
        }

        fun angle(c0: Vec, r: Float, from: Float, to: Float, side: Float, col: Argb) {
            val pts = (0..14).map { i -> val a = deg(from + (to - from) * i / 14); c0 + Vec(side * sin(a), cos(a)) * r }
            ops += DrawOp.StrokePath(VectorPath.of(Smooth.open(pts)), col, 2f, 1f)
        }

        fun text(at: Point, s: String, strong: Boolean, style: LabelStyle = LabelStyle.NORMAL, centered: Boolean = false) {
            labels += SceneLabel(at, s, emphasis = strong, centered = centered, style = style)
        }

        fun badge(ok: Boolean) {
            val col = if (ok) teal else FAULT
            val c0 = Vec(276f, 24f)
            ops += DrawOp.FillPath(Smooth.circle(c0, 14f), Fill.Solid(col))
            val path = if (ok) VectorPath.of(Smooth.open(listOf(c0 + Vec(-6f, 0f), c0 + Vec(-1.5f, 5f), c0 + Vec(7f, -5f))))
            else VectorPath.of(listOf(PathCommand.MoveTo(c0.x - 5f, c0.y - 5f), PathCommand.LineTo(c0.x + 5f, c0.y + 5f), PathCommand.MoveTo(c0.x + 5f, c0.y - 5f), PathCommand.LineTo(c0.x - 5f, c0.y + 5f)))
            ops += DrawOp.StrokePath(path, p.background, 3f, 1f)
        }

        /** Buste vu de dessus, allongé, tête en haut. */
        fun torsoTop(c0: Vec) {
            fillEdge(Smooth.circle(c0 + Vec(0f, -82f), 22f), shade(p.skin, c0 + Vec(-20f, -100f), c0 + Vec(20f, -60f)))
            val body = Smooth.closed(listOf(Vec(-58f, -44f), Vec(-30f, -54f), Vec(30f, -54f), Vec(58f, -44f), Vec(56f, 0f), Vec(46f, 50f), Vec(42f, 80f), Vec(-42f, 80f), Vec(-46f, 50f), Vec(-56f, 0f)).map { c0 + it })
            fillEdge(body, shade(p.muscle, c0 + Vec(-58f, 0f), c0 + Vec(58f, 0f)))
            // Pectoraux : repère de la ligne des mamelons, où la barre doit arriver.
            ops += DrawOp.StrokePath(VectorPath.of(Smooth.open(listOf(c0 + Vec(-44f, -6f), c0 + Vec(-14f, 4f), c0 + Vec(0f, -2f), c0 + Vec(14f, 4f), c0 + Vec(44f, -6f)))), p.edge, 1.2f, 0.5f)
        }

        /** Barre vue de dessus : trait chromé sur toute la largeur. */
        fun barTop(y: Float) {
            ops += DrawOp.FillPath(Smooth.roundRect(Vec(150f, y), 296f, 7f, 3f), Fill.Linear(0f, y - 4f, 0f, y + 4f, listOf(0f to c.chrome.first, 0.5f to c.chrome.second, 1f to c.chrome.third), listOf(1f, 1f, 1f)))
        }

        fun barFront(y: Float) {
            barTop(y)
            listOf(4f, 296f).forEach { x -> ops += DrawOp.FillPath(Smooth.roundRect(Vec(x, y), 12f, 70f, 3f), Fill.Solid(c.plate.second), 0.85f) }
        }

        fun benchFront(c0: Vec) = ops.add(DrawOp.FillPath(Smooth.roundRect(c0, 74f, 18f, 5f), Fill.Solid(c.pad.second)))

        /** Haut du corps allongé, vu depuis les pieds : épaules, poitrine. */
        fun chestFront(c0: Vec) {
            fillEdge(Smooth.closed(listOf(Vec(-66f, 10f), Vec(-60f, -12f), Vec(-36f, -26f), Vec(0f, -30f), Vec(36f, -26f), Vec(60f, -12f), Vec(66f, 10f), Vec(40f, 24f), Vec(-40f, 24f)).map { c0 + it }),
                shade(p.muscle, c0 + Vec(0f, -30f), c0 + Vec(0f, 24f)))
        }

        /** Haut du dos vu de derrière (au banc) : `shrug` remonte les épaules vers les oreilles. */
        fun backTop(c0: Vec, shrug: Float) {
            fillEdge(Smooth.circle(c0 + Vec(0f, -92f), 22f), shade(p.skin, c0 + Vec(-20f, -110f), c0 + Vec(20f, -70f)))
            val body = Smooth.closed(listOf(Vec(-16f, -70f), Vec(-70f, -52f + shrug), Vec(-82f, -36f + shrug), Vec(-76f, 40f), Vec(-60f, 82f), Vec(60f, 82f), Vec(76f, 40f), Vec(82f, -36f + shrug), Vec(70f, -52f + shrug), Vec(16f, -70f)).map { c0 + it })
            fillEdge(body, shade(p.muscle, c0 + Vec(-80f, 0f), c0 + Vec(80f, 0f)))
            ops += DrawOp.StrokePath(line(c0 + Vec(0f, -66f), c0 + Vec(0f, 80f)), p.edge, 1.4f, 0.5f, dash = listOf(3f, 4f))
        }

        fun scapula(c0: Vec, side: Float) {
            val pts = listOf(Vec(0f, -30f), Vec(side * 30f, -26f), Vec(side * 8f, 34f)).map { c0 + it - Vec(side * 10f, 0f) }
            fillEdge(Smooth.closed(pts), shade(p.bone, c0 + Vec(0f, -30f), c0 + Vec(0f, 34f)))
        }

        fun benchSide(y: Float) {
            ops += DrawOp.FillPath(Smooth.roundRect(Vec(150f, y + 8f), 250f, 16f, 5f), Fill.Solid(c.pad.second))
            ops += DrawOp.FillPath(Smooth.roundRect(Vec(150f, y + 40f), 14f, 50f, 2f), Fill.Solid(c.frame))
        }

        /** Buste allongé de profil, poitrine cambrée vers le haut. */
        fun lyingTorso(c0: Vec) {
            fillEdge(Smooth.closed(listOf(Vec(-110f, 22f), Vec(-110f, -8f), Vec(-60f, -24f), Vec(-10f, -36f), Vec(30f, -34f), Vec(80f, -18f), Vec(110f, -6f), Vec(110f, 22f)).map { c0 + it }),
                shade(p.muscle, c0 + Vec(0f, -36f), c0 + Vec(0f, 22f)))
        }

        fun floorLine(y: Float) {
            ops += DrawOp.FillPath(Smooth.roundRect(Vec(150f, y + 3f), 290f, 4f, 2f), Fill.Solid(c.floor))
        }

        /** Pied vu de face (cheville, cou-de-pied, orteils), gros orteil côté axe. */
        fun footFront(at: Vec, side: Float) {
            val pts = listOf(Vec(-10f, -26f), Vec(10f, -26f), Vec(14f, -8f), Vec(20f, -2f), Vec(18f, 0f), Vec(-18f, 0f), Vec(-20f, -2f), Vec(-14f, -8f)).map { Vec(it.x * side, it.y) + at }
            fillEdge(Smooth.closed(pts), shade(p.skin, at + Vec(0f, -26f), at))
        }

        /** Pied vu de dessus, orteils vers le haut de la vignette ; `turn` ouvre la pointe vers l'extérieur. */
        fun footTop(at: Vec, side: Float, turn: Float) {
            val a = deg(turn * side)
            val pts = listOf(Vec(0f, -58f), Vec(12f, -54f), Vec(18f, -36f), Vec(16f, 10f), Vec(12f, 40f), Vec(0f, 48f), Vec(-12f, 40f), Vec(-14f, 10f), Vec(-16f, -36f), Vec(-10f, -54f))
                .map { Vec(it.x * side, it.y).rot(a) + at }
            fillEdge(Smooth.closed(pts), shade(p.skin, at + Vec(-18f, 0f), at + Vec(18f, 0f)))
            ops += DrawOp.StrokePath(VectorPath.of(listOf(Vec(-14f, 0f), Vec(14f, 0f)).map { Vec(it.x * side, it.y).rot(a) + at }.let { listOf(PathCommand.MoveTo(it[0].x, it[0].y), PathCommand.LineTo(it[1].x, it[1].y)) }), p.edge, 1f, 0.5f, dash = listOf(3f, 3f))
        }

        fun palm(c0: Vec) = fillEdge(Smooth.roundRect(c0, 18f, 24f, 8f), shade(p.skin, c0 + Vec(-9f, -12f), c0 + Vec(9f, 12f)))

        /** Haut du corps vu de face, vertical (traction). */
        fun chestUpright(c0: Vec) {
            fillEdge(Smooth.circle(c0 + Vec(0f, -66f), 20f), shade(p.skin, c0 + Vec(-18f, -84f), c0 + Vec(18f, -48f)))
            fillEdge(Smooth.closed(listOf(Vec(-48f, -40f), Vec(48f, -40f), Vec(44f, 10f), Vec(34f, 70f), Vec(-34f, 70f), Vec(-44f, 10f)).map { c0 + it }),
                shade(p.muscle, c0 + Vec(-48f, 0f), c0 + Vec(48f, 0f)))
        }

        fun pelvisFront(c0: Vec) = fillEdge(Smooth.roundRect(c0, 96f, 34f, 14f), shade(p.muscle, c0 + Vec(0f, -17f), c0 + Vec(0f, 17f)))

        fun safetyArm(y: Float) {
            val r = Smooth.roundRect(Vec(150f, y + 6f), 280f, 12f, 3f)
            ops += DrawOp.FillPath(r, Fill.Solid(c.frame), 0.55f)
            ops += DrawOp.StrokePath(r, c.frame, 1.4f, 0.9f)
        }
    }
}
