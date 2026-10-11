package com.programmesport.visual.rig3d

import com.programmesport.visual.ExerciseMotion
import com.programmesport.visual.IK
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.Vec
import kotlin.math.atan2

/**
 * Le profil dessiné **est la projection du gréement 3D** (EXERCISE-VISUALS-2027 §12.6) : chaque segment
 * garde la direction et la longueur qu'il a vu de côté — un bras écarté, une cuisse ouverte vers la
 * pointe du pied paraissent plus courts, jamais allongés. Le tronc, le bassin et la tête sont ceux du
 * gréement (donc du mouvement plan, décalé seulement là où l'allonge réelle l'impose). Le côté droit
 * (vers l'œil) est le membre proche ; le membre lointain garde le décalage de dessin du profil
 * (lisibilité), aux mêmes longueurs projetées.
 */
object ProfileProjection {
    fun pose(m: ExerciseMotion, phase: Float): Pose {
        val base = m.sagittal(phase)
        return Motions3D.of(m.exerciseId)?.let { project(it.frameFrom(base, phase).pose, base, m.farOffset) } ?: base
    }

    fun of(m: ExerciseMotion, base: Pose, phase: Float): Pose =
        Motions3D.of(m.exerciseId)?.let { project(it.frameFrom(base, phase).pose, base, m.farOffset) } ?: base

    fun project(p: Pose3D, base: Pose, far: Vec): Pose {
        fun ang(a: Vec3, b: Vec3) = (b - a).xy().let { atan2(it.y, it.x) }
        fun scale(a: Vec3, b: Vec3, bone: Float) = ((b - a).xy().length / bone).coerceIn(0.15f, 1f)
        val l = p.leg(Side.RIGHT); val a = p.arm(Side.RIGHT)
        val hip = p.pelvis.xy()
        val shoulder = a.shoulder.xy()
        val thigh = ang(l.hip, l.knee); val shank = ang(l.knee, l.ankle)
        val upper = ang(a.shoulder, a.elbow); val fore = ang(a.elbow, a.wrist)
        val ts = scale(l.hip, l.knee, com.programmesport.visual.Bones.THIGH); val ss = scale(l.knee, l.ankle, com.programmesport.visual.Bones.SHANK)
        val us = scale(a.shoulder, a.elbow, com.programmesport.visual.Bones.UPPER_ARM); val fs = scale(a.elbow, a.wrist, com.programmesport.visual.Bones.FOREARM)
        val hand = if (base.grip == Pose.Grip.FLAT) base.hand.getValue(Near.NEAR) else ang(a.wrist, a.knuckles)

        /** Membre lointain : mêmes longueurs projetées, extrémité décalée de [far], pli du même côté que le proche. */
        fun farLimb(root: Vec, mid: Vec, end: Vec, l1: Float, l2: Float): Pair<Float, Float> {
            val target = end + far
            val plus = IK.twoBone(root, target, l1, l2, 1); val minus = IK.twoBone(root, target, l1, l2, -1)
            fun midOf(x: Pair<Float, Float>) = root + Vec.dir(x.first) * l1
            return listOf(plus, minus).minBy { (midOf(it) - (mid + far)).length }
        }
        val legFar = farLimb(hip, l.knee.xy(), l.ankle.xy(), ts * com.programmesport.visual.Bones.THIGH, ss * com.programmesport.visual.Bones.SHANK)
        val armFar = farLimb(shoulder, a.elbow.xy(), a.wrist.xy(), us * com.programmesport.visual.Bones.UPPER_ARM, fs * com.programmesport.visual.Bones.FOREARM)
        fun both(near: Float, farV: Float) = mapOf(Near.NEAR to near, Near.FAR to farV)
        fun same(v: Float) = mapOf(Near.NEAR to v, Near.FAR to v)
        return base.copy(
            hip = hip,
            thigh = both(thigh, legFar.first), shank = both(shank, legFar.second),
            upperArm = both(upper, armFar.first), forearm = both(fore, armFar.second),
            hand = same(hand),
            upperArmScale = same(us), forearmScale = same(fs), thighScale = same(ts), shankScale = same(ss),
        )
    }
}
