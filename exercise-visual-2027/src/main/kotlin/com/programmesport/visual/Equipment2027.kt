package com.programmesport.visual

import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.Argb
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill

/**
 * Matériel dessiné à l'échelle du personnage (1 unité ≈ 1,92 mm) : disque olympique de 45 cm,
 * banc de 43 cm, barre fixe de 32 mm, tapis. Dessiné seulement là où sa position découle du
 * mouvement (la barre est tenue, le banc porte le dos, la barre fixe porte les mains).
 */
object Equipment2027 {
    const val PLATE_R = 117f
    const val BENCH_TOP = 225f
    const val BAR_R = 8f

    data class Colors(
        val plate: Triple<Argb, Argb, Argb>, val rim: Argb, val chrome: Triple<Argb, Argb, Argb>,
        val pad: Triple<Argb, Argb, Argb>, val frame: Argb, val floor: Argb, val mat: Argb, val ink: Argb,
    )

    fun colors(theme: AnatomyTheme) = if (theme == AnatomyTheme.LIGHT) Colors(
        plate = Triple(Argb.rgb(0x4A4F5C), Argb.rgb(0x2B2F38), Argb.rgb(0x16181E)), rim = Argb.rgb(0x5E6472),
        chrome = Triple(Argb.rgb(0xFFFFFF), Argb.rgb(0xC9CED8), Argb.rgb(0x7D8492)),
        pad = Triple(Argb.rgb(0x5A6070), Argb.rgb(0x353A46), Argb.rgb(0x1F232B)), frame = Argb.rgb(0x8A909C),
        floor = Argb.rgb(0xCFC7BE), mat = Argb.rgb(0xDCD5CC), ink = Argb.rgb(0x5B4E45),
    ) else Colors(
        plate = Triple(Argb.rgb(0x5B6273), Argb.rgb(0x2E3340), Argb.rgb(0x15181F)), rim = Argb.rgb(0x77808F),
        chrome = Triple(Argb.rgb(0xF2F5FA), Argb.rgb(0xA8B0BE), Argb.rgb(0x5B6372)),
        pad = Triple(Argb.rgb(0x434A5A), Argb.rgb(0x2A303C), Argb.rgb(0x181C24)), frame = Argb.rgb(0x6B7384),
        floor = Argb.rgb(0x2A303B), mat = Argb.rgb(0x1E232C), ink = Argb.rgb(0xAEB6C6),
    )

    private fun radial(c: Vec, r: Float, t: Triple<Argb, Argb, Argb>, fx: Float = -0.3f, fy: Float = -0.35f) =
        Fill.Radial(c.x + fx * r, c.y + fy * r, r * 1.5f, listOf(0f to t.first, 0.5f to t.second, 1f to t.third))

    /** Barre vue de profil : disque proche, disque lointain légèrement décalé (profondeur), moyeu et manchon chromés. */
    fun barbellFar(center: Vec, c: Colors, alpha: Float, ops: MutableList<DrawOp>, plateR: Float = PLATE_R) {
        val far = center + Vec(7f, -5f)
        ops += DrawOp.FillPath(Smooth.circle(far, plateR), radial(far, plateR, c.plate), 0.16f * alpha)
        ops += DrawOp.StrokePath(Smooth.circle(far, plateR - 3f), c.rim, 1.4f, 0.35f * alpha)
    }

    /**
     * Disque proche « en transparence » : de profil, un disque de 45 cm cacherait tout le haut du
     * corps. Jante, anneau et manchon restent nets ; le corps reste lisible dessous.
     */
    fun barbellNear(center: Vec, c: Colors, alpha: Float, ops: MutableList<DrawOp>) {
        ops += DrawOp.FillPath(Smooth.circle(center, PLATE_R), radial(center, PLATE_R, c.plate), 0.3f * alpha)
        ops += DrawOp.StrokePath(Smooth.circle(center, PLATE_R - 5f), c.plate.third, 9f, 0.55f * alpha)
        ops += DrawOp.StrokePath(Smooth.circle(center, PLATE_R - 1f), c.rim, 1.6f, 0.9f * alpha)
        ops += DrawOp.StrokePath(Smooth.circle(center, PLATE_R * 0.62f), c.rim, 1.1f, 0.45f * alpha)
        ops += DrawOp.FillPath(Smooth.circle(center, 26f), radial(center, 26f, c.chrome), alpha)
        ops += DrawOp.FillPath(Smooth.circle(center, 13f), radial(center, 13f, c.chrome, 0.2f, 0.2f), alpha)
        ops += DrawOp.StrokePath(Smooth.circle(center, 13f), c.chrome.third, 1f, 0.8f * alpha)
    }

    /** Barre seule (main sur la barre, entre les disques) : section ronde chromée. */
    fun barSection(center: Vec, c: Colors, alpha: Float, ops: MutableList<DrawOp>) {
        ops += DrawOp.FillPath(Smooth.circle(center, BAR_R + 1f), radial(center, BAR_R, c.chrome), alpha)
        ops += DrawOp.StrokePath(Smooth.circle(center, BAR_R + 1f), c.chrome.third, 1f, 0.9f * alpha)
    }

    /** Banc plat : coussin (cuir), cadre et pieds. `x0..x1` étendue du coussin. */
    fun bench(floorY: Float, x0: Float, x1: Float, c: Colors, ops: MutableList<DrawOp>) {
        val top = floorY - BENCH_TOP
        val padH = 42f
        val pad = Smooth.roundRect(Vec((x0 + x1) / 2, top + padH / 2), x1 - x0, padH, 12f)
        val legs = listOf(x0 + 60f, x1 - 60f)
        legs.forEach { x ->
            ops += DrawOp.FillPath(Smooth.polygon(listOf(Vec(x - 9f, top + padH), Vec(x + 9f, top + padH), Vec(x + 9f, floorY - 8f), Vec(x - 9f, floorY - 8f))), Fill.Solid(c.frame))
            ops += DrawOp.FillPath(Smooth.roundRect(Vec(x, floorY - 5f), 70f, 10f, 4f), Fill.Solid(c.frame))
        }
        ops += DrawOp.FillPath(Smooth.polygon(listOf(Vec(x0 + 40f, top + padH), Vec(x1 - 40f, top + padH), Vec(x1 - 40f, top + padH + 14f), Vec(x0 + 40f, top + padH + 14f))), Fill.Solid(c.frame))
        ops += DrawOp.FillPath(pad, Fill.Linear(0f, top, 0f, top + padH, listOf(0f to c.pad.first, 0.35f to c.pad.second, 1f to c.pad.third), listOf(1f, 1f, 1f)))
        ops += DrawOp.StrokePath(Smooth.polygon(listOf(Vec(x0 + 10f, top + 6f), Vec(x1 - 10f, top + 6f))), c.pad.first, 1.2f, 0.45f)
    }

    /**
     * Barre fixe murale vue de bout (L-CL-23, revue 0.47 : deux sangles en V se lisaient comme un anneau) : on fait face
     * au mur ; potence horizontale d'environ 58 cm, de la barre au mur devant soi, et platine murale. Rien ne passe
     * derrière le cou.
     */
    fun pullUpBar(center: Vec, c: Colors, ops: MutableList<DrawOp>) {
        val wallX = center.x + PULL_UP_BAR_REACH
        ops += DrawOp.FillPath(rect(center.x, center.y - 6f, wallX, center.y + 6f), Fill.Solid(c.frame), 0.85f)
        ops += DrawOp.FillPath(rect(wallX, center.y - 46f, wallX + 14f, center.y + 46f), Fill.Solid(c.frame), 0.9f)
        ops += DrawOp.FillPath(Smooth.circle(center, 10f), radial(center, 10f, c.chrome))
        ops += DrawOp.StrokePath(Smooth.circle(center, 10f), c.chrome.third, 1.2f, 0.9f)
    }

    /**
     * Bout de la barre fixe, devant la main proche : la barre dépasse la prise vers l'œil. Le poing,
     * plus large que la section, se lit autour (doigts et pouce refermés sur la barre).
     */
    fun pullUpBarEnd(center: Vec, c: Colors, alpha: Float, ops: MutableList<DrawOp>) {
        ops += DrawOp.FillPath(Smooth.circle(center, 10f), radial(center, 10f, c.chrome), alpha)
        ops += DrawOp.StrokePath(Smooth.circle(center, 10f), c.chrome.third, 1.2f, 0.9f * alpha)
        ops += DrawOp.FillPath(Smooth.circle(center + Vec(-3f, -3f), 3f), Fill.Solid(c.chrome.first), 0.8f * alpha)
    }

    /** Potence de la barre fixe murale, de la barre au mur qu'on a devant soi (≈ 58 cm). */
    const val PULL_UP_BAR_REACH = 300f

    /** Longueur des bras de sécurité, depuis le montant vers les pieds (≈ 63 cm). */
    const val SAFETY_LENGTH = 330f

    private fun rect(x0: Float, y0: Float, x1: Float, y1: Float) =
        Smooth.polygon(listOf(Vec(x0, y0), Vec(x1, y0), Vec(x1, y1), Vec(x0, y1)))

    /** Crochet en J : support sous la barre, ouvert vers le haut, bec côté pieds. */
    private fun hook(uprightX: Float, bar: Vec) = Smooth.polygon(listOf(
        Vec(uprightX, bar.y + BAR_R - 2f), Vec(bar.x + 16f, bar.y + BAR_R - 2f), Vec(bar.x + 16f, bar.y - 6f), Vec(bar.x + 23f, bar.y - 6f),
        Vec(bar.x + 23f, bar.y + BAR_R + 8f), Vec(uprightX, bar.y + BAR_R + 8f),
    ))

    /**
     * Rack de développé couché, côté lointain (derrière le personnage) : montant, crochet en J et bras
     * de sécurité. Le montant tient la barre à l'aplomb des yeux ; la sécurité court le long du banc.
     */
    fun benchRackBack(floorY: Float, uprightX: Float, bar: Vec, safetyY: Float, c: Colors, ops: MutableList<DrawOp>) {
        val far = Vec(7f, -5f)
        val top = bar.y - 70f
        ops += DrawOp.FillPath(Smooth.roundRect(Vec(uprightX, floorY - 6f), 120f, 12f, 4f), Fill.Solid(c.frame), 0.9f)
        ops += DrawOp.FillPath(rect(uprightX - 10f + far.x, top + far.y, uprightX + 10f + far.x, floorY - 8f), Fill.Solid(c.frame), 0.75f)
        ops += DrawOp.FillPath(hook(uprightX + far.x, bar + far), Fill.Solid(c.ink), 0.6f)
        ops += DrawOp.FillPath(rect(uprightX + far.x, safetyY + far.y, uprightX + SAFETY_LENGTH + far.x, safetyY + 14f + far.y), Fill.Solid(c.frame), 0.75f)
    }

    /** Rack, côté proche : devant le personnage, en transparence (le corps reste lisible dessous). */
    fun benchRackFront(floorY: Float, uprightX: Float, bar: Vec, safetyY: Float, c: Colors, ops: MutableList<DrawOp>) {
        val top = bar.y - 70f
        val post = rect(uprightX - 10f, top, uprightX + 10f, floorY - 8f)
        ops += DrawOp.FillPath(post, Fill.Solid(c.frame), 0.16f)
        ops += DrawOp.StrokePath(post, c.frame, 1.4f, 0.6f)
        val h = hook(uprightX, bar)
        ops += DrawOp.FillPath(h, Fill.Solid(c.ink), 0.35f)
        ops += DrawOp.StrokePath(h, c.ink, 1.2f, 0.7f)
        val arm = rect(uprightX, safetyY, uprightX + SAFETY_LENGTH, safetyY + 14f)
        ops += DrawOp.FillPath(arm, Fill.Solid(c.frame), 0.12f)
        ops += DrawOp.StrokePath(arm, c.frame, 1.2f, 0.55f)
    }

    /**
     * Rack de squat devant le personnage (on a décroché la barre puis reculé d'un pas) : montant, crochet en J vide un peu
     * sous la barre debout, ouvert vers le personnage, et bras de sécurité qui court vers lui, réglé sous la barre en
     * position basse. Côté lointain derrière le corps ; côté proche ([near]) devant, en transparence.
     */
    fun squatRack(floorY: Float, uprightX: Float, hookY: Float, safetyY: Float, length: Float, near: Boolean, c: Colors, ops: MutableList<DrawOp>) {
        val o = if (near) Vec(0f, 0f) else Vec(7f, -5f)
        val post = rect(uprightX - 10f + o.x, hookY - 150f + o.y, uprightX + 10f + o.x, floorY - 8f)
        val hook = Smooth.polygon(listOf(Vec(uprightX - 10f, hookY + 10f), Vec(uprightX - 40f, hookY + 10f), Vec(uprightX - 40f, hookY - 6f),
            Vec(uprightX - 47f, hookY - 6f), Vec(uprightX - 47f, hookY + 18f), Vec(uprightX - 10f, hookY + 18f)).map { it + o })
        val arm = rect(uprightX - length + o.x, safetyY + o.y, uprightX + o.x, safetyY + 14f + o.y)
        if (near) {
            ops += DrawOp.FillPath(post, Fill.Solid(c.frame), 0.16f); ops += DrawOp.StrokePath(post, c.frame, 1.4f, 0.6f)
            ops += DrawOp.FillPath(hook, Fill.Solid(c.ink), 0.35f); ops += DrawOp.StrokePath(hook, c.ink, 1.2f, 0.7f)
            ops += DrawOp.FillPath(arm, Fill.Solid(c.frame), 0.12f); ops += DrawOp.StrokePath(arm, c.frame, 1.2f, 0.55f)
        } else {
            ops += DrawOp.FillPath(Smooth.roundRect(Vec(uprightX, floorY - 6f), 120f, 12f, 4f), Fill.Solid(c.frame), 0.9f)
            ops += DrawOp.FillPath(post, Fill.Solid(c.frame), 0.75f)
            ops += DrawOp.FillPath(hook, Fill.Solid(c.ink), 0.6f)
            ops += DrawOp.FillPath(arm, Fill.Solid(c.frame), 0.75f)
        }
    }

    fun floor(y: Float, x0: Float, x1: Float, c: Colors, ops: MutableList<DrawOp>) {
        ops += DrawOp.FillPath(Smooth.polygon(listOf(Vec(x0, y), Vec(x1, y), Vec(x1, y + 3f), Vec(x0, y + 3f))),
            Fill.Linear(x0, 0f, x1, 0f, listOf(0f to c.floor, 0.5f to c.floor, 1f to c.floor), listOf(0f, 0.9f, 0f)))
    }

    fun mat(y: Float, x0: Float, x1: Float, c: Colors, ops: MutableList<DrawOp>) {
        ops += DrawOp.FillPath(Smooth.roundRect(Vec((x0 + x1) / 2, y - 5f), x1 - x0, 10f, 5f), Fill.Solid(c.mat))
    }

    /** Mur vu de profil : un pan uni du sol au haut du cadre, arête nette côté corps (planches « au mur »). */
    fun wall(x: Float, top: Float, floorY: Float, c: Colors, ops: MutableList<DrawOp>, left: Boolean = false, target: Float? = null) {
        ops += DrawOp.FillPath(if (left) rect(x - 42f, top, x, floorY + 3f) else rect(x, top, x + 42f, floorY + 3f), Fill.Solid(c.mat))
        ops += DrawOp.StrokePath(com.programmesport.anatomy.VectorPath.of(listOf(com.programmesport.anatomy.PathCommand.MoveTo(x, top), com.programmesport.anatomy.PathCommand.LineTo(x, floorY))), c.frame, 2f, 0.8f)
        // Cible (wall ball) : un repère de hauteur sur la face du mur, pas une norme.
        target?.let { h ->
            val y = floorY - h; val x0 = if (left) x else x - 6f
            ops += DrawOp.FillPath(rect(x0, y - 22f, x0 + 6f, y + 22f), Fill.Solid(c.frame), 0.9f)
        }
    }
}
