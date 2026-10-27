package com.programmesport.visual

import com.programmesport.ContentPack
import com.programmesport.anatomy.*
import java.io.File
import org.junit.Assert.*
import org.junit.Test

/**
 * Réception L-CL-38 : 13 postures sur le moteur figures intégré (vues face/dos/top,
 * matériel frontal, poulies, machines, trunkTwist, vues par étape).
 * SYNTHESIS_UNREVIEWED — revue visuelle, pas validation professionnelle.
 */
class Lcl38ReceptionTest {
    private val ids = listOf(
        "arnold_press", "cable_fly", "cable_lateral", "pec_deck", "reverse_pec_deck",
        "hip_abduction", "hip_adduction", "db_fly", "pallof", "woodchop",
        "thoracic", "turkish_getup", "hip90",
    )

    @Test fun thirteenAdmissionsLoadFromTheCatalogueAndKeepNotes() {
        val catalogue = ContentPack.load().exercises.map { it.id }.toSet()
        ids.forEach { id ->
            assertTrue(id, id in catalogue)
            assertEquals(id, IllustrationShow.AUTHORED, IllustrationReview2027.effectiveEntries.getValue(id).show)
            val figure = requireNotNull(IllustrationReview2027.authored(id))
            assertEquals(id, figure.spec.id)
            assertTrue(id, figure.blocking.isEmpty())
            assertTrue(id, figure.spec.noteFr!!.contains("pas une validation professionnelle"))
            assertFalse(id, IllustrationReview2027.declarations.entries.containsKey(id))
        }
        assertTrue(IllustrationReview2027.declarations.entries.isEmpty())
    }

    @Test fun frontEquipmentCapabilitiesAreUsedWhereRequired() {
        val arnold = requireNotNull(IllustrationReview2027.authored("arnold_press")).spec
        assertEquals("front", arnold.view)
        assertTrue(arnold.held.any { it.kind == "dumbbell" })
        assertTrue(arnold.supports.any { it.kind == "bench" })
        assertTrue(arnold.supports.any { it.kind == "backrest" })

        val fly = requireNotNull(IllustrationReview2027.authored("cable_fly")).spec
        assertEquals(2, fly.supports.count { it.kind == "pulley" })

        val pec = requireNotNull(IllustrationReview2027.authored("pec_deck")).spec
        assertEquals(2, pec.supports.count { it.kind == "lever" })

        val db = requireNotNull(IllustrationReview2027.authored("db_fly")).spec
        // L-CL-40 : flanc pour établir le banc, puis dessus pour l'ouverture.
        assertEquals("flank", db.frames[0].view)
        assertEquals("top", db.frames[1].view)

        val tgu = requireNotNull(IllustrationReview2027.authored("turkish_getup")).spec
        // L-CL-40 : flanc pour établir le décubitus (top restait ambigu).
        assertEquals("flank", tgu.frames[0].view)
        assertNull(tgu.frames[1].view)
        assertEquals(5, tgu.frames.size)

        val hip = requireNotNull(IllustrationReview2027.authored("hip90")).spec
        assertEquals("front", hip.view)
        assertTrue(hip.frames[1].near.hipHorizontal != 0f || hip.frames[1].near.hipRotation != 0f)
        // Pas un geste de bras pour simuler la hanche : les épaules restent en appui au sol.
        assertTrue(hip.frames.all { "near_hand" in it.contacts && "seat" in it.contacts })
    }

    private val correctedLcl40 = setOf("hip90", "thoracic", "turkish_getup", "db_fly")

    @Test fun everyStepAndThumbnailMatchesTheDeliveredLightAndDarkRender() {
        val anatomy = AnatomyV2.default
        val visual = ExerciseVisual2027(anatomy.taxonomy, anatomy.exercises)
        val root38 = File("../docs/evidence/grokbot/croquis-20261025/L-CL-38/rendus-themes")
        val root40 = File("../docs/evidence/grokbot/croquis-20261025/L-CL-40/rendus-themes")
        ids.forEach { id ->
            val root = when (id) {
                "turkish_getup" -> File("../docs/evidence/grokbot/croquis-20261025/L-CL-41/rendus-themes")
                in correctedLcl40 -> root40
                else -> root38
            }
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
