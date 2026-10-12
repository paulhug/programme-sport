package com.programmesport.visual.guide

import com.programmesport.anatomy.Point
import com.programmesport.visual.Bones
import com.programmesport.visual.ExerciseMotion
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.Vec
import com.programmesport.visual.deg
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Place les repères d'un guide sur le rig de profil et mesure ses contrôles. Une seule source de
 * vérité pour le dessin des consignes (marqueurs), le toucher (zones) et les tests de conformité.
 */
object GuideRig {
    /** Phase spéciale : posture d'installation (barre dans les crochets), quand le mouvement en a une. */
    const val SETUP = -1f

    fun pose(motion: ExerciseMotion, at: Float): Pose? = if (at < 0f) motion.setupPose() else motion.pose(at)

    /** Repère du corps sur une posture (membre proche) ; null si le profil ne le montre pas. */
    fun body(anchor: Anchor, p: Pose): Vec? {
        val up = Vec.dir(p.head)
        val front = up.rot(deg(90f) * p.facing)
        fun head(x: Float, y: Float) = p.headPivot + front * x + up * y
        val footAxis = Vec.dir(p.foot.getValue(Near.NEAR))
        val down = footAxis.rot(deg(90f) * p.facing)
        val ankle = p.ankle(Near.NEAR)
        return when (anchor) {
            Anchor.HEAD -> head(4f, 64f)
            Anchor.EYES -> head(44f, 50f)
            Anchor.CHIN -> head(46f, 4f)
            Anchor.NECK -> (p.neckBase + p.headPivot) * 0.5f
            Anchor.SHOULDER -> p.shoulder
            Anchor.SCAPULA -> p.trunkPoint(Point(-44f, 236f))
            Anchor.UPPER_BACK -> p.trunkPoint(Point(-46f, 205f))
            Anchor.CHEST -> p.trunkPoint(Point(46f, 228f))
            Anchor.LOWER_BACK -> p.trunkPoint(Point(-36f, 118f))
            Anchor.ABDOMEN -> p.trunkPoint(Point(38f, 112f))
            Anchor.PELVIS -> p.hip
            Anchor.GLUTES -> p.trunkPoint(Point(-52f, 6f))
            Anchor.KNEE -> p.knee(Near.NEAR)
            Anchor.SHIN -> (p.knee(Near.NEAR) + ankle) * 0.5f
            Anchor.ANKLE -> ankle
            Anchor.FOOT -> ankle + footAxis * 34f + down * Bones.ANKLE_HEIGHT
            Anchor.HEEL -> ankle + footAxis * -24f + down * Bones.ANKLE_HEIGHT
            Anchor.TOES -> ankle + footAxis * 100f + down * (Bones.ANKLE_HEIGHT - 6f)
            Anchor.ELBOW -> p.elbow(Near.NEAR)
            Anchor.FOREARM -> (p.elbow(Near.NEAR) + p.wrist(Near.NEAR)) * 0.5f
            Anchor.WRIST -> p.wrist(Near.NEAR)
            Anchor.HAND -> p.wrist(Near.NEAR) + Vec.dir(p.hand.getValue(Near.NEAR)) * 26f
            else -> null
        }
    }

    /** Repère dans une scène : matériel et points propres au mouvement d'abord, corps ensuite. */
    fun anchor(motion: ExerciseMotion, anchor: Anchor, at: Float): Vec? {
        val p = pose(motion, at) ?: return null
        return motion.landmark(anchor, p, at) ?: body(anchor, p)
    }

    data class Measure(val check: RigCheck, val value: Float) {
        val ok get() = value in check.min..check.max
        val unitFr get() = if (check.kind == CheckKind.SEGMENT_FROM_VERTICAL) "°" else "mm"
    }

    /** Valeur mesurée sur le rig (mm ou degrés) ; null si un repère manque (ce qui est une erreur de guide). */
    fun measure(motion: ExerciseMotion, check: RigCheck): Measure? {
        val a = anchor(motion, check.a, check.at) ?: return null
        val b = check.b?.let { anchor(motion, it, check.at) ?: return null }
        val v = when (check.kind) {
            CheckKind.HORIZONTAL_OFFSET -> (a.x - b!!.x) * UNIT_MM
            CheckKind.HEIGHT_ABOVE -> (b!!.y - a.y) * UNIT_MM
            CheckKind.SEGMENT_FROM_VERTICAL -> Math.toDegrees(atan2(abs(b!!.x - a.x), abs(b.y - a.y)).toDouble()).toFloat()
            CheckKind.COLLINEAR -> {
                val c = anchor(motion, check.c ?: return null, check.at) ?: return null
                val ac = c - a
                abs((b!! - a).let { it.x * ac.y - it.y * ac.x }) / hypot(ac.x, ac.y) * UNIT_MM
            }
        }
        return Measure(check, v)
    }

    /** Tous les contrôles d'un guide, mesurés. */
    fun audit(guide: ExerciseGuide2027, motion: ExerciseMotion): List<Pair<Cue, Measure?>> =
        (guide.setup + guide.cues).mapNotNull { cue -> cue.check?.let { cue to measure(motion, it) } }
}
