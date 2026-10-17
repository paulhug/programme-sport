package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.visual.SketchPosture
import kotlin.collections.getValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Planches redessinées avec le personnage 2027 (L-CL-17). Prouvé : chaque exercice converti se dessine (fiche et
 * vignette, chaque image, clair et sombre) ; la fiche montre la figure 2027 avec sa description ; les étapes de la
 * planche restent (texte, puces, animation) ; une planche LEGACY admise conserve son dessin. La conversion historique reste testée comme outil de relecture.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h1600dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SketchFigure2027JourneyTest {
    @get:Rule val compose = createComposeRule()

    private val covered = ExerciseSketches.keys.filter(SketchFigureCache::covers).sorted()

    @Test fun theFirstLotIsTheReviewedOneAndEveryFigureRenders() {
        assertEquals(35, covered.size)
        assertTrue("wall_pushup" in covered)
        SketchFigureCache.REVIEWED_OUT.forEach { assertTrue("$it écarté à la relecture", it !in covered) }
        covered.forEach { id ->
            assertTrue(id, SketchFigureCache.posture(id) in setOf(SketchPosture.UPRIGHT, SketchPosture.PRONE, SketchPosture.SUPINE))
            val frames = ExerciseSketches.getValue(id).distinctFrames().size
            for (dark in listOf(false, true)) {
                (0 until frames).forEach { f -> assertTrue("$id/$f", SketchFigureCache.get(SketchFigureCache.Key(id, dark, false, f)) != null) }
                assertTrue("$id vignette", SketchFigureCache.get(SketchFigureCache.Key(id, dark, true, 1)) != null)
            }
        }
        // Un décor non converti garde sa planche.
        assertTrue(ExerciseSketches.keys.any { !SketchFigureCache.covers(it) && SketchFigureCache.get(SketchFigureCache.Key(it, false, false)) == null })
    }

    @Test fun theSheetShowsThe2027FigureAndKeepsItsSteps() {
        // Rendu hors fil déjà prouvé ci-dessus ; ici, cache préparé : la fiche lit la figure sans attendre.
        (0..1).forEach { SketchFigureCache.get(SketchFigureCache.Key("wall_pushup", false, false, it, "Pompe au mur")) }
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                androidx.compose.foundation.layout.Column { SketchCard(ExerciseSketches.getValue("wall_pushup"), "wall_pushup", "Pompe au mur") }
            }
        }
        compose.waitUntil(10_000) { compose.onAllNodes(hasContentDescription("Pompe au mur, vue de profil.", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        val said = compose.onAllNodes(hasContentDescription("Pompe au mur, vue de profil.", substring = true)).fetchSemanticsNodes().first()
            .config[SemanticsProperties.ContentDescription].single()
        assertTrue(said, said.endsWith("Illustration synthétique rédigée en angles articulaires et relue visuellement ; elle n'est pas validée par un professionnel."))
        compose.onNodeWithText("Position de départ en transparence", substring = true).assertExists()
        compose.onNodeWithTag("sketch-phase-1").performClick()
        compose.onNodeWithTag("sketch-caption").assertTextContains("2/", substring = true)
        compose.onNodeWithTag("sketch-phase-0").performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(hasContentDescription("Pompe au mur", substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun anAdmittedLegacyExerciseKeepsItsOriginalDrawing() {
        val id = ExerciseSketches.keys.first { ExerciseIllustration2027.kind(it) == IllustrationKind.LEGACY && !SketchFigureCache.covers(it) }
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                androidx.compose.foundation.layout.Column { SketchCard(ExerciseSketches.getValue(id), id, "Exercice") }
            }
        }
        compose.waitForIdle()
        compose.onAllNodes(hasContentDescription("vue de profil", substring = true)).assertCountEquals(0)
        compose.onNodeWithText("Athlète violet", substring = true).assertExists()
    }
}
