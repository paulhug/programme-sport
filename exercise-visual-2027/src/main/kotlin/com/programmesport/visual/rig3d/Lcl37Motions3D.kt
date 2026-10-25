package com.programmesport.visual.rig3d

import com.programmesport.visual.BarRdl
import com.programmesport.visual.BarRow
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

/**
 * Motions 3D L-CL-37 (candidats) — fichier **nouveau**, hors moteur générique.
 * Enregistrement : [Motions3D.CANDIDATES] seulement (pas [Motions3D.ALL] tant que Guides.IDS
 * / ExerciseMotions.ALL ne les admettent pas — parité Rig3DTest).
 *
 * SYNTHESIS_UNREVIEWED — non relu professionnellement.
 *
 * Fidélité (Invariants3 OK sur 0/0.5/1) :
 * - Fidèles : bar_row, bar_rdl.
 * - Non fidèles pour admission 3D stricte (restent dans CANDIDATES + CANDIDATE_UNFAITHFUL_3D_IDS) :
 *   - reverse_lunge : fente asymétrique — Solve3 aligne les deux chevilles.
 *   - hip_thrust : banc non verrouillé.
 *   - front_plank : symétrie / avant-bras.
 *   - goblet_squat : coude + dorsiflexion hors plage.
 *   - dips : épaule derrière le tronc / cheville.
 *   - strict_press : coude > 150° au rack (phase 0).
 */

private val standingFeet = Solve3.Feet(half = 95f, toeOutDeg = 12f)
private val narrowFeet = Solve3.Feet(half = 52f, toeOutDeg = 8f)
private val plankFeet = Solve3.Feet(half = Body3D.HIP_HALF, toeOutDeg = 0f, tuckedFloorY = FrontPlank.floorY)
private val hangElbow = Solve3.ElbowRule { _, reach, _, _, t -> reach.circle.toward(-t.front) }
private val pressElbow = Solve3.ElbowRule { s, reach, _, _, t -> reach.circle.toward(-t.front + Vec3.Z * (0.15f * s.sign)) }
private val plankElbow = Solve3.ElbowRule { _, reach, _, _, t ->
    reach.circle.argmin { e -> if (((e - reach.circle.center) dot t.front) > 0f) 1000f else 0f }
}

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
    override val settings = listOf(
        Setting3("feet", "Pieds", "${Solve3.cm(standingFeet.half * 2)}", "Pieds ancrés, sans élan."),
        Setting3("grip", "Prise", "${Solve3.cm(gripHalf * 2)}", "Prise un peu plus large que les épaules."),
    )
    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val drop = Solve3.legLift(base, standingFeet)
        val lift = Vec(0f, drop)
        val w2 = base.wrist(Near.NEAR)
        val sh = Vec3.of(base.shoulder + lift, Body3D.SHOULDER_HALF)
        // En lockout, ramener le poignet à l'allonge au-dessus de l'épaule (évite coude > 150°).
        val top = Solve3.reachY(sh, w2.x, gripHalf, above = true)
        val wy = maxOf(w2.y + drop, top)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, wy, s.sign * gripHalf) }
        val pose = Solve3.pose(base, lift, standingFeet, w, pressElbow)
        val barAt = Vec(w2.x, wy - 18f)
        val bar = Bar3(Vec3(barAt.x, barAt.y, 0f), Vec3.Z, Equipment2027.BAR_R, BAR_HALF, plates = true)
        return Frame3(pose, bar, Solve3.wristsOn(pose, w, "sur la barre") + Solve3.feetOnFloor(pose, motion.floorY!!),
            bodyShiftMm = drop * UNIT_MM, barShiftMm = (wy - (w2.y + drop)) * UNIT_MM)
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
    override val only3DFaults = listOf(Fault3.KNEES_IN)
    override val settings = listOf(
        Setting3("feet", "Pieds", "${Solve3.cm(standingFeet.half * 2)}, pointes ${standingFeet.toeOutDeg.roundToInt()}°", "Largeur épaules."),
        Setting3("load", "Charge", "Kettlebell devant la poitrine", "Goblet : mains réunies sur l'anse."),
    )
    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val feet = standingFeet
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * handHalf) }
        val pole: (Side, Vec3) -> Vec3 = if (fault == Fault3.KNEES_IN) { s, f -> f - Vec3.Z * (0.32f * s.sign) } else { _, f -> f }
        val rule = Solve3.ElbowRule { _, reach, _, _, t -> reach.circle.toward(-t.front) }
        val pose = Solve3.pose(base, lift, feet, w, rule, pole)
        return Frame3(pose, null, Solve3.wristsOn(pose, w, "sur la kettlebell") + Solve3.feetOnFloor(pose, motion.floorY!!),
            bodyShiftMm = lift.y * UNIT_MM)
    }
}

object FrontPlank3D : Motion3D {
    override val motion = FrontPlank
    private val handHalf = Body3D.SHOULDER_HALF + 20f
    override val settings = listOf(
        Setting3("forearms", "Avant-bras", "${Solve3.cm(handHalf * 2)} entre les appuis", "Coudes sous les épaules."),
        Setting3("feet", "Pieds", "Largeur des hanches, orteils au sol", "Ligne talons–tête."),
    )
    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * handHalf) }
        val pose = Solve3.pose(base, Vec(0f, 0f), plankFeet, w, plankElbow)
        return Frame3(pose, null, Solve3.wristsOn(pose, w, "au sol (avant-bras)") + Side.entries.map { s ->
            pose.leg(s).toe.let { t -> Invariants3.Contact("orteils ${s.labelFr} au sol", t, Vec3(t.x, motion.floorY!!, t.z)) }
        })
    }
}

object Dips3D : Motion3D {
    override val motion = Dips
    private val gripHalf = 180f
    private val barY get() = motion.landmark(com.programmesport.visual.guide.Anchor.BAR, motion.sagittal(0f), 0f)!!.y
    override val settings = listOf(
        Setting3("bars", "Barres", "${Solve3.cm(gripHalf * 2)} entre les prises", "Barres parallèles, prise neutre."),
        Setting3("body", "Corps", "Entre les barres, légèrement incliné", "Sans élan."),
    )
    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val feet = Solve3.Feet(half = 40f, toeOutDeg = 6f, free = true)
        val w = Side.entries.associateWith { s -> Vec3(base.wrist(Near.NEAR).x, base.wrist(Near.NEAR).y, s.sign * gripHalf) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, hangElbow)
        val bar = Bar3(Vec3(w.getValue(Side.RIGHT).x, barY, 0f), Vec3.Z, 10f, 220f, plates = false)
        return Frame3(pose, bar, Solve3.wristsOn(pose, w, "sur les barres parallèles"))
    }
}

/**
 * Hip thrust 3D : approximation — pieds au sol, mains sur la barre au bassin.
 * Le contact épaules–banc n'est **pas** un invariant 3D (pas de banc dans Solve3) :
 * rester candidat pour l'admission 3D stricte.
 */
object HipThrust3D : Motion3D {
    override val motion = HipThrust
    private val gripHalf = 200f
    override val settings = listOf(
        Setting3("feet", "Pieds", "${Solve3.cm(standingFeet.half * 2)}", "Talons ancrés, tibias stables."),
        Setting3("bar", "Barre", "Sur le pli de hanche (pad)", "Approximation 3D : banc non verrouillé."),
    )
    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val lift = Vec(0f, Solve3.legLift(base, standingFeet))
        val w2 = base.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * gripHalf) }
        val pose = Solve3.pose(base, lift, standingFeet, w, hangElbow)
        val barAt = motion.landmark(com.programmesport.visual.guide.Anchor.BAR, base, phase)!! + lift
        val bar = Bar3(Vec3(barAt.x, barAt.y, 0f), Vec3.Z, Equipment2027.BAR_R, BAR_HALF, plates = true)
        return Frame3(pose, bar, Solve3.wristsOn(pose, w, "sur la barre") + Solve3.feetOnFloor(pose, motion.floorY!!),
            bodyShiftMm = lift.y * UNIT_MM)
    }
}

/**
 * Reverse lunge 3D : **non fidèle** — Solve3 duplique la cheville proche des deux côtés.
 * Conservé pour expérimentation ; ne pas admettre en Motions3D.ALL sans fente asymétrique moteur.
 */
object ReverseLunge3D : Motion3D {
    override val motion = ReverseLunge
    override val settings = listOf(
        Setting3("stance", "Fente", "Non fidèle en 3D actuelle", "Les deux pieds devraient avoir des x distincts ; Solve3 les aligne."),
    )
    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val feet = Solve3.Feet(half = 110f, toeOutDeg = 10f)
        val lift = Vec(0f, Solve3.legLift(base, feet))
        val w2 = base.wrist(Near.NEAR) + lift
        val w = Side.entries.associateWith { s -> Vec3(w2.x, w2.y, s.sign * 40f) }
        val pose = Solve3.pose(base, lift, feet, w, hangElbow)
        return Frame3(pose, null, Solve3.feetOnFloor(pose, motion.floorY!!), bodyShiftMm = lift.y * UNIT_MM)
    }
}
