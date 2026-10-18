package com.programmesport.visual

import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.anatomy.PathCommand
import com.programmesport.anatomy.VectorPath
import kotlin.math.cos
import kotlin.math.sin

/**
 * Bibliothèque de matériel de l'atelier (L-CL-24), à l'échelle du personnage (1 unité ≈ 1,92 mm), dessinée de profil
 * avec les mêmes couleurs et les mêmes règles que les guides ([Equipment2027]) : ce qui est derrière le corps est
 * dessiné avant lui, ce qui est devant après lui, en transparence quand il cacherait le corps. Chaque objet est placé
 * par la posture ([AuthoredWorld2027]) : il n'y a pas de position « par défaut » à corriger à la main.
 */
object EquipmentKit2027 {
    private fun rect(x0: Float, y0: Float, x1: Float, y1: Float) =
        Smooth.polygon(listOf(Vec(x0, y0), Vec(x1, y0), Vec(x1, y1), Vec(x0, y1)))

    private fun radial(c: Vec, r: Float, t: Triple<com.programmesport.anatomy.Argb, com.programmesport.anatomy.Argb, com.programmesport.anatomy.Argb>) =
        Fill.Radial(c.x - 0.3f * r, c.y - 0.35f * r, r * 1.5f, listOf(0f to t.first, 0.5f to t.second, 1f to t.third))

    private fun line(a: Vec, b: Vec) = VectorPath.of(listOf(PathCommand.MoveTo(a.x, a.y), PathCommand.LineTo(b.x, b.y)))

    /** Un objet tenu : [front] = la partie devant le corps (après lui), sinon la partie derrière (avant lui). */
    fun held(h: HeldPlacement, front: Boolean, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>, head: Vec? = null) {
        // Disque proche devant le visage (barre aux épaules, au-dessus de la tête) : plus transparent, comme au squat.
        val nearHead = head != null && (h.center - head).length < Equipment2027.PLATE_R + 40f
        when (h.kind) {
            "barbell" -> if (front) {
                Equipment2027.barbellNear(h.center, c, if (nearHead) alpha * 0.5f else alpha, ops)
                // Manchon de mousse vu en bout, autour de la barre (devant le disque proche, il se lit sur le pli de hanche).
                if (h.pad) {
                    ops += DrawOp.FillPath(Smooth.circle(h.center, AuthoredWorld2027.PAD_R), radial(h.center, AuthoredWorld2027.PAD_R, c.pad), 0.95f * alpha)
                    ops += DrawOp.StrokePath(Smooth.circle(h.center, AuthoredWorld2027.PAD_R), c.rim, 1.2f, 0.8f * alpha)
                    ops += DrawOp.FillPath(Smooth.circle(h.center, Equipment2027.BAR_R), radial(h.center, Equipment2027.BAR_R, c.chrome), alpha)
                }
            } else Equipment2027.barbellFar(h.center, c, alpha, ops)
            "ez_bar" -> smallBar(h.center, front, c, alpha, ops)
            "dumbbell" -> if (front == !h.far) dumbbell(h, c, if (h.far) alpha * 0.8f else alpha, ops)
            "kettlebell" -> if (!front && !h.inFront) kettlebell(h, c, alpha, ops)
            "medball" -> if (front) medball(h.center, h.radius, c, alpha, ops)
        }
    }

    /** Ce qui passe devant tout le corps, bras proche compris (kettlebell sur la face externe de l'avant-bras). */
    fun over(h: HeldPlacement, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        if (h.inFront && h.kind == "kettlebell") kettlebell(h, c, alpha * 0.8f, ops)
    }

    /** Barre courte à petits disques (≈ 30 cm) : même logique que la barre olympique, disque proche transparent. */
    private fun smallBar(center: Vec, front: Boolean, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        val r = AuthoredWorld2027.SMALL_PLATE_R
        if (!front) {
            val far = center + Vec(6f, -4f)
            ops += DrawOp.FillPath(Smooth.circle(far, r), radial(far, r, c.plate), 0.18f * alpha)
            return
        }
        ops += DrawOp.FillPath(Smooth.circle(center, r), radial(center, r, c.plate), 0.3f * alpha)
        ops += DrawOp.StrokePath(Smooth.circle(center, r - 4f), c.plate.third, 7f, 0.55f * alpha)
        ops += DrawOp.StrokePath(Smooth.circle(center, r - 1f), c.rim, 1.4f, 0.9f * alpha)
        ops += DrawOp.FillPath(Smooth.circle(center, 18f), radial(center, 18f, c.chrome), alpha)
        ops += DrawOp.StrokePath(Smooth.circle(center, 9f), c.chrome.third, 1f, 0.8f * alpha)
    }

    /**
     * Haltère hexagonal (≈ 12 cm). Prise pronation ou supination : vu en bout, une tête hexagonale autour du poing ;
     * prise neutre : vu de côté, le manche traverse le poing, une tête devant, une derrière.
     */
    private fun dumbbell(h: HeldPlacement, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        val r = AuthoredWorld2027.DB_HEAD_R
        if (h.grip != "neutral") {
            val hex = (0 until 6).map { k -> h.center + Vec.dir(deg(30f + 60f * k)) * r }
            ops += DrawOp.FillPath(Smooth.polygon(hex), radial(h.center, r, c.plate), 0.55f * alpha)
            ops += DrawOp.StrokePath(Smooth.polygon(hex), c.rim, 1.5f, 0.9f * alpha)
            ops += DrawOp.FillPath(Smooth.circle(h.center, 9f), radial(h.center, 9f, c.chrome), alpha)
            return
        }
        val ax = Vec.dir(h.angle); val n = ax.rot(deg(90f))
        val half = AuthoredWorld2027.DB_HALF; val w = AuthoredWorld2027.DB_HEAD_W
        ops += DrawOp.FillPath(Smooth.polygon(listOf(h.center - ax * half - n * 5f, h.center + ax * half - n * 5f, h.center + ax * half + n * 5f, h.center - ax * half + n * 5f)), radial(h.center, half, c.chrome), alpha)
        listOf(-1f, 1f).forEach { sgn ->
            val hc = h.center + ax * (sgn * (half + w / 2))
            val head = Smooth.polygon(listOf(hc - ax * (w / 2) - n * r, hc + ax * (w / 2) - n * r, hc + ax * (w / 2) + n * r, hc - ax * (w / 2) + n * r))
            ops += DrawOp.FillPath(head, radial(hc, r, c.plate), alpha)
            ops += DrawOp.StrokePath(head, c.rim, 1.4f, 0.9f * alpha)
        }
    }

    /** Kettlebell 16 kg : boule à fond plat, anse qui remonte jusqu'à la prise (le poing la referme). */
    private fun kettlebell(h: HeldPlacement, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        val r = AuthoredWorld2027.KB_R
        val down = Vec.dir(h.angle); val side = down.rot(deg(90f))
        val grip = h.center - down * AuthoredWorld2027.KB_REACH
        // Anse : deux montants depuis le haut de la boule, réunis au-dessus de la prise.
        val handle = listOf(h.center - down * (r * 0.55f) + side * (r * 0.62f), grip + side * 26f - down * 4f, grip - down * 12f, grip - side * 26f - down * 4f, h.center - down * (r * 0.55f) - side * (r * 0.62f))
        ops += DrawOp.StrokePath(VectorPath.of(Smooth.open(handle)), c.plate.second, 11f, alpha)
        ops += DrawOp.StrokePath(VectorPath.of(Smooth.open(handle)), c.rim, 1.2f, 0.7f * alpha)
        // Boule, aplatie à la base (le fond plat se pose au sol).
        val ball = (0..24).map { k -> val a = deg(15f * k); val p = Vec(cos(a), sin(a)) * r; Vec(p.x, minOf(p.y, r * 0.86f)) }
            .map { h.center + side * it.x + down * it.y }
        ops += DrawOp.FillPath(Smooth.polygon(ball), radial(h.center, r, c.plate), alpha)
        ops += DrawOp.StrokePath(Smooth.polygon(ball), c.rim, 1.4f, 0.9f * alpha)
    }

    private fun medball(center: Vec, r: Float, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>) {
        ops += DrawOp.FillPath(Smooth.circle(center, r), radial(center, r, c.pad), 0.88f * alpha)
        ops += DrawOp.StrokePath(Smooth.circle(center, r), c.rim, 1.4f, 0.9f * alpha)
        ops += DrawOp.StrokePath(Smooth.ellipse(center, r * 0.32f, r, 0f), c.rim, 1f, 0.5f * alpha)
    }

    /** Un support, côté derrière le corps ([front] = false) ou devant ([front] = true). */
    fun support(sp: SupportPlacement, front: Boolean, frameTop: Float, c: Equipment2027.Colors, ops: MutableList<DrawOp>, ring: Vec? = null, alpha: Float = 1f) {
        val floorY = AuthoredPose2027.FLOOR_Y
        when (sp.kind) {
            "bench" -> if (!front) { if (sp.seat) machineSeat(sp, floorY, c, ops) else if (sp.across) benchAcross(sp, floorY, c, ops) else Equipment2027.bench(floorY, sp.x0, sp.x1, c, ops) }
            "box" -> if (!front) box(sp, floorY, c, ops)
            "incline_bench" -> if (!front) inclineBench(sp, floorY, c, ops)
            // Barre fixe murale vue de bout, comme le guide des tractions admis en L-CL-23 : potence vers le mur devant soi.
            "pullbar" -> sp.point?.let { b -> if (!front) Equipment2027.pullUpBar(b, c, ops) else Equipment2027.pullUpBarEnd(b, c, 1f, ops) }
            "rings" -> sp.point?.let { p0 ->
                val rr = 58f
                // Sangle inclinée (ancrage fixe, l'anneau suit la main) ou verticale (suspendu, l'anneau ne bouge pas).
                val grip = if (sp.strap != null) ring ?: return@let else p0
                val anchor = if (sp.strap != null) p0 else Vec(p0.x, frameTop)
                val up = (anchor - grip).let { it * (1f / it.length) }
                val center = grip + up * (rr - 8f)
                val top = center + up * (rr - 4f); val n = up.rot(deg(90f)) * 7f
                fun strap(o: Vec, a: Float) = ops.add(DrawOp.FillPath(Smooth.polygon(listOf(anchor - n + o, anchor + n + o, top + n + o, top - n + o)), Fill.Solid(c.pad.second), a * alpha))
                if (!front) {
                    // Sangle et anneau lointains derrière le corps (décalés pour la profondeur), ancrage au plafond.
                    strap(Vec(7f, -5f), 0.75f)
                    if (sp.strap != null) {
                        ops += DrawOp.FillPath(rect(anchor.x - 70f, anchor.y - 22f, anchor.x + 70f, anchor.y - 8f), Fill.Solid(c.frame), 0.9f * alpha)
                        ops += DrawOp.StrokePath(Smooth.circle(anchor + Vec(0f, -2f), 7f), c.frame, 3f, 0.9f * alpha)
                    }
                } else {
                    // Les anneaux sont de côté : la sangle proche passe devant la tête et l'épaule, en transparence.
                    strap(Vec(0f, 0f), 0.4f)
                    ops += DrawOp.StrokePath(Smooth.circle(center, rr - 8f), c.plate.second, 14f, 0.55f * alpha)
                    ops += DrawOp.StrokePath(Smooth.circle(center, rr - 8f), c.rim, 1.2f, 0.8f * alpha)
                }
            }
            "dip_bars" -> sp.point?.let { g ->
                val x0 = g.x - 170f; val x1 = g.x + 170f
                if (!front) {
                    val far = Vec(7f, -5f)
                    listOf(x0 + 20f, x1 - 20f).forEach { x -> ops += DrawOp.FillPath(rect(x - 9f + far.x, g.y + far.y, x + 9f + far.x, floorY - 8f), Fill.Solid(c.frame), 0.75f) }
                    ops += DrawOp.FillPath(rect(x0 + far.x, g.y - 9f + far.y, x1 + far.x, g.y + 9f + far.y), radial(g, 30f, c.chrome), 0.8f)
                    ops += DrawOp.FillPath(Smooth.roundRect(Vec(g.x, floorY - 6f), x1 - x0 + 60f, 12f, 4f), Fill.Solid(c.frame), 0.9f)
                } else {
                    val bar = rect(x0, g.y - 9f, x1, g.y + 9f)
                    ops += DrawOp.FillPath(bar, Fill.Solid(c.chrome.second), 0.3f); ops += DrawOp.StrokePath(bar, c.chrome.third, 1.2f, 0.7f)
                    listOf(x0 + 20f, x1 - 20f).forEach { x -> val post = rect(x - 9f, g.y + 9f, x + 9f, floorY - 8f)
                        ops += DrawOp.FillPath(post, Fill.Solid(c.frame), 0.14f); ops += DrawOp.StrokePath(post, c.frame, 1.2f, 0.5f) }
                }
            }
            "low_bar" -> sp.point?.let { b ->
                if (!front) {
                    val far = Vec(7f, -5f)
                    ops += DrawOp.FillPath(Smooth.roundRect(Vec(b.x, floorY - 6f), 120f, 12f, 4f), Fill.Solid(c.frame), 0.9f)
                    ops += DrawOp.FillPath(rect(b.x - 10f + far.x, b.y - 160f + far.y, b.x + 10f + far.x, floorY - 8f), Fill.Solid(c.frame), 0.7f)
                } else Equipment2027.barSection(b, c, 1f, ops)
            }
        }
    }

    /** Assise de machine réglée à la personne : coussin court sur un montant central, pied au sol. */
    private fun machineSeat(sp: SupportPlacement, floorY: Float, c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        val padH = 36f; val mid = (sp.x0 + sp.x1) / 2
        ops += DrawOp.FillPath(rect(mid - 12f, sp.top + padH, mid + 12f, floorY - 8f), Fill.Solid(c.frame))
        ops += DrawOp.FillPath(Smooth.roundRect(Vec(mid, floorY - 5f), sp.x1 - sp.x0 + 40f, 10f, 4f), Fill.Solid(c.frame))
        ops += DrawOp.FillPath(Smooth.roundRect(Vec(mid, sp.top + padH / 2), sp.x1 - sp.x0, padH, 12f),
            Fill.Linear(0f, sp.top, 0f, sp.top + padH, listOf(0f to c.pad.first, 0.35f to c.pad.second, 1f to c.pad.third), listOf(1f, 1f, 1f)))
    }

    /** Banc vu en travers (section du coussin, montant central, pied) : le corps est perpendiculaire à sa longueur. */
    private fun benchAcross(sp: SupportPlacement, floorY: Float, c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        val padH = 42f; val mid = (sp.x0 + sp.x1) / 2
        ops += DrawOp.FillPath(rect(mid - 12f, sp.top + padH, mid + 12f, floorY - 8f), Fill.Solid(c.frame))
        ops += DrawOp.FillPath(Smooth.roundRect(Vec(mid, floorY - 5f), sp.x1 - sp.x0 + 20f, 10f, 4f), Fill.Solid(c.frame))
        ops += DrawOp.FillPath(Smooth.roundRect(Vec(mid, sp.top + padH / 2), sp.x1 - sp.x0, padH, 14f),
            Fill.Linear(0f, sp.top, 0f, sp.top + padH, listOf(0f to c.pad.first, 0.35f to c.pad.second, 1f to c.pad.third), listOf(1f, 1f, 1f)))
    }

    /** Caisse de pliométrie en bois : plateau, chants, poignée découpée. */
    private fun box(sp: SupportPlacement, floorY: Float, c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        val body = rect(sp.x0, sp.top, sp.x1, floorY)
        ops += DrawOp.FillPath(body, Fill.Linear(0f, sp.top, 0f, floorY, listOf(0f to c.mat, 1f to c.floor), listOf(1f, 1f)))
        ops += DrawOp.StrokePath(body, c.frame, 1.6f, 0.9f)
        ops += DrawOp.StrokePath(line(Vec(sp.x0 + 10f, sp.top + 10f), Vec(sp.x1 - 10f, sp.top + 10f)), c.frame, 1.2f, 0.5f)
        val mid = Vec((sp.x0 + sp.x1) / 2, sp.top + (floorY - sp.top) * 0.28f)
        ops += DrawOp.FillPath(Smooth.roundRect(mid, 90f, 22f, 11f), Fill.Solid(c.frame), 0.35f)
    }

    /** Banc incliné : assise, dossier à l'angle déclaré, pieds. */
    private fun inclineBench(sp: SupportPlacement, floorY: Float, c: Equipment2027.Colors, ops: MutableList<DrawOp>) {
        val padH = 42f
        val seat = Smooth.roundRect(Vec(sp.x0 + AuthoredWorld2027.INCLINE_SEAT / 2, sp.top + padH / 2), AuthoredWorld2027.INCLINE_SEAT, padH, 12f)
        val d = sp.backrestDir; val n = d.rot(deg(90f))
        val l = AuthoredWorld2027.INCLINE_BACK
        val backC = sp.backrestFoot + d * (l / 2) - n * (padH / 2)
        val back = Smooth.roundRect(backC, l, padH, 12f, kotlin.math.atan2(d.y, d.x))
        val top = sp.backrestFoot + d * (l * 0.8f) - n * padH
        ops += DrawOp.FillPath(rect(sp.x0 + 30f, sp.top + padH, sp.x0 + 48f, floorY - 8f), Fill.Solid(c.frame))
        ops += DrawOp.FillPath(Smooth.polygon(listOf(top - Vec(9f, 0f), top + Vec(9f, 0f), Vec(top.x + 9f, floorY - 8f), Vec(top.x - 9f, floorY - 8f))), Fill.Solid(c.frame))
        ops += DrawOp.FillPath(Smooth.roundRect(Vec((sp.x0 + top.x) / 2, floorY - 5f), sp.x0 - top.x + 120f, 10f, 4f), Fill.Solid(c.frame))
        ops += DrawOp.FillPath(back, Fill.Solid(c.pad.second))
        ops += DrawOp.FillPath(seat, Fill.Solid(c.pad.second))
    }

    /** Encombrement d'un objet tenu ou d'un support (cadre de la scène). */
    fun extent(h: HeldPlacement): List<Vec> = listOf(h.center - Vec(h.radius, h.radius), h.center + Vec(h.radius, h.radius))
    fun extent(sp: SupportPlacement): List<Vec> = when (sp.kind) {
        "pullbar" -> listOf(sp.point!! + Vec(-40f, -50f), sp.point + Vec(Equipment2027.PULL_UP_BAR_REACH + 20f, 50f))
        "rings" -> listOf(sp.point!! + Vec(-80f, -40f), sp.point + Vec(80f, 20f))
        "dip_bars" -> listOf(sp.point!! + Vec(-200f, -20f), Vec(sp.point.x + 200f, AuthoredPose2027.FLOOR_Y))
        "low_bar" -> listOf(sp.point!! + Vec(-70f, -170f), Vec(sp.point.x + 70f, AuthoredPose2027.FLOOR_Y))
        "incline_bench" -> listOf(Vec(sp.x0 - AuthoredWorld2027.INCLINE_BACK * 0.8f, sp.top - AuthoredWorld2027.INCLINE_BACK * 0.75f), Vec(sp.x1, AuthoredPose2027.FLOOR_Y))
        else -> listOf(Vec(sp.x0, sp.top), Vec(sp.x1, AuthoredPose2027.FLOOR_Y))
    }
}
