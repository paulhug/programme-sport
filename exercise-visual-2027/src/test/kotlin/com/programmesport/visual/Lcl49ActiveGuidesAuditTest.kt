package com.programmesport.visual

import com.programmesport.anatomy.DrawOp
import com.programmesport.visual.guide.Anchor
import com.programmesport.visual.guide.ExerciseGuide2027
import com.programmesport.visual.guide.FaultKind
import com.programmesport.visual.guide.Guides
import com.programmesport.visual.guide.Stage
import com.programmesport.visual.rig3d.Motions3D
import com.programmesport.visual.rig3d.Side
import kotlin.math.abs
import kotlin.math.atan2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * L-CL-49 — audit de fiabilité des guides déjà actifs (`back_squat`, `deadlift`, `pullup`).
 *
 * Les défauts d'[illustration-review-2027.json] (18 oct.) sont des éléments d'enquête, pas une
 * preuve que le rendu actuel est encore défectueux. Chaque assertion ici échouerait sur l'ancien
 * rendu trompeur et doit rester vraie après L-CL-23/24.
 *
 * Pas d'admission registres. SYNTHESIS_UNREVIEWED.
 */
class Lcl49ActiveGuidesAuditTest {
    private fun toDeg(v: Float) = Math.toDegrees(v.toDouble()).toFloat()

    private fun chin(p: Pose): Vec {
        val up = Vec.dir(p.head)
        val front = up.rot(deg(90f) * p.facing)
        return p.headPivot + front * 34f + up * 4f
    }

    private fun load(id: String): ExerciseGuide2027 = requireNotNull(Guides.of(id)) { "Guide actif absent : $id" }

    @Test
    fun threeTargetsRemainInOfficialAdmissionRegisters() {
        assertTrue(Guides.IDS.containsAll(listOf("back_squat", "deadlift", "pullup")))
        assertEquals(setOf("back_squat", "deadlift", "pullup"), Motions3D.ALL.map { it.exerciseId }.toSet().intersect(setOf("back_squat", "deadlift", "pullup")))
        assertEquals(setOf("back_squat", "deadlift", "pullup"), ExerciseMotions.ALL.map { it.exerciseId }.toSet().intersect(setOf("back_squat", "deadlift", "pullup")))
    }

    @Test
    fun backSquatBarSitsOnTrapsBelowC7WithRackAndDistinctStandDescentBottom() {
        val g = load("back_squat")
        val m = BackSquat
        // Labels produit : Debout / Descente / Bas distincts (pas « Retour = position basse »).
        assertEquals(listOf("Debout", "Descente", "Bas"), m.phases.map { it.labelFr })
        assertEquals(0f, m.phases[0].at, 0f)
        assertEquals(0.5f, m.phases[1].at, 0f)
        assertEquals(1f, m.phases[2].at, 0f)
        val stand = g.phases.filter { it.rigAt != null }.filter { it.labelFr == "Debout" }
        assertTrue("guide JSON : départ et verrouillage debout", stand.size >= 2)
        assertTrue(g.phases.any { it.stage == Stage.BOTTOM && it.labelFr == "Bas" && it.rigAt == 1f })
        assertTrue(g.phases.any { it.stage == Stage.ECCENTRIC && it.labelFr == "Descente" })

        val p0 = m.pose(0f)
        val bar = m.tracked(p0)
        val c7 = p0.neckBase
        // Historique : barre ≈ demi-tête au-dessus des épaules / sur la nuque. Actuel : sous C7.
        assertTrue("barre sous C7 (y barre ${bar.y} vs C7 ${c7.y})", bar.y > c7.y + 20f)
        fun dot(a: Vec, b: Vec) = a.x * b.x + a.y * b.y
        val axis = Vec.dir(p0.trunk)
        val rel = (bar - p0.hip).let { Vec(dot(it, axis.rot(deg(90f) * p0.facing)), dot(it, axis)) }
        assertTrue("barre le long du tronc sous C7 (${rel.y} vs ${Bones.NECK_BASE.y})", rel.y < Bones.NECK_BASE.y - 20f)
        // Contact dos : la barre est derrière l'axe du tronc (trapèzes), pas sur la nuque.
        assertTrue("barre derrière l'axe du tronc (rel.x=${rel.x})", rel.x < -50f)
        val backR = ProfileBody.TORSO.back(rel.y / Bones.TRUNK)
        assertTrue("hauteur traps sous C7, rayon dos $backR", backR > 30f)

        // Rack + sécurités dessinés (défaut historique « absents »).
        val ops = mutableListOf<DrawOp>()
        m.setting(Equipment2027.colors(com.programmesport.anatomy.AnatomyTheme.LIGHT), ops)
        m.settingTop(Equipment2027.colors(com.programmesport.anatomy.AnatomyTheme.LIGHT), ops)
        assertTrue("rack/sécurités dans setting", ops.size >= 4)

        // Disque proche translucide : alpha front = 0.5 × alpha (tête lisible).
        val front = mutableListOf<DrawOp>()
        m.equipmentFront(p0, Equipment2027.colors(com.programmesport.anatomy.AnatomyTheme.LIGHT), 1f, front)
        val alphas = front.mapNotNull { op ->
            when (op) {
                is DrawOp.FillPath -> op.alpha
                is DrawOp.StrokePath -> op.alpha
                else -> null
            }
        }
        assertTrue("disque proche atténué ($alphas)", alphas.any { it <= 0.55f })

        // Debout ≠ bas.
        val p1 = m.pose(1f)
        assertTrue(p0.hip.y < p1.hip.y - 80f)
        assertTrue(m.pose(0f).jointAngle(Joint.KNEE) > 150f)
        assertTrue(m.pose(1f).jointAngle(Joint.KNEE) in 45f..80f)

        // Charge : prescription, jamais inventée.
        assertTrue(g.equipmentFr.any { "prescription" in it.lowercase() && "jamais invent" in it.lowercase() })
        assertFalse(g.equipmentFr.any { it.matches(Regex(""".*\b\d{2,3}\s*kg\b.*charge de travail.*""", RegexOption.IGNORE_CASE)) })
    }

    @Test
    fun deadliftLabelsMatchFloorToLockoutKinematicsWithoutSquatStartOrNeckExtension() {
        val g = load("deadlift")
        val m = Deadlift
        // Motion : phase 1 = sol, 0 = verrouillage (ordre pédagogique du geste).
        assertEquals("Départ au sol", m.phases[0].labelFr)
        assertEquals(1f, m.phases[0].at, 0f)
        assertEquals("Passage des genoux", m.phases[1].labelFr)
        assertEquals(0.5f, m.phases[1].at, 0f)
        assertEquals("Verrouillage", m.phases[2].labelFr)
        assertEquals(0f, m.phases[2].at, 0f)

        // Guide JSON : START au sol (rigAt 1), LOCKOUT debout (rigAt 0) — pas d'inversion Départ/Retour.
        val start = g.phases.single { it.stage == Stage.START }
        val lock = g.phases.single { it.stage == Stage.LOCKOUT }
        assertEquals(1f, start.rigAt!!, 0f)
        assertEquals(0f, lock.rigAt!!, 0f)
        assertTrue(start.labelFr.contains("sol", ignoreCase = true))
        assertTrue(lock.labelFr.contains("Verrouillage", ignoreCase = true) || lock.labelFr.contains("Debout", ignoreCase = true))

        val floor = m.pose(1f)
        val mid = m.pose(0.5f)
        val top = m.pose(0f)
        val barFloor = m.tracked(floor)
        val barMid = m.tracked(mid)

        // Sol ≠ verrouillage.
        assertTrue("hanches plus hautes au sol que genoux? non: hip.y ${floor.hip.y} knee ${floor.knee(Near.NEAR).y}", floor.hip.y < floor.knee(Near.NEAR).y)
        assertTrue("hanches nettement au-dessus des genoux (pas squat)", floor.knee(Near.NEAR).y - floor.hip.y > 40f)
        assertTrue(top.jointAngle(Joint.HIP) > 165f)
        assertTrue(floor.jointAngle(Joint.HIP) in 35f..85f)

        // Genou derrière / à la barre au passage (pas nettement devant ≈ squat).
        assertTrue("genou-barre x ${mid.knee(Near.NEAR).x - barMid.x}", mid.knee(Near.NEAR).x <= barMid.x + 12f)
        val shin = (mid.knee(Near.NEAR) - mid.ankle(Near.NEAR)).let { toDeg(atan2(it.x, -it.y)) }
        assertTrue("tibia quasi vertical ($shin°)", abs(shin) < 22f)

        // Disques au sol au départ.
        assertEquals(930f, barFloor.y + Equipment2027.PLATE_R, 1.5f)

        // Cou : tête dans l'axe du dos (pas d'extension marquée).
        val neckFromTrunk = toDeg(floor.neck - floor.trunk)
        assertTrue("cou/tronc au sol $neckFromTrunk°", abs(neckFromTrunk) < 12f)
        val headFromTrunk = toDeg(floor.head - floor.trunk)
        assertTrue("tête/tronc au sol $headFromTrunk°", abs(headFromTrunk) < 18f)

        // Lecture 3D : marques dans l'ordre pédagogique.
        val course = com.programmesport.visual.rig3d.Readings3D.course(Motions3D.of("deadlift")!!, "knee")!!
        assertEquals(listOf(0f to "Départ au sol", 0.5f to "Passage des genoux", 1f to "Verrouillage"), course.marks)

        assertTrue(g.equipmentFr.any { "prescription" in it.lowercase() && "jamais invent" in it.lowercase() })
    }

    @Test
    fun pullupHangChinAboveWithoutNeckHyperextensionOrSupinatedElbows() {
        val g = load("pullup")
        val m = PullUp
        assertEquals(listOf("Suspension", "Tirage", "Menton au-dessus"), m.phases.map { it.labelFr })
        assertEquals(null, m.floorY)

        val hang = m.pose(0f)
        val top = m.pose(1f)
        val bar = m.landmark(Anchor.BAR, hang, 0f)!!

        // Suspension réelle : poignets à la barre, pas d'appui sol.
        assertTrue((hang.wrist(Near.NEAR) - bar).length < 25f)
        Near.entries.forEach { s -> assertTrue(hang.ankle(s).y > bar.y + 200f) }

        // Menton au-dessus sans hyperextension du cou.
        val chinTop = chin(top)
        assertTrue("menton au-dessus (chin.y ${chinTop.y} bar ${bar.y})", chinTop.y < bar.y - 5f)
        val neckTop = toDeg(top.neck - top.trunk)
        val headTop = toDeg(top.head - top.trunk)
        assertTrue("cou neutre en haut ($neckTop°)", abs(neckTop) < 12f)
        assertTrue("tête neutre en haut ($headTop°)", abs(headTop) < 18f)
        // Contraste : la faute HEAD_FORWARD_CHIN tend le cou (défaut historique).
        val fault = m.faultPose(FaultKind.HEAD_FORWARD_CHIN, 1f)!!
        assertTrue("faute cou plus étendu", abs(toDeg(fault.neck - fault.trunk)) > abs(neckTop) + 15f)

        // Coudes : en haut, sous l'épaule et vers le bas/côtés (pronation), pas un curl supiné.
        // En profil, l'épaule est derrière la barre : un coude « devant » l'épaule en x est normal ; on juge en 3D.
        val m3 = Motions3D.of("pullup")!!
        val f3 = m3.frame(1f).pose
        val elbow = f3.arm(Side.RIGHT).elbow
        val shoulder = f3.arm(Side.RIGHT).shoulder
        val wrist = f3.arm(Side.RIGHT).wrist
        assertTrue("3D coude sous l'épaule", elbow.y > shoulder.y + 20f)
        assertTrue("3D coude à l'extérieur de la main (prise large pronation)", abs(elbow.z) + 5f >= abs(wrist.z))
        // Au tirage/haut : l'épaule monte vers la barre ; le coude reste bas sous l'épaule (pas un curl menton).
        assertTrue("épaule plus haute en haut", top.shoulder.y < hang.shoulder.y - 150f)
        assertTrue("coude sous l'épaule en haut (profil)", top.elbow(Near.NEAR).y > top.shoulder.y + 40f)

        // Poids du corps ; lest seulement si prescrit.
        assertTrue(g.equipmentFr.any { it.contains("Poids du corps", ignoreCase = true) })
        assertTrue(g.equipmentFr.any { "lest" in it.lowercase() && "prescrit" in it.lowercase() })
        assertTrue(g.cues.any { it.id == "cue-chin" && it.detailFr.contains("sans tendre le cou") })
    }

    @Test
    fun historicalReviewMarksThemAsCorrectedInLcl23Lcl24() {
        val review = IllustrationReview2027.register.entries
        listOf("back_squat", "deadlift", "pullup").forEach { id ->
            val e = requireNotNull(review[id]) { "entrée revue absente : $id" }
            assertEquals(IllustrationShow.GUIDE, e.show)
            assertTrue(e.reasonFr, "L-CL-23" in e.reasonFr && "L-CL-24" in e.reasonFr)
            assertTrue("issuesFr historiques conservées comme enquête (${e.issuesFr.size})", e.issuesFr.isNotEmpty())
        }
    }
}
