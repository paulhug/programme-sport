package com.programmesport.visual

import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.HighlightRole
import com.programmesport.anatomy.MuscleRole
import com.programmesport.anatomy.Point
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseVisualsTest {
    private val anatomy get() = A
    private val visual get() = V

    companion object {
        private val A by lazy { AnatomyV2.default }
        private val V by lazy { ExerciseVisual2027(A.taxonomy, A.exercises) }
        private val PHASES = (0..20).map { it / 20f }
    }

    private fun near(a: Float, b: Float, tol: Float = 0.6f) = abs(a - b) <= tol

    /**
     * Le profil est la projection du gréement 3D (§12.6) : un segment dessiné n'est jamais plus long que
     * son os, seulement raccourci par la perspective quand il sort du plan ; le membre proche est
     * exactement la projection du côté droit du gréement.
     */
    @Test
    fun boneLengthsNeverChangeOnlyForeshortenWithinBounds() {
        ExerciseMotions.ALL.forEach { m ->
            val m3 = com.programmesport.visual.rig3d.Motions3D.of(m.exerciseId)!!
            PHASES.forEach { p ->
                val pose = m.pose(p)
                Near.entries.forEach { s ->
                    listOf(Triple("cuisse", (pose.knee(s) - pose.hipOf(s)).length, Bones.THIGH),
                        Triple("jambe", (pose.ankle(s) - pose.knee(s)).length, Bones.SHANK),
                        Triple("bras", (pose.elbow(s) - pose.shoulderOf(s)).length, Bones.UPPER_ARM),
                        Triple("avant-bras", (pose.wrist(s) - pose.elbow(s)).length, Bones.FOREARM)).forEach { (what, len, bone) ->
                        assertTrue("${m.exerciseId} $p $what $len : raccourci perspectif seulement", len <= bone + 0.6f && len >= bone * 0.15f)
                    }
                }
                // Le membre lointain est décalé EN BLOC (L-CL-24) : il plie comme le côté gauche du gréement, jamais plus
                // (décaler la seule extrémité pliait de 15 à 27° un genou ou un coude tendu).
                val p3 = m3.frame(p).pose
                val (dl, ds) = pose.knee(Near.FAR) - pose.hipOf(Near.FAR) to pose.ankle(Near.FAR) - pose.knee(Near.FAR)
                val farKnee = Math.toDegrees(kotlin.math.acos(((dl.x * ds.x + dl.y * ds.y) / (dl.length * ds.length)).coerceIn(-1f, 1f).toDouble())).toFloat()
                val leftKnee = com.programmesport.visual.rig3d.Angles3.knee(p3, com.programmesport.visual.rig3d.Side.LEFT)
                assertTrue("${m.exerciseId} $p genou lointain $farKnee° pour $leftKnee° dans le gréement", farKnee <= leftKnee + 1f)
                val r = p3.let { it.leg(com.programmesport.visual.rig3d.Side.RIGHT) to it.arm(com.programmesport.visual.rig3d.Side.RIGHT) }
                assertTrue("${m.exerciseId} $p genou", (pose.knee(Near.NEAR) - r.first.knee.xy()).length < 0.6f)
                assertTrue("${m.exerciseId} $p cheville", (pose.ankle(Near.NEAR) - r.first.ankle.xy()).length < 0.6f)
                assertTrue("${m.exerciseId} $p coude", (pose.elbow(Near.NEAR) - r.second.elbow.xy()).length < 0.6f)
                assertTrue("${m.exerciseId} $p poignet", (pose.wrist(Near.NEAR) - r.second.wrist.xy()).length < 0.6f)
            }
        }
    }

    @Test
    fun realConstraintsHoldAtEveryInstant() {
        fun fixed(m: ExerciseMotion, f: (Pose) -> Vec, what: String) {
            val first = f(m.pose(0f))
            PHASES.forEach { p -> val v = f(m.pose(p)); assertTrue("${m.exerciseId} : $what bouge (${v - first})", (v - first).length < 1.5f) }
        }
        fixed(BackSquat, { it.ankle(Near.NEAR) }, "pied")
        fixed(Deadlift, { it.ankle(Near.NEAR) }, "pied")
        fixed(BenchPress, { it.ankle(Near.NEAR) }, "pied")
        fixed(PushUp, { it.ankle(Near.NEAR) }, "appui des pieds")
        fixed(PushUp, { it.wrist(Near.NEAR) }, "mains au sol")
        fixed(PullUp, { it.wrist(Near.NEAR) }, "mains à la barre")
        // Barre au-dessus du milieu du pied, trajectoire verticale (squat, soulevé de terre).
        listOf(BackSquat, Deadlift).forEach { m ->
            val xs = PHASES.map { m.tracked(m.pose(it)).x }
            assertTrue("${m.exerciseId} : barre ${xs.min()}…${xs.max()}", xs.max() - xs.min() < 2f)
        }
        // Rien ne passe sous le sol ; au départ du soulevé de terre, les disques touchent le sol.
        ExerciseMotions.ALL.filter { it.floorY != null }.forEach { m ->
            PHASES.forEach { p -> Near.entries.forEach { s -> assertTrue(m.exerciseId, m.pose(p).ankle(s).y < m.floorY!! - 40f) } }
        }
        assertEquals(930f, Deadlift.tracked(Deadlift.pose(1f)).y + Equipment2027.PLATE_R, 1.5f)
    }

    @Test
    fun anglesArePlausibleAndKneesBendForward() {
        val squatBottom = BackSquat.pose(1f)
        assertTrue("genou en bas de squat ${squatBottom.jointAngle(Joint.KNEE)}", squatBottom.jointAngle(Joint.KNEE) in 45f..80f)
        assertTrue(BackSquat.pose(0f).jointAngle(Joint.KNEE) > 150f)
        assertTrue("pli de hanche sous le genou", squatBottom.hip.y >= squatBottom.knee(Near.NEAR).y - 5f)
        val dl = Deadlift.pose(1f)
        assertTrue("hanche au départ ${dl.jointAngle(Joint.HIP)}", dl.jointAngle(Joint.HIP) in 35f..85f)
        assertTrue("hanches au-dessus des genoux", dl.hip.y < dl.knee(Near.NEAR).y)
        assertTrue(Deadlift.pose(0f).jointAngle(Joint.HIP) > 165f)
        listOf(BackSquat.pose(0.6f), dl).forEach { p -> assertTrue("genou en avant", p.knee(Near.NEAR).x > p.hip.x) }
        // Pompe : corps gainé, hanche sur la droite cheville → épaule.
        PHASES.map { PushUp.pose(it) }.forEach { p ->
            val a = p.ankle(Near.NEAR); val s = p.shoulder; val h = p.hip
            val d = abs((s.x - a.x) * (a.y - h.y) - (a.x - h.x) * (s.y - a.y)) / (s - a).length
            assertTrue("hanche à $d du gainage", d < 3f)
        }
        // Développé couché : coude sous la barre en bas, bras tendus en haut.
        val bottom = BenchPress.pose(1f)
        assertTrue(bottom.elbow(Near.NEAR).y > bottom.wrist(Near.NEAR).y)
        assertTrue(BenchPress.pose(0f).jointAngle(Joint.ELBOW) > 150f)
    }

    @Test
    fun legendFollowsTheAnatomyCatalogAndSaysWhatIsNotVisible() {
        ExerciseMotions.ALL.forEach { m ->
            val scene = visual.render(m, AnatomyTheme.DARK)
            val ea = anatomy.exercises[m.exerciseId]!!
            val expected = MuscleRole.entries.filter { r -> ea.muscles.containsValue(r) }.size
            assertEquals(m.exerciseId, expected, scene.legend.size)
            assertEquals(HighlightRole.PRIMARY, scene.legend.first().first)
            assertTrue(scene.contentDescriptionFr, "non relue" in scene.contentDescriptionFr && m.nameFr in scene.contentDescriptionFr)
            assertTrue(scene.synthetic)
            assertTrue("halo d'un muscle principal", scene.ops.any { it is DrawOp.Glow })
            assertTrue("trajectoire", scene.ops.any { it is DrawOp.StrokePath && it.dash != null })
            assertTrue("amplitude", scene.labels.any { it.emphasis && ("°" in it.text || "cm" in it.text) })
        }
        // Les rhomboïdes (profonds) travaillent à la traction : dits « non visibles », jamais dessinés de profil.
        assertTrue("Rhomboïdes" in visual.render(PullUp, AnatomyTheme.LIGHT).notVisibleFr)
    }

    @Test
    fun outOfPlaneJointsShowTravelNotAMisleadingAngle() {
        listOf(BenchPress, PullUp, PushUp).forEach { m ->
            assertEquals(AmplitudeKind.TRAVEL, m.amplitudeKind)
            val label = visual.render(m, AnatomyTheme.LIGHT).labels.first { it.emphasis }.text
            val cm = label.filter { it.isDigit() }.toInt()
            assertTrue("${m.exerciseId} : $label", cm in 20..70)
        }
    }

    @Test
    fun verticalMovementIsShownSideBySideWithoutCroppingOrOverlaps() {
        val hero = visual.render(PullUp, AnatomyTheme.LIGHT)
        val dx = PullUp.sideBySideDx!!
        val vb = hero.viewBox
        // Les deux barres, les deux têtes et les deux paires de pieds sont dans le cadre (rien de coupé).
        listOf(0f to dx, 1f to 0f).forEach { (ph, shift) ->
            val p = PullUp.pose(ph)
            val pts = listOf(p.wrist(Near.NEAR) - Vec(0f, 30f), p.headPivot + Vec.dir(p.head) * 108f) +
                Near.entries.map { p.ankle(it) + Vec.dir(p.foot.getValue(it)) * 110f }
            pts.forEach { q -> assertTrue("phase $ph : $q hors du cadre $vb", vb.contains(Point(q.x + shift, q.y))) }
        }
        // Départ montré plein à côté, jamais en fantôme superposé à la fin.
        assertTrue(hero.ops.none { it is DrawOp.FillPath && abs(it.alpha - 0.34f) < 1e-3f })
        assertTrue(hero.labels.any { it.text == "Suspension" && it.centered } && hero.labels.any { it.text == "Menton au-dessus" && it.centered })
        // Étapes : une seule barre, cadre commun aux phases, pas de diptyque.
        visual.steps(PullUp, AnatomyTheme.LIGHT).forEach { (_, s) -> assertTrue(s.viewBox.width < vb.width) }
        // Aucun libellé secondaire ne chevauche un autre libellé (boîtes estimées comme à l'écran).
        ExerciseMotions.ALL.forEach { m ->
            val scene = visual.render(m, AnatomyTheme.LIGHT)
            val k = scene.viewBox.width / 1000f
            fun box(l: SceneLabel): FloatArray {
                val size = (if (l.emphasis) 22f else 14f) * k
                val w = l.text.length * size * 0.55f
                val x0 = when { l.anchorEnd -> l.at.x - w; l.centered -> l.at.x - w / 2; else -> l.at.x }
                return floatArrayOf(x0, l.at.y - size, x0 + w, l.at.y + size * 0.3f)
            }
            scene.labels.filter { it.movable }.forEach { a ->
                scene.labels.filter { it !== a }.forEach { b ->
                    val p = box(a); val q = box(b)
                    assertFalse("${m.exerciseId} : « ${a.text} » sur « ${b.text} »", p[0] < q[2] && q[0] < p[2] && p[1] < q[3] && q[1] < p[3])
                }
            }
        }
    }

    @Test
    fun optionsReducedMotionAndDeterminism() {
        val plain = visual.render(BackSquat, AnatomyTheme.LIGHT, VisualOptions(ghostPhases = emptyList(), trajectory = false, amplitude = false, joints = false, muscles = false, fibers = false))
        assertTrue(plain.ops.none { it is DrawOp.Glow })
        assertTrue(plain.labels.isEmpty())
        // Réduction des animations : l'image fixe complète remplace l'animation, rien d'autre n'est requis.
        val still = visual.render(BackSquat, AnatomyTheme.LIGHT)
        val frames = visual.frames(BackSquat, AnatomyTheme.LIGHT, 12)
        assertEquals(12, frames.size)
        assertTrue(frames.all { it.labels.isEmpty() })
        val a = VisualPreviews.svg(still, 800, AnatomyTheme.LIGHT)
        val b = VisualPreviews.svg(visual.render(BackSquat, AnatomyTheme.LIGHT), 800, AnatomyTheme.LIGHT)
        assertEquals("déterministe", a, b)
        listOf("<script", "href", "<image", "@import").forEach { assertFalse(it, it in a) }
        assertTrue("${a.length} octets", a.length < 600_000)
    }
}
