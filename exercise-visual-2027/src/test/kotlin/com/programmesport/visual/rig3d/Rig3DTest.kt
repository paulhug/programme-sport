package com.programmesport.visual.rig3d

import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.visual.Equipment2027
import com.programmesport.visual.ExerciseMotions
import com.programmesport.visual.Joint
import com.programmesport.visual.Near
import com.programmesport.visual.UNIT_MM
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

/**
 * Gréement 3D (EXERCISE-VISUALS-2027 §12, P0) : ce qui est vérifié ici l'est **sur le gréement**, à
 * la précision du JVM de développement. Rien de biomécanique n'est validé : les angles hors du plan
 * attendent une relecture professionnelle.
 */
class Rig3DTest {
    private val phases = (0..40).map { it / 40f }

    @Test fun everyFrameKeepsBonesContactsSymmetryAndPlausibleRanges() {
        for (m in Motions3D.ALL) for (ph in phases) {
            val f = m.frame(ph)
            val r = Invariants3.check(f.pose, f.contacts, m.mirrored)
            assertTrue("${m.exerciseId} $ph : os ${r.boneErrorMm} mm", r.boneErrorMm < 0.05f)
            assertTrue("${m.exerciseId} $ph : contact ${r.contactErrorMm} mm (${f.contacts.maxByOrNull { it.errorMm }?.labelFr})", r.contactErrorMm < 1f)
            assertTrue("${m.exerciseId} $ph : symétrie ${r.symmetryErrorMm} mm", r.symmetryErrorMm < 0.5f)
            assertTrue("${m.exerciseId} $ph : ${r.breaches}", r.breaches.isEmpty())
            // Les deux sauts admis comprennent un vol explicite, sans appui fictif.
            val flight = when (m.exerciseId) {
                "burpee" -> ph > 0.90f
                "box_jump" -> ph > 0.4f && ph < 0.72f
                else -> false
            }
            if (f.contacts.isEmpty()) {
                assertTrue("${m.exerciseId} $ph : absence de contact hors vol", flight)
                val floor = requireNotNull(m.motion.floorY)
                assertTrue("${m.exerciseId} $ph : pieds au-dessus du sol en vol", Side.entries.all { side ->
                    f.pose.leg(side).let { leg -> listOf(leg.heel, leg.ball, leg.toe).all { it.y < floor } }
                })
            } else assertTrue(f.contacts.isNotEmpty())
        }
        // Les postures fautives gardent os, contacts (sauf ceux que la faute rompt par définition : talons levés,
        // pieds instables) et symétrie. Une borne de plausibilité franchie est la faute elle-même : elle est dite.
        for (m in Motions3D.ALL) for (fault in m.faults) for (ph in phases) {
            val f = m.frame(ph, fault)
            val r = Invariants3.check(f.pose, f.contacts, m.mirrored)
            val tag = "${m.exerciseId} ${fault.name} $ph"
            assertTrue("$tag os ${r.boneErrorMm}", r.boneErrorMm < 0.05f)
            assertTrue("$tag contact ${r.contactErrorMm} (${f.contacts.maxByOrNull { it.errorMm }?.labelFr})", r.contactErrorMm < 1f)
            assertTrue("$tag symétrie ${r.symmetryErrorMm}", r.symmetryErrorMm < 0.5f)
            if (r.breaches.isNotEmpty()) {
                val said = FaultStudies.beyondFr(m, fault, ph)
                r.breaches.forEach { b -> assertTrue("$tag : $said", said != null && said.contains(b.range.labelFr)) }
            }
        }
    }

    @Test fun identitiesMatchTheProfileGuides() {
        assertEquals(ExerciseMotions.ALL.map { it.exerciseId }.toSet(), Motions3D.ALL.map { it.exerciseId }.toSet())
        for (m in Motions3D.ALL) {
            assertEquals(m.motion.phases, ExerciseMotions.of(m.exerciseId)!!.phases)
            assertTrue(m.settings.isNotEmpty())
            m.settings.forEach { assertTrue(it.sourceFr, it.sourceFr.isNotBlank()) }
        }
    }

    @Test fun benchGripFollowsTheGuideAndTheElbowsLandInItsRange() {
        // « En bas, avant-bras verticaux, de face comme de profil » : la prise en découle.
        val bottom = Bench3D.frame(1f).pose
        val a = bottom.arm(Side.RIGHT)
        assertEquals(0f, Angles3.fromVertical(a.elbow, a.wrist, Vec3.Z), 1f)
        assertEquals(0f, Angles3.fromVertical(a.elbow, a.wrist, Vec3.X), 1f)
        // « Coudes à 45–70° du buste, vus de dessus » : sur toute la descente où l'écartement se lit, pas seulement en bas.
        assertTrue("${Bench3D.bottomFlareDeg}", Bench3D.bottomFlareDeg in 45f..70f)
        val flares = phases.mapNotNull { ph -> Angles3.elbowFlare(Bench3D.frame(ph).pose, Side.RIGHT)?.let { ph to it } }
        assertTrue(flares.size > 20)
        // Tel qu'affiché (au degré) : là où l'écartement devient lisible, le pli côté sol le tient à 70,2°.
        flares.forEach { (ph, f) -> assertTrue("$ph : $f°", f.roundToInt() in 45..70) }
        // Le coude plie du côté du sol, jamais vers le plafond (mesuré depuis l'axe épaule–poignet).
        phases.forEach { ph -> val p = Bench3D.frame(ph).pose; val a = p.arm(Side.RIGHT)
            val u = (a.wrist - a.shoulder).normalized(); val foot = a.shoulder + u * ((a.elbow - a.shoulder) dot u)
            assertTrue("$ph", ((a.elbow - foot) dot p.front) <= 0.05f) }
        // La faute est bien hors de la plage.
        assertTrue(Angles3.elbowFlare(Bench3D.frame(1f, Fault3.ELBOWS_FLARED).pose, Side.RIGHT)!! > 85f)
        // Mains fixes sur la barre pendant toute la répétition.
        val grips = phases.map { Bench3D.frame(it).pose.arm(Side.RIGHT).wrist.z }
        assertEquals(grips.min(), grips.max(), 0.01f)
    }

    @Test fun pushUpElbowsAt45AndNeverTowardTheFloor() {
        for (ph in listOf(0.5f, 0.75f, 1f)) {
            val p = PushUp3D.frame(ph).pose
            assertEquals(45f, Angles3.elbowFlare(p, Side.RIGHT)!!, 2f)
            // Le coude sort de la ligne épaule–main vers le haut (dos), jamais vers le sol.
            Side.entries.forEach { s -> val a = p.arm(s); val mid = (a.shoulder + a.wrist) * 0.5f
                assertTrue(((a.elbow - mid) dot p.front) < 0f) }
            assertTrue(Readings3D.bodyLineMm(p) < 15f)
        }
        assertTrue(Angles3.elbowFlare(PushUp3D.frame(1f, Fault3.ELBOWS_FLARED).pose, Side.RIGHT)!! > 80f)
    }

    @Test fun squatKneesFollowTheToesAndTheFaultDoesNot() {
        for (ph in listOf(0.25f, 0.5f, 0.75f, 1f)) {
            val p = Squat3D.frame(ph).pose
            Side.entries.forEach { s -> assertTrue("$ph", Angles3.kneeTracking(p, s)!! < 1f) }
            // Pointes ouvertes de 15 à 30° (guide).
            val toeOut = Math.toDegrees(kotlin.math.atan2(p.leg(Side.RIGHT).footDir.z.toDouble(), p.leg(Side.RIGHT).footDir.x.toDouble()))
            assertTrue("$toeOut", toeOut in 15.0..30.0)
        }
        val fault = Squat3D.frame(1f, Fault3.KNEES_IN).pose
        assertTrue(Angles3.kneeTracking(fault, Side.RIGHT)!! > 12f)
        // Le genou fautif passe à l'intérieur de la pointe du pied.
        assertTrue(fault.leg(Side.RIGHT).knee.z < Squat3D.frame(1f).pose.leg(Side.RIGHT).knee.z - 20f)
    }

    @Test fun standingMeansStraightKnees() {
        // Debout (squat), verrouillage (soulevé de terre), planche (pompe) : moins de 7° de flexion.
        assertTrue(Angles3.knee(Squat3D.frame(0f).pose, Side.RIGHT) < 7f)
        assertTrue(Angles3.knee(Deadlift3D.frame(0f).pose, Side.RIGHT) < 7f)
        phases.forEach { assertTrue(Angles3.knee(PushUp3D.frame(it).pose, Side.RIGHT) < 7f) }
        // Et le profil corrigé en dit autant (constat 3D : 20°, 16° et 11° d'hyperextension avant correction).
        listOf(ExerciseMotions.of("back_squat")!!.pose(0f), ExerciseMotions.of("deadlift")!!.pose(0f)).forEach {
            assertTrue(180f - it.jointAngle(Joint.KNEE) < 7f)
        }
        // Pompe de profil : le genou plie vers le sol (l'avant du corps), jamais vers le plafond.
        val p = ExerciseMotions.of("pushup")!!.pose(0.5f)
        val line = p.ankle(Near.NEAR) - p.hip; val off = p.knee(Near.NEAR) - p.hip
        val perp = off - line * ((off.x * line.x + off.y * line.y) / (line.x * line.x + line.y * line.y))
        assertTrue(perp.x * p.trunkFront.x + perp.y * p.trunkFront.y >= 0f)
    }

    @Test fun deadliftBarRestsOnTheFloorAndTheArmsPassOutsideTheKnees() {
        val start = Deadlift3D.frame(1f)
        assertEquals(Deadlift3D.floorY!!, start.bar!!.center.y + Equipment2027.PLATE_R, 1.5f)
        for (ph in phases) {
            val p = Deadlift3D.frame(ph).pose
            assertTrue("$ph", p.arm(Side.RIGHT).wrist.z - 23f > p.leg(Side.RIGHT).knee.z + 30f)
            assertTrue(Angles3.elbow(p, Side.RIGHT) < 10f)
        }
    }

    @Test fun pullUpTopStaysWithinElbowRangeAndWideGripIsMeasured() {
        assertTrue(Angles3.elbow(PullUp3D.frame(1f).pose, Side.RIGHT) <= 140f)
        assertTrue(PullUp3D.frame(1f, Fault3.GRIP_TOO_WIDE).pose.arm(Side.RIGHT).wrist.z > PullUp3D.gripHalf * 1.3f)
        // Le corps pend aux mains : en bas, bras presque tendus.
        assertTrue(Angles3.elbow(PullUp3D.frame(0f).pose, Side.RIGHT) < 10f)
    }

    @Test fun whatThe3DMovedFromTheProfileIsMeasuredAndBounded() {
        // Développé couché : bras tendus à cette largeur, la barre ne monte pas aussi haut (≈ 5 cm).
        assertTrue(Bench3D.shiftMm(0f) in 30f..70f)
        assertEquals(0f, Bench3D.shiftMm(1f), 0.01f)
        // Tronc, bassin et tête restent ceux du profil à moins de 3 cm, partout.
        for (m in Motions3D.ALL) for (ph in phases) {
            val f = m.frame(ph); val p2 = m.motion.sagittal(ph)
            val d = (f.pose.pelvis.xy() - p2.hip).length * UNIT_MM
            assertTrue("${m.exerciseId} $ph : $d mm", d < 30f)
            assertEquals(f.bodyShiftMm, d, 0.5f)
        }
    }

    @Test fun profileViewIsExactlyThePlaneOfTheFigure() {
        val v = NamedView.PROFILE.view
        val p = Vec3(312f, -48f, 77f)
        val q = v.project(p)
        assertEquals(p.x, q.x, 1e-3f); assertEquals(p.y, q.y, 1e-3f); assertEquals(p.z, q.depth, 1e-3f)
        // De face, le côté droit de la personne est à gauche de l'écran (on lui fait face).
        val front = NamedView.FRONT.view
        assertTrue(front.project(Vec3(0f, 0f, 100f)).x < front.project(Vec3(0f, 0f, -100f)).x)
        // Dessus : l'avant-bras vertical se réduit à un point.
        val top = NamedView.TOP.view
        assertEquals(0f, (top.project(Vec3(0f, 0f, 0f)).xy() - top.project(Vec3(0f, 125f, 0f)).xy()).length, 1e-3f)
        // Orthographique : une longueur ne dépend pas de la distance.
        val v3 = NamedView.THREE_QUARTER.view
        assertEquals((v3.project(Vec3(0f, 0f, 0f)).xy() - v3.project(Vec3(0f, 100f, 0f)).xy()).length,
            (v3.project(Vec3(900f, 0f, -400f)).xy() - v3.project(Vec3(900f, 100f, -400f)).xy()).length, 1e-3f)
    }

    @Test fun orbitTurnsWithOneFingerAndLeavesVerticalScrollToThePage() {
        val o = Orbit3D()
        assertEquals(Orbit3D.Claim.ORBIT, o.claim(30f, 4f, 1))
        assertEquals(Orbit3D.Claim.PAGE_SCROLL, o.claim(4f, 30f, 1))
        assertEquals(Orbit3D.Claim.ELEVATE, o.claim(2f, 30f, 2))
        assertEquals(o, o.drag(3f, 40f, 1))
        // Pas d'auto-rotation : rien ne bouge sans geste ; au lâcher, aimantation à une vue proche.
        val near = Orbit3D(34f, 13f).release()
        assertEquals(Orbit3D.of(NamedView.THREE_QUARTER), near)
        assertEquals("Trois-quarts", near.describeFr())
        val free = Orbit3D(150f, 40f)
        assertEquals(free, free.release())
        assertTrue(free.describeFr().startsWith("Vue libre"))
        assertEquals(Orbit3D.MAX_PITCH, Orbit3D(0f, 80f).drag(0f, 100f, 2).pitchDeg, 1e-3f)
        // Transition entre vues choisies : par le plus court chemin.
        assertEquals(355f, Orbit3D.between(Orbit3D(350f, 0f), Orbit3D(10f, 0f), 0.25f).yawDeg, 3f)
    }

    @Test fun touchPicksTheJointNearestTheEyeWhenTwoOverlap() {
        val p = Squat3D.frame(0f).pose
        val v = NamedView.PROFILE.view
        val knee = v.project(p.leg(Side.RIGHT).knee)
        // De profil, les deux genoux se superposent presque : le droit (vers l'œil) l'emporte.
        assertEquals(Joint3(JointKind.KNEE, Side.RIGHT), Hit3D.joint(p, v, knee.x, knee.y, 40f))
        assertNull(Hit3D.joint(p, v, -500f, -500f, 40f))
        val front = NamedView.FRONT.view
        val left = front.project(p.leg(Side.LEFT).knee)
        assertEquals(Joint3(JointKind.KNEE, Side.LEFT), Hit3D.joint(p, front, left.x, left.y, 30f))
    }

    @Test fun readingsAreMeasuredInTheJointPlane() {
        val r = Readings3D.of(Bench3D, 1f)
        val elbow = r.first { it.key == "elbow" }
        // Le profil d'origine ne pouvait montrer que la course : la 3D donne l'angle vrai du coude écarté.
        assertEquals(Angles3.elbow(Bench3D.frame(1f).pose, Side.RIGHT), elbow.value, 0.01f)
        assertTrue(r.any { it.key == "flare" && it.bestView == NamedView.TOP })
        assertTrue(Readings3D.of(Bench3D, 0f).none { it.key == "flare" })
        assertNotNull(Readings3D.of(Squat3D, 1f).firstOrNull { it.key == "tracking" })
        for (m in Motions3D.ALL) assertTrue(m.exerciseId, Readings3D.of(m, 0.5f).isNotEmpty())
    }

    @Test fun rendererIsStableDeterministicAndDescribed() {
        val fig = Figure3D(AnatomyTheme.LIGHT)
        for (m in Motions3D.ALL) for (nv in NamedView.entries) {
            val a = fig.render(m, 0.3f, nv.view); val b = fig.render(m, 0.9f, nv.view)
            assertEquals("${m.exerciseId} ${nv.name} : cadre stable", a.viewBox, b.viewBox)
            assertTrue(a.ops.size > 30)
            assertTrue(a.descriptionFr, a.descriptionFr.contains(nv.labelFr.lowercase()))
            // Toutes les articulations sont dans le cadre, à toutes les phases.
            phases.forEach { ph -> fig.render(m, ph, nv.view).joints.values.forEach { j ->
                assertTrue("${m.exerciseId} ${nv.name} $ph", a.viewBox.contains(com.programmesport.anatomy.Point(j.x, j.y))) } }
        }
        val s1 = Rig3DPreviews.svg(fig.render(Bench3D, 0.5f, NamedView.TOP.view), 300, AnatomyTheme.LIGHT)
        val s2 = Rig3DPreviews.svg(fig.render(Bench3D, 0.5f, NamedView.TOP.view), 300, AnatomyTheme.LIGHT)
        assertEquals(s1, s2)
        val sel = fig.render(Bench3D, 1f, NamedView.THREE_QUARTER.view, Figure3D.Options(selected = Joint3(JointKind.ELBOW, Side.RIGHT)))
        assertTrue(sel.labels.single().text.endsWith("° de flexion"))
        assertTrue(fig.render(Squat3D, 1f, NamedView.FRONT.view, Figure3D.Options(fault = Fault3.KNEES_IN)).descriptionFr.contains("genoux qui rentrent"))
    }
}
