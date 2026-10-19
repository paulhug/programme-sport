package com.programmesport.visual.rig3d

import com.programmesport.visual.ExerciseMotion
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.Vec
import kotlin.math.atan2

/**
 * Le profil dessiné **est la projection du gréement 3D** (EXERCISE-VISUALS-2027 §12.6) : chaque segment
 * garde la direction et la longueur qu'il a vu de côté — un bras écarté, une cuisse ouverte vers la
 * pointe du pied paraissent plus courts, jamais allongés. Le tronc, le bassin et la tête sont ceux du
 * gréement (donc du mouvement plan, décalé seulement là où l'allonge réelle l'impose). Le côté droit
 * (vers l'œil) est le membre proche ; le lointain est la projection du côté gauche réel, décalée EN BLOC du décalage de
 * dessin du profil (lisibilité), racine comprise (L-CL-24 : décaler la seule extrémité pliait un membre tendu).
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

        // Côté lointain : la projection du côté gauche réel du gréement, décalée en bloc de [far] (racine comprise).
        val lf = p.leg(Side.LEFT); val af = p.arm(Side.LEFT)
        val handFar = if (base.grip == Pose.Grip.FLAT) base.hand.getValue(Near.FAR) else ang(af.wrist, af.knuckles)
        fun both(near: Float, farV: Float) = mapOf(Near.NEAR to near, Near.FAR to farV)
        return base.copy(
            hip = hip,
            thigh = both(thigh, ang(lf.hip, lf.knee)), shank = both(shank, ang(lf.knee, lf.ankle)),
            upperArm = both(upper, ang(af.shoulder, af.elbow)), forearm = both(fore, ang(af.elbow, af.wrist)),
            hand = both(hand, handFar),
            upperArmScale = both(us, scale(af.shoulder, af.elbow, com.programmesport.visual.Bones.UPPER_ARM)),
            forearmScale = both(fs, scale(af.elbow, af.wrist, com.programmesport.visual.Bones.FOREARM)),
            thighScale = both(ts, scale(lf.hip, lf.knee, com.programmesport.visual.Bones.THIGH)),
            shankScale = both(ss, scale(lf.knee, lf.ankle, com.programmesport.visual.Bones.SHANK)),
            farShift = far,
        )
    }
}
