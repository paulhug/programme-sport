package com.programmesport.visual.rig3d

import com.programmesport.visual.BarRdl
import com.programmesport.visual.BarRow
import com.programmesport.visual.Bones
import com.programmesport.visual.Dips
import com.programmesport.visual.Equipment2027
import com.programmesport.visual.FrontPlank
import com.programmesport.visual.GobletSquat
import com.programmesport.visual.HipThrust
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.ReverseLunge
import com.programmesport.visual.StrictPress
import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.Vec
import com.programmesport.visual.deg
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Motions 3D L-CL-37 (candidats) — fichier **nouveau**, hors moteur générique.
 * Enregistrement : [Motions3D.CANDIDATES] seulement (pas [Motions3D.ALL] tant que Guides.IDS
 * / ExerciseMotions.ALL ne les admettent pas — parité Rig3DTest).
 *
 * SYNTHESIS_UNREVIEWED — non relu professionnellement.
 *
 * Résolution moteur (lot moteur 3D, 26/10) : les six candidats tiennent les invariants stricts (os, contacts,
 * symétrie des articulations que le geste tient en miroir, amplitudes) sur toute la répétition, par des primitives
 * du moteur — appuis distincts ([Solve3.Feet.split]), pôle du genou repris du profil ([Solve3.kneeFromProfile]),
 * flexion du coude bornée par placement de la charge ([Solve3.clearFlexion]) et matériel 3D ([Prop3]) — jamais par
 * une limite relâchée. `CandidateGuides3DTest` reproduit chaque défaut d'origine et vérifie sa levée.
 */

private val standingFeet = Solve3.Feet(half = 95f, toeOutDeg = 12f)
private val narrowFeet = Solve3.Feet(half = 52f, toeOutDeg = 8f)
private val plankFeet = Solve3.Feet(half = Body3D.HIP_HALF, toeOutDeg = 0f, tuckedFloorY = FrontPlank.floorY)
private val hangElbow = Solve3.ElbowRule { _, reach, _, _, t -> reach.circle.toward(-t.front) }

object BarRow3D : Motion3D {
    override val motion = BarRow
    private val gripHalf = 180f
    override val settings = listOf(
        Setting3("feet", "Pieds", "${Solve3.cm(standingFeet.half * 2)} entre les chevilles", "Base stable, largeur hanches–épaules."),
        Setting3("grip", "Prise", "${Solve3.cm(gripHalf * 2)} entre les mains", "Prise pronation, juste hors des genoux."),
    )
    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val drop = Solve3.legLift(base, standingFeet)
        val lift = Vec(0f, drop)
        val w2 = base.wrist(Near.NEAR)
        val sh = Vec3.of(base.shoulder + lift, Body3D.SHOULDER_HALF)
        // Poignet à l'allonge : ne pas viser plus bas que le bras tendu (Y vers le bas).
        val hang = Solve3.reachY(sh, w2.x, gripHalf, above = false)
        val wy = minOf(w2.y + drop, hang)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, wy, s.sign * gripHalf) }
        val pose = Solve3.pose(base, lift, standingFeet, w, hangElbow)
        val barAt = Vec(w2.x, wy + 18f)
        val bar = Bar3(Vec3(barAt.x, barAt.y, 0f), Vec3.Z, Equipment2027.BAR_R, BAR_HALF, plates = true)
        return Frame3(pose, bar, Solve3.wristsOn(pose, w, "sur la barre") + Solve3.feetOnFloor(pose, motion.floorY!!),
            bodyShiftMm = drop * UNIT_MM)
    }
}

object StrictPress3D : Motion3D {
    override val motion = StrictPress
    private val gripHalf = 160f
    /** Flexion de coude visée au rack : sous la borne du gréement (150°), la barre posée devant les clavicules. */
    private const val RACK_FLEX = 148f
    override val settings = listOf(
        Setting3("feet", "Pieds", "${Solve3.cm(standingFeet.half * 2)}", "Pieds ancrés, sans élan."),
        Setting3("grip", "Prise", "${Solve3.cm(gripHalf * 2)}", "Prise un peu plus large que les épaules."),
        Setting3("rack", "Rack", "Barre devant les clavicules, coudes devant et sous la barre",
            "« Barre aux épaules, coudes devant » : au rack, la barre avance juste assez pour que le coude ne dépasse pas ${RACK_FLEX.roundToInt()}°."),
    )

    /**
     * Coudes devant la barre au rack (« coudes devant »), puis sous la barre pendant la poussée : le coude vise
     * l'avant du buste et le bas, et s'ouvre à peine sur le côté (avant-bras presque verticaux vus de face).
     */
    private fun elbows(phase: Float) = Solve3.ElbowRule { s, reach, _, _, t ->
        val forward = 0.9f * (1f - phase) + 0.15f
        reach.circle.toward(t.front * forward + Vec3.DOWN + t.right * (0.25f * s.sign))
    }

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val drop = Solve3.legLift(base, standingFeet)
        val lift = Vec(0f, drop)
        val w2 = base.wrist(Near.NEAR) + lift
        val sh = Vec3.of(base.shoulder + lift, Body3D.SHOULDER_HALF)
        val front = Vec3.of(base.trunkFront)
        // Verrouillage : poignet ramené à l'allonge au-dessus de l'épaule (bras tendus, jamais allongés).
        val top = Solve3.reachY(sh, w2.x, gripHalf, above = true)
        val held = Vec3(w2.x, maxOf(w2.y, top), gripHalf)
        // Rack : la barre avance devant les clavicules tant que le coude dépasserait la flexion visée.
        val wr = Solve3.clearFlexion(sh, held, front, RACK_FLEX)
        val w = Side.entries.associateWith { s -> Vec3(wr.x, wr.y, s.sign * gripHalf) }
        val pose = Solve3.pose(base, lift, standingFeet, w, elbows(phase))
        val bar = Bar3(Vec3(wr.x, wr.y - 18f, 0f), Vec3.Z, Equipment2027.BAR_R, BAR_HALF, plates = true)
        return Frame3(pose, bar, Solve3.wristsOn(pose, w, "sur la barre") + Solve3.feetOnFloor(pose, motion.floorY!!),
            bodyShiftMm = drop * UNIT_MM, barShiftMm = wr.distanceTo(Vec3(w2.x, w2.y, gripHalf)) * UNIT_MM)
    }
}

object BarRdl3D : Motion3D {
    override val motion = BarRdl
    private val gripHalf = 160f
    override val settings = listOf(
        Setting3("feet", "Pieds", "${Solve3.cm(narrowFeet.half * 2)}, pointes ${narrowFeet.toeOutDeg.roundToInt()}°", "Largeur hanches."),
        Setting3("grip", "Prise", "${Solve3.cm(gripHalf * 2)}", "Mains juste hors des cuisses."),
    )
    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val drop = Solve3.legLift(base, narrowFeet)
        val lift = Vec(0f, drop)
        val w2 = base.wrist(Near.NEAR)
        val sh = Vec3.of(base.shoulder + lift, Body3D.SHOULDER_HALF)
        val hang = Solve3.reachY(sh, w2.x, gripHalf, above = false)
        val wy = minOf(w2.y + drop, hang)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, wy, s.sign * gripHalf) }
        val pose = Solve3.pose(base, lift, narrowFeet, w, hangElbow)
        val barAt = Vec(w2.x, wy + 18f)
        val bar = Bar3(Vec3(barAt.x, barAt.y, 0f), Vec3.Z, Equipment2027.BAR_R, BAR_HALF, plates = true)
        return Frame3(pose, bar, Solve3.wristsOn(pose, w, "sur la barre") + Solve3.feetOnFloor(pose, motion.floorY!!),
            bodyShiftMm = drop * UNIT_MM)
    }
}

object GobletSquat3D : Motion3D {
    override val motion = GobletSquat
    private val handHalf = Body3D.SHOULDER_HALF * 0.55f
    /** Flexion de coude visée, charge contre le sternum (sous la borne de 150° du gréement). */
    private const val HOLD_FLEX = 145f
    override val only3DFaults = listOf(Fault3.KNEES_IN)
    override val settings = listOf(
        Setting3("feet", "Pieds", "${Solve3.cm(standingFeet.half * 2)}, pointes ${standingFeet.toeOutDeg.roundToInt()}°", "Largeur épaules."),
        Setting3("load", "Charge", "Kettlebell tenue par l'anse, contre le sternum",
            "Goblet : mains réunies sur l'anse, coudes bas ; la charge s'écarte juste assez du buste pour un coude ≤ ${HOLD_FLEX.roundToInt()}°."),
    )

    /** Coudes bas, vers les hanches, un peu devant le buste : ils passent entre les genoux en bas. */
    private val elbowsDown = Solve3.ElbowRule { _, reach, _, _, t -> reach.circle.toward(-t.axis + t.front * 0.35f) }

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val feet = standingFeet
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val sh = Vec3.of(base.shoulder + lift, Body3D.SHOULDER_HALF)
        val wr = Solve3.clearFlexion(sh, Vec3(w2.x, w2.y, handHalf), Vec3.of(base.trunkFront), HOLD_FLEX)
        val w = Side.entries.associateWith { s -> Vec3(wr.x, wr.y, s.sign * handHalf) }
        val pole: (Side, Vec3) -> Vec3 = if (fault == Fault3.KNEES_IN) { s, f -> f - Vec3.Z * (0.32f * s.sign) } else { _, f -> f }
        val pose = Solve3.pose(base, lift, feet, w, elbowsDown, pole)
        // Boule sous l'anse, comme sur le profil (même portée).
        val kb = Prop3.Ball(Vec3(wr.x, wr.y + com.programmesport.visual.AuthoredWorld2027.KB_REACH, 0f), com.programmesport.visual.AuthoredWorld2027.KB_R, Prop3.Role.LOAD)
        return Frame3(pose, null, Solve3.wristsOn(pose, w, "sur l'anse") + Solve3.feetOnFloor(pose, motion.floorY!!),
            bodyShiftMm = lift.y * UNIT_MM, barShiftMm = wr.distanceTo(Vec3(w2.x, w2.y, handHalf)) * UNIT_MM, props = listOf(kb))
    }
}

object FrontPlank3D : Motion3D {
    override val motion = FrontPlank
    private val handHalf = Body3D.SHOULDER_HALF + 20f
    override val settings = listOf(
        Setting3("forearms", "Avant-bras", "${Solve3.cm(handHalf * 2)} entre les appuis, parallèles", "Coudes sous les épaules, avant-bras à plat au sol."),
        Setting3("feet", "Pieds", "Largeur des hanches, orteils au sol", "Ligne talons–tête."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val floorY = base.wrist(Near.NEAR).y
        // Avant-bras à plat : le coude au sol, au plus près sous l'épaule (bras à sa longueur), le poignet devant lui.
        val elbows = Side.entries.associateWith { s ->
            val sh = Vec3.of(base.shoulder, s.sign * Body3D.SHOULDER_HALF)
            val dy = floorY - sh.y; val dz = s.sign * handHalf - sh.z
            val dx = sqrt((Bones.UPPER_ARM * Bones.UPPER_ARM - dy * dy - dz * dz).coerceAtLeast(0f))
            Vec3(sh.x + dx, floorY, s.sign * handHalf)
        }
        val w = elbows.mapValues { (_, e) -> e + Vec3.X * Bones.FOREARM }
        val onFloor = Solve3.ElbowRule { s, reach, _, _, _ -> reach.circle.argmin { it.distanceTo(elbows.getValue(s)) } }
        val pose = Solve3.pose(base, Vec(0f, 0f), plankFeet, w, onFloor)
        return Frame3(pose, null, Solve3.wristsOn(pose, w, "au sol (avant-bras)") + Side.entries.flatMap { s ->
            listOf(
                Invariants3.Contact("coude ${s.labelFr} au sol", pose.arm(s).elbow, elbows.getValue(s)),
                pose.leg(s).toe.let { t -> Invariants3.Contact("orteils ${s.labelFr} au sol", t, Vec3(t.x, motion.floorY!!, t.z)) },
            )
        })
    }
}

object Dips3D : Motion3D {
    override val motion = Dips
    private val gripHalf = 180f
    private val feet = Solve3.Feet(half = 40f, toeOutDeg = 6f, free = true)
    override val settings = listOf(
        Setting3("bars", "Barres", "${Solve3.cm(gripHalf * 2)} entre les barres parallèles", "Barres parallèles, prise neutre."),
        Setting3("body", "Corps", "Entre les barres, légèrement incliné, jambes fléchies derrière", "Sans élan."),
    )

    /**
     * Coudes vers l'arrière, le long du buste (« coudes vers l'arrière, torse légèrement incliné ») : le coude vise le
     * bas du tronc et un peu l'arrière, jamais plus loin derrière que l'épaule ne le permet.
     */
    private val dipElbow = Solve3.ElbowRule { s, reach, _, _, t -> reach.circle.toward(-t.axis - t.front * 0.25f + t.right * (0.15f * s.sign)) }

    /** Deux barres parallèles, d'avant en arrière, chacune sous une main, sur leurs montants. */
    private val bars: List<Prop3> by lazy {
        val g = Dips.grip
        val floor = motion.floorY!!
        Side.entries.flatMap { s ->
            val z = s.sign * gripHalf
            listOf(Prop3.Rod(Vec3(g.x - Dips.BAR_HALF_LENGTH, g.y, z), Vec3(g.x + Dips.BAR_HALF_LENGTH, g.y, z), 12f, Prop3.Role.FRAME)) +
                listOf(-1f, 1f).map { k -> Prop3.Rod(Vec3(g.x + k * (Dips.BAR_HALF_LENGTH - 20f), g.y, z), Vec3(g.x + k * (Dips.BAR_HALF_LENGTH - 20f), floor, z), 10f, Prop3.Role.FRAME) }
        }
    }

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w = Side.entries.associateWith { s -> Vec3(base.wrist(Near.NEAR).x, base.wrist(Near.NEAR).y, s.sign * gripHalf) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, dipElbow, Solve3.kneeFromProfile(base, feet))
        // Les poignets tiennent sur les barres : la cible est la prise du profil, dans la longueur de chaque barre.
        return Frame3(pose, null, Solve3.wristsOn(pose, w, "sur la barre parallèle"), props = bars)
    }
}

/**
 * Hip thrust 3D : haut du dos posé sur le banc (l'épaule pivote sur son bord), pieds à plat, tibias verticaux en haut,
 * barre au pli de hanche. Le banc est un [Prop3] et l'appui des épaules un contact vérifié.
 */
object HipThrust3D : Motion3D {
    override val motion = HipThrust
    private val gripHalf = 200f
    override val settings = listOf(
        Setting3("feet", "Pieds", "${Solve3.cm(standingFeet.half * 2)}, à plat", "Talons ancrés, tibias verticaux en haut."),
        Setting3("bench", "Banc", "Haut du dos sur le bord, en travers", "L'épaule pivote sur le bord du banc ; elle n'en décolle pas."),
        Setting3("bar", "Barre", "Sur le pli de hanche (pad)", "Mains de part et d'autre du bassin."),
    )

    private val bench: Prop3.Block by lazy {
        val floor = motion.floorY!!
        val half = (floor - HipThrust.benchTop) / 2f
        Prop3.Block(Vec3((HipThrust.benchX0 + HipThrust.benchX1) / 2f, HipThrust.benchTop + half, 0f),
            Vec3.X * ((HipThrust.benchX1 - HipThrust.benchX0) / 2f), Vec3.DOWN * half, Vec3.Z * 230f, Prop3.Role.PAD)
    }

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val lift = Vec(0f, Solve3.legLift(base, standingFeet))
        val w2 = base.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * gripHalf) }
        val pose = Solve3.pose(base, lift, standingFeet, w, hangElbow, Solve3.kneeFromProfile(base, standingFeet))
        val barAt = motion.landmark(com.programmesport.visual.guide.Anchor.BAR, base, phase)!! + lift
        val bar = Bar3(Vec3(barAt.x, barAt.y, 0f), Vec3.Z, Equipment2027.BAR_R, BAR_HALF, plates = true)
        // Épaules sur le bord du banc : chaque articulation d'épaule à sa hauteur d'appui, au-dessus de l'assise.
        val shoulders = Side.entries.map { s ->
            val a = pose.arm(s).shoulder
            Invariants3.Contact("épaule ${s.labelFr} sur le banc", a,
                Vec3(a.x.coerceIn(HipThrust.benchX0, HipThrust.benchX1), HipThrust.benchTop - SHOULDER_ABOVE_PAD, a.z.coerceIn(-230f, 230f)))
        }
        return Frame3(pose, bar, Solve3.wristsOn(pose, w, "sur la barre") + Solve3.feetOnFloor(pose, motion.floorY!!) + shoulders,
            bodyShiftMm = lift.y * UNIT_MM, props = listOf(bench))
    }

    /** Hauteur de l'articulation d'épaule au-dessus de l'assise (le dos posé), la même que sur le profil. */
    private const val SHOULDER_ABOVE_PAD = 8f
}

/**
 * Fente arrière 3D : deux appuis distincts (pied avant à plat, pied arrière sur l'avant-pied) repris des deux jambes du
 * profil ([Solve3.Feet.split]). Le haut du corps reste en miroir ; les jambes, asymétriques par définition, sont
 * vérifiées contre le profil (CandidateGuides3DTest).
 */
object ReverseLunge3D : Motion3D {
    override val motion = ReverseLunge
    private val feet = Solve3.Feet(half = 60f, toeOutDeg = 6f, split = true)
    private val handHalf = Body3D.SHOULDER_HALF + 34f
    override val mirrored = setOf(JointKind.SHOULDER, JointKind.ELBOW, JointKind.WRIST, JointKind.HAND)
    override val settings = listOf(
        Setting3("stance", "Fente", "Pied avant à plat, pied arrière sur l'avant-pied, ${Solve3.cm(feet.half * 2)} entre les chevilles",
            "« Un pas arrière, talon avant au sol » : deux appuis distincts, sur deux rails à largeur de hanches."),
    )

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val sh = Vec3.of(base.shoulder + lift, Body3D.SHOULDER_HALF)
        // Bras le long du corps, hors des cuisses, jamais allongés.
        val wy = minOf(w2.y, Solve3.reachY(sh, w2.x, handHalf, above = false))
        val w = Side.entries.associateWith { s -> Vec3(w2.x, wy, s.sign * handHalf) }
        val pose = Solve3.pose(base, lift, feet, w, hangElbow)
        val floor = motion.floorY!!
        val back = pose.leg(Side.LEFT)
        val contacts = Solve3.feetOnFloor(pose, floor).filter { it.labelFr.endsWith("droit au sol") } +
            Invariants3.Contact("avant-pied gauche au sol", back.ball, Vec3(back.ball.x, floor, back.ball.z)) +
            // Talon arrière : au sol au départ seulement (pied à plat), décollé ensuite.
            listOfNotNull(if (kotlin.math.abs(base.foot.getValue(Near.FAR)) < deg(0.05f))
                Invariants3.Contact("talon gauche au sol", back.heel, Vec3(back.heel.x, floor, back.heel.z)) else null)
        return Frame3(pose, null, contacts, bodyShiftMm = lift.y * UNIT_MM)
    }
}
