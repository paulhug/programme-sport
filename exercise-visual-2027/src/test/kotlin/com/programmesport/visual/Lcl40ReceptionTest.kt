package com.programmesport.visual

import com.programmesport.ContentPack
import com.programmesport.anatomy.*
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

/**
 * Réception L-CL-40 : corrections ciblées des 4 postures à lecture incertaine
 * (hip90, thoracic, turkish_getup, db_fly). Statut toujours CANDIDAT pour Codex.
 * SYNTHESIS_UNREVIEWED — revue visuelle, pas validation professionnelle.
 */
class Lcl40ReceptionTest {
    private val ids = listOf("hip90", "thoracic", "turkish_getup", "db_fly")

    @Test fun fourCorrectedPosesLoadWithoutBlockingIssues() {
        val catalogue = ContentPack.load().exercises.map { it.id }.toSet()
        ids.forEach { id ->
            assertTrue(id, id in catalogue)
            val figure = requireNotNull(IllustrationReview2027.authored(id))
            assertEquals(id, figure.spec.id)
            assertTrue("$id blocking=${figure.blocking}", figure.blocking.isEmpty())
            assertTrue(id, figure.spec.noteFr!!.contains("pas une validation professionnelle"))
            assertTrue(id, figure.spec.noteFr!!.contains("SYNTHESIS_UNREVIEWED"))
        }
    }

    @Test fun hip90AlternatesHipsNotArms() {
        val figure = requireNotNull(IllustrationReview2027.authored("hip90"))
        val spec = figure.spec
        assertEquals("front", spec.view)
        assertEquals(12f, spec.frames[0].yaw, 0.1f)
        // Même tronc nominal et mêmes épaules sur les images basculées : le geste est aux hanches.
        val f0 = spec.frames[0]; val f1 = spec.frames[1]; val f2 = spec.frames[2]
        assertEquals(f0.near.shoulder, f1.near.shoulder, 0.1f)
        assertEquals(f0.near.shoulderAbduction, f1.near.shoulderAbduction, 0.1f)
        assertEquals(f1.near.shoulder, f2.near.shoulder, 0.1f)
        assertTrue(abs(f1.near.hipHorizontal) > 20f || abs(f1.near.hipRotation) > 20f)
        assertTrue(abs(f2.near.hipHorizontal) > 20f || abs(f2.near.hipRotation) > 20f)
        // Bascule opposée des genoux (milieu relatif).
        fun mid(i: Int): Float {
            val b = figure.bodies[i]
            return (b.knee.getValue(Near.NEAR).x + b.knee.getValue(Near.FAR).x) / 2f - b.pelvis.x
        }
        // bodies indexés par frame (3 frames), pas par sequence
        assertTrue("bascule 0→1 ${mid(1) - mid(0)}", mid(1) - mid(0) > 60f)
        assertTrue("bascule 0→2 ${mid(0) - mid(2)}", mid(0) - mid(2) > 60f)
        assertTrue(spec.frames.all { "near_hand" in it.contacts && "seat" in it.contacts })
    }

    @Test fun thoracicEstablishesSideLyingThenOpensFromAbove() {
        val figure = requireNotNull(IllustrationReview2027.authored("thoracic"))
        val spec = figure.spec
        assertEquals("flank", spec.frames[0].view)
        assertEquals("top", spec.frames[1].view)
        assertTrue(abs(spec.frames[1].trunkTwist) >= 40f)
        assertTrue(abs(spec.frames[1].far!!.shoulderHorizontal) > 80f)
        assertTrue("near_knee" in spec.frames[0].contacts)
        assertTrue("near_knee" in spec.frames[1].contacts)
    }

    @Test fun turkishGetupShowsElbowThenHandBeforeKneelAndStand() {
        val figure = requireNotNull(IllustrationReview2027.authored("turkish_getup"))
        val spec = figure.spec
        assertEquals(5, spec.frames.size)
        assertEquals("flank", spec.frames[0].view)
        assertTrue("far_forearm" in spec.frames[1].contacts)
        assertTrue("far_hand" in spec.frames[2].contacts)
        assertTrue("far_knee" in spec.frames[3].contacts)
        assertTrue(spec.held.any { it.kind == "kettlebell" })
        assertTrue(spec.held.none { it.kind == "dumbbell" })
        assertTrue(spec.noteFr!!.contains("kettlebell"))
        assertFalse(spec.noteFr!!.contains("haltère") || spec.noteFr!!.contains("Haltère"))
        assertTrue(spec.noteFr!!.contains("flanc") || spec.noteFr!!.contains("décubitus"))
        assertTrue(figure.bodies[4].grip(Near.NEAR).y < figure.bodies[4].headPivot.y - 150f)
        // La boule FrontKit pend sous le poing. Elle doit rester sur l'avant-bras porteur, pas dans la tête.
        figure.bodies.forEachIndexed { i, b ->
            val grip = b.grip(Near.NEAR)
            val ball = grip + V3(0f, AuthoredWorld2027.KB_REACH, 0f)
            val elbow = b.elbow.getValue(Near.NEAR)
            val wrist = b.wrist.getValue(Near.NEAR)
            val along = wrist - elbow
            val t = (((ball - elbow).let { it.x * along.x + it.y * along.y + it.z * along.z }) / (along.length * along.length)).coerceIn(0f, 1f)
            val off = (ball - (elbow + along * t)).length
            assertTrue("étape $i : boule à ${off.toInt()} de l'avant-bras", off <= AuthoredWorld2027.KB_R)
            assertTrue("étape $i : la boule doit pendre sous la prise", ball.y > grip.y + 40f)
            assertTrue("étape $i : boule dans la tête", (ball - b.headPivot).length > AuthoredWorld2027.KB_R + 40f)
        }
    }

    @Test fun dbFlyUsesFlankThenTopToShowOpenAndClose() {
        val figure = requireNotNull(IllustrationReview2027.authored("db_fly"))
        val spec = figure.spec
        assertEquals("flank", spec.frames[0].view)
        assertEquals("top", spec.frames[1].view)
        assertEquals("top", spec.frames[2].view)
        assertTrue(spec.held.any { it.kind == "dumbbell" })
        assertTrue(spec.supports.any { it.kind == "bench" })
        // Image 0 fermée, image 1 ouverte (shoulderHorizontal plus proche de 0 = plus ouvert).
        assertTrue(spec.frames[0].near.shoulderHorizontal < -60f)
        assertTrue(abs(spec.frames[1].near.shoulderHorizontal) < 20f)
        assertTrue(spec.frames[2].near.shoulderHorizontal < -60f)
    }

    @Test fun correctedThemeRendersMatchDeliveredEvidence() {
        val anatomy = AnatomyV2.default
        val visual = ExerciseVisual2027(anatomy.taxonomy, anatomy.exercises)
        val root40 = File("../docs/evidence/grokbot/croquis-20261025/L-CL-40/rendus-themes")
        val rootKb = File("../docs/evidence/grokbot/croquis-20261025/L-CL-41/rendus-themes")
        ids.forEach { id ->
            val root = if (id == "turkish_getup") rootKb else root40
            val figure = requireNotNull(IllustrationReview2027.authored(id))
            val steps = figure.spec.sequence?.size ?: figure.spec.frames.size
            listOf(AnatomyTheme.LIGHT to "light", AnatomyTheme.DARK to "dark").forEach { (theme, directory) ->
                val painter = FigurePainter(anatomy.taxonomy, AnatomyPalette2027.of(theme))
                val names = (0 until steps).map { "step-$it" to it } + listOf("thumb" to 1.coerceAtMost(steps - 1))
                names.forEach { (name, step) ->
                    val thumb = name == "thumb"
                    val scene = AuthoredPose2027.scene(visual, painter, figure, id, theme, step, thumb)
                    val svg = AnatomySvg2027.ops(listOf(scene.ops), listOf(0f to 0f), scene.viewBox, scene.background,
                        if (thumb) 320 else 640, if (thumb) 320 else 480, id)
                    val delivered = File(root, "$id/$directory/$name.svg").readText()
                    assertTrue("$id/$directory/$name", AuthoredRenderLock2027.same(
                        AuthoredRenderLock2027.signature(delivered), AuthoredRenderLock2027.signature(svg)))
                }
            }
        }
    }
}
