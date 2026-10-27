package com.programmesport.visual.rig3d

import com.programmesport.visual.LatPulldown
import com.programmesport.visual.LegPress
import com.programmesport.visual.MachineKit2027
import com.programmesport.visual.Near
import com.programmesport.visual.Pose
import com.programmesport.visual.Vec
import com.programmesport.visual.deg

/**
 * Machines guidées en 3D (lot moteur 3D, 26/10) : presse à cuisses à 45° et tirage vertical, construites avec le kit
 * [Prop3] (assise, dossier, plateau, glissières, poulie, câble, barre, cales). Chaque appui est un contact vérifié :
 * soles plaquées sur le plateau incliné, dos et bassin au dossier, cuisses sous les cales, mains sur la barre.
 *
 * **Candidats L-CL-41**, enregistrés dans [Motions3D.CANDIDATES] (pas [Motions3D.ALL]) : guides JSON avec consignes
 * mesurables et faute dessinable (voir [com.programmesport.visual.MachineStudyMotions]). Admission Codex.
 */

/** Contact d'un point avec un plan (point [at], normale unitaire [n]) : sa projection orthogonale sur le plan. */
internal fun onPlane(label: String, p: Vec3, at: Vec3, n: Vec3) = Invariants3.Contact(label, p, p - n * ((p - at) dot n))

object LegPress3D : Motion3D {
    override val motion = LegPress
    private val feet = Solve3.Feet(half = 105f, toeOutDeg = 10f, toeOutOnSole = true)
    private val handleHalf = Body3D.HIP_HALF + 134f
    /** Demi-épaisseur du tronc derrière son axe : le dos touche le dossier à cette distance (même repère que le kit 2D). */
    private const val BACK_DEPTH = 50f
    private val rail3 = Vec3.of(LegPress.rail)
    private val up3 = Vec3.of(Vec.dir(LegPress.foot))
    /** Glissières sous le chariot : côté sol du plateau, un peu derrière lui. */
    private val underRails = -up3 * 150f + rail3 * 30f

    override val settings = listOf(
        Setting3("platform", "Plateau", "Pieds à ${Solve3.cm(feet.half * 2)}, pointes ouvertes de 10° sur le plateau",
            "« Pieds à plat sur le plateau » : la sole reste plaquée, l'ouverture se fait dans le plan du plateau."),
        Setting3("backrest", "Dossier", "Incliné à 45°, dos et bassin posés", "« Dos et bassin contre le dossier »."),
        Setting3("rail", "Glissière", "45°, dans l'axe des hanches", "Le plateau glisse sur sa glissière ; genoux de 22° à 90°."),
    )

    private val elbows = Solve3.ElbowRule { s, reach, _, _, t -> reach.circle.toward(Vec3.DOWN + t.right * (0.3f * s.sign)) }

    private val fixed: List<Prop3> by lazy {
        val axis = Vec3.of(Vec.dir(LegPress.trunk)); val hip = Vec3.of(LegPress.hip)
        val back = -Vec3.of(Vec.dir(LegPress.trunk).rot(deg(90f)))
        // Glissières sous le chariot (côté sol du plateau), du bas de course au-delà du haut ; montants jusqu'au sol.
        val railA = Vec3.of(LegPress.platformAt(1f) - LegPress.rail * 60f) + underRails; val railB = Vec3.of(LegPress.platformAt(0f) + LegPress.rail * 120f) + underRails
        val floor = motion.floorY!!
        val seatBottom = LegPress.hip.y + 79f
        listOf(
            // Dossier le long du dos, assise sous le bassin.
            Prop3.Block(hip + axis * 150f + back * (BACK_DEPTH + 20f), axis * 165f, back * 20f, Vec3.Z * 150f, Prop3.Role.PAD),
            Prop3.Block(Vec3(LegPress.hip.x + 10f, LegPress.hip.y + 62f, 0f), Vec3.X * 85f, Vec3.DOWN * 17f, Vec3.Z * 150f, Prop3.Role.PAD),
        ) + listOf(-1f, 1f).map { k -> Prop3.Rod(railA + Vec3.Z * (k * 170f), railB + Vec3.Z * (k * 170f), 9f, Prop3.Role.FRAME) } +
            Side.entries.map { s -> Prop3.Rod(handle(s) - Vec3.X * 30f, handle(s) + Vec3.X * 30f, 9f, Prop3.Role.FRAME) } +
            listOf(
                Prop3.Rod(Vec3(LegPress.hip.x - 20f, seatBottom, 0f), Vec3(LegPress.hip.x - 20f, floor, 0f), 13f, Prop3.Role.FRAME),
                Prop3.Rod(railA, Vec3(railA.x, floor, 0f), 13f, Prop3.Role.FRAME),
                Prop3.Rod(railB, Vec3(railB.x, floor, 0f), 13f, Prop3.Role.FRAME),
                Prop3.Rod(Vec3(LegPress.hip.x - 20f, floor - 6f, 0f), Vec3(railB.x, floor - 6f, 0f), 10f, Prop3.Role.FRAME),
            )
    }

    private fun handle(s: Side) = Vec3.of(LegPress.handle, s.sign * handleHalf)
    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w = Side.entries.associateWith { handle(it) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, elbows, Solve3.kneeFromProfile(base, feet))
        // Plateau : son plan passe par les soles (normale = glissière), il glisse avec la cheville.
        val plate = Vec3.of(LegPress.platformAt(phase))
        val platform = Prop3.Block(plate + up3 * 40f + rail3 * 12f, up3 * 130f, rail3 * 12f, Vec3.Z * 190f, Prop3.Role.FRAME)
        // Chariot : du bas du plateau jusqu'aux glissières, de chaque côté ; il glisse avec le plateau.
        val carriage = listOf(-1f, 1f).map { k ->
            Prop3.Rod(plate - up3 * 85f + rail3 * 24f + Vec3.Z * (k * 170f), plate + underRails + Vec3.Z * (k * 170f), 9f, Prop3.Role.FRAME)
        }
        val soles = Side.entries.flatMap { s ->
            val l = pose.leg(s)
            listOf(onPlane("talon ${s.labelFr} sur le plateau", l.heel, plate, rail3), onPlane("avant-pied ${s.labelFr} sur le plateau", l.ball, plate, rail3))
        }
        // Dos et bassin au dossier : à la même distance du plan du dossier à toutes les phases.
        val backAt = Vec3.of(LegPress.hip) - pose.front * BACK_DEPTH
        // The rounded-back fault deliberately lifts the pelvis off the pad. Do not claim a
        // contact that the illustrated error breaks; hands and soles stay constrained.
        val backrest = if (fault?.sagittal == com.programmesport.visual.guide.FaultKind.ROUNDED_BACK) emptyList() else listOf(
            onPlane("dos au dossier", pose.pelvis + pose.axis * com.programmesport.visual.Bones.SHOULDER.y - pose.front * BACK_DEPTH, backAt, pose.front),
            onPlane("bassin au dossier", pose.pelvis - pose.front * BACK_DEPTH, backAt, pose.front),
        )
        return Frame3(pose, null, Solve3.wristsOn(pose, w, "sur la poignée") + soles + backrest, props = fixed + platform + carriage)
    }
}

object LatPulldown3D : Motion3D {
    override val motion = LatPulldown
    private val feet = Solve3.Feet(half = 90f, toeOutDeg = 10f)
    private val gripHalf = 165f
    private const val BAR_HALF = 330f
    /** Flexion du coude en bas, barre au haut de la poitrine (sous la borne de 150°). */
    private const val BOTTOM_FLEX = 140f

    override val settings = listOf(
        Setting3("grip", "Prise", "${Solve3.cm(gripHalf * 2)} entre les mains, pronation", "Prise large sur la barre de tirage."),
        Setting3("pads", "Cales", "Cuisses bloquées sous les cales, pieds à plat", "« Siège, cales, prise » : le bassin ne décolle pas."),
        Setting3("cable", "Câble", "Poulie haute à l'aplomb de la barre", "La barre descend devant le visage, jamais derrière la nuque."),
    )

    /** Coudes vers le bas et l'extérieur, un peu devant le buste (« coudes vers le bas »). */
    private val elbows = Solve3.ElbowRule { s, reach, _, _, t -> reach.circle.toward(Vec3.DOWN + t.right * (0.9f * s.sign) + t.front * 0.1f) }

    /** Cale de cuisse réglée sur la cuisse assise (les jambes ne bougent pas) : son dessous touche le dessus de la cuisse. */
    private val padBottomY: Float by lazy {
        val p = motion.sagittal(0f)
        val legs = Solve3.pose(p, Vec(0f, 0f), feet, Side.entries.associateWith { s -> Vec3.of(p.wrist(Near.NEAR), s.sign * gripHalf) },
            elbows, Solve3.kneeFromProfile(p, feet))
        Side.entries.minOf { s -> thighTop(legs.leg(s)).y }
    }

    private fun thighTop(l: Leg3) = l.hip + (l.knee - l.hip) * LatPulldown.PAD_AT + Vec3.UP * LatPulldown.thighTop

    private val fixed: List<Prop3> by lazy {
        val pulley = Vec3.of(LatPulldown.pulley)
        val column = LatPulldown.hip.x - 170f
        listOf(
            Prop3.Block(Vec3(LatPulldown.hip.x + 10f, LatPulldown.seatTop + 14f, 0f), Vec3.X * 95f, Vec3.DOWN * 14f, Vec3.Z * 140f, Prop3.Role.PAD),
            Prop3.Block(Vec3(LatPulldown.pad.x, padBottomY - MachineKit2027.PAD_R, 0f), Vec3.X * MachineKit2027.PAD_R, Vec3.DOWN * MachineKit2027.PAD_R,
                Vec3.Z * 170f, Prop3.Role.PAD),
            Prop3.Rod(Vec3(column, pulley.y - 20f, 0f), Vec3(column, motion.floorY!!, 0f), 15f, Prop3.Role.FRAME),
            Prop3.Rod(Vec3(column, pulley.y - 20f, 0f), pulley + Vec3.UP * 20f, 10f, Prop3.Role.FRAME),
            Prop3.Ball(pulley, 22f, Prop3.Role.FRAME),
        )
    }

    override fun frameFrom(base: Pose, phase: Float, fault: Fault3?): Frame3 {
        val w2 = base.wrist(Near.NEAR)
        val sh = Vec3.of(base.shoulder, Body3D.SHOULDER_HALF)
        // Bras hauts : à l'allonge réelle de la prise large ; en bas, la barre recule devant la poitrine si le coude
        // dépasserait la flexion visée.
        val top = Solve3.reachY(sh, w2.x, gripHalf, above = true)
        val held = Solve3.clearFlexion(sh, Vec3(w2.x, maxOf(w2.y, top), gripHalf), Vec3.of(base.trunkFront), BOTTOM_FLEX)
        val w = Side.entries.associateWith { s -> Vec3(held.x, held.y, s.sign * gripHalf) }
        val pose = Solve3.pose(base, Vec(0f, 0f), feet, w, elbows, Solve3.kneeFromProfile(base, feet))
        val bar = Bar3(Vec3(held.x, held.y - 18f, 0f), Vec3.Z, 11f, BAR_HALF, plates = false)
        val cable = Prop3.Rod(bar.center, Vec3.of(LatPulldown.pulley), 3f, Prop3.Role.CABLE)
        val thighs = Side.entries.map { s ->
            val t = thighTop(pose.leg(s))
            Invariants3.Contact("cuisse ${s.labelFr} sous la cale", t, Vec3(t.x, padBottomY, t.z))
        }
        return Frame3(pose, bar, Solve3.wristsOn(pose, w, "sur la barre") + Solve3.feetOnFloor(pose, motion.floorY!!) + thighs,
            barShiftMm = held.distanceTo(Vec3(w2.x, w2.y, gripHalf)) * com.programmesport.visual.UNIT_MM, props = fixed + cable)
    }
}
