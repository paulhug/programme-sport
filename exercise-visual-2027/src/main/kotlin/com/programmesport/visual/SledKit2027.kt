package com.programmesport.visual

import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.anatomy.PathCommand
import com.programmesport.anatomy.VectorPath

/**
 * Traîneau partagé (L-CL-45) : châssis + surface de contact, montants de poussée, attache de corde.
 *
 * Variantes distinctes — ne pas fusionner :
 * - [drawPush] : poussée, mains sur les montants hauts derrière le châssis ;
 * - [drawPull] : traction à la corde, attache avant du châssis, corde vers les mains.
 *
 * 1 unité ≈ 1,92 mm. SYNTHESIS_UNREVIEWED.
 */
object SledKit2027 {
    /** Longueur du châssis (avant → arrière, axe de progression). */
    const val CHASSIS_LEN = 300f
    /** Hauteur du plateau du châssis au-dessus du sol. */
    const val CHASSIS_H = 48f
    /** Hauteur des poignées de poussée au-dessus du sol (≈ 1 m). */
    const val HANDLE_H = 520f
    /** Demi-largeur entre montants (profondeur de dessin 2D / écart Z 3D). */
    const val POST_HALF = 95f
    /** Épaisseur visuelle d'un montant. */
    const val POST_W = 14f
    /** Charge schématique (disques) — poids non mesuré ici. */
    const val LOAD_W = 140f
    const val LOAD_H = 110f

    private fun rect(x0: Float, y0: Float, x1: Float, y1: Float) =
        Smooth.polygon(listOf(Vec(x0, y0), Vec(x1, y0), Vec(x1, y1), Vec(x0, y1)))

    private fun line(a: Vec, b: Vec) =
        VectorPath.of(listOf(PathCommand.MoveTo(a.x, a.y), PathCommand.LineTo(b.x, b.y)))

    /**
     * Ancre des poignées de poussée : X du montant arrière (côté pousseur), Y du sommet.
     * [noseX] = nez du châssis (vers la direction de progression, +X).
     */
    fun pushHandle(noseX: Float, floorY: Float): Vec =
        Vec(noseX - CHASSIS_LEN + 18f, floorY - HANDLE_H)

    /** Centre du plateau (pour la charge). */
    fun chassisCenter(noseX: Float, floorY: Float): Vec =
        Vec(noseX - CHASSIS_LEN / 2f, floorY - CHASSIS_H / 2f)

    /**
     * Poussée : châssis bas + deux montants verticaux + charge sur le plateau.
     * [noseX] avance avec le corps ; les montants restent derrière le plateau.
     */
    fun drawPush(
        noseX: Float, floorY: Float, c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>,
        front: Boolean,
    ) {
        val x0 = noseX - CHASSIS_LEN
        val x1 = noseX
        val top = floorY - CHASSIS_H
        val handleY = floorY - HANDLE_H
        val mid = (x0 + x1) / 2f
        if (!front) {
            // Pied / skis au sol (surface de contact).
            ops += DrawOp.FillPath(rect(x0 - 10f, floorY - 10f, x1 + 6f, floorY), Fill.Solid(c.frame), 0.85f * alpha)
            // Châssis.
            ops += DrawOp.FillPath(rect(x0, top, x1, floorY - 8f), Fill.Solid(c.frame), 0.92f * alpha)
            ops += DrawOp.StrokePath(rect(x0, top, x1, floorY - 8f), c.ink, 1.2f, 0.45f * alpha)
            // Charge (disques schématiques) — jamais de kg inventés.
            ops += DrawOp.FillPath(
                rect(mid - LOAD_W / 2f, top - LOAD_H, mid + LOAD_W / 2f, top),
                Fill.Linear(0f, top - LOAD_H, 0f, top, listOf(0f to c.plate.first, 1f to c.plate.third), listOf(1f, 1f)),
                0.9f * alpha,
            )
            ops += DrawOp.StrokePath(rect(mid - LOAD_W / 2f, top - LOAD_H, mid + LOAD_W / 2f, top), c.rim, 1.3f, 0.8f * alpha)
            // Montant lointain (profondeur).
            val far = Vec(6f, -4f)
            ops += DrawOp.FillPath(
                rect(x0 + 10f + far.x, handleY + far.y, x0 + 10f + POST_W + far.x, top + far.y),
                Fill.Solid(c.frame), 0.55f * alpha,
            )
        } else {
            // Montant proche + poignée transversale haute (lisibilité de la prise).
            ops += DrawOp.FillPath(rect(x0 + 8f, handleY, x0 + 8f + POST_W, top), Fill.Solid(c.chrome.second), 0.85f * alpha)
            ops += DrawOp.StrokePath(rect(x0 + 8f, handleY, x0 + 8f + POST_W, top), c.chrome.third, 1.2f, 0.7f * alpha)
            val grip = Smooth.roundRect(Vec(x0 + 8f + POST_W / 2f, handleY + 8f), 36f, 18f, 6f)
            ops += DrawOp.FillPath(grip, Fill.Solid(c.chrome.first), 0.7f * alpha)
            ops += DrawOp.StrokePath(grip, c.rim, 1.1f, 0.75f * alpha)
        }
    }

    /**
     * Traction corde : même châssis, sans montants hauts ; attache basse à l'avant ;
     * [ropePts] = polyline corde (attache → main avant → main arrière → mou au sol).
     */
    fun drawPull(
        noseX: Float, floorY: Float, ropePts: List<Vec>,
        c: Equipment2027.Colors, alpha: Float, ops: MutableList<DrawOp>, front: Boolean,
    ) {
        val x0 = noseX - CHASSIS_LEN
        val x1 = noseX
        val top = floorY - CHASSIS_H
        val mid = (x0 + x1) / 2f
        if (!front) {
            ops += DrawOp.FillPath(rect(x0 - 8f, floorY - 10f, x1 + 6f, floorY), Fill.Solid(c.frame), 0.85f * alpha)
            ops += DrawOp.FillPath(rect(x0, top, x1, floorY - 8f), Fill.Solid(c.frame), 0.92f * alpha)
            ops += DrawOp.StrokePath(rect(x0, top, x1, floorY - 8f), c.ink, 1.2f, 0.45f * alpha)
            ops += DrawOp.FillPath(
                rect(mid - LOAD_W / 2f, top - LOAD_H, mid + LOAD_W / 2f, top),
                Fill.Linear(0f, top - LOAD_H, 0f, top, listOf(0f to c.plate.first, 1f to c.plate.third), listOf(1f, 1f)),
                0.9f * alpha,
            )
            // Attache basse côté pratiquant (nez = côté corde si on tire vers -X… ici nose vers la personne).
            val hitch = Vec(x0 + 12f, top + 6f)
            ops += DrawOp.FillPath(Smooth.circle(hitch, 10f), Fill.Solid(c.chrome.second), alpha)
        } else if (ropePts.size >= 2) {
            val path = VectorPath.of(Smooth.open(ropePts))
            ops += DrawOp.StrokePath(path, c.chrome.third, 11f, 0.55f * alpha)
            ops += DrawOp.StrokePath(path, c.rim, 1.2f, 0.7f * alpha)
        }
    }

    /** Polyline de corde : attache → main avancée → main ramenée → mou derrière (hors pieds). */
    fun ropePath(hitch: Vec, leadHand: Vec, trailHand: Vec, slackOnFloor: Vec): List<Vec> =
        listOf(hitch, leadHand, trailHand, slackOnFloor)
}
