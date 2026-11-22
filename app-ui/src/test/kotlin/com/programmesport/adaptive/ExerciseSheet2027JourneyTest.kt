package com.programmesport.adaptive

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.experience.pedagogy.*
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Fiche d'exercice 2027 (PEDAGOGY-2027) : la fiche essentielle montre son niveau, son but, chaque
 * erreur suivie de sa correction, quand s'arrêter et sa provenance ; une fiche du catalogue garde la
 * même structure sans inventer de correction. Les titres de section sont des titres pour TalkBack.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExerciseSheet2027JourneyTest {
    @get:Rule val compose = createComposeRule()

    private fun exercise(id: String, fr: String, technique: Technique) =
        Exercise(id, fr, fr, emptyList(), "strength", emptySet(), emptyMap(), emptyMap(), emptySet(), technique)
    private val catalogueTechnique = Technique("Installez-vous sur la machine réglée.", "Poussez puis revenez.", "Respirez régulièrement.",
        "Ne pas verrouiller les coudes. Ne pas décoller le dos.", "Interrompre en cas de douleur.", "Ajouter une variable à la fois.", "Réduire la charge.",
        steps = listOf("Réglez le siège.", "Poussez les poignées.", "Revenez lentement."))
    /** Ressource embarquée (Android) ; sur le banc desktop, la source du dépôt. */
    private fun guide(id: String) = runCatching { EssentialGuides.of(id) }.getOrNull()
        ?: EssentialGuide.parse(File("experience-2027/src/main/resources/pedagogy/$id.json").readText())

    private fun show(scene: ExerciseSheetScene) = compose.setContent {
        MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
            Column(Modifier.verticalScroll(rememberScrollState())) { ExerciseSheet2027(scene) }
        }
    }

    @Test fun anEssentialSheetTeachesAndSaysWhereItComesFrom() {
        val dips = guide("dips")
        show(ExerciseSheets.of(exercise("dips", "Dips aux barres parallèles", catalogueTechnique), dips, hasFullGuide = false))
        compose.onNodeWithTag("exercise-sheet-tier").assertTextContains("Fiche essentielle 2027", ignoreCase = true)
        compose.onNodeWithTag("exercise-sheet-purpose").assertTextEquals(dips.purposeFr)
        dips.errors.forEach { compose.onNodeWithText("→ ${it.fixFr}").assertExists() }
        compose.onNodeWithText(dips.stopFr).assertExists()
        compose.onNodeWithTag("exercise-sheet-provenance").assertTextContains("non relue par un professionnel", substring = true)
        compose.onNodeWithText("Séries, répétitions, charges, allures et repos", substring = true).assertExists()
        val headings = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).fetchSemanticsNodes().size
        assertTrue("titres de section lus comme titres : $headings", headings >= 7)
        compose.onAllNodesWithTag("exercise-sheet-coached").assertCountEquals(0)
    }

    @Test fun aTechnicalLiftSaysToLearnItWithSomeoneFirst() {
        val swing = guide("kb_swing")
        val technique = catalogueTechnique.copy(progression = "Apprentissage technique accompagné avant un travail chargé ou chronométré.")
        show(ExerciseSheets.of(exercise("kb_swing", "Balancement de kettlebell", technique), swing, hasFullGuide = false))
        compose.onNodeWithTag("exercise-sheet-coached").assertExists()
        compose.onNodeWithText(ExerciseSheets.COACHED_FR).assertExists()
        compose.onNodeWithText("À apprendre accompagné").assertExists()
    }

    @Test fun aCatalogueSheetKeepsTheStructureWithoutInventingCorrections() {
        show(ExerciseSheets.of(exercise("chest_press", "Développé à la machine", catalogueTechnique), null, hasFullGuide = false))
        compose.onNodeWithTag("exercise-sheet-tier").assertTextContains("Fiche du catalogue", ignoreCase = true)
        compose.onAllNodesWithTag("exercise-sheet-purpose").assertCountEquals(0)
        compose.onNodeWithText("Ne pas verrouiller les coudes.").assertExists()
        assertEquals("aucune correction inventée", 0, compose.onAllNodesWithText("→ ", substring = true).fetchSemanticsNodes().size)
        compose.onNodeWithText("Réglez le siège.").assertExists()
        compose.onNodeWithTag("exercise-sheet-provenance").assertTextContains("en attente d’une fiche essentielle", substring = true)
    }
    @Test fun coachingAndSectionsRemainReadableAtFontScaleTwo() {
        compose.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides
                androidx.compose.ui.unit.Density(density.density, 2f)) {
                MaterialTheme(colorScheme=sportColors(true), typography=SportTypography, shapes=SportShapes) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        ExerciseSheet2027(ExerciseSheets.of(exercise("kb_swing", "Balancement de kettlebell", catalogueTechnique), guide("kb_swing"), false))
                    }
                }
            }
        }
        compose.onNodeWithText("À apprendre accompagné").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("exercise-sheet-provenance").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(guide("kb_swing").stopFr).performScrollTo().assertIsDisplayed()
    }

    @Test fun theRealExerciseDetailLoadsRepresentativeFamiliesAndKeepsItsReturn() {
        val pack=com.programmesport.ContentPack.load()
        var id by androidx.compose.runtime.mutableStateOf("bench")
        var returns=0
        compose.setContent {
            MaterialTheme(colorScheme=sportColors(false), typography=SportTypography, shapes=SportShapes) {
                androidx.compose.runtime.key(id) { ExerciseDetailScreen(pack.exercises.first { it.id==id }, "Retour au contexte") { returns++ } }
            }
        }
        listOf("bench","db_bench","leg_press","dips","ankle","bike_easy","run","power_snatch","front_plank").forEach { next ->
            compose.runOnIdle { id=next }
            println("EXERCISE_SHEET_REAL_DETAIL id=$next")
            if (ExerciseIllustration2027.kind(next) == IllustrationKind.GUIDE) {
                // The guide is built off main. Its placeholder has a different height;
                // await the published frame before scrolling to the sections below it.
                compose.awaitOrDump("$next : guide prêt avant lecture de la fiche") {
                    compose.onAllNodesWithTag("exercise-explorer").fetchSemanticsNodes().firstOrNull()
                        ?.config?.getOrNull(androidx.compose.ui.semantics.SemanticsActions.CustomActions)
                        ?.any { it.label.startsWith("Voir : ") } == true
                }
            }
            compose.onNodeWithTag("exercise-sheet-tier").performScrollTo()
            compose.awaitOrDump("$next : en-tête de fiche visible après transition") {
                compose.onNodeWithTag("exercise-sheet-tier").isDisplayed()
            }
            compose.onNodeWithTag("exercise-sheet-tier").performScrollTo().assertIsDisplayed()
            // Inspect the actual readable text, rather than requiring its entire tinted
            // container to fit inside the viewport after a long guide.
            val exercise = pack.exercises.first { it.id == next }
            val sheet = ExerciseSheets.of(exercise, EssentialGuides.of(next), ExplorerGuides.has(next))
            // The discovery stage quotes the same stop rule. Assert the sheet's own block, once.
            compose.onNodeWithTag("exercise-sheet-stop").performScrollTo().assertIsDisplayed()
            // The stop block can intersect the viewport while its own paragraph is below it.
            // Scroll the actual safety text into view, retaining both display assertions.
            compose.onNode(hasAnyAncestor(hasTestTag("exercise-sheet-stop")) and hasText(sheet.stopFr)).performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("exercise-sheet-provenance").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("return-from-exercise").performClick()
        }
        assertEquals(9,returns)
    }

}
