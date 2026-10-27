package com.programmesport.visual.rig3d

import com.programmesport.visual.Bones
import com.programmesport.visual.Dips
import com.programmesport.visual.FrontPlank
import com.programmesport.visual.GobletSquat
import com.programmesport.visual.HipThrust
import com.programmesport.visual.LatPulldown
import com.programmesport.visual.LegPress
import com.programmesport.visual.Near
import com.programmesport.visual.ReverseLunge
import com.programmesport.visual.StrictPress
import com.programmesport.visual.UNIT_MM
import com.programmesport.visual.Vec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Les six guides 3D candidats (lot moteur 3D) : chaque défaut d'origine est d'abord **reproduit** avec la primitive
 * d'origine (cheville proche dupliquée, coude choisi par une règle générique, cible de poignet du profil, genou vers la
 * pointe du pied), puis **levé** par la primitive corrigée — et tous tiennent les invariants stricts du gréement sur
 * toute la répétition, aux mêmes seuils que les sept guides admis (aucune limite relâchée).
 */
class CandidateGuides3DTest {
    private val phases = (0..20).map { it / 20f }
    private val elbowLimit = Limits3.ELBOW.max
    private val ankleLimit = Limits3.ANKLE.max

    @Test
    fun everyCandidateHoldsTheStrictInvariantsOverTheWholeRepetition() {
        Motions3D.CANDIDATES.forEach { m ->
            phases.forEach { ph ->
                val f = m.frame(ph)
                val r = Invariants3.check(f.pose, f.contacts, m.mirrored)
                assertTrue("${m.exerciseId} $ph os ${r.boneErrorMm}", r.boneErrorMm < 0.05f)
                assertTrue("${m.exerciseId} $ph contact ${r.contactErrorMm} (${f.contacts.maxByOrNull { it.errorMm }?.labelFr})", r.contactErrorMm < 1f)
                assertTrue("${m.exerciseId} $ph symétrie ${r.symmetryErrorMm}", r.symmetryErrorMm < 0.5f)
                assertTrue("${m.exerciseId} $ph ${r.breaches}", r.breaches.isEmpty())
            }
        }
        // Les seuils sont ceux du gréement, inchangés.
        assertEquals(150f, Limits3.ELBOW.max, 0f); assertEquals(155f, Limits3.KNEE.max, 0f); assertEquals(45f, Limits3.ANKLE.max, 0f)
        assertEquals(50f, Limits3.SHOULDER_BEHIND.max, 0f); assertEquals(-25f, Limits3.HIP_FLEXION.min, 0f)
        assertTrue(Motions3D.CANDIDATE_UNFAITHFUL_3D_IDS.isEmpty())
    }

    @Test
    fun reverseLungeHasTwoRealAnklesTakenFromBothProfileLegs() {
        // Défaut reproduit : sans appuis distincts, les deux chevilles viennent de la jambe proche (même x).
        val bottom = ReverseLunge.sagittal(1f)
        val merged = Solve3.pose(bottom, Vec(0f, 0f), Solve3.Feet(half = 60f, toeOutDeg = 6f), Side.entries.associateWith { s ->
            Vec3.of(bottom.wrist(Near.NEAR), s.sign * 126f) }, { _, r, _, _, t -> r.circle.toward(-t.front) })
        assertEquals(merged.leg(Side.RIGHT).ankle.x, merged.leg(Side.LEFT).ankle.x, 0.01f)
        // Levé : chaque côté reprend sa jambe du profil (la lointaine sans son décalage de dessin), à 1 mm près.
        phases.forEach { ph ->
            val p = ReverseLunge3D.motion.sagittal(ph); val pose = ReverseLunge3D.frame(ph).pose
            val front = p.ankle(Near.NEAR); val back = p.ankle(Near.FAR) - p.farShift
            assertTrue("avant $ph", (Vec(pose.leg(Side.RIGHT).ankle.x, pose.leg(Side.RIGHT).ankle.y) - front).length * UNIT_MM < 1f)
            assertTrue("arrière $ph", (Vec(pose.leg(Side.LEFT).ankle.x, pose.leg(Side.LEFT).ankle.y) - back).length * UNIT_MM < 1f)
        }
        val f = ReverseLunge3D.frame(1f)
        assertTrue("pas arrière réel", (f.pose.leg(Side.RIGHT).ankle.x - f.pose.leg(Side.LEFT).ankle.x) * UNIT_MM > 700f)
        // Pied avant à plat, pied arrière sur l'avant-pied, talon arrière levé ; genou arrière proche du sol.
        val labels = f.contacts.map { it.labelFr }
        assertTrue(labels.containsAll(listOf("talon droit au sol", "avant-pied droit au sol", "avant-pied gauche au sol")))
        assertTrue("talon arrière levé", f.pose.leg(Side.LEFT).heel.y < ReverseLunge.floorY!! - 40f)
        assertTrue("genou arrière proche du sol", (ReverseLunge.floorY!! - f.pose.leg(Side.LEFT).knee.y) * UNIT_MM in 40f..160f)
        // Les deux chevilles sous la borne (le pas d'origine les pliait à 55°).
        Side.entries.forEach { s -> assertTrue(Angles3.ankleDorsiflexion(f.pose, s) < ankleLimit) }
        assertTrue(ReverseLunge3D.mirrored.none { it in setOf(JointKind.HIP, JointKind.KNEE, JointKind.ANKLE, JointKind.HEEL, JointKind.TOE) })
    }

    @Test
    fun strictPressRacksUnderTheElbowLimitAndLocksOut() {
        // Défaut reproduit : la cible du profil au rack demande au coude plus de 150°.
        val rack = StrictPress.sagittal(0f)
        val sh = Vec3.of(rack.shoulder, Body3D.SHOULDER_HALF)
        val raw = Vec3.of(rack.wrist(Near.NEAR), 160f)
        assertTrue("défaut reproduit", flexionFor(sh.distanceTo(raw)) > elbowLimit)
        // Levé : la barre avance devant les clavicules, mesuré ; coudes devant au rack, bras tendus en haut.
        val f0 = StrictPress3D.frame(0f)
        Side.entries.forEach { s ->
            assertTrue(Angles3.elbow(f0.pose, s) <= elbowLimit)
            assertTrue("coudes devant", Angles3.shoulderBehind(f0.pose, s) < -30f)
        }
        assertTrue("déplacement mesuré, borné", f0.barShiftMm in 1f..120f)
        val top = StrictPress3D.frame(1f).pose
        Side.entries.forEach { s -> assertTrue("verrouillage ${Angles3.elbow(top, s)}", Angles3.elbow(top, s) < 12f) }
        assertTrue("barre au-dessus de la tête", top.arm(Side.RIGHT).wrist.y < top.headPivot.y - 100f)
    }

    @Test
    fun hipThrustRestsTheShouldersOnTheBenchAndKeepsTheFeetFlat() {
        // Défauts reproduits, avec la géométrie d'origine du profil (cheville à x = 620, bassin bas à 40 unités derrière
        // elle, 120 au-dessus du sol, épaule visée au bord d'un banc à x = 380) : genou plié à plus de 155°, et l'épaule
        // du gréement (à 262 unités de la hanche le long du tronc) dépassait le bord du banc de 41 unités (≈ 8 cm).
        val oldAnkle = Vec(620f, HipThrust.floorY!! - Bones.ANKLE_HEIGHT); val oldHip = Vec(oldAnkle.x - 40f, HipThrust.floorY!! - 120f)
        val d = (oldAnkle - oldHip).length
        val oldKnee = 180f - Math.toDegrees(kotlin.math.acos(((Bones.THIGH * Bones.THIGH + Bones.SHANK * Bones.SHANK - d * d) /
            (2 * Bones.THIGH * Bones.SHANK)).toDouble())).toFloat()
        assertTrue("défaut reproduit : genou $oldKnee", oldKnee > Limits3.KNEE.max)
        val oldPivot = Vec(380f, HipThrust.benchTop - 8f)
        assertTrue("défaut reproduit : épaule hors du banc", abs((oldPivot - oldHip).length - Bones.SHOULDER.y) > 30f)
        // Levé : la hanche tourne autour de l'épaule posée, à la distance exacte du tronc.
        phases.forEach { ph ->
            val p = HipThrust.sagittal(ph)
            assertEquals(HipThrust.benchTop - 8f, p.shoulder.y, 0.5f)
        }
        phases.forEach { ph ->
            val f = HipThrust3D.frame(ph)
            assertTrue(f.props.any { it is Prop3.Block && it.role == Prop3.Role.PAD })
            assertTrue(f.contacts.count { it.labelFr.startsWith("épaule") && it.labelFr.endsWith("sur le banc") } == 2)
            Side.entries.forEach { s -> assertTrue(f.pose.arm(s).shoulder.x in HipThrust.benchX0..HipThrust.benchX1) }
            assertTrue(f.contacts.count { it.labelFr.endsWith("au sol") } == 4)
        }
        // En haut : tibias verticaux, épaules–bassin–genoux alignés.
        val top = HipThrust3D.frame(1f).pose
        val l = top.leg(Side.RIGHT)
        assertTrue("tibia vertical", Angles3.fromVertical(l.knee, l.ankle, Vec3.Z) < 5f)
        assertTrue("hanche en extension neutre", abs(Angles3.hipFlexion(top, Side.RIGHT)) < 12f)
    }

    @Test
    fun frontPlankForearmsAndFeetAreSymmetricAndOnTheFloor() {
        // Défaut reproduit : le coude d'origine (premier point d'un coût en escalier) n'est pas le reflet de l'autre.
        val p = FrontPlank.sagittal(0.5f)
        val w = Side.entries.associateWith { s -> Vec3.of(p.wrist(Near.NEAR), s.sign * (Body3D.SHOULDER_HALF + 20f)) }
        val old = Solve3.pose(p, Vec(0f, 0f), Solve3.Feet(Body3D.HIP_HALF, 0f, tuckedFloorY = FrontPlank.floorY), w,
            { _, r, _, _, t -> r.circle.argmin { e -> if (((e - r.circle.center) dot t.front) > 0f) 1000f else 0f } })
        assertTrue("défaut reproduit", Invariants3.symmetryErrorMm(old) > 100f)
        phases.forEach { ph ->
            val f = FrontPlank3D.frame(ph)
            assertTrue(Invariants3.symmetryErrorMm(f.pose) < 0.5f)
            Side.entries.forEach { s ->
                val a = f.pose.arm(s)
                assertEquals("avant-bras à plat", a.elbow.y, a.wrist.y, 0.3f)
                assertEquals("avant-bras parallèles", 0f, (a.wrist - a.elbow).normalized().z, 0.01f)
                assertTrue("coude sous l'épaule", abs(a.elbow.x - a.shoulder.x) < Bones.UPPER_ARM * 0.35f)
            }
            assertTrue(f.contacts.count { it.labelFr.startsWith("coude") } == 2 && f.contacts.count { it.labelFr.startsWith("orteils") } == 2)
        }
    }

    @Test
    fun dipsKeepTheShouldersInRangeBetweenTwoParallelBars() {
        // Défaut reproduit : coude « vers l'arrière » générique → bras à 87° derrière le buste en bas.
        val p = Dips.sagittal(1f)
        val feet = Solve3.Feet(half = 40f, toeOutDeg = 6f, free = true)
        val w = Side.entries.associateWith { s -> Vec3.of(p.wrist(Near.NEAR), s.sign * 180f) }
        val old = Solve3.pose(p, Vec(0f, 0f), feet, w, { _, r, _, _, t -> r.circle.toward(-t.front) })
        assertTrue("défaut reproduit", Angles3.shoulderBehind(old, Side.RIGHT) > Limits3.SHOULDER_BEHIND.max)
        phases.forEach { ph ->
            val f = Dips3D.frame(ph)
            Side.entries.forEach { s ->
                assertTrue(Angles3.shoulderBehind(f.pose, s) <= Limits3.SHOULDER_BEHIND.max)
                assertTrue("pied relâché", Angles3.ankleDorsiflexion(f.pose, s) in Limits3.ANKLE.min..0f)
            }
            // Suspendu : les pieds ne touchent jamais le sol (au moins 5 cm).
            Side.entries.forEach { s -> assertTrue("pieds au-dessus du sol $ph", (Dips.floorY!! - maxOf(f.pose.leg(s).toe.y, f.pose.leg(s).ball.y, f.pose.leg(s).heel.y)) * UNIT_MM > 50f) }
            // Deux barres parallèles d'avant en arrière, une sous chaque main.
            val bars = f.props.filterIsInstance<Prop3.Rod>().filter { abs(it.a.y - it.b.y) < 1e-3f }
            assertEquals(2, bars.size)
            Side.entries.forEach { s ->
                val wr = f.pose.arm(s).wrist
                assertTrue(bars.any { b -> abs(b.a.z - wr.z) < 1f && wr.x in b.a.x..b.b.x && abs(b.a.y - Dips.grip.y) < 1e-3f })
            }
        }
        // En bas, épaules à hauteur des coudes ou juste au-dessus (consigne du guide).
        val bottom = Dips3D.frame(1f).pose.arm(Side.RIGHT)
        assertTrue("épaule ${bottom.shoulder.y} coude ${bottom.elbow.y}", bottom.shoulder.y <= bottom.elbow.y + 10f)
    }

    @Test
    fun gobletSquatHoldsTheLoadElbowsDownAndHeelsDown() {
        // Défauts reproduits : la cible du profil contre le sternum demande au coude plus de 150° ; le bassin d'origine
        // (au-dessus des pieds, même profondeur) pliait la cheville à 72°.
        val p0 = GobletSquat.sagittal(0f)
        val sh = Vec3.of(p0.shoulder, Body3D.SHOULDER_HALF)
        assertTrue("défaut reproduit", flexionFor(sh.distanceTo(Vec3.of(p0.wrist(Near.NEAR), Body3D.SHOULDER_HALF * 0.55f))) > elbowLimit)
        phases.forEach { ph ->
            val f = GobletSquat3D.frame(ph)
            Side.entries.forEach { s ->
                assertTrue(Angles3.elbow(f.pose, s) <= elbowLimit)
                assertTrue(Angles3.ankleDorsiflexion(f.pose, s) <= ankleLimit)
                assertTrue("coude bas", f.pose.arm(s).elbow.y > f.pose.arm(s).wrist.y)
            }
            val kb = f.props.filterIsInstance<Prop3.Ball>().single()
            assertEquals(Prop3.Role.LOAD, kb.role)
            assertTrue("charge sous les mains", kb.center.y > f.pose.arm(Side.RIGHT).wrist.y && abs(kb.center.x - f.pose.arm(Side.RIGHT).wrist.x) < 1f)
            assertTrue(f.contacts.count { it.labelFr.endsWith("au sol") } == 4)
        }
        assertTrue("profondeur conservée", Angles3.knee(GobletSquat3D.frame(1f).pose, Side.RIGHT) > 100f)
    }

    @Test
    fun machinesAreModelledWithEveryPadAndContactHeld() {
        // L-CL-41 : machines passées en candidats (guides check+fault) ; parking MACHINE_STUDIES vidé.
        assertEquals(emptyList<String>(), Motions3D.MACHINE_STUDIES.map { it.exerciseId })
        assertEquals(emptyList<String>(), com.programmesport.visual.ExerciseMotions.CANDIDATE_BLOCKED_IDS)
        assertTrue(Motions3D.CANDIDATES.any { it.exerciseId == "leg_press" })
        assertTrue(Motions3D.CANDIDATES.any { it.exerciseId == "lat_pulldown" })
        listOf(LegPress3D, LatPulldown3D).forEach { m ->
            phases.forEach { ph ->
                val f = m.frame(ph)
                val r = Invariants3.check(f.pose, f.contacts, m.mirrored)
                assertTrue("${m.exerciseId} $ph os ${r.boneErrorMm}", r.boneErrorMm < 0.05f)
                assertTrue("${m.exerciseId} $ph contact ${r.contactErrorMm} (${f.contacts.maxByOrNull { it.errorMm }?.labelFr})", r.contactErrorMm < 1f)
                assertTrue("${m.exerciseId} $ph symétrie ${r.symmetryErrorMm}", r.symmetryErrorMm < 0.5f)
                assertTrue("${m.exerciseId} $ph ${r.breaches}", r.breaches.isEmpty())
            }
        }
        // Presse : soles sur le plateau incliné, dos et bassin au dossier ; le plateau suit la glissière.
        val top = LegPress3D.frame(0f); val bottom = LegPress3D.frame(1f)
        listOf("talon droit sur le plateau", "avant-pied gauche sur le plateau", "dos au dossier", "bassin au dossier").forEach { l ->
            assertTrue(l, top.contacts.any { it.labelFr == l })
        }
        assertTrue("genoux souples en haut", Angles3.knee(top.pose, Side.RIGHT) in 5f..20f)
        assertTrue("genoux ≈ 90° en bas", Angles3.knee(bottom.pose, Side.RIGHT) in 80f..100f)
        assertTrue("bassin posé (hanche ≤ 135°)", Angles3.hipFlexion(bottom.pose, Side.RIGHT) <= 135f)
        val travel = Vec3.of(LegPress.platformAt(0f)) - Vec3.of(LegPress.platformAt(1f))
        assertEquals("plateau sur sa glissière", 1f, travel.normalized() dot Vec3.of(LegPress.rail), 1e-4f)
        val blocks = top.props.filterIsInstance<Prop3.Block>()
        assertEquals(3, blocks.size); assertEquals(10, top.props.count { it is Prop3.Rod })
        // Tirage : cuisses sous la cale, pieds à plat, câble de la barre à la poulie, barre devant le visage.
        phases.forEach { ph ->
            val f = LatPulldown3D.frame(ph)
            assertEquals(2, f.contacts.count { it.labelFr.endsWith("sous la cale") })
            assertTrue("devant le visage $ph", f.bar!!.center.x > f.pose.headPivot.x + 30f || f.bar.center.y > f.pose.headPivot.y + 60f)
            val cable = f.props.filterIsInstance<Prop3.Rod>().single { it.role == Prop3.Role.CABLE }
            assertTrue(cable.a.distanceTo(f.bar.center) < 1e-3f && cable.b.distanceTo(Vec3.of(LatPulldown.pulley)) < 1e-3f)
        }
        val armsUp = LatPulldown3D.frame(0f).pose; val chest = LatPulldown3D.frame(1f).pose
        Side.entries.forEach { s ->
            assertTrue("bras allongés en haut ${Angles3.elbow(armsUp, s)}", Angles3.elbow(armsUp, s) < 15f)
            assertTrue("coudes fléchis en bas", Angles3.elbow(chest, s) in 90f..elbowLimit)
            assertTrue("coudes sous les mains en bas", chest.arm(s).elbow.y > chest.arm(s).wrist.y)
        }
    }

    /** Flexion du coude imposée par une distance épaule–poignet (deux os à leur longueur). */
    private fun flexionFor(d: Float): Float {
        val a = Bones.UPPER_ARM; val b = Bones.FOREARM
        val inner = Math.toDegrees(kotlin.math.acos(((a * a + b * b - d * d) / (2 * a * b)).coerceIn(-1f, 1f)).toDouble()).toFloat()
        return 180f - inner
    }
}
