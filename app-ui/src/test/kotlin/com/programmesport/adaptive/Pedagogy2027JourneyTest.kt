package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import com.programmesport.*
import com.programmesport.experience.pedagogy.SessionGuides
import com.programmesport.experience.training.PlanPreviews
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Famille 12 — pédagogie (PEDAGOGY-2027 §8 à §10) : la fiche dit la dose de la séance d'où l'on vient (ou son manque),
 * ce que l'exercice demande (poids du corps ou charge, matériel, muscles par rôle), l'étape d'apprentissage (une autre
 * se lit sans verrou) ; un mot du lexique s'ouvre sur place ; l'aperçu d'une séance s'explique sans la quitter.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Pedagogy2027JourneyTest {
    @get:Rule val compose = createComposeRule()

    private val pack: Pack by lazy {
        val text = Pedagogy2027JourneyTest::class.java.getResourceAsStream("/base-fr.json")?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: java.io.File("content/src/main/resources/base-fr.json").readText()
        Codec.json.decodeFromString(Pack.serializer(), text)
    }
    private val ex by lazy { pack.exercises.associateBy { it.id } }

    private fun step(exercise: String, load: Load, block: Block = Block.MAIN, sets: Int = 4, reps: Int? = 5, seconds: Int? = null, rest: Int = 180, rir: Int? = 2) =
        Step("s-$exercise-$block", exercise, block, sets, reps, seconds, null, load, rest, null, rir, false, null, null, "Consigne.", "But.")

    private fun show(fontScale: Float = 1f, scroll: Boolean = true, content: @androidx.compose.runtime.Composable () -> Unit) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                if (scroll) Column(Modifier.verticalScroll(rememberScrollState())) { content() } else content()
            }
        }
    }

    /** Un texte affiché dans la zone [tag] (les blocs ne fusionnent pas leurs descendants). */
    private fun textIn(tag: String, text: String) =
        compose.onNode(hasText(text, substring = true) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)

    @Test fun aLoadedExerciseOpenedFromASessionSaysItsPrescribedLoadAndItsMuscles() {
        show { ExercisePedagogy2027(ex.getValue("bench"), pack, hasFullGuide = false, step = step("bench", Load(LoadKind.BAR_TOTAL, 57.5))) }
        compose.onNodeWithTag("exercise-dose").assertExists()
        compose.onNodeWithTag("exercise-dose-load").assertTextContains("57,5 kg", substring = true)
        textIn("exercise-facts", "Avec charge").assertExists()
        compose.onNodeWithTag("exercise-muscles-primary", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("learning-stage-label").assertTextEquals("Découverte")
        compose.onAllNodesWithTag("exercise-anatomy").assertCountEquals(0)
    }

    /**
     * R22 : la carte des muscles (préparée par l'hôte) se place sous le mouvement, avant les noms écrits ; sa légende dit
     * chaque couleur en mots, TalkBack lit ce qu'elle montre et où sont les noms. Ici, une figure de DÉMONSTRATION.
     */
    @Test fun theMuscleMapSitsAboveTheWrittenNamesAndSaysItsColours() {
        val legend = listOf(com.programmesport.anatomy.HighlightRole.PRIMARY, com.programmesport.anatomy.HighlightRole.SECONDARY).map {
            com.programmesport.anatomy.LegendItem(it, it.labelFr, com.programmesport.anatomy.Argb.rgb(0xF2533A))
        }
        show { ExercisePedagogy2027(ex.getValue("bench"), pack, hasFullGuide = false,
            anatomy = ExerciseAnatomyFigure(legend) { m -> androidx.compose.foundation.layout.Box(m.testTag("demo-figure")) }) }
        compose.onNodeWithTag("demo-figure", useUnmergedTree = true).assertExists()
        textIn("exercise-anatomy", "Muscle principal").assertExists()
        textIn("exercise-anatomy", "Muscle secondaire").assertExists()
        val said = compose.onNodeWithTag("exercise-anatomy-figure").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.ContentDescription].joinToString()
        org.junit.Assert.assertTrue(said, said.contains("muscle principal") && said.contains("liste qui suit"))
        val map = compose.onNodeWithTag("exercise-anatomy").fetchSemanticsNode().boundsInRoot
        val names = compose.onNodeWithTag("exercise-muscles-primary", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertTrue("la carte précède les noms", map.bottom <= names.top + 0.5f)
    }

    @Test fun aMissingLoadIsSaidNeverInvented() {
        show { ExercisePedagogy2027(ex.getValue("bench"), pack, hasFullGuide = false, step = step("bench", Load(LoadKind.BAR_TOTAL, null))) }
        compose.onNodeWithTag("exercise-dose-missing", useUnmergedTree = true).assertTextContains("Charge non prescrite", substring = true)
    }

    @Test fun aBodyweightExerciseOpenedOutsideASessionHasNoDose() {
        show { ExercisePedagogy2027(ex.getValue("pushup"), pack, hasFullGuide = false) }
        compose.onAllNodesWithTag("exercise-dose").assertCountEquals(0)
        textIn("exercise-facts", "Poids du corps").assertExists()
    }

    @Test fun anotherStageCanBeReadAndTheJournalStageStaysSaid() {
        val day = 86_400_000L
        val journal = (1..5).map { i ->
            Activity("a$i", "strength", i * day, "Europe/Paris", sources = emptyList(),
                sets = listOf(SetResult("r$i", "s", "squat", Block.MAIN, 1, i * day, Load(LoadKind.BODYWEIGHT), reps = 8, techniqueOk = true)))
        }
        show { ExercisePedagogy2027(ex.getValue("squat"), pack, hasFullGuide = false, activities = journal, now = 10 * day) }
        compose.onNodeWithTag("learning-stage-label").assertTextEquals("Consolidation")
        compose.onNodeWithTag("learning-stage-MASTERY").performScrollTo().performClick()
        compose.onNodeWithTag("learning-stage-label").assertTextEquals("Perfectionnement")
        compose.onNodeWithTag("learning-stage-why", useUnmergedTree = true).assertTextContains("celle qui correspond à votre journal est « Consolidation »", substring = true)
    }

    @Test fun aGlossaryWordOpensInPlaceAndCloses() {
        show { ExercisePedagogy2027(ex.getValue("squat"), pack, hasFullGuide = false) }
        compose.onAllNodesWithTag("glossary-definition").assertCountEquals(0)
        val chip = compose.onAllNodes(hasTestTagStartingWith("glossary-term-"))[0]
        chip.performScrollTo().performClick()
        compose.onNodeWithTag("glossary-definition").assertExists()
        chip.performClick()
        compose.onAllNodesWithTag("glossary-definition").assertCountEquals(0)
    }

    @Test fun aSessionExplainsItselfWithoutLeavingThePreview() {
        val plan = pack.templates.first { it.id == "push" }
        val guide = SessionGuides.of(plan, ex, pack.qualities.associate { it.id to it.name }, pack.glossary)
        show(scroll = false) { TrainingPreview2027(PlanPreviews.of(plan, ex), busy = false, error = null, onStart = {}, onDismiss = {}, openExercise = {}, guide = guide) }
        compose.onAllNodesWithTag("session-guide").assertCountEquals(0)
        compose.onNodeWithTag("training-preview-understand").performScrollTo().performClick()
        listOf("warmup", "sequence", "recovery", "effort", "cooldown").forEach { compose.onNodeWithTag("session-guide-$it").assertExists() }
        textIn("session-guide-effort", "RIR 2").assertExists()
        compose.onNodeWithTag("session-glossary").assertExists()
        compose.onNodeWithTag("training-start").assertExists()
    }

    @Test fun atTwiceTheTextSizeOnANarrowScreenEverythingStaysReachable() {
        show(fontScale = 2f) { ExercisePedagogy2027(ex.getValue("bench"), pack, hasFullGuide = false, step = step("bench", Load(LoadKind.BAR_TOTAL, 57.5))) }
        listOf("exercise-dose", "exercise-facts", "learning-stage", "exercise-sheet", "exercise-glossary").forEach {
            compose.onNodeWithTag(it).performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithTag("learning-stage-MASTERY").performScrollTo().assertIsDisplayed()
    }

    private fun hasTestTagStartingWith(prefix: String) = SemanticsMatcher("testTag commence par $prefix") {
        it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.TestTag)?.startsWith(prefix) == true
    }
}
