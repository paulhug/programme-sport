package com.programmesport.visual

import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.visual.guide.ExerciseGuide2027
import com.programmesport.visual.guide.GuideRig
import com.programmesport.visual.guide.Guides
import com.programmesport.visual.rig3d.Motions3D
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * L-CL-37 (correction) : motions candidates + contrôles sol/matériel/cues/fautes + parité Motions3D.CANDIDATES.
 * Deux guides reçus (row/RDL), six candidats isolés, deux machines bloquées.
 */
class Lcl37GuideMotionsTest {
    private val anatomy by lazy { AnatomyV2.default }
    private val visual by lazy { ExerciseVisual2027(anatomy.taxonomy, anatomy.exercises) }
    private val phases = (0..10).map { it / 10f }

    private fun loadGuide(id: String): ExerciseGuide2027 {
        val text = requireNotNull(javaClass.getResourceAsStream("/guides/$id.json")) { "Guide absent : $id" }
            .use { it.readBytes().toString(Charsets.UTF_8) }
        return ExerciseGuide2027.parse(text)
    }

    @Test
    fun candidatesAreRegisteredAndBlockedAreDocumented() {
        assertEquals(
            listOf(
                "reverse_lunge", "strict_press", "hip_thrust",
                "front_plank", "dips", "goblet_squat",
                "leg_press", "lat_pulldown",
                "dead_hang", "farmer",
                "bulgarian_split", "db_step_up",
                "burpee", "box_jump", "bear_crawl", "hanging_knee",
                "sled_push", "sled_pull",
                // Lot L-CL-48 : trois exercices sans guide, choisis par fréquence dans les modèles de séances.
                "squat", "scap_pull", "walk",
                // Lot L-CL-49 : cinq exercices sans guide, choisis par fréquence puis par ordre alphabétique.
                "calf", "diamond_pushup",
                // Lot L-CL-50 : lot 5 (reprise de bird_dog ; nouveaux bar_curl, biceps_curl, box_squat, front_raise).
                "bar_curl", "biceps_curl", "box_squat", "front_raise", "hip_hinge",
        // Reprises du lot 5 : bird_dog et db_lunge, corrigees sur le moteur 3D.
        "bird_dog", "db_lunge",
        // Lot L-CL-51 : trois nouveaux exercices sans guide.
        "db_press", "good_morning", "triceps_pushdown",
        // Lot L-CL-52 : lot 7, cinq mobilités sans guide.
        "ankle", "breathing", "wall_slide", "leg_swing", "cat_cow",
        // Lot L-CL-53 : lot 8, cinq exercices sans guide.
        "hip_stretch", "dead_bug", "bridge", "sit_stand", "kb_swing",
        // Lot L-CL-54 : lot 9, cinq exercices sans guide.
        "arch_hold", "broad_jump", "burpee_step", "chest_bar", "crunch",
        // Lot L-CL-55 : lot 10, cinq exercices au sol sans guide.
        "hollow_hold", "hollow_rock", "reverse_crunch", "single_bridge", "scap_pushup",
        // Lot L-CL-56 : lot 11, cinq exercices sans guide.
        "db_bench", "hollow_tuck", "mountain_climber", "calf_seated", "db_row",
        // Lot L-CL-57 : lot 12, cinq exercices sans guide.
        "knee_pushup", "arm_circle", "pullover", "double_calf", "knee_march",
        // Lot L-CL-58 : lot 13, cinq exercices sans guide.
        "incline_pushup", "couch_stretch", "shoulder_tap", "front_squat", "step_up",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-58 : lot 13, cinq exercices sans guide.
        "incline_pushup", "couch_stretch", "shoulder_tap", "front_squat", "step_up",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-58 : lot 13, cinq exercices sans guide.
        "incline_pushup", "couch_stretch", "shoulder_tap", "front_squat", "step_up",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-57 : lot 12, cinq exercices sans guide.
        "knee_pushup", "arm_circle", "pullover", "double_calf", "knee_march",
        // Lot L-CL-58 : lot 13, cinq exercices sans guide.
        "incline_pushup", "couch_stretch", "shoulder_tap", "front_squat", "step_up",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-58 : lot 13, cinq exercices sans guide.
        "incline_pushup", "couch_stretch", "shoulder_tap", "front_squat", "step_up",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-58 : lot 13, cinq exercices sans guide.
        "incline_pushup", "couch_stretch", "shoulder_tap", "front_squat", "step_up",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-57 : lot 12, cinq exercices sans guide.
        "knee_pushup", "arm_circle", "pullover", "double_calf", "knee_march",
        // Lot L-CL-58 : lot 13, cinq exercices sans guide.
        "incline_pushup", "couch_stretch", "shoulder_tap", "front_squat", "step_up",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-58 : lot 13, cinq exercices sans guide.
        "incline_pushup", "couch_stretch", "shoulder_tap", "front_squat", "step_up",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-58 : lot 13, cinq exercices sans guide.
        "incline_pushup", "couch_stretch", "shoulder_tap", "front_squat", "step_up",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-59 : lot 14, cinq exercices sans guide.
        "pike_pushup", "sumo_squat", "single_rdl", "triceps_kickback", "chinup",
        // Lot L-CL-60 : lot 15, cinq exercices sans guide.
        "split_squat", "kb_deadlift", "situp", "neutral_pullup", "l_sit",
        // Lot L-CL-61 : lot 16, le gainage latéral (modèle 3D dédié).
        "side_plank",
            ).filterNot { it in receivedLcl46 },
            ExerciseMotions.CANDIDATE_IDS,
        )
        assertEquals(emptyList<String>(), ExerciseMotions.CANDIDATE_BLOCKED_IDS)
        ExerciseMotions.CANDIDATE_IDS.forEach { id ->
            assertNotNull(id, ExerciseMotions.ofCandidate(id))
            assertNull(id, ExerciseMotions.of(id))
            assertNull(id, Guides.of(id))
            assertNull(id, GuideThumbnails.scene(visual, id, AnatomyTheme.LIGHT))
            assertTrue(id, id !in ExerciseMotions.ALL.map { it.exerciseId })
            assertNotNull(id, GuideThumbnails.CANDIDATE_CHOICES[id])
            assertNotNull(id, Motions3D.ofCandidate(id))
            assertTrue(id, id !in Motions3D.ALL.map { it.exerciseId })
        }
        assertEquals(ExerciseMotions.CANDIDATE_IDS.toSet(), Motions3D.CANDIDATES.map { it.exerciseId }.toSet())
        ExerciseMotions.CANDIDATE_BLOCKED_IDS.forEach { id ->
            assertNull(id, ExerciseMotions.ofCandidate(id))
            assertFalse(id, GuideThumbnails.CANDIDATE_CHOICES.containsKey(id))
        }
        assertEquals(
            setOf("bench", "back_squat", "deadlift", "pullup", "pushup", "bar_row", "bar_rdl") + receivedLcl46,
            GuideThumbnails.CHOICES.keys,
        )
        assertEquals(Guides.IDS.toSet(), GuideThumbnails.CHOICES.keys)
    }

    @Test
    fun candidateFeetOrHandsStayPlantedWhereRequired() {
        fun fixed(m: ExerciseMotion, f: (Pose) -> Vec, what: String) {
            val first = f(m.pose(0f))
            phases.forEach { p ->
                val v = f(m.pose(p))
                assertTrue("${m.exerciseId} : $what bouge (${v - first})", (v - first).length < 2.5f)
            }
        }
        fixed(ReverseLunge, { it.ankle(Near.NEAR) }, "pied avant")
        fixed(BarRow, { it.ankle(Near.NEAR) }, "pieds")
        fixed(StrictPress, { it.ankle(Near.NEAR) }, "pieds")
        fixed(BarRdl, { it.ankle(Near.NEAR) }, "pieds")
        fixed(GobletSquat, { it.ankle(Near.NEAR) }, "pieds")
        fixed(HipThrust, { it.ankle(Near.NEAR) }, "pieds")
        fixed(LatPulldown, { it.ankle(Near.NEAR) }, "pieds")
        fixed(Dips, { it.wrist(Near.NEAR) }, "mains sur barres")
        fixed(FrontPlank, { it.wrist(Near.NEAR) }, "avant-bras")
        val h0 = FrontPlank.pose(0f).hip
        phases.forEach { p ->
            assertTrue("front_plank isométrique", (FrontPlank.pose(p).hip - h0).length < 1.5f)
        }
        assertNotNull(FrontPlank.setupPose())
    }

    @Test
    fun candidateBonesNeverLengthen() {
        ExerciseMotions.CANDIDATES.forEach { m ->
            phases.forEach { p ->
                val pose = m.pose(p)
                Near.entries.forEach { s ->
                    listOf(
                        (pose.knee(s) - pose.hipOf(s)).length to Bones.THIGH,
                        (pose.ankle(s) - pose.knee(s)).length to Bones.SHANK,
                        (pose.elbow(s) - pose.shoulderOf(s)).length to Bones.UPPER_ARM,
                        (pose.wrist(s) - pose.elbow(s)).length to Bones.FOREARM,
                    ).forEach { (len, bone) ->
                        assertTrue(
                            "${m.exerciseId} $p $len > $bone",
                            len <= bone + 0.8f && len >= bone * 0.15f,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun candidateThumbnailsAndRendersBothThemes() {
        ExerciseMotions.CANDIDATES.forEach { m ->
            val choice = GuideThumbnails.CANDIDATE_CHOICES.getValue(m.exerciseId)
            assertTrue(m.exerciseId, choice.phase in m.phases.map { it.at })
            assertEquals(m.exerciseId, choice.phaseFr, m.phases.first { it.at == choice.phase }.labelFr)
            for (theme in AnatomyTheme.entries) {
                val scene = visual.render(m, theme)
                assertTrue(m.exerciseId, scene.ops.isNotEmpty())
                assertTrue(m.exerciseId, "non relue" in scene.contentDescriptionFr || scene.synthetic)
                val thumb = GuideThumbnails.candidateScene(visual, m.exerciseId, theme)
                assertNotNull(m.exerciseId, thumb)
                assertTrue(m.exerciseId, thumb!!.labels.isEmpty())
                assertEquals(m.exerciseId, thumb.viewBox.width, thumb.viewBox.height, 0.01f)
            }
        }
    }

    /** Genoux, hanches, mains, bassin et chevilles jamais sous le sol (pas seulement les chevilles). */
    @Test
    fun jointsStayAboveFloor() {
        val margin = 8f
        ExerciseMotions.CANDIDATES.filter { it.floorY != null }.forEach { m ->
            val floor = m.floorY!!
            phases.forEach { p ->
                val pose = m.pose(p)
                fun above(label: String, y: Float) =
                    assertTrue("${m.exerciseId} $p $label y=$y ≥ floor=$floor", y < floor - margin)
                Near.entries.forEach { s ->
                    above("ankle-$s", pose.ankle(s).y)
                    above("knee-$s", pose.knee(s).y)
                    above("wrist-$s", pose.wrist(s).y)
                    above("hip-$s", pose.hipOf(s).y)
                }
                above("hip", pose.hip.y)
                above("shoulder", pose.shoulder.y)
            }
        }
        // Fente : genou arrière proche du sol mais jamais au-dessous (régression +8 px).
        phases.forEach { p ->
            val pose = ReverseLunge.pose(p)
            assertTrue("reverse_lunge genou FAR $p", pose.knee(Near.FAR).y < ReverseLunge.floorY!! - margin)
        }
    }

    /** Contact réel avec le matériel (tolérance en unités de dessin). */
    @Test
    fun equipmentContactsHold() {
        fun near(a: Vec, b: Vec, tol: Float, tag: String) =
            assertTrue("$tag dist=${(a - b).length}", (a - b).length <= tol)
        phases.forEach { p ->
            near(BarRow.pose(p).wrist(Near.NEAR), BarRow.tracked(BarRow.pose(p)) + Vec(0f, 18f), 1.5f, "bar_row $p")
            near(StrictPress.pose(p).wrist(Near.NEAR), StrictPress.tracked(StrictPress.pose(p)) + Vec(0f, 18f), 1.5f, "strict_press $p")
            near(BarRdl.pose(p).wrist(Near.NEAR), BarRdl.tracked(BarRdl.pose(p)) - Vec(0f, 18f), 1.5f, "bar_rdl $p")
            // Hip thrust : barre au bassin (pad), mains proches ; épaules près du banc.
            val ht = HipThrust.pose(p)
            val bar = HipThrust.landmark(com.programmesport.visual.guide.Anchor.BAR, ht, p)!!
            val bench = HipThrust.landmark(com.programmesport.visual.guide.Anchor.BENCH, ht, p)!!
            near(ht.wrist(Near.NEAR), bar, 25f, "hip_thrust mains-barre $p")
            assertTrue("hip_thrust épaules-banc $p", abs(ht.shoulder.y - bench.y) < 40f)
            // Dips : poignets ancrés sur la barre (landmark fixe).
            val grip = Dips.landmark(com.programmesport.visual.guide.Anchor.BAR, Dips.pose(p), p)!!
            near(Dips.pose(p).wrist(Near.NEAR), grip + Vec(0f, 18f), 2f, "dips $p")
            // Goblet : kettlebell sous les mains (KB_REACH).
            val gs = GobletSquat.pose(p)
            val kb = GobletSquat.tracked(gs)
            assertTrue("goblet $p", abs(kb.y - gs.wrist(Near.NEAR).y) in 50f..120f)
            assertTrue("goblet x $p", abs(kb.x - gs.wrist(Near.NEAR).x) < 30f)
            // Lat pulldown : poignets sur la barre (landmark).
            val lp = LatPulldown.pose(p)
            near(lp.wrist(Near.NEAR), LatPulldown.tracked(lp) + Vec(0f, 18f), 1.5f, "lat_pulldown $p")
        }
    }

    /** Même contrôle que les guides admis, sur les JSON candidats (hors Guides.IDS). */
    @Test
    fun candidateDrawingObeysItsOwnCues() {
        ExerciseMotions.CANDIDATE_IDS.forEach { id ->
            val g = loadGuide(id)
            val motion = requireNotNull(ExerciseMotions.ofCandidate(id))
            val audit = GuideRig.audit(g, motion)
            assertTrue("$id : au moins trois consignes mesurées (got ${audit.size})", audit.size >= 3)
            audit.forEach { (cue, m) ->
                assertNotNull("${cue.id} : repère introuvable", m)
                assertTrue(
                    "${cue.id} « ${cue.shortFr} » : %.1f hors de %.0f…%.0f".format(m!!.value, m.check.min, m.check.max),
                    m.ok,
                )
            }
        }
    }

    @Test
    fun candidateDeclaredFaultsAreDrawableAndDiffer() {
        ExerciseMotions.CANDIDATE_IDS.forEach { id ->
            val g = loadGuide(id)
            val motion = requireNotNull(ExerciseMotions.ofCandidate(id))
            val drawable = g.errors.filter { it.fault != null }
            assertTrue("$id : au moins une faute dessinable", drawable.isNotEmpty())
            // Isométrique (front_plank) : pas de ECCENTRIC/CONCENTRIC → pas de RepTimeline.
            val tl = runCatching { com.programmesport.visual.explorer.RepTimeline.of(g) }.getOrNull()
            drawable.forEach { e ->
                val f = e.fault!!
                val phase = if (tl != null) {
                    tl.at(requireNotNull(tl.momentOf(e.stages, e.moment)) { "${e.id} étape" }).rigPhase
                } else {
                    g.phases.firstOrNull { it.rigAt != null && it.stage.name == "TOP_PAUSE" }?.rigAt
                        ?: motion.phases.first { it.at >= 0.4f }.at
                }
                val wrongPose = motion.faultPose(f, phase)
                assertNotNull("$id : faute $f non dessinable", wrongPose)
                val wrong = wrongPose!!
                val right = motion.pose(phase)
                val moved = listOf(
                    wrong.hip - right.hip, wrong.headPivot - right.headPivot,
                    wrong.wrist(Near.NEAR) - right.wrist(Near.NEAR),
                    wrong.ankle(Near.NEAR) - right.ankle(Near.NEAR),
                ).maxOf { it.length }
                assertTrue("$id : faute $f trop discrète ($moved)", moved > 12f)
            }
        }
    }

    @Test
    fun candidateMotion3DFramesKeepBonesAndContacts() {
        val sample = listOf(0f, 0.5f, 1f)
        listOf(com.programmesport.visual.rig3d.BarRow3D, com.programmesport.visual.rig3d.BarRdl3D).forEach { m ->
            sample.forEach { ph ->
                val f = m.frame(ph)
                val r = com.programmesport.visual.rig3d.Invariants3.check(f.pose, f.contacts)
                assertTrue("${m.exerciseId} $ph os ${r.boneErrorMm}", r.boneErrorMm < 0.05f)
                assertTrue("${m.exerciseId} $ph contact ${r.contactErrorMm}", r.contactErrorMm < 1.5f)
                assertTrue("${m.exerciseId} $ph sym ${r.symmetryErrorMm}", r.symmetryErrorMm < 0.5f)
                assertTrue("${m.exerciseId} $ph ${r.breaches}", r.breaches.isEmpty())
                assertTrue(f.contacts.isNotEmpty())
            }
        }
        // Les non fidèles existent mais ne sont pas soumis au même seuil d'admission.
        Motions3D.CANDIDATE_UNFAITHFUL_3D_IDS.forEach { id ->
            assertNotNull(Motions3D.ofCandidate(id))
        }
    }
}
