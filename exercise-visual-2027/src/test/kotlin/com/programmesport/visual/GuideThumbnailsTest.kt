package com.programmesport.visual

import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.visual.guide.Guides
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Recette 0.46 (WC-G46-PED-01) : la vignette d'un exercice guidé est sa figure, pas un autre dessin. */
class GuideThumbnailsTest {
    private val a = AnatomyV2.default
    private val visual = ExerciseVisual2027(a.taxonomy, a.exercises)

    @Test fun everyGuideHasAThumbnailCutFromItsOwnFigure() {
        assertEquals(Guides.IDS.toSet(), GuideThumbnails.CHOICES.keys)
        for (id in Guides.IDS) for (theme in AnatomyTheme.entries) {
            val motion = ExerciseMotions.of(id)!!
            val choice = GuideThumbnails.CHOICES.getValue(id)
            val thumb = GuideThumbnails.scene(visual, id, theme)!!
            // Mêmes opérations de dessin que la figure de la fiche à la même phase : rien n'est redessiné.
            fun svg(ops: List<com.programmesport.anatomy.DrawOp>) = AnatomySvg2027.ops(listOf(ops), listOf(0f to 0f), thumb.viewBox, null, 64, 64, id)
            assertEquals(id, svg(visual.render(motion, theme, GuideThumbnails.options(choice)).ops), svg(thumb.ops))
            assertTrue("aucun texte dans une vignette", thumb.labels.isEmpty())
            assertEquals("cadre carré", thumb.viewBox.width, thumb.viewBox.height, 0.01f)
            val body = BodyBounds.of(motion.pose(choice.phase))
            assertTrue("$id : le corps entier est dans le cadre", body.left >= thumb.viewBox.left - 0.5f && body.right <= thumb.viewBox.right + 0.5f &&
                body.top >= thumb.viewBox.top - 0.5f && body.bottom <= thumb.viewBox.bottom + 0.5f)
            assertTrue(choice.phase in motion.phases.map { it.at })
            assertEquals(choice.phaseFr, motion.phases.first { it.at == choice.phase }.labelFr)
        }
    }

    @Test fun anExerciseWithoutGuideKeepsItsSheetDrawing() {
        assertNull(GuideThumbnails.scene(visual, "lunge", AnatomyTheme.LIGHT))
    }
}
