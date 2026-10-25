package com.programmesport.visual

import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * L-CL-37 : motions candidates pour les 10 guides L-CL-35.
 * N'ajoute rien à [guide.Guides.IDS] ni à [ExerciseMotions.ALL] (parité Motions3D).
 */
class Lcl37GuideMotionsTest {
    private val anatomy by lazy { AnatomyV2.default }
    private val visual by lazy { ExerciseVisual2027(anatomy.taxonomy, anatomy.exercises) }
    private val phases = (0..10).map { it / 10f }

    @Test
    fun candidatesAreRegisteredAndBlockedAreDocumented() {
        assertEquals(
            listOf(
                "reverse_lunge", "bar_row", "strict_press", "hip_thrust", "bar_rdl",
                "front_plank", "dips", "goblet_squat",
            ),
            ExerciseMotions.CANDIDATE_COMPLETE_IDS,
        )
        assertEquals(listOf("leg_press", "lat_pulldown"), ExerciseMotions.CANDIDATE_BLOCKED_IDS)
        ExerciseMotions.CANDIDATE_COMPLETE_IDS.forEach { id ->
            assertNotNull(id, ExerciseMotions.of(id))
            assertTrue(id, id !in ExerciseMotions.ALL.map { it.exerciseId })
            assertNotNull(id, GuideThumbnails.CANDIDATE_CHOICES[id])
        }
        ExerciseMotions.CANDIDATE_BLOCKED_IDS.forEach { id ->
            assertNull(id, ExerciseMotions.of(id))
            assertFalse(id, GuideThumbnails.CANDIDATE_CHOICES.containsKey(id))
        }
        // CHOICES publics inchangés (égalité avec Guides.IDS conservée).
        assertEquals(
            setOf("bench", "back_squat", "deadlift", "pullup", "pushup"),
            GuideThumbnails.CHOICES.keys,
        )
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
        fixed(Dips, { it.wrist(Near.NEAR) }, "mains sur barres")
        fixed(FrontPlank, { it.wrist(Near.NEAR) }, "avant-bras")
        // Front plank : isométrique — hanche stable sur les phases de maintien.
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
                val thumb = GuideThumbnails.scene(visual, m.exerciseId, theme)
                assertNotNull(m.exerciseId, thumb)
                assertTrue(m.exerciseId, thumb!!.labels.isEmpty())
                assertEquals(m.exerciseId, thumb.viewBox.width, thumb.viewBox.height, 0.01f)
            }
        }
    }

    @Test
    fun anklesStayAboveFloor() {
        ExerciseMotions.CANDIDATES.filter { it.floorY != null }.forEach { m ->
            phases.forEach { p ->
                Near.entries.forEach { s ->
                    assertTrue(
                        "${m.exerciseId} $p $s",
                        m.pose(p).ankle(s).y < m.floorY!! - 30f,
                    )
                }
            }
        }
    }
}
