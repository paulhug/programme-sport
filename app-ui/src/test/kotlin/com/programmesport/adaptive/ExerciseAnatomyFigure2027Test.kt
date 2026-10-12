package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.programmesport.*
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * R22 côté Android : [rememberExerciseAnatomyFigure] prépare la VRAIE carte (atlas [TodayAnatomy.shared], rejeu natif
 * [NativeDrawOps]) hors fil principal. Une fiche d'exercice connu la montre avec sa légende en mots, en clair et en
 * sombre, à 360 dp × police 200 % ; un exercice sans anatomie connue garde sa liste écrite, sans carte ni espace vide.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExerciseAnatomyFigure2027Test {
    @get:Rule val compose = createComposeRule()

    private val pack: Pack by lazy {
        val text = ExerciseAnatomyFigure2027Test::class.java.getResourceAsStream("/base-fr.json")?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: java.io.File("content/src/main/resources/base-fr.json").readText()
        Codec.json.decodeFromString(Pack.serializer(), text)
    }

    private fun sheet(exercise: Exercise, dark: Boolean, fontScale: Float = 1f) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ExercisePedagogy2027(exercise, pack, hasFullGuide = false, anatomy = rememberExerciseAnatomyFigure(exercise.id))
                }
            }
        }
    }

    /** La préparation tourne sur Dispatchers.Default : on attend son retour, borné. */
    private fun awaitFigure() = compose.waitUntil(20_000) { compose.onAllNodesWithTag("exercise-anatomy-figure").fetchSemanticsNodes().isNotEmpty() }

    private fun exerciseWithAnatomy(): Exercise =
        pack.exercises.firstOrNull { it.id == "bench" && (TodayAnatomy.shared.catalog[it.id] != null) }
            ?: pack.exercises.first { (TodayAnatomy.shared.catalog[it.id] != null) }

    private fun assertFigureShown() {
        awaitFigure()
        compose.onNodeWithTag("exercise-anatomy").assertExists()
        val said = compose.onNodeWithTag("exercise-anatomy-figure").fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString()
        assertTrue(said, said.contains("Carte des muscles") && said.contains("liste qui suit"))
        val figure = compose.onNodeWithTag("exercise-anatomy-figure").fetchSemanticsNode().boundsInRoot
        assertTrue("la carte occupe une surface réelle : $figure", figure.width > 0f && figure.height > 0f)
        val names = compose.onNodeWithTag("exercise-muscles-primary", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val map = compose.onNodeWithTag("exercise-anatomy").fetchSemanticsNode().boundsInRoot
        assertTrue("la carte précède les noms écrits", map.bottom <= names.top + 0.5f)
    }

    @Test fun aKnownExerciseShowsTheRealAtlasInLightTheme() {
        sheet(exerciseWithAnatomy(), dark = false)
        assertFigureShown()
    }

    @Test fun aKnownExerciseShowsTheRealAtlasInDarkThemeAtLargeFont() {
        sheet(exerciseWithAnatomy(), dark = true, fontScale = 2f)
        assertFigureShown()
    }

    @Test fun anExerciseWithoutKnownAnatomyKeepsItsWrittenListOnly() {
        val bare = pack.exercises.firstOrNull { !(TodayAnatomy.shared.catalog[it.id] != null) }
            ?: exerciseWithAnatomy().copy(id = "exercice-sans-anatomie-test")
        sheet(bare, dark = false)
        compose.waitForIdle()
        Thread.sleep(500)
        compose.waitForIdle()
        compose.onAllNodesWithTag("exercise-anatomy").assertCountEquals(0)
        compose.onAllNodesWithTag("exercise-anatomy-figure").assertCountEquals(0)
    }
}
