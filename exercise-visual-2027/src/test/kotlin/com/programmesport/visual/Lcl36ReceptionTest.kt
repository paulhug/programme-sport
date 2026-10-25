package com.programmesport.visual

import com.programmesport.ContentPack
import com.programmesport.anatomy.*
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class Lcl36ReceptionTest {
    private val ids = listOf("arm_circle", "reverse_fly", "side_plank", "cat_cow", "cable_crunch", "lateral_raise", "cossack", "lateral_lunge", "wall_slide")

    @Test fun nineAdmissionsLoadFromTheCatalogueAndKeepTheirOwnSequenceAndLimits() {
        val catalogue = ContentPack.load().exercises.map { it.id }.toSet()
        ids.forEach { id ->
            assertTrue(id, id in catalogue)
            assertEquals(id, IllustrationShow.AUTHORED, IllustrationReview2027.effectiveEntries.getValue(id).show)
            val spec = requireNotNull(IllustrationReview2027.authored(id)).spec
            assertEquals(id, spec.id)
            assertEquals(id, 3, spec.sequence!!.size)
            assertTrue(id, spec.noteFr!!.contains("pas une validation professionnelle"))
            assertFalse(id, IllustrationReview2027.declarations.entries.containsKey(id))
        }
        listOf("lateral_raise", "cossack", "lateral_lunge", "wall_slide").forEach {
            assertEquals(it, IllustrationShow.LEGACY, IllustrationReview2027.register.entries.getValue(it).show)
        }
    }

    @Test fun everyStepAndThumbnailMatchesTheDeliveredLightAndDarkRender() {
        val anatomy = AnatomyV2.default
        val visual = ExerciseVisual2027(anatomy.taxonomy, anatomy.exercises)
        val root = File("../docs/evidence/grokbot/croquis-20261025/L-CL-36/rendus-themes")
        ids.forEach { id ->
            val figure = requireNotNull(IllustrationReview2027.authored(id))
            listOf(AnatomyTheme.LIGHT to "light", AnatomyTheme.DARK to "dark").forEach { (theme, directory) ->
                val painter = FigurePainter(anatomy.taxonomy, AnatomyPalette2027.of(theme))
                listOf("step-0" to 0, "step-1" to 1, "step-2" to 2, "thumb" to 1).forEach { (name, step) ->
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

    @Test fun frontalAnglesAndSideBendingAreRecognizedWithoutInventingElbowMotion() {
        val rest = FrameSpec(near = LimbSpec())
        listOf(LimbSpec(shoulderAbduction = 68f), LimbSpec(hipAbduction = 30f),
            LimbSpec(shoulderRotation = 40f), LimbSpec(hipRotation = 20f)).forEach { limb ->
            assertTrue(AuthoredPose2027.change(rest, rest.copy(near = limb)) >= 20f)
            assertTrue(AuthoredPose2027.change(rest, rest.copy(far = limb)) >= 20f)
        }
        assertEquals(72f, AuthoredPose2027.change(rest, rest.copy(trunkSide = 72f)), 0f)
        assertEquals(0f, AuthoredPose2027.change(rest, rest), 0f)
    }
}
